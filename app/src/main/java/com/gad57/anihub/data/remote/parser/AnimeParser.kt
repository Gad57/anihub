package com.gad57.anihub.data.remote.parser

import android.util.Log
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import androidx.compose.runtime.Immutable

// ==========================================
//  БАЗОВЫЕ КОНСТАНТЫ И УТИЛИТЫ
// ==========================================

const val domain = "https://aniliberty.top"

fun getFullPosterUrl(posterUrl: String?): String {
    if (posterUrl.isNullOrEmpty()) return ""
    return if (posterUrl.startsWith("http")) posterUrl else "$domain$posterUrl"
}

fun getFullImageUrl(path: String?): String = getFullPosterUrl(path)

// ==========================================
//  КЭШ ПОСТЕРОВ (потокобезопасный!)
// ==========================================

object PosterCache {
    private val cache = ConcurrentHashMap<String, String>()

    fun put(animeId: String, posterUrl: String?) {
        if (!posterUrl.isNullOrEmpty()) {
            cache[animeId] = posterUrl
        }
    }

    fun get(animeId: String): String? {
        return cache[animeId]
    }
}

// ==========================================
//  МОДЕЛИ ДАННЫХ
// ==========================================

@Immutable
data class Episode(
    val id: String,
    val number: Int,
    val title: String?,
    @SerializedName("video_url") val videoUrl: String?,
    @SerializedName("video_url_480") val videoUrl480: String?,
    @SerializedName("video_url_720") val videoUrl720: String?,
    @SerializedName("video_url_1080") val videoUrl1080: String?
)

@Immutable
data class Anime(
    val id: String,
    val title: String,
    @SerializedName("posterUrl") val posterUrl: String?
)

@Immutable
data class AnimeDetails(
    val id: String,
    val title: String,
    @SerializedName("titleEnglish") val titleEnglish: String?,
    @SerializedName("posterUrl") val posterUrl: String?,
    val description: String?,
    val year: Int?,
    val type: String?,
    @SerializedName("ageRating") val ageRating: String?,
    @SerializedName("episodesTotal") val episodesTotal: Int?,
    val genres: List<String>,
    @SerializedName("favoritesCount") val favoritesCount: Int
)

@Immutable
data class Collection(
    val id: String,
    val title: String,
    @SerializedName("animeIds") val animeIds: List<String>,
    @SerializedName("animeList") val animeList: List<Anime>
)

// ==========================================
//  ПАРСЕР (Singleton OkHttpClient + HTTP-кэш!)
// ==========================================

class AnimeParser {

    companion object {
        private var _context: android.content.Context? = null

        fun init(context: android.content.Context) {
            _context = context.applicationContext
        }

        val client: OkHttpClient by lazy {
            val ctx = _context
                ?: throw IllegalStateException("Вызови AnimeParser.init(context) в MainActivity!")

            val cacheDir = File(ctx.cacheDir, "http_cache")
            val cache = Cache(cacheDir, 10 * 1024 * 1024L) // 10 МБ

            OkHttpClient.Builder()
                .cache(cache)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
        }

        private val gson = Gson()

        const val BASE_URL = "http://83.217.192.139"
    }

    // ==========================================
    //  УНИВЕРСАЛЬНЫЙ ASYNC-ЗАПРОС
    //  ✅ Проверка HTTP-кода
    // ==========================================

