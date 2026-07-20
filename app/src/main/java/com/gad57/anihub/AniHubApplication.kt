package com.gad57.anihub

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache

class AniHubApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        val imageLoader = ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)  // 25% RAM под кэш картинок
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.05)  // 5% диска под кэш
                    .build()
            }
            .crossfade(true)  // Плавное появление картинок
            .build()

        Coil.setImageLoader(imageLoader)
    }
}