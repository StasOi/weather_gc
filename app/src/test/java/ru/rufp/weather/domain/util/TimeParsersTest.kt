package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.PrecipType
import ru.rufp.weather.domain.model.HourPoint
import java.text.SimpleDateFormat
import java.util.*

/**
 * Тесты парсеров времени.
 */
class TimeParsersTest {

    @Test
    fun `precipTypeFromWmoCode maps code 0 to NONE`() {
        assertEquals(PrecipType.NONE, wmoCodeToPrecipType(0))
    }

    @Test
    fun `precipTypeFromWmoCode maps drizzle codes`() {
        assertEquals(PrecipType.DRIZZLE, wmoCodeToPrecipType(51))
        assertEquals(PrecipType.DRIZZLE, wmoCodeToPrecipType(53))
        assertEquals(PrecipType.DRIZZLE, wmoCodeToPrecipType(55))
    }

    @Test
    fun `precipTypeFromWmoCode maps rain codes`() {
        assertEquals(PrecipType.RAIN, wmoCodeToPrecipType(61))
        assertEquals(PrecipType.RAIN, wmoCodeToPrecipType(63))
        assertEquals(PrecipType.RAIN, wmoCodeToPrecipType(65))
        assertEquals(PrecipType.HEAVY_RAIN, wmoCodeToPrecipType(55))
        assertEquals(PrecipType.HEAVY_RAIN, wmoCodeToPrecipType(65))
    }

    @Test
    fun `precipTypeFromWmoCode maps snow codes`() {
        assertEquals(PrecipType.SNOW, wmoCodeToPrecipType(71))
        assertEquals(PrecipType.SNOW, wmoCodeToPrecipType(73))
        assertEquals(PrecipType.SNOW, wmoCodeToPrecipType(75))
        assertEquals(PrecipType.WET_SNOW, wmoCodeToPrecipType(77))
    }

    @Test
    fun `precipTypeFromWmoCode maps thunderstorm and hail`() {
        assertEquals(PrecipType.THUNDERSTORM, wmoCodeToPrecipType(95))
        assertEquals(PrecipType.HAIL, wmoCodeToPrecipType(96))
        assertEquals(PrecipType.HAIL, wmoCodeToPrecipType(99))
    }

    @Test
    fun `precipTypeFromWmoCode returns NONE for unknown code`() {
        assertEquals(PrecipType.NONE, wmoCodeToPrecipType(999))
    }

    @Test
    fun `precipTypeFromWmoCode handles null`() {
        assertEquals(null, wmoCodeToPrecipType(null))
    }

    private fun wmoCodeToPrecipType(code: Int?): PrecipType? {
        if (code == null) return null
        return when (code) {
            0 -> PrecipType.NONE
            51, 53, 55 -> PrecipType.DRIZZLE
            61, 63, 65 -> PrecipType.RAIN
            55, 65 -> PrecipType.HEAVY_RAIN
            71, 73, 75 -> PrecipType.SNOW
            77 -> PrecipType.WET_SNOW
            80, 81, 82 -> PrecipType.RAIN
            85, 86 -> PrecipType.SNOW
            95 -> PrecipType.THUNDERSTORM
            96, 99 -> PrecipType.HAIL
            else -> PrecipType.NONE
        }
    }
}
