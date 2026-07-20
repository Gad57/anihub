package com.gad57.anihub.data.remote.parser

import android.util.Log
import com.google.gson.Gson

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

// ==========================================
// 🌐 БАЗОВЫЕ КОНСТАНТЫ И УТИЛИТЫ
// ==========================================

const val domain = "https://aniliberty.top"

fun getFullPosterUrl(posterUrl: String?): String {
    if (posterUrl.isNullOrEmpty()) return ""
    return if (posterUrl.startsWith("http")) posterUrl else "$domain$posterUrl"
}

// ✅ Функция для картинок жанров (делегат в getFullPosterUrl)
fun getFullImageUrl(path: String?): String = getFullPosterUrl(path)

// ==========================================
// 🚀 КЭШ ПОСТЕРОВ
// ==========================================

object PosterCache {
    private val cache = mutableMapOf<String, String>()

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
// 📦 МОДЕЛИ ДАННЫХ (✅ ВСЕ В camelCase)
// ==========================================

data class Episode(
    val id: String,
    val number: Int,
    val title: String?,
    @SerializedName("video_url") val videoUrl: String?,
    @SerializedName("video_url_480")    // ✅ ИСПРАВЛЕНО: добавлено подчёркивание
    val videoUrl480: String?,

    @SerializedName("video_url_720")    // ✅ ИСПРАВЛЕНО
    val videoUrl720: String?,

    @SerializedName("video_url_1080")   // ✅ ИСПРАВЛЕНО
    val videoUrl1080: String?
)

data class Anime(
    val id: String,
    val title: String,
    @SerializedName("posterUrl") val posterUrl: String?
)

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

data class Collection(
    val id: String,
    val title: String,
    @SerializedName("animeIds") val animeIds: List<String>,
    @SerializedName("animeList") val animeList: List<Anime>
)

// ==========================================
// 🔧 ПАРСЕР
// ==========================================

class AnimeParser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()

    // ⚠️ Замените на реальный IP/домен вашего сервера
    private val baseUrl = "http://192.168.1.3:8000"

    // ==========================================
    // 📺 МЕТОДЫ ДЛЯ ЭКРАНА СЕРИЙ
    // ==========================================

