package com.gad57.anihub.data.repository

import android.content.Context
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.WatchProgress
import kotlinx.coroutines.flow.Flow

class WatchProgressRepository(context: Context) {


    private val dao = AppDatabase.getInstance(context).watchProgressDao()

    /**
     * Flow со всеми прогрессами (для UI "Продолжить просмотр")
     */
    fun getAllProgress(): Flow<List<WatchProgress>> = dao.getAllProgress()

    /**
     * Получить прогресс для конкретного аниме
     */
    suspend fun getProgressForAnime(animeId: String): WatchProgress? {
        return dao.getProgressForAnime(animeId)
    }

    /**
     * Сохранить прогресс просмотра
     */
    suspend fun saveProgress(
        animeId: String,
        animeTitle: String,
        posterUrl: String?,
        episodeIndex: Int,
        episodeNumber: Int,
        episodeTitle: String?,
        position: Long,
        duration: Long
    ) {
        val progress = WatchProgress(
            animeId = animeId,
            animeTitle = animeTitle,
            posterUrl = posterUrl,
            episodeIndex = episodeIndex,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            position = position,
            duration = duration
        )
        dao.upsertProgress(progress)
    }


    /**
     * Удалить прогресс (например, после полного просмотра)
     */
    suspend fun deleteProgress(animeId: String) {
        dao.deleteProgress(animeId)
    }
}

