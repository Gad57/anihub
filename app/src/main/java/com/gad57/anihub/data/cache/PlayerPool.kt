package com.gad57.anihub.data.cache

import android.content.Context
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Пул из 3 ExoPlayer.
 * Вместо создания нового плеера при каждом свайпе —
 * переиспользуем существующие (экономия 50–100ms на свайп).
 */
object PlayerPool {

    private val pool = ConcurrentLinkedQueue<ExoPlayer>()
    private var cacheDataSourceFactory: CacheDataSource.Factory? = null
    private var isInitialized = false
    private var isDestroyed = false
    private const val MAX_POOL_SIZE = 3

    /**
     * Вызвать один раз в MainActivity.onCreate()
     */
    fun init(context: Context) {
        // ✅ Защита от повторного вызова
        if (isInitialized) return

        cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(VideoCache.getCache(context))
            .setUpstreamDataSourceFactory(
                DefaultHttpDataSource.Factory().setUserAgent("AniHub/1.0")
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // Предсоздаём 3 плеера
        repeat(MAX_POOL_SIZE) {
            pool.offer(createPlayer(context))
        }

        isInitialized = true
        isDestroyed = false
    }

    private fun createPlayer(context: Context): ExoPlayer {
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(cacheDataSourceFactory!!)
            )
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }
    }

    /**
     * Взять плеер из пула (или создать новый, если пул пуст)
     */
    fun acquire(context: Context): ExoPlayer {
        return pool.poll() ?: createPlayer(context)
    }

    /**
     * Вернуть плеер в пул (или уничтожить, если пул полон)
     */
    fun release(player: ExoPlayer) {
        player.stop()
        player.clearMediaItems()
        if (pool.size < MAX_POOL_SIZE) {
            pool.offer(player)
        } else {
            player.release()
        }
    }

    /**
     * Полное уничтожение: вызвать только при выходе из приложения.
     */
    fun destroy() {
        // ✅ Защита от повторного вызова
        if (isDestroyed) return

        while (pool.isNotEmpty()) {
            pool.poll()?.release()
        }

        VideoCache.release()

        // ✅ Сбрасываем фабрику, чтобы при повторном init() создалась новая
        cacheDataSourceFactory = null
        isInitialized = false
        isDestroyed = true
    }
}