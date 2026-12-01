package ru.rufp.weather.domain.util

import ru.rufp.weather.domain.model.*

/**
 * Агрегирует почасовые данные от нескольких источников.
 *
 * Правила:
 * - Временная сетка — целые часы от мин до макс по всем источникам.
 * - Для каждого часа берётся ближайшая точка каждого источника в радиусе 90 минут.
 * - Вероятность при null: 0.7 если intensity > 0.05, иначе 0.05.
 * - probability — взвешенное среднее; spread — std; min/maxProbability — min/max.
 * - Метеополя — взвешенные средние.
 * - Тип осадков — голосование весами. HAIL/THUNDERSTORM ×1.5.
 * - Мокрый снег: temp -1.5..+1.5°C, если доля сильнейшей группы < 0.75 → WET_SNOW.
 */
object PrecipitationAggregator {

    /**
     * Агрегирует данные от источников.
     * @param sourceHours map: sourceId → list of HourPoints
     * @param sourceWeights map: sourceId → weight
     * @return list of AggregatedHour
     */
    fun aggregate(
        sourceHours: Map<String, List<HourPoint>>,
        sourceWeights: Map<String, Double>
    ): List<AggregatedHour> {
        if (sourceHours.isEmpty()) return emptyList()

        // Собираем все времена
        val allTimes = sourceHours.values.flatten().map { it.time }.toSet().sorted()
        if (allTimes.isEmpty()) return emptyList()

        val startHour = allTimes.first()
        val endHour = allTimes.last()

        // Выравниваем на целые часы
        val alignedStart = (startHour / 3600) * 3600
        val alignedEnd = ((endHour + 3599) / 3600) * 3600

        val result = mutableListOf<AggregatedHour>()

        var current = alignedStart
        while (current <= alignedEnd) {
            val pointsBySource = sourceHours.mapValues { (_, points) ->
                points.nearestAt(current, 90)
            }

            // Фильтруем null и применяем fallback вероятности
            val validPoints = pointsBySource.mapValues { (_, p) ->
                p?.withFallbackProbability()
            }.filterValues { it != null }.mapValues { it.value!! }

            if (validPoints.isEmpty()) {
                current += 3600
                continue
            }

            // Взвешенное среднее вероятности
            var weightedProbSum = 0.0
            var weightSum = 0.0
            val probs = mutableListOf<Double>()

            for ((sourceId, point) in validPoints) {
                val weight = sourceWeights[sourceId] ?: 0.0
                val prob = point.precipProbability ?: 0.0
                weightedProbSum += prob * weight
                weightSum += weight
                probs.add(prob)
            }

            val avgProb = if (weightSum > 0) weightedProbSum / weightSum else 0.0
            val spread = probs.stdDev()
            val minProb = probs.minOrNull() ?: 0.0
            val maxProb = probs.maxOrNull() ?: 0.0

            // Интенсивность — взвешенное среднее
            var weightedIntensitySum = 0.0
            var intensityWeightSum = 0.0
            for ((_, point) in validPoints) {
                val intensity = point.precipIntensity
                if (intensity != null) {
                    val weight = sourceWeights[validPoints.keys.firstOrNull { it == point }]
                        ?: sourceWeights.values.firstOrNull() ?: 1.0
                    weightedIntensitySum += intensity * weight
                    intensityWeightSum += weight
                }
            }
            val avgIntensity = if (intensityWeightSum > 0) weightedIntensitySum / intensityWeightSum else 0.0

            // Метеополя — взвешенные средние
            fun weightedAvg(
                fn: (HourPoint) -> Double?,
                default: Double
            ): Double? {
                var sum = 0.0
                var wSum = 0.0
                for ((sourceId, point) in validPoints) {
                    val v = fn(point)
                    if (v != null) {
                        val w = sourceWeights[sourceId] ?: 1.0
                        sum += v * w
                        wSum += w
                    }
                }
                return if (wSum > 0) sum / wSum else default
            }

            val avgTemp = weightedAvg({ it.temperature }, 0.0)
            val avgApparent = weightedAvg({ it.apparentTemperature })
                ?: avgTemp ?: 0.0
            val avgWind = weightedAvg({ it.windSpeed }, 0.0)
            val avgHumidity = weightedAvg({ it.humidity }, 0.0)
            val avgPressure = weightedAvg({ it.pressure }, 0.0)

            // Тип осадков — голосование весами
            val precipType = votePrecipType(validPoints, sourceWeights, avgTemp)

            result.add(
                AggregatedHour(
                    time = current,
                    probability = avgProb,
                    minProbability = minProb,
                    maxProbability = maxProb,
                    spread = spread,
                    intensity = avgIntensity,
                    type = precipType,
                    temperature = avgTemp,
                    apparentTemperature = avgApparent,
                    windSpeed = avgWind,
                    humidity = avgHumidity,
                    pressure = avgPressure
                )
            )
            current += 3600
        }

        return result
    }

    /**
     * Голосование весами для определения типа осадков.
     * HAIL и THUNDERSTORM ×1.5.
     * Если сумма весов осадков < веса NONE → NONE.
     * Мокрый снег при temp -1.5..+1.5°C.
     */
    private fun votePrecipType(
        validPoints: Map<String, HourPoint>,
        sourceWeights: Map<String, Double>,
        avgTemp: Double?
    ): PrecipType {
        val weightsByType = mutableMapOf<PrecipType, Double>()

        for ((sourceId, point) in validPoints) {
            val weight = (sourceWeights[sourceId] ?: 1.0).toDouble()
            val type = point.precipType ?: PrecipType.NONE
            val typeWeight = if (type in listOf(PrecipType.HAIL, PrecipType.THUNDERSTORM)) {
                weight * 1.5
            } else {
                weight
            }
            weightsByType[type] = (weightsByType[type] ?: 0.0) + typeWeight
        }

        // Если нет осадков — NONE
        val precipWeights = weightsByType.entries
            .filter { it.key.isPrecipitation }
            .sumOf { it.value }
        val noneWeight = weightsByType[PrecipType.NONE] ?: 0.0

        if (precipWeights < noneWeight) return PrecipType.NONE

        // Проверяем мокрый снег
        val temp = avgTemp
        if (temp != null && temp in (-1.5..1.5)) {
            val snowGroup = weightsByType.entries
                .filter { it.key.isSnow }
                .sumOf { it.value }
            val rainGroup = weightsByType.entries
                .filter { it.key.isRain }
                .sumOf { it.value }
            val totalGroup = snowGroup + rainGroup
            if (totalGroup > 0) {
                val maxGroupRatio = maxOf(snowGroup, rainGroup) / totalGroup
                if (maxGroupRatio < 0.75) {
                    return PrecipType.WET_SNOW
                }
            }
        }

        // Возвращаем тип с максимальным весом
        return weightsByType.maxByOrNull { it.value }?.key ?: PrecipType.NONE
    }

    /**
     * Определяет, расходятся ли источники.
     * >= 2 источников и существует час с probability > 0.05 и spread > 0.25.
     */
    fun sourcesDisagree(hours: List<AggregatedHour>): Boolean {
        return hours.any { it.probability > 0.05 && it.spread > 0.25 }
    }
}
