package com.gad57.anihub.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Хранит прогресс просмотра для каждого аниме.
 * Используется для секции "Продолжить просмотр" на главном экране.
 */
@Entity(tableName = "watch_progress")
data class WatchProgress(
    @PrimaryKey
    val animeId: String,

    val animeTitle: String,
    val posterUrl: String?,

    val episodeIndex: Int,
    val episodeNumber: Int,
    val episodeTitle: String?,

    val position: Long,       // Позиция в миллисекундах внутри серии
    val duration: Long,       // Общая длительность серии в мс

    val updatedAt: Long = System.currentTimeMillis()  // Когда последний раз смотрели
) {
    /**
     * Прогресс просмотра серии в процентах (0.0 - 1.0)
     */
    val progress: Float
        get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
}
