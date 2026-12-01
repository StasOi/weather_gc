package ru.rufp.weather.domain.util

import ru.rufp.weather.domain.model.*
import kotlin.math.*
import kotlin.time.Duration.Companion.hours

/**
 * Хелпер для поиска ближайшей HourPoint в радиусе windowMinutes минут.
 */
fun List<HourPoint>.nearestAt(targetTime: Long, windowMinutes: Long = 90): HourPoint? {
    val windowMs = windowMinutes.minutes.inWholeMilliseconds
    return this.minByOrNull { abs(it.time * 1000 - targetTime) }
        .takeIf { it != null && abs(it.time * 1000 - targetTime) <= windowMs }
}

/**
 * Линейная интерполяция между двумя точками на целые часы.
 */
class HourlyInterpolator {

    /**
     * Интерполирует 3-часовую точку OWM на целые часы.
     * Для каждого целевого часа ищет две ближайшие точки и интерполирует.
     */
    fun interpolate(
        points: List<HourPoint>,
        startHour: Long,
        endHour: Long
    ): List<HourPoint> {
        if (points.size < 2) return points

        val result = mutableListOf<HourPoint>()
        var hour = startHour
        while (hour <= endHour) {
            val prev = points.filter { it.time <= hour }.lastOrNull()
            val next = points.filter { it.time > hour }.firstOrNull()

            if (prev == null && next == null) {
                hour += 3600
                continue
            }

            if (prev != null && next == null) {
                result.add(prev)
            } else if (prev == null) {
                result.add(next!!)
            } else {
                val fraction = (hour - prev.time).toDouble() / (next.time - prev.time)
                result.add(interpolatePoint(prev, next, fraction))
            }
            hour += 3600
        }
        return result
    }

    private fun interpolatePoint(a: HourPoint, b: HourPoint, f: Double): HourPoint {
        fun interpNullable(fn: (HourPoint) -> Double?): Double? {
            val va = fn(a)
            val vb = fn(b)
            if (va == null && vb == null) return null
            if (va == null) return vb
            if (vb == null) return va
            return va + (vb - va) * f
        }

        // Тип: f < 0.5 → a, иначе b
        val type = if (f < 0.5) a.precipType ?: b.precipType else b.precipType ?: a.precipType

        return HourPoint(
            time = a.time + (b.time - a.time) * f.toLong(),
            precipProbability = interpNullable { it.precipProbability },
            precipIntensity = interpNullable { it.precipIntensity },
            precipType = type,
            temperature = interpNullable { it.temperature },
            apparentTemperature = interpNullable { it.apparentTemperature },
            windSpeed = interpNullable { it.windSpeed },
            humidity = interpNullable { it.humidity },
            pressure = interpNullable { it.pressure }
        )
    }
}

/**
 * Формирует вероятность из интенсивности, если вероятность null.
 * > 0.05 мм/ч → 0.7, иначе 0.05.
 */
fun HourPoint.withFallbackProbability(): HourPoint {
    val prob = this.precipProbability
    if (prob != null) return this
    val intensity = this.precipIntensity
    val fallback = if (intensity != null && intensity > 0.05) 0.7 else 0.05
    return copy(precipProbability = fallback)
}

/**
 * Вычисляет стандартное отклонение списка значений.
 */
fun List<Double>.stdDev(): Double {
    if (size < 2) return 0.0
    val mean = sum() / size
    val variance = map { (it - mean) * (it - mean) }.sum() / size
    return sqrt(variance)
}

/**
 * Округляет координаты до 2 знаков.
 */
fun roundCoord(coord: Double): Double = Math.round(coord * 100.0) / 100.0
