package com.example.spotconnect.data.sync

import android.util.Log
import com.example.spotconnect.data.local.CacheMirror
import com.example.spotconnect.data.local.UserDao
import com.example.spotconnect.data.remote.BlockRemoteSource
import com.example.spotconnect.data.remote.BluetoothTokenRemoteSource
import com.example.spotconnect.data.remote.EncounterRemoteSource
import com.example.spotconnect.data.remote.FriendshipRemoteSource
import com.example.spotconnect.data.remote.UserRemoteSource
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the Room cache in step with the cloud while the app is open.
 *
 * Each collection gets one snapshot listener, and every snapshot is written to Room by
 * [CacheMirror]. Screens read Room, never Firestore, so a screen keeps working when the phone is
 * offline and updates itself when the next snapshot arrives.
 *
 * One listener set exists per signed-in user. Signing out cancels them all, and signing in as
 * someone else starts a new set, so one account's documents never land in another account's cache.
 *
 * The same set also drains the queue of local changes ([WriteQueue]), so a change made offline is
 * sent as soon as the phone is online again.
 */
class DataSyncer(
    private val session: SessionProvider,
    private val cache: CacheMirror,
    private val userDao: UserDao,
    private val users: UserRemoteSource,
    private val encounters: EncounterRemoteSource,
    private val friendships: FriendshipRemoteSource,
    private val blocks: BlockRemoteSource,
    private val tokens: BluetoothTokenRemoteSource,
    private val writeQueue: WriteQueue,
    private val sharedActivity: SharedActivitySyncer,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private var jobs: List<Job> = emptyList()

    // Profiles already asked for, so a missing one isn't requested again on every snapshot.
    private val lookedUpProfiles = mutableSetOf<String>()

    // Follow whoever is signed in, starting over when the account changes.
    fun start() {
        scope.launch {
            session.userIdFlow.collectLatest { userId -> restart(userId) }
        }
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
    }

    private fun restart(userId: String?) {
        stop()
        lookedUpProfiles.clear()
        if (userId == null) return

        jobs =
            listOf(
                collect("shared activity") { sharedActivity.run(userId) },
                // Drain what this user changed, and keep retrying while signed in. A flush that
                // fails leaves its changes queued and is tried again on the next pass.
                collect("writes") {
                    while (true) {
                        writeQueue.flush(userId)
                        delay(WRITE_RETRY_MILLIS)
                    }
                },
                collect("profile") {
                    users.watchUser(userId).collect { profile -> profile?.let { cache.cacheProfile(it) } }
                },
                collect("encounters") {
                    encounters.watchEncounters(userId).collect { cached ->
                        cache.replaceEncounters(userId, cached)
                        cacheProfiles(cached.map { it.otherUserId })
                    }
                },
                collect("friendships") {
                    friendships.watchFriendships(userId).collect { cached ->
                        cache.replaceFriendships(userId, cached)
                        cacheProfiles(cached.flatMap { listOf(it.requesterId, it.receiverId) })
                    }
                },
                collect("blocks") {
                    blocks.watchBlocksInvolving(userId).collect { cached -> cache.replaceBlocks(userId, cached) }
                },
                collect("tokens") {
                    tokens.watchTokens(userId).collect { cached -> cache.replaceTokens(userId, cached) }
                },
            )
    }

    // Fetch and cache the profiles of the people the user sees, so names are available offline.
    private suspend fun cacheProfiles(userIds: Collection<String>) {
        for (userId in userIds) {
            if (userId in lookedUpProfiles || userDao.getUser(userId) != null) continue

            lookedUpProfiles += userId
            val profile = runCatching { users.getUser(userId) }.getOrNull() ?: continue
            cache.cacheProfile(profile)
        }
    }

    /**
     * Runs one collection's listener.
     *
     * A failed listener is logged and dropped rather than retried: a revoked rule or a signed-out
     * session would fail the same way again, and the next sign-in starts a fresh set.
     */
    private fun collect(
        name: String,
        block: suspend () -> Unit,
    ): Job =
        scope.launch {
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w(TAG, "Sync of $name stopped", error)
            }
        }

    private companion object {
        const val TAG = "DataSyncer"

        // Long enough not to hammer Firestore while offline, short enough to send a change made
        // during a short connection drop soon after it comes back.
        const val WRITE_RETRY_MILLIS = 30_000L
    }
}
