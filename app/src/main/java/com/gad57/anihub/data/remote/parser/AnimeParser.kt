package com.gad57.anihub.data.remote.parser

import com.gad57.anihub.domain.model.Anime
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class AnimeParser {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val BASE_URL = "http://192.168.1.3:8000"

    suspend fun fetchTrending(): List<Anime> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/anime/popular"
            println("📡 Запрос к серверу: $url")
            val response = executeRequest(url)

            if (response == null) {
                println("❌ Ошибка: пустой ответ от сервера")
                return@withContext emptyList()
            }

            val jsonArray = JsonParser.parseString(response).asJsonArray
                ?: return@withContext emptyList()

            val animeList = mutableListOf<Anime>()

            for (element in jsonArray) {
                try {
                    val obj = element.asJsonObject

                    val id = obj.get("id")?.asString ?: continue
                    val title = obj.get("title")?.asString ?: "Без названия"
                    val posterUrl = obj.get("poster_url")?.asString ?: ""

                    animeList.add(
                        Anime(
                            id = id,
                            title = title,
                            posterUrl = posterUrl
                        )
                    )
                } catch (e: Exception) {
                    println("⚠️ Ошибка парсинга: ${e.message}")
                }
            }

            println("✅ Загружено аниме: ${animeList.size}")
            animeList
        } catch (e: Exception) {
            println("❌ Ошибка: ${e.message}")
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun fetchEpisodes(animeId: String): List<Episode> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/anime/$animeId/episodes"
            println("📡 Запрос серий: $url")
            val response = executeRequest(url)

            if (response == null) {
                println("❌ Ошибка: пустой ответ от сервера")
                return@withContext emptyList()
            }

            val jsonArray = JsonParser.parseString(response).asJsonArray
                ?: return@withContext emptyList()

            val episodes = mutableListOf<Episode>()

            for (element in jsonArray) {
                try {
                    val obj = element.asJsonObject

                    val id = obj.get("id")?.asString ?: continue
                    val number = obj.get("number")?.asInt ?: 0
                    val title = obj.get("title")?.asString ?: "Серия $number"

                    val videoUrl = obj.get("video_url")?.asString
                    val videoUrl480 = obj.get("video_url_480")?.asString
                    val videoUrl720 = obj.get("video_url_720")?.asString
                    val videoUrl1080 = obj.get("video_url_1080")?.asString

                    episodes.add(
                        Episode(
                            id = id,
                            number = number,
                            title = title,
                            videoUrl = videoUrl,
                            videoUrl480 = videoUrl480,
                            videoUrl720 = videoUrl720,
                            videoUrl1080 = videoUrl1080
                        )
                    )
                } catch (e: Exception) {
                    println("⚠️ Ошибка парсинга серии: ${e.message}")
                }
            }

            println("✅ Загружено серий: ${episodes.size}")
            episodes
        } catch (e: Exception) {
            println("❌ Ошибка загрузки серий: ${e.message}")
            emptyList()
        }
    }

    private fun executeRequest(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "AniHub/1.0 (Android)")
                .addHeader("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    println("❌ Ошибка HTTP: ${response.code} для $url")
                    return null
                }
                response.body?.string()
            }
        } catch (e: Exception) {
            println("❌ Ошибка сети: ${e.message}")
            null
        }
    }
}

data class Episode(
    val id: String,
    val number: Int,
    val title: String,
    val videoUrl: String?,
    val videoUrl480: String? = null,
    val videoUrl720: String? = null,
    val videoUrl1080: String? = null
)