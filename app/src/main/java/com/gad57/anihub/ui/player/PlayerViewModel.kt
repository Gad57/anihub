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
import com.gad57.anihub.data.remote.parser.AnimeDetails
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Episode
import kotlinx.coroutines.launch

private const val TAG = "PlayerViewModel"

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    // ==========================================
    // 🗄️ КЭШ ДАННЫХ (для быстрого возврата с плеера)
    // ==========================================
    var cachedAnimeId: String? = null
    var cachedDetails: AnimeDetails? = null
    val cachedEpisodes = mutableStateListOf<Episode>()

    // ==========================================
    // 📺 ТЕКУЩЕЕ СОСТОЯНИЕ ПЛЕЕРА (Compose State!)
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
    // 💾 СОСТОЯНИЕ ПЛЕЕРА (для resume)
    // ==========================================
    var savedPosition: Long by mutableStateOf(0L)
        private set

    var wasPlaying: Boolean by mutableStateOf(false)
        private set

    // Внутреннее состояние для восстановления между экранами
    private var playerStateToRestore: Pair<Long, Boolean>? = null

    // ==========================================
    // 🗃️ БАЗА ДАННЫХ
    // ==========================================
    private var db: AppDatabase? = null
    private var watchProgressDao: com.gad57.anihub.data.local.dao.WatchProgressDao? = null

    fun initRepository(context: Context) {
        this.db = AppDatabase.getInstance(context)
        this.watchProgressDao = db?.watchProgressDao()
        Log.d(TAG, "✅ Repository инициализирован")
    }

    // ==========================================
    // 🎯 УПРАВЛЕНИЕ СЕРИЯМИ
    // ==========================================

    /**
     * Установить список серий (вызывается из EpisodesScreen).
     */
    fun setEpisodes(animeId: String, title: String, episodes: List<Episode>, startIndex: Int) {
        this.currentAnimeId = animeId
        this.animeTitle = title

        // ✅ Правильно очищаем и заполняем mutableStateList
        episodesList.clear()
        episodesList.addAll(episodes)

        currentEpisodeIndex = startIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
        Log.d(TAG, "📺 Установлено ${episodes.size} серий, индекс: $startIndex")
    }

    /**
     * Загрузить серии с сервера.
     */
    fun loadEpisodes(animeId: String, title: String, startIndex: Int) {
        viewModelScope.launch {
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

    /**
     * Сохранить данные в кэш (для быстрого возврата).
     */
    fun cacheAnimeData(animeId: String, details: AnimeDetails?, episodes: List<Episode>) {
        this.cachedAnimeId = animeId
        this.cachedDetails = details
        cachedEpisodes.clear()
        cachedEpisodes.addAll(episodes)
        Log.d(TAG, "💾 Данные закэшированы: animeId=$animeId, episodes=${episodes.size}")
    }

    // ==========================================
    // 🎬 РАБОТА С ТЕКУЩИМ ЭПИЗОДОМ
    // ==========================================

    /**
     * Получить текущий эпизод.
     */
    fun getCurrentEpisode(): Episode? {
        return episodesList.getOrNull(currentEpisodeIndex)
    }

    /**
     * Получить мапу качества для текущего эпизода.
     * Ключи: "480", "720", "1080", "auto"
     */
    fun getCurrentQualityMap(): Map<String, String>? {
        val episode = getCurrentEpisode() ?: return null
        val map = mutableMapOf<String, String>()

        // Логируем все доступные поля для отладки
        Log.d(TAG, "🔍 Поля эпизода: " +
                "videoUrl=${episode.videoUrl?.take(30)}, " +
                "480=${episode.videoUrl480?.take(30)}, " +
                "720=${episode.videoUrl720?.take(30)}, " +
                "1080=${episode.videoUrl1080?.take(30)}")

        // Добавляем только если URL действительно есть
        episode.videoUrl480?.takeIf { it.isNotBlank() }?.let { map["480"] = it }
        episode.videoUrl720?.takeIf { it.isNotBlank() }?.let { map["720"] = it }
        episode.videoUrl1080?.takeIf { it.isNotBlank() }?.let { map["1080"] = it }

        // Fallback: если нет 1080, но есть auto — добавляем как "1080"
        if (!map.containsKey("1080")) {
            episode.videoUrl?.takeIf { it.isNotBlank() }?.let { map["1080"] = it }
        } else {
            // Если 1080 есть — добавляем auto отдельно
            episode.videoUrl?.takeIf { it.isNotBlank() }?.let { map["auto"] = it }
        }

        Log.d(TAG, "📊 Итоговая карта качеств: ${map.keys}")
        return if (map.isNotEmpty()) map else null
    }

    /**
     * Переключиться на предыдущую серию.
     */
    fun previousEpisode(): Boolean {
        if (currentEpisodeIndex > 0) {
            currentEpisodeIndex -= 1
            savedPosition = 0L  // ✅ Сбрасываем позицию для новой серии
            Log.d(TAG, "⬅️ Предыдущая серия: $currentEpisodeIndex")
            return true
        }
        return false
    }

    /**
     * Переключиться на следующую серию.
     */
    fun nextEpisode(): Boolean {
        val maxIndex = episodesList.size - 1
        if (currentEpisodeIndex < maxIndex) {
            currentEpisodeIndex += 1
            savedPosition = 0L  // ✅ Сбрасываем позицию для новой серии
            Log.d(TAG, "➡️ Следующая серия: $currentEpisodeIndex")
            return true
        }
        return false
    }

    // ==========================================
    // 💾 СОХРАНЕНИЕ/ВОССТАНОВЛЕНИЕ ПРОГРЕССА
    // ==========================================

    /**
     * Сохранить состояние плеера (throttled, раз в 500мс).
     */
    fun savePlayerState(position: Long, playing: Boolean) {
        savedPosition = position
        wasPlaying = playing
    }

    /**
     * Быстрое сохранение в БД (при onPause/остановке).
     */
    fun savePlayerStateNow(position: Long, playing: Boolean) {
        val episode = getCurrentEpisode() ?: return
        val animeId = currentAnimeId ?: return

        savedPosition = position
        wasPlaying = playing

        viewModelScope.launch {
            try {
                val progress = WatchProgress(
                    animeId = animeId,
                    animeTitle = animeTitle,
                    posterUrl = cachedDetails?.posterUrl,
                    episodeIndex = currentEpisodeIndex,
                    episodeNumber = episode.number,
                    episodeTitle = episode.title,
                    position = position,
                    duration = 0L,
                    updatedAt = System.currentTimeMillis()
                )
                watchProgressDao?.upsertProgress(progress)
                Log.d(TAG, "✅ Прогресс сохранён в БД")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка сохранения: ${e.message}")
            }
        }
    }

    /**
     * Получить состояние для восстановления (НЕ очищает).
     * Вызывается из PlayerScreen при первом запуске.
     */
    fun getPlayerStateToRestore(): Pair<Long, Boolean>? {
        return playerStateToRestore
    }

    /**
     * Очистить состояние после применения.
     * Вызывается из LaunchedEffect после использования состояния.
     */
    fun clearPlayerState() {
        playerStateToRestore = null
        Log.d(TAG, "🧹 Состояние плеера очищено")
    }

    /**
     * Применить позицию для resume (из "Продолжить просмотр").
     * Вызывается из NavGraph перед переходом в PlayerScreen.
     */
    fun applyResumePosition(position: Long, episodeIndex: Int) {
        playerStateToRestore = Pair(position, position > 0L)
        currentEpisodeIndex = episodeIndex
        Log.d(TAG, "▶️ Resume позиция: ${position}ms, индекс: $episodeIndex")
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "🧹 PlayerViewModel очищен")
    }
}