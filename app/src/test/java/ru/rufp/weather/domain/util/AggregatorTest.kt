package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.*

/**
 * Тесты агрегатора осадков.
 * Домен — чистый Kotlin, без Android SDK.
 */
class AggregatorTest {

    @Test
    fun `aggregate returns empty list when no sources`() {
        val result = PrecipitationAggregator.aggregate(emptyMap(), emptyMap())
        assertTrue(result.isEmpty())
    }

    @Test
    fun `aggregate computes weighted probability`() {
        val now = System.currentTimeMillis() / 1000
        val hour1 = now

        val sourceA = listOf(
            HourPoint(
                time = hour1,
                precipProbability = 0.8,
                precipIntensity = 2.0,
                precipType = PrecipType.RAIN,
                temperature = 5.0
            )
        )
        val sourceB = listOf(
            HourPoint(
                time = hour1,
                precipProbability = 0.4,
                precipIntensity = 0.5,
                precipType = PrecipType.NONE,
                temperature = 6.0
            )
        )

        val sourceHours = mapOf(
            "A" to sourceA,
            "B" to sourceB
        )
        val weights = mapOf("A" to 0.6, "B" to 0.4)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        assertEquals(1, result.size)
        // Weighted average: 0.8*0.6 + 0.4*0.4 = 0.48 + 0.16 = 0.64
        assertEquals(0.64, result[0].probability, 0.001)
        // Temperature: 5.0*0.6 + 6.0*0.4 = 3.0 + 2.4 = 5.4
        assertEquals(5.4, result[0].temperature!!, 0.001)
    }

    @Test
    fun `aggregate applies probability fallback when null`() {
        val now = System.currentTimeMillis() / 1000

        val sourceA = listOf(
            HourPoint(
                time = now,
                precipProbability = null,
                precipIntensity = 0.1, // > 0.05 → fallback 0.7
                precipType = PrecipType.RAIN
            )
        )

        val sourceHours = mapOf("A" to sourceA)
        val weights = mapOf("A" to 1.0)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        assertEquals(1, result.size)
        assertEquals(0.7, result[0].probability, 0.001)
    }

    @Test
    fun `aggregate uses 0.05 fallback when intensity is low`() {
        val now = System.currentTimeMillis() / 1000

        val sourceA = listOf(
            HourPoint(
                time = now,
                precipProbability = null,
                precipIntensity = 0.01, // < 0.05 → fallback 0.05
                precipType = null
            )
        )

        val sourceHours = mapOf("A" to sourceA)
        val weights = mapOf("A" to 1.0)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        assertEquals(0.05, result[0].probability, 0.001)
    }

    @Test
    fun `aggregate votes precip type by weights`() {
        val now = System.currentTimeMillis() / 1000

        val sourceRain = listOf(
            HourPoint(time = now, precipProbability = 0.9, precipIntensity = 3.0, precipType = PrecipType.RAIN)
        )
        val sourceSnow = listOf(
            HourPoint(time = now, precipProbability = 0.3, precipIntensity = 0.1, precipType = PrecipType.SNOW)
        )

        val sourceHours = mapOf(
            "rain" to sourceRain,
            "snow" to sourceSnow
        )
        // Rain has higher weight
        val weights = mapOf("rain" to 0.8, "snow" to 0.2)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        assertEquals(PrecipType.RAIN, result[0].type)
    }

    @Test
    fun `aggregate applies HAIL 1.5x multiplier`() {
        val now = System.currentTimeMillis() / 1000

        val sourceRain = listOf(
            HourPoint(time = now, precipProbability = 0.5, precipType = PrecipType.RAIN)
        )
        val sourceHail = listOf(
            HourPoint(time = now, precipProbability = 0.3, precipType = PrecipType.HAIL)
        )

        val sourceHours = mapOf(
            "rain" to sourceRain,
            "hail" to sourceHail
        )
        val weights = mapOf("rain" to 1.0, "hail" to 1.0)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        // HAIL weight = 1.0 * 1.5 = 1.5, RAIN weight = 1.0
        // HAIL wins
        assertEquals(PrecipType.HAIL, result[0].type)
    }

    @Test
    fun `aggregate returns NONE when precip weight < none weight`() {
        val now = System.currentTimeMillis() / 1000

        val sourceNone = listOf(
            HourPoint(time = now, precipProbability = 0.1, precipType = PrecipType.NONE)
        )
        val sourceRain = listOf(
            HourPoint(time = now, precipProbability = 0.3, precipType = PrecipType.RAIN)
        )

        val sourceHours = mapOf(
            "none" to sourceNone,
            "rain" to sourceRain
        )
        val weights = mapOf("none" to 0.9, "rain" to 0.1)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        assertEquals(PrecipType.NONE, result[0].type)
    }

    @Test
    fun `aggregate wet snow logic at marginal temperature`() {
        val now = System.currentTimeMillis() / 1000

        val sourceSnow = listOf(
            HourPoint(time = now, precipProbability = 0.6, precipType = PrecipType.SNOW, temperature = 0.5)
        )
        val sourceRain = listOf(
            HourPoint(time = now, precipProbability = 0.5, precipType = PrecipType.RAIN, temperature = 0.5)
        )

        val sourceHours = mapOf(
            "snow" to sourceSnow,
            "rain" to sourceRain
        )
        val weights = mapOf("snow" to 0.5, "rain" to 0.5)

        val result = PrecipitationAggregator.aggregate(sourceHours, weights)

        // At 0.5°C, snow and rain have equal weight → max group ratio = 0.5 < 0.75 → WET_SNOW
        assertEquals(PrecipType.WET_SNOW, result[0].type)
    }

    @Test
    fun `sourcesDisagree returns true when spread > 0.25 and prob > 0.05`() {
        val hours = listOf(
            AggregatedHour(
                time = System.currentTimeMillis() / 1000,
                probability = 0.6,
                minProbability = 0.2,
                maxProbability = 0.8,
                spread = 0.3,
                intensity = 1.0,
                type = PrecipType.RAIN
            )
        )

        assertTrue(PrecipitationAggregator.sourcesDisagree(hours))
    }

    @Test
    fun `sourcesDisagree returns false when spread is low`() {
        val hours = listOf(
            AggregatedHour(
                time = System.currentTimeMillis() / 1000,
                probability = 0.6,
                minProbability = 0.55,
                maxProbability = 0.65,
                spread = 0.05,
                intensity = 1.0,
                type = PrecipType.RAIN
            )
        )

        assertFalse(PrecipitationAggregator.sourcesDisagree(hours))
    }

    @Test
    fun `aggregate handles single source`() {
        val now = System.currentTimeMillis() / 1000

        val source = listOf(
            HourPoint(
                time = now,
                precipProbability = 0.5,
                precipIntensity = 1.0,
                precipType = PrecipType.RAIN,
                temperature = 3.0,
                windSpeed = 5.0,
                humidity = 80.0,
                pressure = 1013.0
            )
        )

        val result = PrecipitationAggregator.aggregate(
            mapOf("single" to source),
            mapOf("single" to 1.0)
        )

        assertEquals(1, result.size)
        assertEquals(0.5, result[0].probability, 0.001)
        assertEquals(3.0, result[0].temperature!!, 0.001)
        assertEquals(5.0, result[0].windSpeed!!, 0.001)
        assertEquals(80.0, result[0].humidity!!, 0.001)
        assertEquals(1013.0, result[0].pressure!!, 0.001)
    }
}
