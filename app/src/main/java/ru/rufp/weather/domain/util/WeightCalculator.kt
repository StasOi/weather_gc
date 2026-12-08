package ru.rufp.weather.domain.util

import ru.rufp.weather.domain.model.SourceMetrics
import kotlin.math.exp
import kotlin.math.ln

/**
 * Вычисляет веса источников на основе Brier score.
 *
 * Правила:
 * - observations < 20 или все Brier NaN → warmUp: равные веса 1/N.
 * - Иначе weight_i = 1 / (brier_i + 0.02), нормируется в сумму 1.
 * - Источники с NaN/нулевыми выборками исключаются.
 */
object WeightCalculator {

    private const val MIN_OBSERVATIONS = 20
    private const val HALF_LIFE_DAYS = 15.0
    private val LN2 = ln(2.0)

    /**
     * Вычисляет вес наблюдения с экспоненциальным затуханием.
     * w = exp(-ageDays * ln2 / 15)
     */
    fun ageWeight(lastUpdateMillis: Long, nowMillis: Long): Double {
        val ageDays = (nowMillis - lastUpdateMillis) / (24.0 * 3600_000.0)
        return exp(-ageDays * LN2 / HALF_LIFE_DAYS)
    }

    /**
     * Вычисляет Brier score для одного наблюдения.
     * f = 1 если событие произошло, 0 если нет.
     * p = предсказанная вероятность.
     * Brier = (f - p)^2
     */
    fun computeBrier(observed: Boolean, predictedProbability: Double): Double {
        val f = if (observed) 1.0 else 0.0
        return (f - predictedProbability) * (f - predictedProbability)
    }

    /**
     * Вычисляет MAE температуры.
     */
    fun computeMaeTemperature(predicted: Double?, actual: Double?): Double {
        if (predicted == null || actual == null) return Double.NaN
        return kotlin.math.abs(predicted - actual)
    }

    /**
     * Вычисляет hit rate: вероятность >= 0.5 = «предсказано».
     * hitRate = hits / observed (когда событие реально произошло).
     */
    fun computeHitRate(predictions: List<Pair<Boolean, Double>>, actualEvents: List<Boolean>): Double {
        if (predictions.isEmpty() || actualEvents.isEmpty()) return Double.NaN
        val minSize = minOf(predictions.size, actualEvents.size)
        var hits = 0
        for (i in 0 until minSize) {
            if (actualEvents[i] && predictions[i].second >= 0.5) hits++
        }
        val observedCount = actualEvents.count { it }
        return if (observedCount > 0) hits.toDouble() / observedCount else Double.NaN
    }

    /**
     * Вычисляет CSI = hits / (hits + FA + misses).
     */
    fun computeCSI(
        predictions: List<Pair<Boolean, Double>>,
        actualEvents: List<Boolean>
    ): Double {
        if (predictions.isEmpty() || actualEvents.isEmpty()) return Double.NaN
        val minSize = minOf(predictions.size, actualEvents.size)
        var hits = 0
        var falseAlarms = 0
        var misses = 0
        for (i in 0 until minSize) {
            val predicted = predictions[i].second >= 0.5
            val actual = actualEvents[i]
            when {
                predicted && actual -> hits++
                predicted && !actual -> falseAlarms++
                !predicted && actual -> misses++
            }
        }
        val denominator = hits + falseAlarms + misses
        return if (denominator > 0) hits.toDouble() / denominator else Double.NaN
    }

    /**
     * Вычисляет false alarm rate = FA / predicted.
     */
    fun computeFalseAlarmRate(
        predictions: List<Pair<Boolean, Double>>,
        actualEvents: List<Boolean>
    ): Double {
        if (predictions.isEmpty()) return Double.NaN
        val minSize = minOf(predictions.size, actualEvents.size)
        var falseAlarms = 0
        var predictedCount = 0
        for (i in 0 until minSize) {
            if (predictions[i].second >= 0.5) {
                predictedCount++
                if (!actualEvents.getOrElse(i) { false }) falseAlarms++
            }
        }
        return if (predictedCount > 0) falseAlarms.toDouble() / predictedCount else Double.NaN
    }

    /**
     * Вычисляет type accuracy — долю совпадений типа осадков.
     */
    fun computeTypeAccuracy(
        predictedTypes: List<ru.rufp.weather.domain.model.PrecipType?>,
        actualTypes: List<ru.rufp.weather.domain.model.PrecipType?>
    ): Double {
        if (predictedTypes.isEmpty()) return Double.NaN
        val minSize = minOf(predictedTypes.size, actualTypes.size)
        val matches = predictedTypes.zip(actualTypes).count { (p, a) -> p == a }
        return matches.toDouble() / minSize
    }

    /**
     * Определяет bucket для lead time.
     */
    fun leadBucket(hours: Int): String {
        return when {
            hours <= 1 -> "1"
            hours <= 3 -> "3"
            hours <= 6 -> "6"
            hours <= 12 -> "12"
            else -> "24"
        }
    }

    /**
     * Вычисляет веса для списка метрик.
     * @return Pair<weights, isWarmUp>
     */
    fun computeWeights(metricsList: List<SourceMetrics>): Pair<Map<String, Double>, Boolean> {
        if (metricsList.isEmpty()) return emptyMap<String, Double>() to true

        // Проверяем, есть ли у всех NaN brier или мало наблюдений
        val allWarmUp = metricsList.all { it.sampleCount < MIN_OBSERVATIONS || it.brier == null }
        if (allWarmUp) {
            val equalWeight = 1.0 / metricsList.size
            val weights = metricsList.associate { it.sourceId to equalWeight }
            return weights to true
        }

        // Фильтруем источники с валидными данными
        val validMetrics = metricsList.filter {
            it.brier != null && it.sampleCount >= MIN_OBSERVATIONS && !it.brier.isNaN()
        }

        if (validMetrics.isEmpty()) {
            // Fallback на равные веса
            val equalWeight = 1.0 / metricsList.size
            val weights = metricsList.associate { it.sourceId to equalWeight }
            return weights to true
        }

        // weight_i = 1 / (brier_i + 0.02)
        val rawWeights = validMetrics.associate { m ->
            m.sourceId to (1.0 / (m.brier!! + 0.02))
        }

        // Нормализуем в сумму 1
        val totalWeight = rawWeights.values.sum()
        val normalizedWeights = if (totalWeight > 0) {
            rawWeights.mapValues { it.value / totalWeight }
        } else {
            rawWeights
        }

        // Добавляем источники без данных с нулевым весом
        val allWeights = metricsList.associate { m ->
            m.sourceId to (normalizedWeights[m.sourceId] ?: 0.0)
        }

        return allWeights to false
    }
}
