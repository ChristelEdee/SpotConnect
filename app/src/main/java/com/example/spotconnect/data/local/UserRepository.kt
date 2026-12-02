package com.example.spotconnect.data.local

import androidx.room.withTransaction
import com.example.spotconnect.data.remote.UserRemoteSource
import com.example.spotconnect.data.remote.UsernameClaimRemoteSource
import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** What happened when a new profile was saved. */
sealed interface ProfileResult {
    data class Created(
        val user: User,
    ) : ProfileResult

    /** Another user already has the username. */
    data object UsernameTaken : ProfileResult

    /** Nothing usable is left once the username is cleaned up, for example "!!!". */
    data object UsernameInvalid : ProfileResult

    /** The username couldn't be checked or claimed, usually because the phone is offline. */
    data object Unavailable : ProfileResult
}

/**
 * The signed-in user's profile.
 *
 * Usernames are stored in lower case, so "Lea" and "lea" count as the same username. That makes the
 * comparison predictable with the unique index on the User table, which is case-sensitive itself.
 * The username is the name other users see; the account is created and signed in with an email.
 *
 * Two things keep a username unique: the unique index, which only covers this phone, and a claim
 * document in the cloud, which covers every phone. The claim is the real gate.
 */
class UserRepository(
    private val userDao: UserDao,
    private val syncQueue: SyncQueue,
    private val remoteUsers: UserRemoteSource,
    private val usernameClaims: UsernameClaimRemoteSource,
    private val database: SpotConnectDatabase,
) {
    /** Saves only editable fields and queues the cloud update in the same transaction. */
    suspend fun updateProfile(
        userId: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
        dailyStepGoal: Int,
    ) = database.withTransaction {
        require(profilePhotoUrlError(photoUrl.orEmpty()) == null) { "Invalid profile image URL." }
        require(isValidDailyStepGoal(dailyStepGoal)) { "Choose 1,000–50,000 steps in increments of 500." }
        val current = checkNotNull(userDao.getUser(userId)) { "Profile is not available yet." }
        userDao.saveUser(current.copy(displayName = displayName, bio = bio, photoUrl = photoUrl, dailyStepGoal = dailyStepGoal))
        syncQueue.queueUpsert(SyncCollection.USERS, userId, userId)
    }

    /** Keeps visibility changes offline and lets the shared sync send them to Firestore. */
    suspend fun setVisibility(
        userId: String,
        visible: Boolean,
    ) = database.withTransaction {
        val current = checkNotNull(userDao.getUser(userId)) { "Profile is not available yet." }
        userDao.saveUser(current.copy(visible = visible))
        syncQueue.queueUpsert(SyncCollection.USERS, userId, userId)
    }

    /**
     * Record that the user has finished the welcome pages.
     *
     * Room is written first, so finishing offline is remembered on this phone; the cloud copy
     * follows through the shared sync queue, so the same account doesn't see the pages again on
     * another device. Signing out does not undo it either way.
     */
    suspend fun markOnboarded(userId: String) =
        database.withTransaction {
            val current = userDao.getUser(userId) ?: return@withTransaction
            if (current.onboarded) return@withTransaction
            userDao.saveUser(current.copy(onboarded = true))
            syncQueue.queueUpsert(SyncCollection.USERS, userId, userId)
        }

    // Always observe a user's profile.
    // Used by the Profile screen.
    fun watchProfile(userId: String): Flow<User?> = userDao.watchUser(userId)

    // Always observe the profiles of the people a screen needs names for.
    // Used by the History screen.
    fun watchUsers(userIds: List<String>): Flow<List<User>> =
        if (userIds.isEmpty()) flowOf(emptyList()) else userDao.watchUsers(userIds.distinct())

    // Get a user's profile, or null if it isn't saved on this phone yet.
    suspend fun getProfile(userId: String): User? = userDao.getUser(userId)

    // Check if a username is free, on this phone and in the cloud.
    // Used before an account is created for it. Offline it can only speak for this phone, so the
    // claim in createProfile stays the real check.
    suspend fun isUsernameTaken(username: String): Boolean {
        val normalized = normalizeUsername(username)
        if (normalized.isBlank()) return false
        if (userDao.getUserByUsername(normalized) != null) return true
        return runCatching { usernameClaims.ownerOf(normalized) != null }.getOrDefault(false)
    }

    /**
     * Save the profile of a user who just signed up, with the username they chose.
     *
     * The account already exists by the time this runs, so a username that turns out to be taken
     * leaves the account without a profile; [ensureProfile] creates one the next time that user
     * signs in.
     */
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

        // The claim is what makes the name unique across devices.
        val claimed = runCatching { usernameClaims.claim(normalized, userId) }.getOrNull() ?: return ProfileResult.Unavailable
        if (!claimed) {
            return ProfileResult.UsernameTaken
        }

        val user =
            User(
                userId = userId,
                username = normalized,
                displayName = displayName.trim().ifBlank { normalized },
            )
        return try {
            userDao.saveUser(user)
            syncQueue.queueUpsert(SyncCollection.USERS, userId, userId)
            ProfileResult.Created(user)
        } catch (error: Exception) {
            // The name is claimed but no profile was saved: give it back rather than lock it up.
            runCatching { usernameClaims.release(normalized, userId) }
            ProfileResult.UsernameTaken
        }
    }

    /**
     * Make sure a signed-in user has a profile, without replacing one they already have.
     *
     * Order matters: the cloud is asked first, because an account may have signed up on another
     * device and inventing a local username here would give the same account two different names.
     * Only when there is no profile anywhere is one created, with a username claimed in the cloud.
     *
     * Returns null when no profile could be made, which happens when the phone is offline and the
     * account has never had a profile. The next sign-in tries again.
     */
    suspend fun ensureProfile(
        userId: String,
        displayName: String?,
        email: String?,
    ): User? {
        userDao.getUser(userId)?.let { return it }

        // The account may already have a profile from another device: keep that one.
        val remote = runCatching { remoteUsers.getUser(userId) }.getOrNull()
        if (remote != null) {
            runCatching { userDao.saveUser(remote) }
            return remote
        }

        val preferredName =
            displayName
                ?.takeIf { it.isNotBlank() }
                ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }

        val username = claimFreeUsername(preferredName, userId) ?: return null
        val user =
            User(
                userId = userId,
                username = username,
                displayName = preferredName?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_DISPLAY_NAME,
                // A recovered profile belongs to an account that already existed, so it is not a
                // new sign-up and must not replay the welcome pages.
                onboarded = true,
            )
        return try {
            userDao.saveUser(user)
            syncQueue.queueUpsert(SyncCollection.USERS, userId, userId)
            user
        } catch (error: Exception) {
            runCatching { usernameClaims.release(username, userId) }
            null
        }
    }

    // Usernames are lower case, without spaces or characters that would be awkward to type.
    private fun normalizeUsername(username: String): String =
        username
            .trim()
            .lowercase()
            .replace(USERNAME_PUNCTUATION, "")
            .take(MAX_USERNAME_LENGTH)

    // Find a username nobody has claimed yet, adding a number when the preferred one is taken.
    private suspend fun claimFreeUsername(
        preferred: String?,
        userId: String,
    ): String? {
        val base = normalizeUsername(preferred ?: "").ifBlank { DEFAULT_USERNAME }

        for (suffix in 1..MAX_CLAIM_ATTEMPTS) {
            val candidate =
                if (suffix == 1) {
                    base
                } else {
                    "${base.take(MAX_USERNAME_LENGTH - suffix.toString().length)}$suffix"
                }
            if (userDao.getUserByUsername(candidate) != null) continue

            // An exception means the claim couldn't be made at all, so there is nothing to retry.
            val claimed = runCatching { usernameClaims.claim(candidate, userId) }.getOrNull() ?: return null
            if (claimed) return candidate
        }
        return null
    }

    private companion object {
        val USERNAME_PUNCTUATION = Regex("[^a-z0-9._-]")
        const val DEFAULT_USERNAME = "user"
        const val DEFAULT_DISPLAY_NAME = "SpotConnect user"
        const val MAX_USERNAME_LENGTH = 20

        // Each attempt is a round trip to Firestore, so this stays small on purpose.
        const val MAX_CLAIM_ATTEMPTS = 20
    }
}
