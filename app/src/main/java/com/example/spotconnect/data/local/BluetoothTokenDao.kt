package com.example.spotconnect.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface BluetoothTokenDao {
    // Save a token. Inserts it, or replaces the token that is already saved.
    @Upsert
    suspend fun saveToken(token: BluetoothToken)

    // Every token cached for a user. Used by the sync to keep queued rows.
    @Query("SELECT * FROM bluetooth_token WHERE userId = :userId")
    suspend fun getTokensForUser(userId: String): List<BluetoothToken>

    // The tokens that have expired and can be removed from the cloud too.
    @Query("SELECT * FROM bluetooth_token WHERE validDate <= :now")
    suspend fun getExpiredTokens(now: Long): List<BluetoothToken>

    // Save a batch of tokens, replacing any copy already cached.
    // Used by the sync that mirrors the cloud into this cache.
    @Upsert
    suspend fun saveTokens(tokens: List<BluetoothToken>)

    // Get a token and the user it belongs to, or null if the token is unknown.
    // Used when this phone discovers another phone.
    @Query("SELECT * FROM bluetooth_token WHERE token = :token")
    suspend fun getToken(token: String): BluetoothToken?

    // The tokens a user registered that are still valid.
    // Used when this phone advertises itself.
    @Query("SELECT * FROM bluetooth_token WHERE userId = :userId AND validDate > :now")
    suspend fun getValidTokens(
        userId: String,
        now: Long,
    ): List<BluetoothToken>

    // Delete the tokens that have expired.
    // Used when the app starts, so expired identifiers stop being advertised.
    @Query("DELETE FROM bluetooth_token WHERE validDate <= :now")
    suspend fun deleteExpiredTokens(now: Long)

    // Delete every token a user registered, for example when they sign out.
    @Query("DELETE FROM bluetooth_token WHERE userId = :userId")
    suspend fun deleteTokensForUser(userId: String)
}
