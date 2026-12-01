package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.SourceMetrics
import kotlin.math.exp
import kotlin.math.ln

/**
 * Тесты метрик точности и взвешивания.
 */
class MetricsTest {

    @Test
    fun `computeWeights returns equal weights in warmUp`() {
        val metrics = listOf(
            SourceMetrics("A", "loc1", "24", brier = null, sampleCount = 5),
            SourceMetrics("B", "loc1", "24", brier = null, sampleCount = 3)
        )

        val (weights, isWarmUp) = WeightCalculator.computeWeights(metrics)

        assertTrue(isWarmUp)
        assertEquals(2, weights.size)
        assertEquals(0.5, weights["A"]!!, 0.001)
        assertEquals(0.5, weights["B"]!!, 0.001)
    }

    @Test
    fun `computeWeights excludes sources with NaN brier`() {
        val metrics = listOf(
            SourceMetrics("A", "loc1", "24", brier = 0.2, sampleCount = 25),
            SourceMetrics("B", "loc1", "24", brier = null, sampleCount = 30),
            SourceMetrics("C", "loc1", "24", brier = 0.4, sampleCount = 25)
        )

        val (weights, isWarmUp) = WeightCalculator.computeWeights(metrics)

        assertFalse(isWarmUp)
        // Only A and C have valid brier
        assertTrue(weights.containsKey("A"))
        assertTrue(weights.containsKey("B"))
        assertTrue(weights.containsKey("C"))
        // B should have 0 weight
        assertEquals(0.0, weights["B"]!!, 0.001)
        // A has lower brier → higher weight
        assertTrue(weights["A"]!! > weights["C"]!!)
    }

    @Test
    fun `computeWeights normalizes to sum 1`() {
        val metrics = listOf(
            SourceMetrics("A", "loc1", "24", brier = 0.1, sampleCount = 30),
            SourceMetrics("B", "loc1", "24", brier = 0.2, sampleCount = 30),
            SourceMetrics("C", "loc1", "24", brier = 0.3, sampleCount = 30)
        )

        val (weights, _) = WeightCalculator.computeWeights(metrics)

        val sum = weights.values.sum()
        assertEquals(1.0, sum, 0.001)
    }

    @Test
    fun `computeWeights lower brier gets higher weight`() {
        val metrics = listOf(
            SourceMetrics("good", "loc1", "24", brier = 0.05, sampleCount = 50),
            SourceMetrics("bad", "loc1", "24", brier = 0.5, sampleCount = 50)
        )

        val (weights, _) = WeightCalculator.computeWeights(metrics)

        assertTrue(weights["good"]!! > weights["bad"]!!)
    }

    @Test
    fun `computeWeights all NaN returns warmUp`() {
        val metrics = listOf(
            SourceMetrics("A", "loc1", "24", brier = Double.NaN, sampleCount = 30),
            SourceMetrics("B", "loc1", "24", brier = Double.NaN, sampleCount = 30)
        )

        val (weights, isWarmUp) = WeightCalculator.computeWeights(metrics)

        assertTrue(isWarmUp)
        assertEquals(0.5, weights["A"]!!, 0.001)
        assertEquals(0.5, weights["B"]!!, 0.001)
    }

    @Test
    fun `computeBrier perfect prediction`() {
        // Observed = true, predicted = 1.0 → perfect
        val brier = WeightCalculator.computeBrier(true, 1.0)
        assertEquals(0.0, brier, 0.001)

        // Observed = false, predicted = 0.0 → perfect
        val brier2 = WeightCalculator.computeBrier(false, 0.0)
        assertEquals(0.0, brier2, 0.001)
    }

    @Test
    fun `computeBrier worst prediction`() {
        // Observed = true, predicted = 0.0 → worst
        val brier = WeightCalculator.computeBrier(true, 0.0)
        assertEquals(1.0, brier, 0.001)

        // Observed = false, predicted = 1.0 → worst
        val brier2 = WeightCalculator.computeBrier(false, 1.0)
        assertEquals(1.0, brier2, 0.001)
    }

    @Test
    fun `computeBrier random prediction`() {
        val brier = WeightCalculator.computeBrier(true, 0.5)
        assertEquals(0.25, brier, 0.001)
    }

    @Test
    fun `ageWeight exponential decay`() {
        val now = System.currentTimeMillis()
        // 0 days → weight = 1.0
        val w0 = WeightCalculator.ageWeight(now, now)
        assertEquals(1.0, w0, 0.001)

        // 15 days → weight = exp(-ln2) = 0.5
        val w15 = WeightCalculator.ageWeight(now - 15L * 24 * 3600_000, now)
        assertEquals(0.5, w15, 0.01)

        // 30 days → weight = exp(-2*ln2) = 0.25
        val w30 = WeightCalculator.ageWeight(now - 30L * 24 * 3600_000, now)
        assertEquals(0.25, w30, 0.02)
    }

