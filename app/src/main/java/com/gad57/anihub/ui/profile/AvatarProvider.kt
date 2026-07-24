package com.gad57.anihub.ui.profile

import kotlin.random.Random

/**
 * Провайдер аватаров через DiceBear API.
 * Генерирует уникальные стилизованные аватары.
 * Работает бесплатно, без ограничений, без hotlink-защиты.
 */
object AvatarProvider {

    private val avatarSeeds = listOf(
        "Naruto", "Goku", "Luffy", "Ichigo", "Levi",
        "Saitama", "Light", "Edward", "Spike", "Gojo",
        "Tanjiro", "Eren", "Deku", "Kakashi", "Zoro"
    )

    /**
     * Возвращает URL аватара на основе seed.
     * Один и тот же seed всегда даёт один и тот же аватар.
     */
    fun getRandomAvatar(seed: String = "default"): String {
        val random = Random(seed.hashCode().toLong().coerceAtLeast(0))
        val avatarSeed = avatarSeeds[random.nextInt(avatarSeeds.size)]
        return "https://api.dicebear.com/9.x/adventurer/png?seed=$avatarSeed&size=200&backgroundColor=1a1a2e"
    }

    /**
     * Возвращает все доступные аватары (для экрана выбора).
     */
    fun getAllAvatars(): List<String> {
        return avatarSeeds.map { seed ->
            "https://api.dicebear.com/9.x/adventurer/png?seed=$seed&size=200&backgroundColor=1a1a2e"
        }
    }
}

