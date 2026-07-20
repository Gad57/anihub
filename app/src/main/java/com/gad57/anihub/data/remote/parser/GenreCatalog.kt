package com.gad57.anihub.data.remote.parser

import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "GenreCatalog"

object GenreCatalog {
    private var cachedGenres: List<Genre> = emptyList()
    private var cacheTimestamp: Long = 0L
    private const val CACHE_LIFETIME_MS = 30 * 60 * 1000L
    private val mutex = Mutex()

    private val gradients = listOf(
        0xFFFF6B6B to 0xFFFFA500,
        0xFFFF9AA2 to 0xFFFFDAC1,
        0xFFB19CD9 to 0xFF6A5ACD,
        0xFFFFF44F to 0xFFFFA500,
        0xFF5D6D7E to 0xFF2C3E50,
        0xFFFF7F50 to 0xFFFF4500,
        0xFFFFB7C5 to 0xFFE6A8D7,
        0xFF2C003E to 0xFF5D2E8C,
        0xFF4FC3F7 to 0xFF0288D1,
        0xFF78909C to 0xFF263238,
    )

    fun getGradient(index: Int): Pair<Long, Long> {
        return gradients[index % gradients.size]
    }

    suspend fun getGenres(parser: AnimeParser): List<Genre> {
        Log.d(TAG, "🎯 getGenres() вызван")

        val now = System.currentTimeMillis()

        if (cachedGenres.isNotEmpty() && now - cacheTimestamp < CACHE_LIFETIME_MS) {
            Log.d(TAG, "✅ Используем кэш (${cachedGenres.size} жанров)")
            return cachedGenres
        }

        mutex.withLock {
            if (cachedGenres.isNotEmpty() && System.currentTimeMillis() - cacheTimestamp < CACHE_LIFETIME_MS) {
                Log.d(TAG, "✅ Двойная проверка кэша: OK")
                return cachedGenres
            }

            Log.d(TAG, "📡 Загружаем жанры с сервера...")
            try {
                val genres = parser.fetchGenres()
                Log.d(TAG, "📥 Получено от сервера: ${genres.size} жанров")

                if (genres.isEmpty()) {
                    Log.w(TAG, "⚠️ Сервер вернул пустой список жанров!")
                    return emptyList()
                }

                val sorted = genres
                    .sortedByDescending { it.totalReleases }
                    .take(10)

                Log.d(TAG, "✂️ После сортировки и take(10): ${sorted.size} жанров")
                sorted.forEachIndexed { index, genre ->
                    Log.d(TAG, "   $index. ${genre.name} (id=${genre.id}, releases=${genre.totalReleases})")
                }

                cachedGenres = sorted
                cacheTimestamp = System.currentTimeMillis()
                Log.d(TAG, "💾 Кэш обновлён")
                return sorted
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка: ${e.message}", e)
                return cachedGenres
            }
        }
    }

    fun clear() {
        cachedGenres = emptyList()
        cacheTimestamp = 0L
    }
}

