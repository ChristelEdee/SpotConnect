package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    // Save a user's profile. Inserts it, or replaces the profile that is already saved.
    @Upsert
    suspend fun saveUser(user: User)

    // Get one user's profile, or null if it isn't saved on this phone yet.
    @Query("SELECT * FROM user WHERE userId = :userId")
    suspend fun getUser(userId: String): User?

    // Always observe one user's profile.
    // Used by the Profile screen.
    @Query("SELECT * FROM user WHERE userId = :userId")
    fun watchUser(userId: String): Flow<User?>

    // Get the user who took a username, or null if the username is still free.
    // Used to keep usernames unique.
    @Query("SELECT * FROM user WHERE username = :username")
    suspend fun getUserByUsername(username: String): User?

    // Delete a user's profile, for example when they sign out or delete their account.
    @Query("DELETE FROM user WHERE userId = :userId")
    suspend fun deleteUser(userId: String)
}
