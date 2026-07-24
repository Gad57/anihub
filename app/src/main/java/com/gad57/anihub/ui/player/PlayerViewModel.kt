package com.gad57.anihub.ui.player

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.WatchProgress
import com.gad57.anihub.data.remote.firestore.FirestoreSync
import com.gad57.anihub.data.remote.parser.AnimeDetails
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Episode
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val TAG = "PlayerViewModel"

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    // ==========================================
    // ⚡ КЭШ ДАННЫХ (для быстрого возврата с плеера)
    // ==========================================

    var cachedAnimeId: String? = null
    var cachedDetails: AnimeDetails? = null
    val cachedEpisodes = mutableStateListOf<Episode>()

    // ==========================================
    // 🎬 ТЕКУЩЕЕ СОСТОЯНИЕ ПЛЕЕРА (Compose State)
    // ==========================================

    var currentAnimeId: String? by mutableStateOf(null)
        private set

    var animeTitle: String by mutableStateOf("")
        private set

    val episodesList = mutableStateListOf<Episode>()

    var currentEpisodeIndex: Int by mutableStateOf(0)
        private set

    var isLoading: Boolean by mutableStateOf(false)
        private set

    // ==========================================
    // ⏯ СОСТОЯНИЕ ДЛЯ RESUME
    // ==========================================

    var savedPosition: Long by mutableStateOf(0L)
        private set

    var wasPlaying: Boolean by mutableStateOf(false)
        private set

    var lastKnownDuration: Long by mutableStateOf(0L)
        private set

    private var playerStateToRestore: Pair<Long, Boolean>? = null

    private var pendingTitle: String = ""

    private var loadJob: kotlinx.coroutines.Job? = null

    // ==========================================
    // 🗄 БАЗА ДАННЫХ
    // ==========================================

    private var db: AppDatabase? = null
    private var watchProgressDao: com.gad57.anihub.data.local.dao.WatchProgressDao? = null

    fun initRepository(context: Context) {
        this.db = AppDatabase.getInstance(context)
        this.watchProgressDao = db?.watchProgressDao()
        Log.d(TAG, "✅ Repository инициализирован")
    }

    // ==========================================
    // 📚 УПРАВЛЕНИЕ СЕРИЯМИ
    // ==========================================

    fun setEpisodes(
        animeId: String,
        title: String,
        episodes: List<Episode>,
        startIndex: Int
    ) {
        this.currentAnimeId = animeId

        if (title.isNotBlank()) {
            this.animeTitle = title
        }

        episodesList.clear()
        episodesList.addAll(episodes)

        currentEpisodeIndex = startIndex.coerceIn(
            0,
            (episodes.size - 1).coerceAtLeast(0)
        )

        lastKnownDuration = 0L

        Log.d(TAG, "📺 Установлено ${episodes.size} серий, индекс: $currentEpisodeIndex")
    }

    fun loadEpisodes(
        animeId: String,
        title: String,
        startIndex: Int
    ) {
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            isLoading = true

            try {
                val parser = AnimeParser()
                val episodes = parser.fetchEpisodes(animeId)

                setEpisodes(animeId, title, episodes, startIndex)

                Log.d(TAG, "✅ Загружено ${episodes.size} серий")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка загрузки серий: ${e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    fun loadAnimeForPlayer(
        animeId: String,
        startIndex: Int
    ) {
        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            isLoading = true

            try {
                val parser = AnimeParser()

                val details = parser.fetchAnimeDetails(animeId)
                val episodes = parser.fetchEpisodes(animeId)

                cacheAnimeData(animeId, details, episodes)

                val title = details?.title?.takeIf { it.isNotBlank() }
                    ?: pendingTitle

                setEpisodes(animeId, title, episodes, startIndex)

                pendingTitle = ""

                Log.d(
                    TAG,
                    "✅ loadAnimeForPlayer: ${details?.title}, серий: ${episodes.size}"
                )
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка loadAnimeForPlayer: ${e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    fun ensureLoadingForAnime(animeId: String) {
        if (currentAnimeId != animeId) {
            isLoading = true
        }
    }

    fun cacheAnimeData(
        animeId: String,
        details: AnimeDetails?,
        episodes: List<Episode>
    ) {
        this.cachedAnimeId = animeId
        this.cachedDetails = details

        cachedEpisodes.clear()
        cachedEpisodes.addAll(episodes)

        if (currentAnimeId == animeId) {
            details?.title
                ?.takeIf { it.isNotBlank() }
                ?.let { animeTitle = it }
        }

        Log.d(TAG, "💾 Данные закэшированы: animeId=$animeId, episodes=${episodes.size}")
    }

    // ==========================================
    // 🎞 РАБОТА С ТЕКУЩИМ ЭПИЗОДОМ
    // ==========================================

    fun getCurrentEpisode(): Episode? {
        return episodesList.getOrNull(currentEpisodeIndex)
    }

    fun getCurrentQualityMap(): Map<String, String>? {
        val episode = getCurrentEpisode() ?: return null

        val map = mutableMapOf<String, String>()

        Log.d(
            TAG,
            "🔎 Поля эпизода: " +
                    "videoUrl=${episode.videoUrl?.take(30)}, " +
                    "480=${episode.videoUrl480?.take(30)}, " +
                    "720=${episode.videoUrl720?.take(30)}, " +
                    "1080=${episode.videoUrl1080?.take(30)}"
        )

        episode.videoUrl480?.takeIf { it.isNotBlank() }?.let { map["480"] = it }
        episode.videoUrl720?.takeIf { it.isNotBlank() }?.let { map["720"] = it }
        episode.videoUrl1080?.takeIf { it.isNotBlank() }?.let { map["1080"] = it }

        if (!map.containsKey("1080")) {
            episode.videoUrl?.takeIf { it.isNotBlank() }?.let { map["1080"] = it }
        } else {
            episode.videoUrl?.takeIf { it.isNotBlank() }?.let { map["auto"] = it }
        }

        Log.d(TAG, "🎚 Итоговая карта качеств: ${map.keys}")

        return if (map.isNotEmpty()) map else null
    }

    fun previousEpisode(): Boolean {
        if (currentEpisodeIndex > 0) {
            // ✅ Сохраняем прогресс текущей серии перед переключением
            savePlayerStateNow(savedPosition, lastKnownDuration, wasPlaying)

            currentEpisodeIndex -= 1
            savedPosition = 0L
            lastKnownDuration = 0L

            Log.d(TAG, "⬅️ Предыдущая серия: $currentEpisodeIndex")
            return true
        }

        return false
    }

    fun nextEpisode(): Boolean {
        val maxIndex = episodesList.size - 1

        if (currentEpisodeIndex < maxIndex) {
            // ✅ Сохраняем прогресс текущей серии перед переключением
            savePlayerStateNow(savedPosition, lastKnownDuration, wasPlaying)

            currentEpisodeIndex += 1
            savedPosition = 0L
            lastKnownDuration = 0L

            Log.d(TAG, "➡️ Следующая серия: $currentEpisodeIndex")
            return true
        }

        return false
    }

    // ==========================================
    // 💾 СОХРАНЕНИЕ / ВОССТАНОВЛЕНИЕ ПРОГРЕССА
    // ==========================================

    fun savePlayerState(position: Long, duration: Long, playing: Boolean) {
        savedPosition = position
        wasPlaying = playing

        if (duration > 0L) {
            lastKnownDuration = duration
        }
    }

    fun savePlayerStateNow(position: Long, duration: Long, playing: Boolean) {
        val episode = getCurrentEpisode() ?: return
        val animeId = currentAnimeId ?: return

        savedPosition = position
        wasPlaying = playing

        val finalDuration = if (duration > 0L) duration else lastKnownDuration

        if (finalDuration > 0L) {
            lastKnownDuration = finalDuration
        }

        val finalTitle = animeTitle.ifBlank {
            cachedDetails?.title ?: ""
        }

        viewModelScope.launch {
            try {
                val progress = WatchProgress(
                    animeId = animeId,
                    animeTitle = finalTitle,
                    posterUrl = cachedDetails?.posterUrl,
                    episodeIndex = currentEpisodeIndex,
                    episodeNumber = episode.number,
                    episodeTitle = episode.title,
                    position = position,
                    duration = finalDuration,
                    updatedAt = System.currentTimeMillis(),
                    genres = cachedDetails?.genres?.joinToString(",") ?: ""
                )

                watchProgressDao?.upsertProgress(progress)
                FirestoreSync.pushProgress(progress)

                // ✅ Обновляем стрик и статистику
                updateStreakAndStats()

                Log.d(TAG, "✅ Прогресс сохранён: ep=${episode.number}, pos=${position}ms")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка сохранения: ${e.message}")
            }
        }
    }

    // ==========================================
    // 🔥 СТРИК И СТАТИСТИКА
    // ==========================================

    private suspend fun updateStreakAndStats() {
        try {
            val profileDao = db?.userProfileDao() ?: return
            val profile = profileDao.getProfile() ?: return

            val today = LocalDate.now().toEpochDay()
            val lastWatch = profile.lastWatchDate

            // Считаем стрик
            val newStreak = when {
                lastWatch == today -> profile.streakDays
                lastWatch == today - 1 -> profile.streakDays + 1
                else -> 1
            }

            // Общее количество серий
            val totalEpisodes = watchProgressDao?.getTotalWatchedEpisodes()?.toInt() ?: 0

            profileDao.insertProfile(
                profile.copy(
                    streakDays = newStreak,
                    lastWatchDate = today,
                    totalEpisodesWatched = totalEpisodes,
                    updatedAt = System.currentTimeMillis()
                )
            )

            Log.d(TAG, "🔥 Стрик: $newStreak дней, серий: $totalEpisodes")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления стрика: ${e.message}")
        }
    }

    // ==========================================
    // ⏯ ВОССТАНОВЛЕНИЕ
    // ==========================================

    fun getPlayerStateToRestore(): Pair<Long, Boolean>? {
        return playerStateToRestore
    }

    fun clearPlayerState() {
        playerStateToRestore = null
        Log.d(TAG, "🧹 Состояние плеера очищено")
    }

    fun consumeResumePosition() {
        savedPosition = 0L
        wasPlaying = false
        playerStateToRestore = null
    }

    fun applyResumePosition(position: Long, episodeIndex: Int) {
        savedPosition = position
        wasPlaying = position > 0L
        playerStateToRestore = Pair(position, position > 0L)

        currentEpisodeIndex = if (episodesList.isEmpty()) {
            episodeIndex
        } else {
            episodeIndex.coerceIn(
                0,
                (episodesList.size - 1).coerceAtLeast(0)
            )
        }

        Log.d(TAG, "▶️ Resume позиция: ${position}ms, индекс: $currentEpisodeIndex")
    }

    fun prepareContinueWatching(
        animeId: String,
        title: String,
        position: Long,
        episodeIndex: Int
    ) {
        pendingTitle = title

        applyResumePosition(position, episodeIndex)

        Log.d(
            TAG,
            "▶️ prepareContinueWatching: $title, animeId=$animeId, ep=$episodeIndex"
        )
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "🧼 PlayerViewModel очищен")
    }
}