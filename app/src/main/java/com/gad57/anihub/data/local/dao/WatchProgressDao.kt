package com.gad57.anihub.data.local.dao

import androidx.room.*
import com.gad57.anihub.data.local.entity.WatchProgress
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchProgressDao {

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun getAllProgress(): Flow<List<WatchProgress>>

    @Query("SELECT * FROM watch_progress WHERE animeId = :animeId LIMIT 1")
    suspend fun getProgressForAnime(animeId: String): WatchProgress?

    @Upsert
    suspend fun upsertProgress(progress: WatchProgress)

    @Query("DELETE FROM watch_progress WHERE animeId = :animeId")
    suspend fun deleteProgress(animeId: String)

    @Query("DELETE FROM watch_progress")
    suspend fun deleteAll()

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    suspend fun getAllWatchProgress(): List<WatchProgress>

    @Query("SELECT COUNT(*) FROM watch_progress")
    suspend fun getWatchedAnimeCount(): Int

    @Query("SELECT SUM(episodeIndex + 1) FROM watch_progress")
    suspend fun getTotalWatchedEpisodes(): Long?

    @Query("SELECT SUM(position) FROM watch_progress")
    suspend fun getTotalWatchedMs(): Long?

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC LIMIT :limit")
    fun getRecent(limit: Int = 20): Flow<List<WatchProgress>>

    @Query("SELECT * FROM watch_progress WHERE animeId = :animeId LIMIT 1")
    fun getByAnimeId(animeId: String): Flow<WatchProgress?>

    /**
     * Синхронное получение записи (для проверки в savePlayerStateNow).
     */
    @Query("SELECT * FROM watch_progress WHERE animeId = :animeId LIMIT 1")
    fun getByAnimeIdSync(animeId: String): WatchProgress?
}