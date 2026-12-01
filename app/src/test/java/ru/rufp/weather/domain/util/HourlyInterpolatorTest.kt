package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.HourPoint
import ru.rufp.weather.domain.model.PrecipType

/**
 * Тесты интерполяции HourlyInterpolator.
 */
class HourlyInterpolatorTest {

    @Test
    fun `interpolate returns original point when single point`() {
        val interpolator = HourlyInterpolator()
        val now = 1000000L
        val points = listOf(
            HourPoint(time = now, precipProbability = 0.5, temperature = 5.0)
        )

        val result = interpolator.interpolate(points, now, now + 3600)

        assertEquals(1, result.size)
        assertEquals(now, result[0].time)
        assertEquals(0.5, result[0].precipProbability!!, 0.001)
    }

    @Test
    fun `interpolate produces hourly points between two sources`() {
        val interpolator = HourlyInterpolator()
        val t0 = 1000000L
        val t3 = t0 + 3 * 3600L

        val points = listOf(
            HourPoint(time = t0, precipProbability = 0.0, temperature = 5.0),
            HourPoint(time = t3, precipProbability = 1.0, temperature = 8.0)
        )

        val result = interpolator.interpolate(points, t0, t3)

        // Should produce points at t0, t0+1h, t0+2h, t0+3h
        assertTrue(result.size >= 4)

        // First point should match source
        assertEquals(t0, result[0].time)
        assertEquals(0.0, result[0].precipProbability!!, 0.001)

        // Last point should match source
        assertEquals(t3, result[result.size - 1].time)
        assertEquals(1.0, result[result.size - 1].precipProbability!!, 0.001)

        // Middle points should have interpolated values
        for (i in 1 until result.size - 1) {
            val prob = result[i].precipProbability
            assertNotNull("Middle point $i should have probability", prob)
            assertTrue("Middle point $i probability should be between 0 and 1", prob!! in (0.0..1.0))
        }
    }

    @Test
    fun `interpolate handles null values correctly`() {
        val interpolator = HourlyInterpolator()
        val t0 = 1000000L
        val t3 = t0 + 3 * 3600L

        val points = listOf(
            HourPoint(time = t0, precipProbability = 0.5, temperature = null),
            HourPoint(time = t3, precipProbability = 0.8, temperature = 10.0)
        )

        val result = interpolator.interpolate(points, t0, t3)

        // Temperature should be interpolated for middle points
        val middlePoint = result.find { it.time == t0 + 3600L }
        assertNotNull("Should have point at t0+1h", middlePoint)
        // First point has null temp, so middle should interpolate
        // Actually, first is null, second is 10.0, fraction = 1/3
        // interp(null, 10.0, 1/3) → since first is null, returns second
        // The implementation: if va == null return vb
        assertEquals(10.0, middlePoint!!.temperature!!, 0.001)
    }

    @Test
    fun `interpolate precipType uses nearest point rule`() {
        val interpolator = HourlyInterpolator()
        val t0 = 1000000L
        val t3 = t0 + 3 * 3600L

        val points = listOf(
            HourPoint(time = t0, precipType = PrecipType.RAIN),
            HourPoint(time = t3, precipType = PrecipType.SNOW)
        )

        val result = interpolator.interpolate(points, t0, t3)

        // At fraction < 0.5 → RAIN, >= 0.5 → SNOW
        val t1 = result.find { it.time == t0 + 3600L }
        val t2 = result.find { it.time == t0 + 2 * 3600L }

        assertNotNull(t1)
        assertNotNull(t2)

        // t1: fraction = 1/3 < 0.5 → RAIN
        assertEquals(PrecipType.RAIN, t1!!.precipType)
        // t2: fraction = 2/3 >= 0.5 → SNOW
        assertEquals(PrecipType.SNOW, t2!!.precipType)
    }

    @Test
    fun `interpolate with empty list returns empty`() {
        val interpolator = HourlyInterpolator()
        val result = interpolator.interpolate(emptyList(), 0L, 36000L)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `withFallbackProbability uses intensity threshold`() {
        // Intensity > 0.05 → 0.7
        val point1 = HourPoint(
            time = 1000000L,
            precipProbability = null,
            precipIntensity = 0.1
        ).withFallbackProbability()
        assertEquals(0.7, point1.precipProbability!!, 0.001)

        // Intensity <= 0.05 → 0.05
        val point2 = HourPoint(
            time = 1000000L,
            precipProbability = null,
            precipIntensity = 0.01
        ).withFallbackProbability()
        assertEquals(0.05, point2.precipProbability!!, 0.001)

        // Intensity = null → 0.05
        val point3 = HourPoint(
            time = 1000000L,
            precipProbability = null,
            precipIntensity = null
        ).withFallbackProbability()
        assertEquals(0.05, point3.precipProbability!!, 0.001)

        // Probability already set → no change
        val point4 = HourPoint(
            time = 1000000L,
            precipProbability = 0.5,
            precipIntensity = 0.1
        ).withFallbackProbability()
        assertEquals(0.5, point4.precipProbability!!, 0.001)
    }

    @Test
    fun `stdDev returns 0 for single value`() {
        val stddev = listOf(5.0).stdDev()
        assertEquals(0.0, stddev, 0.001)
    }

    @Test
    fun `stdDev returns 0 for empty list`() {
        val stddev = emptyList<Double>().stdDev()
        assertEquals(0.0, stddev, 0.001)
    }

    @Test
    fun `stdDev calculates correctly for known values`() {
        // [1, 2, 3, 4, 5] → mean = 3, variance = 2, std = √2 ≈ 1.414
        val stddev = listOf(1.0, 2.0, 3.0, 4.0, 5.0).stdDev()
        val expected = kotlin.math.sqrt(2.0)
        assertEquals(expected, stddev, 0.001)
    }

    @Test
    fun `nearestAt finds closest point within window`() {
        val now = 1000000L
        val points = listOf(
            HourPoint(time = now - 3600),
            HourPoint(time = now + 1800),
            HourPoint(time = now + 7200)
        )

        val nearest = points.nearestAt(now, 90)
        assertNotNull(nearest)
        assertEquals(now - 3600, nearest!!.time)
    }

    @Test
    fun `nearestAt returns null when outside window`() {
        val now = 1000000L
        val points = listOf(
            HourPoint(time = now - 7200)
        )

        val nearest = points.nearestAt(now, 30)
        assertNull(nearest)
    }

    @Test
    fun `roundCoord rounds to 2 decimal places`() {
        assertEquals(55.76, roundCoord(55.7558), 0.001)
        assertEquals(37.62, roundCoord(37.6173), 0.001)
        assertEquals(0.0, roundCoord(0.004), 0.001)
        assertEquals(0.01, roundCoord(0.006), 0.001)
    }
}
