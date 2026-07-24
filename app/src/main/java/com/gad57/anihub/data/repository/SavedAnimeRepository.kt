package com.gad57.anihub.data.repository

import android.content.Context
import android.util.Log
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.SavedAnime
import com.gad57.anihub.data.remote.firestore.FirestoreSync
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.PosterCache
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val TAG = "SavedAnimeRepository"

class SavedAnimeRepository(context: Context) {

    private val dao = AppDatabase.getInstance(context).savedAnimeDao()

    val savedAnime: Flow<List<SavedAnime>> = dao.getAll()

    val savedIds: Flow<Set<String>> = dao.getIds()
        .map { it.toSet() }

    suspend fun toggleSave(animeId: String, fallbackTitle: String) {
        val existing = dao.getById(animeId)

        if (existing != null) {
            dao.deleteById(animeId)
            FirestoreSync.deleteSaved(animeId)
            Log.d(TAG, "🗑 Удалено из сохранённых: $animeId")
            return
        }

        val saved = SavedAnime(
            animeId = animeId,
            title = fallbackTitle,
            posterUrl = PosterCache.get(animeId)
        )

        dao.upsert(saved)
        FirestoreSync.pushSaved(saved)

        Log.d(TAG, "💾 Сохранено (fallback): $fallbackTitle")

        enrichFromDetails(animeId)
    }

    suspend fun enrichFromDetails(animeId: String) {
        try {
            val parser = AnimeParser()
            val details = parser.fetchAnimeDetails(animeId) ?: return

            val realTitle = details.title.takeIf { it.isNotBlank() } ?: return
            val poster = details.posterUrl ?: PosterCache.get(animeId)

            dao.updateData(animeId, realTitle, poster)

            val updated = dao.getById(animeId)
            updated?.let {
                FirestoreSync.pushSaved(it)
            }

            Log.d(TAG, "✅ Уточнено: $realTitle")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка enrichFromDetails: ${e.message}")
        }
    }

    suspend fun remove(animeId: String) {
        dao.deleteById(animeId)
        FirestoreSync.deleteSaved(animeId)
    }
}