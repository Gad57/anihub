package com.gad57.anihub.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.gad57.anihub.data.local.dao.CacheDao
import com.gad57.anihub.data.local.dao.SavedAnimeDao
import com.gad57.anihub.data.local.dao.UserProfileDao
import com.gad57.anihub.data.local.dao.WatchProgressDao
import com.gad57.anihub.data.local.entity.CacheEntity
import com.gad57.anihub.data.local.entity.SavedAnime
import com.gad57.anihub.data.local.entity.UserProfile
import com.gad57.anihub.data.local.entity.WatchProgress

@Database(
    entities = [
        WatchProgress::class,
        UserProfile::class,
        SavedAnime::class,
        CacheEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun watchProgressDao(): WatchProgressDao

    abstract fun userProfileDao(): UserProfileDao

    abstract fun savedAnimeDao(): SavedAnimeDao

    abstract fun cacheDao(): CacheDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "anihub_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}