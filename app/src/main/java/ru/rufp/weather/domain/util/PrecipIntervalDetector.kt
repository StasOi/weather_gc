package ru.rufp.weather.domain.util

import ru.rufp.weather.domain.model.*

/**
 * Определяет интервалы осадков из агрегированных часов.
 *
 * Правила:
 * - Активный час: probability >= 0.5 или intensity >= 0.1 мм/ч.
 * - Берётся самый длинный непрерывный прогон.
 * - Разрыв > 1 часа разрывает интервал.
 * - peak = max(probability + intensity), peakTime = время пика + 30 мин.
 * - end = конец прогона + 1 час.
 */
object PrecipIntervalDetector {

    /**
     * Находит самый длинный непрерывный прогон активных часов.
     * @return список AggregatedHour, образующих самый длинный интервал, или null
     */
    fun detectInterval(hours: List<AggregatedHour>): PrecipInterval? {
        if (hours.isEmpty()) return null

        val activeIndices = hours.mapIndexedNotNull { index, hour ->
            if (isActive(hour)) index else null
        }

        if (activeIndices.isEmpty()) return null

        // Группируем непрерывные прогоны (разрыв > 1 часа)
        val runs = mutableListOf<MutableList<Int>>()
        var currentRun = mutableListOf(activeIndices[0])

        for (i in 1 until activeIndices.size) {
            val prevIdx = activeIndices[i - 1]
            val currIdx = activeIndices[i]
            // Разрыв: разница индексов > 1 (т.е. пропущен хотя бы 1 час)
            if (currIdx - prevIdx > 1) {
                runs.add(currentRun.toList())
                currentRun = mutableListOf(currIdx)
            } else {
                currentRun.add(currIdx)
            }
        }
        runs.add(currentRun)

        // Берём самый длинный
        val longestRun = runs.maxByOrNull { it.size } ?: return null

        // Находим пик
        var peakHour = longestRun[0]
        var peakScore = -1.0
        for (idx in longestRun) {
            val hour = hours[idx]
            val score = hour.probability + hour.intensity
            if (score > peakScore) {
                peakScore = score
                peakHour = idx
            }
        }

        val peakTime = hours[peakHour].time + 1800 // +30 мин
        val start = hours[longestRun.first()].time
        val end = hours[longestRun.last()].time + 3600 // +1 час

        // Тип — самый частый в интервале
        val typeCounts = longestRun.map { hours[it].type }
            .groupingBy { it }
            .count()
        val dominantType = typeCounts.maxByOrNull { it.value }?.key ?: PrecipType.NONE

        return PrecipInterval(
            start = start,
            end = end,
            peakTime = peakTime,
            peakProbability = peakScore,
            type = dominantType
        )
    }

    private fun isActive(hour: AggregatedHour): Boolean {
        return hour.probability >= 0.5 || hour.intensity >= 0.1
    }
}
