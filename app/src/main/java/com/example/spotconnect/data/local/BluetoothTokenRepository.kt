package com.example.spotconnect.data.local

import android.util.Base64
import com.example.spotconnect.data.sync.SyncQueue
import java.security.SecureRandom

/**
 * The Bluetooth tokens a phone advertises, so another phone can recognise it and find out which
 * user it belongs to.
 *
 * Tokens expire so an identifier a user was seen with can't be followed around forever. A phone
 * advertises the tokens that are still valid and asks this repository for a new one when they run
 * out, which replaces the old ones.
 */
class BluetoothTokenRepository(
    private val tokenDao: BluetoothTokenDao,
    private val syncQueue: SyncQueue,
    private val tokenGenerator: () -> String = { newToken() },
) {
    // The user a token belongs to, or null when the token is unknown or expired.
    // Used when this phone discovers another phone.
    suspend fun userIdForToken(
        token: String,
        now: Long = System.currentTimeMillis(),
    ): String? = tokenDao.getToken(token)?.takeIf { it.validDate > now }?.userId

    // The tokens a user can still advertise.
    suspend fun validTokens(
        userId: String,
        now: Long = System.currentTimeMillis(),
    ): List<BluetoothToken> = tokenDao.getValidTokens(userId, now)

    // Issue a new token for a user, replacing the tokens that were advertised before.
    suspend fun rotateToken(
        userId: String,
        now: Long = System.currentTimeMillis(),
        validFor: Long = TOKEN_LIFETIME_MILLIS,
    ): BluetoothToken {
        // The tokens being replaced have to stop resolving in the cloud too, not only on this phone.
        tokenDao.getTokensForUser(userId).forEach { previous ->
            syncQueue.queueDelete(SyncCollection.TOKENS, userId, previous.token)
        }
        tokenDao.deleteTokensForUser(userId)

        val token =
            BluetoothToken(
                token = tokenGenerator(),
                userId = userId,
                validDate = now + validFor,
            )
        tokenDao.saveToken(token)
        syncQueue.queueUpsert(SyncCollection.TOKENS, userId, token.token)
        return token
    }

    // Delete the tokens that have expired.
    // Used when the app starts, so expired identifiers stop being advertised.
    suspend fun deleteExpiredTokens(now: Long = System.currentTimeMillis()) {
        tokenDao.getExpiredTokens(now).forEach { expired ->
            syncQueue.queueDelete(SyncCollection.TOKENS, expired.userId, expired.token)
        }
        tokenDao.deleteExpiredTokens(now)
    }

    // Delete every token a user registered, for example when they sign out.
    suspend fun deleteTokensForUser(userId: String) {
        tokenDao.getTokensForUser(userId).forEach { token ->
            syncQueue.queueDelete(SyncCollection.TOKENS, userId, token.token)
        }
        tokenDao.deleteTokensForUser(userId)
    }

    companion object {
        // A day is long enough that a phone doesn't rotate constantly, and short enough that old
        // sightings stop resolving to the user.
        const val TOKEN_LIFETIME_MILLIS = 24 * 60 * 60 * 1000L

        // 128 random bits, URL-safe and without padding so it survives an advertisement as text.
        fun newToken(): String {
            val bytes = ByteArray(TOKEN_BYTES)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }

        private const val TOKEN_BYTES = 16
    }
}
