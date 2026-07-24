package com.gad57.anihub.data.local

import android.content.Context
import android.util.Log
import com.gad57.anihub.data.local.entity.CacheEntity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

private const val TAG = "DiskCache"

object DiskCache {

    private val gson = Gson()

    const val TTL_HERO = 30 * 60 * 1000L
    const val TTL_COLLECTIONS = 30 * 60 * 1000L
    const val TTL_CURATED_TOPS = 30 * 60 * 1000L
    const val TTL_POPULAR = 15 * 60 * 1000L
    const val TTL_GENRES = 24 * 60 * 60 * 1000L

    private fun dao(context: Context) = AppDatabase.getInstance(context).cacheDao()

    suspend fun <T> put(context: Context, key: String, data: T) {
        try {
            val json = gson.toJson(data)
            dao(context).put(
                CacheEntity(
                    key = key,
                    data = json,
                    createdAt = System.currentTimeMillis()
                )
            )
            Log.d(TAG, "💾 DiskCache put: $key (${json.length} chars)")
        } catch (e: Exception) {
            Log.e(TAG, "❌ DiskCache put error: ${e.message}")
        }
    }

    suspend fun <T> get(context: Context, key: String, type: Class<T>, ttl: Long): T? {
        return try {
            val entry = dao(context).get(key) ?: return null
            val age = System.currentTimeMillis() - entry.createdAt
            if (age > ttl) return null
            gson.fromJson(entry.data, type)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * ✅ reified — тип T не стирается.
     * ✅ Не использует private-члены объекта (gson, dao) —
     *    создаёт Gson() и обращается к DAO напрямую.
     */
    suspend inline fun <reified T> getList(context: Context, key: String, ttl: Long): List<T>? {
        return try {
            val entry = AppDatabase.getInstance(context).cacheDao().get(key) ?: return null
            val age = System.currentTimeMillis() - entry.createdAt
            if (age > ttl) return null
            val type = object : TypeToken<List<T>>() {}.type
            Gson().fromJson(entry.data, type)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun <T> getStale(context: Context, key: String, type: Class<T>): T? {
        return try {
            val entry = dao(context).get(key) ?: return null
            gson.fromJson(entry.data, type)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun cleanup(context: Context) {
        try {
            val oldest = System.currentTimeMillis() - TTL_GENRES
            dao(context).deleteOlderThan(oldest)
            Log.d(TAG, "🧹 DiskCache cleanup done")
        } catch (e: Exception) {
            Log.e(TAG, "❌ DiskCache cleanup error: ${e.message}")
        }
    }
}