    @Test
    fun `leadBucket maps correctly`() {
        assertEquals("1", WeightCalculator.leadBucket(0))
        assertEquals("1", WeightCalculator.leadBucket(1))
        assertEquals("3", WeightCalculator.leadBucket(2))
        assertEquals("3", WeightCalculator.leadBucket(3))
        assertEquals("6", WeightCalculator.leadBucket(4))
        assertEquals("6", WeightCalculator.leadBucket(6))
        assertEquals("12", WeightCalculator.leadBucket(7))
        assertEquals("12", WeightCalculator.leadBucket(12))
        assertEquals("24", WeightCalculator.leadBucket(13))
        assertEquals("24", WeightCalculator.leadBucket(24))
    }

    @Test
    fun `computeMaeTemperature returns absolute difference`() {
        val mae = WeightCalculator.computeMaeTemperature(5.0, 3.0)
        assertEquals(2.0, mae, 0.001)

        val mae2 = WeightCalculator.computeMaeTemperature(-2.0, 3.0)
        assertEquals(5.0, mae2, 0.001)
    }

    @Test
    fun `computeMaeTemperature returns NaN when null`() {
        val mae = WeightCalculator.computeMaeTemperature(null, 3.0)
        assertTrue(mae.isNaN())

        val mae2 = WeightCalculator.computeMaeTemperature(5.0, null)
        assertTrue(mae2.isNaN())
    }

    @Test
    fun `computeHitRate calculates correctly`() {
        // Predictions: [0.8, 0.3, 0.6, 0.9]
        // Actual: [true, false, true, true]
        // Predicted ≥ 0.5: indices 0, 2, 3
        // Observed true: indices 0, 2, 3
        // Hits (predicted ≥ 0.5 AND actual): 3
        // Observed count: 3
        // Hit rate = 3/3 = 1.0
        val predictions = listOf(
            true to 0.8,
            false to 0.3,
            true to 0.6,
            true to 0.9
        )
        val actual = listOf(true, false, true, true)

        val hitRate = WeightCalculator.computeHitRate(predictions, actual)
        assertEquals(1.0, hitRate, 0.001)
    }

    @Test
    fun `computeCSI calculates correctly`() {
        // Predictions: [0.8, 0.3, 0.6, 0.2]
        // Actual: [true, false, true, true]
        // Predicted ≥ 0.5: indices 0, 2
        // Actual true: indices 0, 2, 3
        // Hits: 0, 2 → 2
        // False alarms: none (0.2 < 0.5 at index 3)
        // Misses: index 3 (actual true but predicted < 0.5)
        // CSI = 2 / (2 + 0 + 1) = 2/3
        val predictions = listOf(
            true to 0.8,
            false to 0.3,
            true to 0.6,
            false to 0.2
        )
        val actual = listOf(true, false, true, true)

        val csi = WeightCalculator.computeCSI(predictions, actual)
        assertEquals(2.0 / 3.0, csi, 0.01)
    }

    @Test
    fun `computeFalseAlarmRate calculates correctly`() {
        // Predictions: [0.8, 0.6, 0.3]
        // Actual: [true, false, false]
        // Predicted ≥ 0.5: indices 0, 1
        // False alarms at index 1 (predicted but not actual)
        // FAR = 1/2 = 0.5
        val predictions = listOf(
            true to 0.8,
            true to 0.6,
            false to 0.3
        )
        val actual = listOf(true, false, false)

        val far = WeightCalculator.computeFalseAlarmRate(predictions, actual)
        assertEquals(0.5, far, 0.001)
    }

    @Test
    fun `computeTypeAccuracy calculates correctly`() {
        val predicted = listOf(PrecipType.RAIN, PrecipType.NONE, PrecipType.SNOW)
        val actual = listOf(PrecipType.RAIN, PrecipType.NONE, PrecipType.RAIN)

        val accuracy = WeightCalculator.computeTypeAccuracy(predicted, actual)
        assertEquals(2.0 / 3.0, accuracy, 0.001)
    }

    @Test
    fun `computeTypeAccuracy returns NaN when empty`() {
        val accuracy = WeightCalculator.computeTypeAccuracy(emptyList(), emptyList())
        assertTrue(accuracy.isNaN())
    }

    @Test
    fun `computeWeights empty list returns empty`() {
        val (weights, isWarmUp) = WeightCalculator.computeWeights(emptyList())
        assertTrue(weights.isEmpty())
        assertTrue(isWarmUp)
    }
}
