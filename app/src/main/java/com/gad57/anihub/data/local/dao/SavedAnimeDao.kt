package com.gad57.anihub.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.gad57.anihub.data.local.entity.SavedAnime
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedAnimeDao {

    @Query("SELECT * FROM saved_anime ORDER BY createdAt DESC")
    fun getAll(): Flow<List<SavedAnime>>

    @Query("SELECT animeId FROM saved_anime")
    fun getIds(): Flow<List<String>>

    @Query("SELECT * FROM saved_anime WHERE animeId = :animeId LIMIT 1")
    suspend fun getById(animeId: String): SavedAnime?

    @Upsert
    suspend fun upsert(savedAnime: SavedAnime)

    @Query("DELETE FROM saved_anime WHERE animeId = :animeId")
    suspend fun deleteById(animeId: String)

    @Query("UPDATE saved_anime SET posterUrl = :posterUrl WHERE animeId = :animeId")
    suspend fun updatePoster(animeId: String, posterUrl: String?)

    /**
     * Обновить название и постер реальными данными аниме.
     */
    @Query("UPDATE saved_anime SET title = :title, posterUrl = :posterUrl WHERE animeId = :animeId")
    suspend fun updateData(animeId: String, title: String, posterUrl: String?)
}