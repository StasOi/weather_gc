package ru.rufp.weather.domain.model

/**
 * Тип осадков по WMO-классификации.
 */
enum class PrecipType {
    NONE,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    SNOW,
    WET_SNOW,
    FREEZING_RAIN,
    HAIL,
    THUNDERSTORM;

    val isPrecipitation: Boolean
        get() = this != NONE

    val isSnow: Boolean
        get() = this == SNOW || this == WET_SNOW

    val isRain: Boolean
        get() = this == DRIZZLE || this == RAIN || this == HEAVY_RAIN

    /**
     * Глиф-символ для отображения типа осадков.
     */
    val glyph: String
        get() = when (this) {
            NONE -> "\u25CB"       // ○
            DRIZZLE -> "\u00B7"   // ·
            RAIN -> "\u2573"      // ╳
            HEAVY_RAIN -> "\u2261" // ≡
            SNOW -> "\u002A"      // *
            WET_SNOW -> "\u2044\u002F" // /*
            FREEZING_RAIN -> "\u2044\u00B7" // /·
            HAIL -> "\u25B2"      // ▲
            THUNDERSTORM -> "\u224B" // ≋
        }
}
