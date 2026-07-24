package com.gad57.anihub.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_anime")
data class SavedAnime(
    @PrimaryKey
    val animeId: String,
    val title: String,
    val posterUrl: String?,
    val createdAt: Long = System.currentTimeMillis()
)
