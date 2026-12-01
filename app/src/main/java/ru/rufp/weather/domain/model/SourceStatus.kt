package ru.rufp.weather.domain.model

/**
 * Статус источника данных.
 */
enum class SourceStatus {
    OK,
    ERROR,
    STALE;

    companion object {
        /**
         * Определяет STALE на основе наличия снапшотов и времени последнего успеха.
         */
        fun fromSnapshotInfo(hasSnapshot: Boolean, lastSuccessAt: Long?): SourceStatus {
            if (hasSnapshot) return OK
            if (lastSuccessAt == null) return ERROR
            // STALE: был успех, но снапшотов нет, либо прошло > 6 часов
            if (System.currentTimeMillis() - lastSuccessAt > 6 * 3600_000L) return STALE
            return STALE
        }
    }
}
