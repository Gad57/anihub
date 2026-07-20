package com.gad57.anihub.data.local.dao

import androidx.room.*
import com.gad57.anihub.data.local.entity.WatchProgress
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchProgressDao {

    /**
     * Возвращает все прогрессы, отсортированные по дате обновления (новые сверху).
     * Flow автоматически обновляет UI при изменениях.
     */
    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun getAllProgress(): Flow<List<WatchProgress>>

    /**
     * Получает прогресс для конкретного аниме
     */
    @Query("SELECT * FROM watch_progress WHERE animeId = :animeId LIMIT 1")
    suspend fun getProgressForAnime(animeId: String): WatchProgress?

    /**
     * Сохраняет или обновляет прогресс (UPSERT)
     */
    @Upsert
    suspend fun upsertProgress(progress: WatchProgress)

    /**
     * Удаляет прогресс для конкретного аниме
     */
    @Query("DELETE FROM watch_progress WHERE animeId = :animeId")
    suspend fun deleteProgress(animeId: String)

    /**
     * Удаляет все прогрессы (для сброса)
     */
    @Query("DELETE FROM watch_progress")
    suspend fun deleteAll()

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    suspend fun getAllWatchProgress(): List<WatchProgress>
}