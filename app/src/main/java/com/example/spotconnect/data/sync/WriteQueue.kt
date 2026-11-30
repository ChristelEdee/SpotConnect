package com.example.spotconnect.data.sync

import android.util.Log
import com.example.spotconnect.data.local.BlockDao
import com.example.spotconnect.data.local.BluetoothTokenDao
import com.example.spotconnect.data.local.EncounterDao
import com.example.spotconnect.data.local.FriendshipDao
import com.example.spotconnect.data.local.PendingOperation
import com.example.spotconnect.data.local.PendingWrite
import com.example.spotconnect.data.local.PendingWriteDao
import com.example.spotconnect.data.local.SharedDailyActivityDao
import com.example.spotconnect.data.local.SyncCollection
import com.example.spotconnect.data.local.UserDao
import com.example.spotconnect.data.remote.BlockRemoteSource
import com.example.spotconnect.data.remote.BluetoothTokenRemoteSource
import com.example.spotconnect.data.remote.EncounterRemoteSource
import com.example.spotconnect.data.remote.FriendshipRemoteSource
import com.example.spotconnect.data.remote.SharedDailyActivityRemoteSource
import com.example.spotconnect.data.remote.UserRemoteSource
import kotlinx.coroutines.CancellationException

/**
 * Sends the queued local changes to Firestore, oldest first.
 *
 * A change leaves the queue only after the cloud accepted it. If the phone is offline, or the rules
 * reject the write, the change stays queued and is tried again later; the cache meanwhile keeps
 * showing the local version, because [com.example.spotconnect.data.local.CacheMirror] skips rows that
 * are still queued.
 *
 * The row's current contents are read from Room at send time rather than stored in the queue, so a
 * row edited twice sends its latest state and not an outdated copy.
 */
class WriteQueue(
    private val pendingWriteDao: PendingWriteDao,
    private val userDao: UserDao,
    private val encounterDao: EncounterDao,
    private val friendshipDao: FriendshipDao,
    private val blockDao: BlockDao,
    private val tokenDao: BluetoothTokenDao,
    private val remoteUsers: UserRemoteSource,
    private val remoteEncounters: EncounterRemoteSource,
    private val remoteFriendships: FriendshipRemoteSource,
    private val remoteBlocks: BlockRemoteSource,
    private val remoteTokens: BluetoothTokenRemoteSource,
    private val sharedActivityDao: SharedDailyActivityDao,
    private val remoteSharedActivity: SharedDailyActivityRemoteSource,
) {
    /**
     * Sends everything the signed-in user queued and returns how many changes reached the cloud.
     *
     * Only that user's changes are sent: the queue outlives a session, and another account signing
     * in must not push them under its own credentials.
     */
    suspend fun flush(userId: String): Int {
        var sent = 0
        for (write in pendingWriteDao.allForUser(userId)) {
            val pushed = runCatching { push(write) }
            (pushed.exceptionOrNull() as? CancellationException)?.let { throw it }
            if (pushed.isSuccess) {
                pendingWriteDao.deleteIfUnchanged(
                    write.collection,
                    write.documentId,
                    write.relatedId,
                    write.userId,
                    write.operation,
                    write.queuedAt,
                )
                sent++
            } else {
                // One failed change must not block the rest: the next flush retries it.
                Log.w(TAG, "Could not push ${write.collection}/${write.key}", pushed.exceptionOrNull())
            }
        }
        return sent
    }

    private suspend fun push(write: PendingWrite) {
        when (SyncCollection.entries.firstOrNull { it.name == write.collection }) {
            SyncCollection.USERS -> pushProfile(write)
            SyncCollection.ENCOUNTERS -> pushEncounter(write)
            SyncCollection.FRIENDSHIPS -> pushFriendship(write)
            SyncCollection.BLOCKS -> pushBlock(write)
            SyncCollection.TOKENS -> pushToken(write)
            SyncCollection.SOCIAL_ACTIVITY -> {
                check(write.operation == PendingOperation.UPSERT && write.documentId == write.userId)
                val summary =
                    sharedActivityDao.get(write.userId, write.userId, write.relatedId)
                        ?: error("Queued daily summary is missing.")
                remoteSharedActivity.save(summary.summary())
            }
            null -> error("Unknown collection ${write.collection}")
        }
    }

    private suspend fun pushProfile(write: PendingWrite) {
        val profile = userDao.getUser(write.documentId) ?: return
        remoteUsers.saveProfile(profile)
    }

    private suspend fun pushEncounter(write: PendingWrite) {
        if (write.operation == PendingOperation.DELETE) {
            remoteEncounters.deleteEncounter(write.userId, write.documentId)
            return
        }
        encounterDao.getEncounter(write.documentId, write.userId)?.let { remoteEncounters.saveEncounter(it) }
    }

    private suspend fun pushFriendship(write: PendingWrite) {
        if (write.operation == PendingOperation.DELETE) {
            remoteFriendships.deleteFriendship(write.documentId, write.relatedId)
            return
        }
        friendshipDao.getFriendshipBetween(write.documentId, write.relatedId)?.let { remoteFriendships.saveRequest(it) }
    }

    private suspend fun pushBlock(write: PendingWrite) {
        if (write.operation == PendingOperation.DELETE) {
            remoteBlocks.deleteBlock(write.documentId, write.relatedId)
            return
        }
        blockDao.getBlock(write.documentId, write.relatedId)?.let { remoteBlocks.saveBlock(it) }
    }

    private suspend fun pushToken(write: PendingWrite) {
        if (write.operation == PendingOperation.DELETE) {
            remoteTokens.deleteToken(write.documentId)
            return
        }
        tokenDao.getToken(write.documentId)?.let { remoteTokens.saveToken(it) }
    }

    private companion object {
        const val TAG = "WriteQueue"
    }
}
