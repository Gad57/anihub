package com.gad57.anihub.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.gad57.anihub.data.local.dao.UserProfileDao
import com.gad57.anihub.data.local.dao.WatchProgressDao
import com.gad57.anihub.data.local.entity.UserProfile
import com.gad57.anihub.data.local.entity.WatchProgress

@Database(
    entities = [
        WatchProgress::class,
        UserProfile::class  // ✅ ДОБАВЛЕНО
    ],
    version = 2,  // ✅ ИЗМЕНЕНО с 1 на 2
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun watchProgressDao(): WatchProgressDao

    abstract fun userProfileDao(): UserProfileDao  // ✅ ДОБАВЛЕНО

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
                    .fallbackToDestructiveMigration()  // Автоматически пересоздаст БД
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

