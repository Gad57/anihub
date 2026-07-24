package com.gad57.anihub.data.remote.firestore

import android.content.Context
import android.util.Log
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.SavedAnime
import com.gad57.anihub.data.local.entity.UserProfile
import com.gad57.anihub.data.local.entity.WatchProgress
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

private const val TAG = "FirestoreSync"

object FirestoreSync {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private fun uid(): String? = auth.currentUser?.uid

    // ==========================================
    // PROFILE
    // ==========================================

    fun pushProfile(profile: UserProfile) {
        val uid = uid() ?: return

        val data = mapOf(
            "name" to profile.name,
            "avatarUrl" to profile.avatarUrl,
            "totalEpisodesWatched" to profile.totalEpisodesWatched,
            "streakDays" to profile.streakDays,
            "updatedAt" to profile.updatedAt
        )

        firestore.collection("users")
            .document(uid)
            .set(data)
            .addOnSuccessListener {
                Log.d(TAG, "☁️ Профиль отправлен в Firestore")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Ошибка pushProfile: ${e.message}")
            }
    }

    // ==========================================
    // SAVED ANIME
    // ==========================================

    fun pushSaved(saved: SavedAnime) {
        val uid = uid() ?: return

        val data = mapOf(
            "title" to saved.title,
            "posterUrl" to saved.posterUrl,
            "createdAt" to saved.createdAt
        )

        firestore.collection("users")
            .document(uid)
            .collection("saved")
            .document(saved.animeId)
            .set(data)
            .addOnSuccessListener {
                Log.d(TAG, "☁️ Saved отправлен: ${saved.title}")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Ошибка pushSaved: ${e.message}")
            }
    }

    fun deleteSaved(animeId: String) {
        val uid = uid() ?: return

        firestore.collection("users")
            .document(uid)
            .collection("saved")
            .document(animeId)
            .delete()
            .addOnSuccessListener {
                Log.d(TAG, "🗑 Saved удалён из Firestore: $animeId")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Ошибка deleteSaved: ${e.message}")
            }
    }

    // ==========================================
    // WATCH PROGRESS
    // ==========================================

    fun pushProgress(progress: WatchProgress) {
        val uid = uid() ?: return

        val data = mapOf(
            "animeTitle" to progress.animeTitle,
            "posterUrl" to progress.posterUrl,
            "episodeIndex" to progress.episodeIndex,
            "episodeNumber" to progress.episodeNumber,
            "episodeTitle" to progress.episodeTitle,
            "position" to progress.position,
            "duration" to progress.duration,
            "updatedAt" to progress.updatedAt
        )

        firestore.collection("users")
            .document(uid)
            .collection("progress")
            .document(progress.animeId)
            .set(data)
            .addOnSuccessListener {
                Log.d(TAG, "☁️ Progress отправлен: ${progress.animeTitle}")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Ошибка pushProgress: ${e.message}")
            }
    }

    // ==========================================
    // FULL SYNC
    // ==========================================

    /**
     * Полная синхронизация:
     * 1. Тянем данные из Firestore
     * 2. Мержим с локальной базой
     * 3. Отправляем локальные данные обратно
     */
    suspend fun fullSync(context: Context) {
        val uid = uid()

        if (uid == null) {
            Log.w(TAG, "⚠️ Нет UID, синхронизация пропущена")
            return
        }

        val db = AppDatabase.getInstance(context)

        try {
            pullAndMerge(db)
            pushLocal(db)
            Log.d(TAG, "✅ fullSync завершён")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка fullSync: ${e.message}")
        }
    }

    private suspend fun pullAndMerge(db: AppDatabase) {
        val uid = uid() ?: return

        // ==========================================
        // PULL SAVED
        // ==========================================

        try {
            val savedSnapshot = firestore.collection("users")
                .document(uid)
                .collection("saved")
                .get()
                .await()

            for (doc in savedSnapshot.documents) {
                val animeId = doc.id
                val title = doc.getString("title") ?: continue
                val posterUrl = doc.getString("posterUrl")
                val createdAt = doc.getLong("createdAt") ?: 0L

                val local = db.savedAnimeDao().getById(animeId)

                if (local == null || createdAt > local.createdAt) {
                    db.savedAnimeDao().upsert(
                        SavedAnime(
                            animeId = animeId,
                            title = title,
                            posterUrl = posterUrl,
                            createdAt = createdAt
                        )
                    )
                }
            }

            Log.d(TAG, "⬇️ Saved pulled: ${savedSnapshot.size()}")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка pull saved: ${e.message}")
        }

        // ==========================================
        // PULL PROGRESS
        // ==========================================

        try {
            val progressSnapshot = firestore.collection("users")
                .document(uid)
                .collection("progress")
                .get()
                .await()

            for (doc in progressSnapshot.documents) {
                val animeId = doc.id
                val animeTitle = doc.getString("animeTitle") ?: continue
                val posterUrl = doc.getString("posterUrl")
                val episodeIndex = (doc.getLong("episodeIndex") ?: 0L).toInt()
                val episodeNumber = (doc.getLong("episodeNumber") ?: 1L).toInt()
                val episodeTitle = doc.getString("episodeTitle")
                val position = doc.getLong("position") ?: 0L
                val duration = doc.getLong("duration") ?: 0L
                val updatedAt = doc.getLong("updatedAt") ?: 0L

                val local = db.watchProgressDao().getProgressForAnime(animeId)

                if (local == null || updatedAt > local.updatedAt) {
                    db.watchProgressDao().upsertProgress(
                        WatchProgress(
                            animeId = animeId,
                            animeTitle = animeTitle,
                            posterUrl = posterUrl,
                            episodeIndex = episodeIndex,
                            episodeNumber = episodeNumber,
                            episodeTitle = episodeTitle,
                            position = position,
                            duration = duration,
                            updatedAt = updatedAt
                        )
                    )
                }
            }

            Log.d(TAG, "⬇️ Progress pulled: ${progressSnapshot.size()}")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка pull progress: ${e.message}")
        }
    }

    private suspend fun pushLocal(db: AppDatabase) {
        try {
            val saved = db.savedAnimeDao().getAll().first()
            saved.forEach { pushSaved(it) }

            val progress = db.watchProgressDao().getAllWatchProgress()
            progress.forEach { pushProgress(it) }

            Log.d(TAG, "⬆️ Local pushed: saved=${saved.size}, progress=${progress.size}")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка pushLocal: ${e.message}")
        }
    }
}