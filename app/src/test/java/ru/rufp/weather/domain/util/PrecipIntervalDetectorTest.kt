package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.*

/**
 * Тесты детектора интервалов осадков.
 */
class PrecipIntervalDetectorTest {

    @Test
    fun `detectInterval returns null for empty list`() {
        val result = PrecipIntervalDetector.detectInterval(emptyList())
        assertNull(result)
    }

    @Test
    fun `detectInterval returns null when no active hours`() {
        val hours = listOf(
            AggregatedHour(
                time = 1000000L,
                probability = 0.1,
                minProbability = 0.0,
                maxProbability = 0.1,
                spread = 0.0,
                intensity = 0.0,
                type = PrecipType.NONE
            )
        )

        val result = PrecipIntervalDetector.detectInterval(hours)
        assertNull(result)
    }

    @Test
    fun `detectInterval finds single active hour`() {
        val now = 1000000L
        val hours = listOf(
            AggregatedHour(time = now, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN),
            AggregatedHour(time = now + 3600, probability = 0.1, intensity = 0.0, type = PrecipType.NONE)
        )

        val result = PrecipIntervalDetector.detectInterval(hours)

        assertNotNull(result)
        assertEquals(now, result!!.start)
        assertEquals(now + 7200, result.end) // end = active + 1h
        assertEquals(now + 1800, result.peakTime) // peak = time + 30min
    }

    @Test
    fun `detectInterval finds longest continuous run`() {
        val now = 1000000L

        // Run 1: 1 hour
        val run1 = AggregatedHour(time = now, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN)
        // Gap: 1 hour
        val gap = AggregatedHour(time = now + 3600, probability = 0.1, intensity = 0.0, type = PrecipType.NONE)
        // Run 2: 3 hours
        val run2a = AggregatedHour(time = now + 7200, probability = 0.5, intensity = 0.0, type = PrecipType.RAIN)
        val run2b = AggregatedHour(time = now + 10800, probability = 0.7, intensity = 0.2, type = PrecipType.RAIN)
        val run2c = AggregatedHour(time = now + 14400, probability = 0.5, intensity = 0.0, type = PrecipType.RAIN)

        val hours = listOf(run1, gap, run2a, run2b, run2c)

        val result = PrecipIntervalDetector.detectInterval(hours)

        // Run 2 is longer (3 hours vs 1 hour)
        assertNotNull(result)
        assertEquals(now + 7200, result!!.start)
        assertEquals(now + 14400 + 3600, result.end) // end = last + 1h
    }

    @Test
    fun `detectInterval breaks at gap > 1 hour`() {
        val now = 1000000L

        val active1 = AggregatedHour(time = now, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN)
        val gap1 = AggregatedHour(time = now + 3600, probability = 0.1, intensity = 0.0, type = PrecipType.NONE)
        val gap2 = AggregatedHour(time = now + 7200, probability = 0.1, intensity = 0.0, type = PrecipType.NONE)
        val active2 = AggregatedHour(time = now + 10800, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN)

        val hours = listOf(active1, gap1, gap2, active2)

        val result = PrecipIntervalDetector.detectInterval(hours)

        // Both runs are 1 hour, first one wins (or either)
        assertNotNull(result)
        // The longest run is 1 hour (both are equal), so first one found
        assertEquals(now, result!!.start)
    }

    @Test
    fun `detectInterval peak is max probability + intensity`() {
        val now = 1000000L

        val low = AggregatedHour(time = now, probability = 0.5, intensity = 0.0, type = PrecipType.RAIN)
        val high = AggregatedHour(time = now + 3600, probability = 0.7, intensity = 0.3, type = PrecipType.HEAVY_RAIN)
        val mid = AggregatedHour(time = now + 7200, probability = 0.6, intensity = 0.1, type = PrecipType.RAIN)

        val hours = listOf(low, high, mid)

        val result = PrecipIntervalDetector.detectInterval(hours)

        assertNotNull(result)
        // Peak should be at high (0.7 + 0.3 = 1.0 > 0.6 + 0.1 = 0.7 > 0.5)
        assertEquals(now + 3600 + 1800, result!!.peakTime) // peakTime = time + 30min
        assertEquals(1.0, result.peakProbability, 0.001)
    }

    @Test
    fun `detectInterval uses intensity threshold`() {
        val now = 1000000L

        // Not active by probability but active by intensity
        val lowProb = AggregatedHour(
            time = now,
            probability = 0.3,
            intensity = 0.15,
            type = PrecipType.RAIN
        )

        val hours = listOf(lowProb)

        val result = PrecipIntervalDetector.detectInterval(hours)

        assertNotNull(result)
    }

    @Test
    fun `detectInterval type is most common in interval`() {
        val now = 1000000L

        val rain1 = AggregatedHour(time = now, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN)
        val rain2 = AggregatedHour(time = now + 3600, probability = 0.6, intensity = 0.0, type = PrecipType.RAIN)
        val snow = AggregatedHour(time = now + 7200, probability = 0.6, intensity = 0.0, type = PrecipType.SNOW)

        val hours = listOf(rain1, rain2, snow)

        val result = PrecipIntervalDetector.detectInterval(hours)

        assertNotNull(result)
        assertEquals(PrecipType.RAIN, result!!.type) // Rain appears 2 times
    }

    @Test
    fun `detectInterval handles intensity-only active hours`() {
        val now = 1000000L

        val active = AggregatedHour(
            time = now,
            probability = 0.3,
            intensity = 0.2,
            type = PrecipType.DRIZZLE
        )

        val hours = listOf(active)

        val result = PrecipIntervalDetector.detectInterval(hours)

        assertNotNull(result)
        assertEquals(PrecipType.DRIZZLE, result!!.type)
    }
}
