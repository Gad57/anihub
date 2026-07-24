package com.gad57.anihub.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграция 1 → 2: добавить таблицу user_profile
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `user_profile` (
                `uid` TEXT NOT NULL PRIMARY KEY,
                `username` TEXT NOT NULL DEFAULT '',
                `avatarUrl` TEXT,
                `createdAt` INTEGER NOT NULL DEFAULT 0,
                `streakDays` INTEGER NOT NULL DEFAULT 0
            )
        """)
    }
}

/**
 * Миграция 2 → 3: добавить таблицу saved_anime
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `saved_anime` (
                `animeId` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL DEFAULT '',
                `posterUrl` TEXT,
                `savedAt` INTEGER NOT NULL DEFAULT 0
            )
        """)
    }
}

/**
 * Миграция 3 → 4: добавить таблицу cache
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `cache` (
                `key` TEXT NOT NULL PRIMARY KEY,
                `data` TEXT NOT NULL DEFAULT '',
                `createdAt` INTEGER NOT NULL DEFAULT 0
            )
        """)
    }
}
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE watch_progress ADD COLUMN genres TEXT NOT NULL DEFAULT ''")
    }
}