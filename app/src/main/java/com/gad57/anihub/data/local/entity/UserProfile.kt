package com.gad57.anihub.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Профиль пользователя.
 * Хранит имя, аватар, статистику просмотра.
 */
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey
    val id: String = "local",  // Всегда "local" для одного устройства

    val name: String = "Гость",
    val avatarUrl: String? = null,
    val firebaseUid: String? = null,

    // Статистика
    val totalEpisodesWatched: Int = 0,
    val streakDays: Int = 0,
    val lastWatchDate: Long = 0L,

    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /**
     * Часы просмотра (эпизоды × 20 минут)
     */
    val hoursWatched: Float
        get() = (totalEpisodesWatched * 20f) / 60f
}
