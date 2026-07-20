package com.gad57.anihub.ui.profile

import kotlin.random.Random

/**
 * Провайдер случайных аниме-аватаров.
 * Использует публичные картинки персонажей из аниме.
 */
object AvatarProvider {

    // URL картинок аниме-персонажей (публичные CDN)
    private val animeAvatars = listOf(
        "https://cdn.myanimelist.net/images/characters/9/310307.jpg",  // Naruto
        "https://cdn.myanimelist.net/images/characters/15/383517.jpg", // Goku
        "https://cdn.myanimelist.net/images/characters/9/90494.jpg",   // Luffy
        "https://cdn.myanimelist.net/images/characters/2/284129.jpg",  // Ichigo
        "https://cdn.myanimelist.net/images/characters/9/241413.jpg",  // Levi
        "https://cdn.myanimelist.net/images/characters/11/310387.jpg", // Saitama
        "https://cdn.myanimelist.net/images/characters/16/383237.jpg", // Light Yagami
        "https://cdn.myanimelist.net/images/characters/15/270519.jpg", // Edward Elric
        "https://cdn.myanimelist.net/images/characters/11/38503.jpg",  // Spike Spiegel
        "https://cdn.myanimelist.net/images/characters/15/261715.jpg"  // Gojo Satoru
    )

    /**
     * Возвращает случайный URL аватара на основе seed.
     * Один и тот же seed всегда даёт один и тот же аватар.
     */
    fun getRandomAvatar(seed: String = "default"): String {
        val random = Random(seed.hashCode().toLong().coerceAtLeast(0))
        val index = random.nextInt(animeAvatars.size)
        return animeAvatars[index]
    }

    /**
     * Возвращает все доступные аватары (для экрана выбора).
     */
    fun getAllAvatars(): List<String> = animeAvatars
}