    suspend fun fetchEpisodes(animeId: String): List<Episode> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/anime/$animeId/episodes")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    if (json != null) {
                        val array = gson.fromJson(json, Array<Episode>::class.java)
                        continuation.resume(array.toList())
                    } else {
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }

    suspend fun fetchAnimeDetails(animeId: String): AnimeDetails? {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/anime/$animeId")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    if (json != null) {
                        val details = gson.fromJson(json, AnimeDetails::class.java)
                        continuation.resume(details)
                    } else {
                        continuation.resume(null)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    continuation.resume(null)
                }
            }.start()
        }
    }

    // ==========================================
    // 🏠 МЕТОДЫ ДЛЯ ГЛАВНОЙ СТРАНИЦЫ
    // ==========================================

    suspend fun fetchTrending(): List<Anime> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/anime/popular")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    if (json != null) {
                        val array = gson.fromJson(json, Array<Anime>::class.java)
                        val list = array.toList()
                        list.forEach { PosterCache.put(it.id, it.posterUrl) }
                        continuation.resume(list)
                    } else {
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }

    suspend fun fetchPopular(): List<Anime> = fetchTrending()

    suspend fun searchAnime(query: String): List<Anime> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val encodedQuery = URLEncoder.encode(query, "UTF-8")
                    val request = Request.Builder()
                        .url("$baseUrl/anime/search?query=$encodedQuery")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    if (json != null) {
                        val array = gson.fromJson(json, Array<Anime>::class.java)
                        val list = array.toList()
                        list.forEach { PosterCache.put(it.id, it.posterUrl) }
                        continuation.resume(list)
                    } else {
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }

    // ==========================================
    // 🎭 МЕТОДЫ ДЛЯ ЖАНРОВ (OkHttp + Gson)
    // ==========================================

    /**
     * Получить список всех жанров с сервера
     */
    suspend fun fetchGenres(): List<Genre> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val url = "$baseUrl/anime/genres"
                    Log.d("AnimeParser", "🎭 fetchGenres: URL = $url")

                    val request = Request.Builder()
                        .url(url)
                        .build()

                    Log.d("AnimeParser", "📡 Отправляем запрос...")
                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    Log.d("AnimeParser", "📥 Ответ: code=${response.code}, размер=${json?.length ?: 0}")

                    if (json != null) {
                        Log.d("AnimeParser", "📄 JSON (первые 500 симв): ${json.take(500)}")
                    }

                    if (json != null && response.isSuccessful) {
                        val type = object : com.google.gson.reflect.TypeToken<List<Genre>>() {}.type
                        val genres: List<Genre> = gson.fromJson(json, type) ?: emptyList()
                        Log.d("AnimeParser", "✅ Распарсили ${genres.size} жанров")

                        if (genres.isNotEmpty()) {
                            Log.d("AnimeParser", "   Первый жанр: ${genres[0].name} (id=${genres[0].id})")
                        }

                        continuation.resume(genres)
                    } else {
                        Log.e("AnimeParser", "❌ Неудачный ответ: code=${response.code}")
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    Log.e("AnimeParser", "❌ Ошибка fetchGenres: ${e.message}", e)
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }
    /**
     * Получить релизы конкретного жанра
     */
    suspend fun fetchReleasesByGenre(genreId: Int, page: Int = 1, limit: Int = 40): List<Anime> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val url = "$baseUrl/anime/genres/$genreId/releases?page=$page&limit=$limit"
                    val request = Request.Builder()
                        .url(url)
                        .build()

                    Log.d("AnimeParser", "📡 Релизы жанра $genreId: $url")
                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    Log.d("AnimeParser", "📥 Ответ: code=${response.code}, размер=${json?.length ?: 0}")
                    if (json != null) {
                        Log.d("AnimeParser", "📄 JSON (первые 300): ${json.take(300)}")
                    }

                    if (json != null && response.isSuccessful) {
                        // ✅ Парсим как обычный массив (так же как fetchTrending, searchAnime)
                        val array = gson.fromJson(json, Array<Anime>::class.java)
                        val list = array?.toList() ?: emptyList()
                        Log.d("AnimeParser", "✅ Распарсили ${list.size} релизов")

                        list.forEach { PosterCache.put(it.id, it.posterUrl) }
                        continuation.resume(list)
                    } else {
                        Log.e("AnimeParser", "❌ Неудачный ответ: code=${response.code}")
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    Log.e("AnimeParser", "❌ Ошибка fetchReleasesByGenre: ${e.message}", e)
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }

    // ==========================================
    // 🆕 HERO И ПОДБОРКИ
    // ==========================================

    suspend fun fetchHero(): List<Anime> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/anime/hero")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    if (json != null) {
                        val array = gson.fromJson(json, Array<Anime>::class.java)
                        val list = array.toList()
                        list.forEach { PosterCache.put(it.id, it.posterUrl) }
                        continuation.resume(list)
                    } else {
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }

    suspend fun fetchCollections(): List<Collection> {
        return suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val request = Request.Builder()
                        .url("$baseUrl/anime/collections")
                        .build()

                    val response = client.newCall(request).execute()
                    val json = response.body?.string()

                    Log.d("AnimeParser", "📥 Collections response code: ${response.code}")
                    Log.d("AnimeParser", "📥 Collections JSON (500 симв): ${json?.take(500) ?: "null"}")

                    if (json != null && json.isNotBlank() && json != "[]") {
                        val array = gson.fromJson(json, Array<Collection>::class.java)
                        val list = array.toList()
                        Log.d("AnimeParser", "✅ Распарсили ${list.size} подборок")
                        list.forEach { collection ->
                            Log.d("AnimeParser", "   📂 ${collection.title}: ${collection.animeList.size} аниме")
                            collection.animeList.forEach { anime ->
                                PosterCache.put(anime.id, anime.posterUrl)
                            }
                        }
                        continuation.resume(list)
                    } else {
                        Log.d("AnimeParser", "⚠️ Пустой ответ от сервера")
                        continuation.resume(emptyList())
                    }
                } catch (e: Exception) {
                    Log.e("AnimeParser", "❌ Ошибка fetchCollections: ${e.message}", e)
                    e.printStackTrace()
                    continuation.resume(emptyList())
                }
            }.start()
        }
    }
}