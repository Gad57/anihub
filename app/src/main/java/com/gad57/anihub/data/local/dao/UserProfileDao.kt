package com.gad57.anihub.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.gad57.anihub.data.local.entity.UserProfile

@Dao
interface UserProfileDao {

    @Query("SELECT * FROM user_profile WHERE id = 'local' LIMIT 1")
    suspend fun getProfile(): UserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: UserProfile)

    @Query("UPDATE user_profile SET name = :newName, updatedAt = :timestamp WHERE id = 'local'")
    suspend fun updateName(newName: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE user_profile SET avatarUrl = :avatarUrl, updatedAt = :timestamp WHERE id = 'local'")
    suspend fun updateAvatar(avatarUrl: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE user_profile SET firebaseUid = :uid, updatedAt = :timestamp WHERE id = 'local'")
    suspend fun updateFirebaseUid(uid: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE user_profile SET totalEpisodesWatched = totalEpisodesWatched + 1, updatedAt = :timestamp WHERE id = 'local'")
    suspend fun incrementEpisodesWatched(timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM user_profile")
    suspend fun deleteProfile()
}
