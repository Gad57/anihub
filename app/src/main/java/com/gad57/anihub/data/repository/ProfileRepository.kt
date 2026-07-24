package com.gad57.anihub.data.repository

import android.util.Log
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.UserProfile
import com.gad57.anihub.ui.profile.AvatarProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.gad57.anihub.data.remote.firestore.FirestoreSync

private const val TAG = "ProfileRepository"

class ProfileRepository(
    private val db: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Получить или создать профиль пользователя.
     */
    suspend fun getProfile(): UserProfile {
        // ✅ Используем userProfileDao (не watchProgressDao)
        val localProfile = db.userProfileDao().getProfile()

        if (localProfile != null) {
            Log.d(TAG, "✅ Найден локальный профиль: ${localProfile.name}")
            return localProfile
        }

        // Создаём новый профиль
        val firebaseUid = auth.currentUser?.uid
        val newProfile = UserProfile(
            id = "local",
            name = if (firebaseUid != null) "Пользователь" else "Гость",
            avatarUrl = AvatarProvider.getRandomAvatar(firebaseUid ?: "guest"),
            firebaseUid = firebaseUid
        )

        db.userProfileDao().insertProfile(newProfile)
        Log.d(TAG, "✨ Создан новый профиль: ${newProfile.name}")
        return newProfile
    }

    /**
     * Обновить имя пользователя.
     */
    suspend fun updateName(newName: String) {
        val profile = getProfile()
        val updated = profile.copy(
            name = newName,
            updatedAt = System.currentTimeMillis()
        )
        db.userProfileDao().insertProfile(updated)
        Log.d(TAG, "📝 Имя обновлено: $newName")

        // Синхронизируем с Firestore
        profile.firebaseUid?.let { uid ->
            syncToFirestore(updated)
        }
    }

    /**
     * Обновить аватар.
     */
    suspend fun updateAvatar(newAvatarUrl: String) {
        val profile = getProfile()
        val updated = profile.copy(
            avatarUrl = newAvatarUrl,
            updatedAt = System.currentTimeMillis()
        )
        db.userProfileDao().insertProfile(updated)
        Log.d(TAG, "🖼️ Аватар обновлён")

        profile.firebaseUid?.let { syncToFirestore(updated) }
    }

    /**
     * Получить статистику пользователя.
     */
    /**
     * Получить статистику пользователя.
     */
    suspend fun getStats(): ProfileStats {
        val profile = getProfile()

        val animeCount = db.watchProgressDao().getWatchedAnimeCount()
        val totalEpisodes = db.watchProgressDao().getTotalWatchedEpisodes()?.toInt() ?: 0
        // ✅ 1 серия ≈ 20 минут (стандарт аниме)
        val hoursWatched = totalEpisodes * 20f / 60f

        // ✅ Считаем любимый жанр
        val favoriteGenre = calculateFavoriteGenre()

        return ProfileStats(
            animeCount = animeCount,
            totalEpisodes = totalEpisodes,
            hoursWatched = hoursWatched,
            favoriteGenre = "—",
            streakDays = profile.streakDays
        )
    }
    /**
     * Подсчёт любимого жанра из истории просмотров.
     */
    private suspend fun calculateFavoriteGenre(): String {
        return try {
            val allProgress = db.watchProgressDao().getAllWatchProgress()
            val genreCount = mutableMapOf<String, Int>()

            allProgress.forEach { progress ->
                if (progress.genres.isNotBlank()) {
                    progress.genres.split(",").forEach { genre ->
                        val trimmed = genre.trim()
                        if (trimmed.isNotEmpty()) {
                            genreCount[trimmed] = (genreCount[trimmed] ?: 0) + 1
                        }
                    }
                }
            }

            genreCount.maxByOrNull { it.value }?.key ?: "—"
        } catch (e: Exception) {
            "—"
        }
    }


    /**
     * Синхронизировать профиль с Firestore.
     */
    private suspend fun syncToFirestore(profile: UserProfile) {
        FirestoreSync.pushProfile(profile)
    }

    /**
     * Автоматический вход через Firebase (анонимный).
     */
    suspend fun signInAnonymously() {
        try {
            if (auth.currentUser != null) {
                Log.d(TAG, "✅ Уже авторизован: ${auth.currentUser?.uid}")
                return
            }

            Log.d(TAG, "🔐 Анонимный вход...")
            auth.signInAnonymously().await()
            Log.d(TAG, "✅ Анонимный вход выполнен: ${auth.currentUser?.uid}")

            // Обновляем профиль с Firebase UID
            val profile = getProfile()
            val updated = profile.copy(
                firebaseUid = auth.currentUser?.uid,
                updatedAt = System.currentTimeMillis()
            )
            db.userProfileDao().insertProfile(updated)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка входа: ${e.message}")
        }
    }

}

/**
 * Статистика пользователя.
 */
data class ProfileStats(
    val animeCount: Int,
    val totalEpisodes: Int,
    val hoursWatched: Float,
    val favoriteGenre: String,
    val streakDays: Int
)