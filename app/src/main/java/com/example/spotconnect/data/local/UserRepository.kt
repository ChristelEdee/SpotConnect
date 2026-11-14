package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

/** What happened when a new profile was saved. */
sealed interface ProfileResult {
    data class Created(
        val user: User,
    ) : ProfileResult

    /** Another user already has the username. */
    data object UsernameTaken : ProfileResult

    /** Nothing usable is left once the username is cleaned up, for example "!!!". */
    data object UsernameInvalid : ProfileResult
}

/**
 * The signed-in user's profile.
 *
 * Usernames are stored in lower case, so "Lea" and "lea" count as the same username. That makes the
 * comparison predictable with the unique index on the User table, which is case-sensitive itself.
 * The username is the name other users see; the account is created and signed in with an email.
 */
class UserRepository(
    private val userDao: UserDao,
) {
    // Always observe a user's profile.
    // Used by the Profile screen.
    fun watchProfile(userId: String): Flow<User?> = userDao.watchUser(userId)

    // Get a user's profile, or null if it isn't saved on this phone yet.
    suspend fun getProfile(userId: String): User? = userDao.getUser(userId)

    // Check if a username is free before an account is created for it.
    suspend fun isUsernameTaken(username: String): Boolean = userDao.getUserByUsername(normalizeUsername(username)) != null

    // Save the profile of a user who just signed up, with the username they chose.
    suspend fun createProfile(
        userId: String,
        username: String,
        displayName: String = username,
    ): ProfileResult {
        val normalized = normalizeUsername(username)
        if (normalized.isBlank()) {
            return ProfileResult.UsernameInvalid
        }

        if (isUsernameTaken(normalized)) {
            return ProfileResult.UsernameTaken
        }

        val user =
            User(
                userId = userId,
                username = normalized,
                displayName = displayName.trim().ifBlank { normalized },
            )
        userDao.saveUser(user)
        return ProfileResult.Created(user)
    }

    /**
     * Make sure a signed-in user has a profile.
     *
     * Accounts created before the profile table existed have no row yet, so one is saved the first
     * time they sign in. The username comes from the account's display name (or its email address),
     * with a number added if that name is already taken.
     */
    suspend fun ensureProfile(
        userId: String,
        displayName: String?,
        email: String?,
    ): User {
        userDao.getUser(userId)?.let { return it }

        val preferredName =
            displayName
                ?.takeIf { it.isNotBlank() }
                ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }

        val user =
            User(
                userId = userId,
                username = freeUsername(preferredName, userId),
                displayName = preferredName?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_DISPLAY_NAME,
            )
        userDao.saveUser(user)
        return user
    }

    // Usernames are lower case, without spaces or characters that would be awkward to type.
    private fun normalizeUsername(username: String): String =
        username
            .trim()
            .lowercase()
            .replace(USERNAME_PUNCTUATION, "")
            .take(MAX_USERNAME_LENGTH)

    // Find a username that isn't taken yet, adding a number when the preferred one is.
    private suspend fun freeUsername(
        preferred: String?,
        userId: String,
    ): String {
        val base = normalizeUsername(preferred ?: "").ifBlank { DEFAULT_USERNAME }
        if (!isUsernameTaken(base)) return base

        for (suffix in 2..MAX_USERNAME_ATTEMPTS) {
            val numbered = "${base.take(MAX_USERNAME_LENGTH - suffix.toString().length)}$suffix"
            if (!isUsernameTaken(numbered)) return numbered
        }

        // Last resort: the account id is unique, so part of it is too.
        val uniquePart = userId.replace(USERNAME_PUNCTUATION, "").lowercase()
        return if (uniquePart.isBlank()) {
            "$DEFAULT_USERNAME${System.currentTimeMillis()}"
        } else {
            DEFAULT_USERNAME + uniquePart.takeLast(MAX_USERNAME_LENGTH - DEFAULT_USERNAME.length)
        }
    }

    private companion object {
        val USERNAME_PUNCTUATION = Regex("[^a-z0-9._-]")
        const val DEFAULT_USERNAME = "user"
        const val DEFAULT_DISPLAY_NAME = "SpotConnect user"
        const val MAX_USERNAME_LENGTH = 20
        const val MAX_USERNAME_ATTEMPTS = 100
    }
}