    private suspend fun fetchJson(url: String): String? {
        return suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url(url)
                .build()

            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e("AnimeParser", "❌ Сетевая ошибка: ${e.message}")
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        // ✅ Проверяем HTTP-код
                        if (!response.isSuccessful) {
                            Log.e("AnimeParser", "❌ HTTP ${response.code}: $url")
                            response.close()
                            if (continuation.isActive) continuation.resume(null)
                            return
                        }

                        val json = response.body?.string()
                        if (continuation.isActive) continuation.resume(json)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            })
        }
    }

    // ==========================================
    //  МЕТОДЫ ДЛЯ ЭКРАНА СЕРИЙ
    // ==========================================

    suspend fun fetchEpisodes(animeId: String): List<Episode> {
        return try {
            val json = fetchJson("$BASE_URL/anime/$animeId/episodes")
            if (json != null) {
                val array = gson.fromJson(json, Array<Episode>::class.java)
                array?.toList() ?: emptyList()
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchEpisodes: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchAnimeDetails(animeId: String): AnimeDetails? {
        return try {
            val json = fetchJson("$BASE_URL/anime/$animeId")
            if (json != null) gson.fromJson(json, AnimeDetails::class.java)
            else null
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchAnimeDetails: ${e.message}")
            null
        }
    }

    // ==========================================
    //  МЕТОДЫ ДЛЯ ГЛАВНОЙ СТРАНИЦЫ
    // ==========================================

    suspend fun fetchTrending(): List<Anime> {
        return try {
            val json = fetchJson("$BASE_URL/anime/popular")
            if (json != null) {
                val array = gson.fromJson(json, Array<Anime>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { PosterCache.put(it.id, it.posterUrl) }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchTrending: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchPopular(): List<Anime> = fetchTrending()

    suspend fun searchAnime(query: String): List<Anime> {
        return try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val json = fetchJson("$BASE_URL/anime/search?query=$encodedQuery")
            if (json != null) {
                val array = gson.fromJson(json, Array<Anime>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { PosterCache.put(it.id, it.posterUrl) }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка searchAnime: ${e.message}")
            emptyList()
        }
    }

    // ==========================================
    //  МЕТОДЫ ДЛЯ ЖАНРОВ
    // ==========================================

    suspend fun fetchGenres(): List<Genre> {
        return try {
            val json = fetchJson("$BASE_URL/anime/genres")
            if (json != null) {
                val type = object : com.google.gson.reflect.TypeToken<List<Genre>>() {}.type
                gson.fromJson(json, type) ?: emptyList()
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchGenres: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchReleasesByGenre(genreId: Int, page: Int = 1, limit: Int = 40): List<Anime> {
        return try {
            val json = fetchJson("$BASE_URL/anime/genres/$genreId/releases?page=$page&limit=$limit")
            if (json != null) {
                val array = gson.fromJson(json, Array<Anime>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { PosterCache.put(it.id, it.posterUrl) }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchReleasesByGenre: ${e.message}")
            emptyList()
        }
    }

    // ==========================================
    //  HERO, ПОДБОРКИ И ТОПЫ
    // ==========================================

    suspend fun fetchHero(): List<Anime> {
        return try {
            val json = fetchJson("$BASE_URL/anime/hero")
            if (json != null) {
                val array = gson.fromJson(json, Array<Anime>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { PosterCache.put(it.id, it.posterUrl) }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchHero: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchCollections(): List<Collection> {
        return try {
            val json = fetchJson("$BASE_URL/anime/collections")
            if (json != null && json.isNotBlank() && json != "[]") {
                val array = gson.fromJson(json, Array<Collection>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { collection ->
                    collection.animeList.forEach { anime ->
                        PosterCache.put(anime.id, anime.posterUrl)
                    }
                }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchCollections: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchCuratedTops(): List<Collection> {
        return try {
            val json = fetchJson("$BASE_URL/anime/curated-tops")
            if (json != null && json.isNotBlank() && json != "[]") {
                val array = gson.fromJson(json, Array<Collection>::class.java)
                val list = array?.toList() ?: emptyList()
                list.forEach { collection ->
                    collection.animeList.forEach { anime ->
                        PosterCache.put(anime.id, anime.posterUrl)
                    }
                }
                list
            } else emptyList()
        } catch (e: Exception) {
            Log.e("AnimeParser", "❌ Ошибка fetchCuratedTops: ${e.message}")
            emptyList()
        }
    }

    // ==========================================
    //  ✅ ПАРАЛЛЕЛЬНАЯ ЗАГРУЗКА ПО ID
    //  Было: последовательно (5 ID = 5 запросов подряд)
    //  Стало: параллельно (5 запросов одновременно)
    // ==========================================

    suspend fun fetchAnimeByIds(ids: List<String>): List<Anime> {
        return coroutineScope {
            ids.map { id ->
                async {
                    try {
                        val details = fetchAnimeDetails(id)
                        if (details != null) {
                            val anime = Anime(
                                id = details.id,
                                title = details.title,
                                posterUrl = details.posterUrl
                            )
                            PosterCache.put(anime.id, anime.posterUrl)
                            anime
                        } else null
                    } catch (e: Exception) {
                        Log.e("AnimeParser", "❌ Не удалось загрузить ID=$id: ${e.message}")
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }
}