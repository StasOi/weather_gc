package ru.rufp.weather.domain.util

import org.junit.Assert.*
import org.junit.Test
import ru.rufp.weather.domain.model.PrecipType

/**
 * Тесты маппинга типов осадков.
 */
class PrecipMappersTest {

    @Test
    fun `isPrecipitation is false for NONE`() {
        assertFalse(PrecipType.NONE.isPrecipitation)
    }

    @Test
    fun `isPrecipitation is true for all other types`() {
        PrecipType.entries.filter { it != PrecipType.NONE }.forEach {
            assertTrue("${it.name} should be precipitation", it.isPrecipitation)
        }
    }

    @Test
    fun `isSnow returns correct values`() {
        assertTrue(PrecipType.SNOW.isSnow)
        assertTrue(PrecipType.WET_SNOW.isSnow)
        assertFalse(PrecipType.RAIN.isSnow)
        assertFalse(PrecipType.NONE.isSnow)
    }

    @Test
    fun `isRain returns correct values`() {
        assertTrue(PrecipType.DRIZZLE.isRain)
        assertTrue(PrecipType.RAIN.isRain)
        assertTrue(PrecipType.HEAVY_RAIN.isRain)
        assertFalse(PrecipType.SNOW.isRain)
        assertFalse(PrecipType.NONE.isRain)
    }

    @Test
    fun `glyph returns correct symbols`() {
        assertEquals("\u25CB", PrecipType.NONE.glyph)       // ○
        assertEquals("\u00B7", PrecipType.DRIZZLE.glyph)    // ·
        assertEquals("\u2573", PrecipType.RAIN.glyph)       // ╳
        assertEquals("\u2261", PrecipType.HEAVY_RAIN.glyph) // ≡
        assertEquals("\u002A", PrecipType.SNOW.glyph)       // *
        assertEquals("\u2044\u002F", PrecipType.WET_SNOW.glyph) // /*
        assertEquals("\u2044\u00B7", PrecipType.FREEZING_RAIN.glyph) // /·
        assertEquals("\u25B2", PrecipType.HAIL.glyph)       // ▲
        assertEquals("\u224B", PrecipType.THUNDERSTORM.glyph) // ≋
    }

    @Test
    fun `all PrecipType entries have non-null glyphs`() {
        PrecipType.entries.forEach {
            assertNotNull("${it.name} glyph should not be null", it.glyph)
            assertFalse("${it.name} glyph should not be empty", it.glyph.isEmpty())
        }
    }
}
