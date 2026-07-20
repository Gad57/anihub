package com.gad57.anihub.data

import com.gad57.anihub.data.remote.parser.Anime
import com.gad57.anihub.data.remote.parser.Collection

/**
 * In-memory кэш для HomeScreen.
 * Данные хранятся в памяти пока приложение работает.
 * Обновляются автоматически через 10 минут.
 */
object HomeCache {
    var heroAnime: List<Anime>? = null
    var collections: List<Collection>? = null
    var popularAnime: List<Anime>? = null

    private var timestamp: Long = 0L

    // Кэш считается свежим в течение 10 минут
    private const val CACHE_LIFETIME_MS = 10 * 60 * 1000L

    fun isFresh(): Boolean {
        if (heroAnime == null) return false
        return System.currentTimeMillis() - timestamp < CACHE_LIFETIME_MS
    }

    fun update(hero: List<Anime>, colls: List<Collection>, popular: List<Anime>) {
        heroAnime = hero
        collections = colls
        popularAnime = popular
        timestamp = System.currentTimeMillis()
    }

    fun clear() {
        heroAnime = null
        collections = null
        popularAnime = null
        timestamp = 0L
    }
}

