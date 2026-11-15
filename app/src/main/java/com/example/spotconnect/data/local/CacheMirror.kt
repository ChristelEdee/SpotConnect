package com.example.spotconnect.data.local

import androidx.room.withTransaction

/**
 * Writes what the cloud has into the Room cache, without undoing changes the cloud hasn't seen yet.
 *
 * The cloud is the shared copy and Room is this phone's copy of it, so a change that arrives here
 * replaces the cached rows for that user instead of being merged into them. Rows with a queued
 * change are the exception: those are kept as they are, and the cloud's version of them is dropped,
 * because the queued change is the newer one and is on its way out.
 *
 * The replace happens in one transaction, so a screen watching the table never sees the empty state
 * in between.
 *
 * Local-only data is left alone: the step counter writes [DailyActivity] and nothing here touches it.
 */
class CacheMirror(
    private val db: SpotConnectDatabase,
    private val pendingWriteDao: PendingWriteDao,
) {
    // Mirror a user's encounters. Each user only ever caches their own copies.
    suspend fun replaceEncounters(
        ownerId: String,
        remote: List<Encounter>,
    ) = db.withTransaction {
        val pending = pendingKeys(SyncCollection.ENCOUNTERS, ownerId)
        val queued = db.encounterDao().getEncountersFor(ownerId).filter { it.encounterId in pending }
        db.encounterDao().deleteEncountersFor(ownerId)
        db.encounterDao().saveEncounters(queued + remote.filterNot { it.encounterId in pending })
    }

    // Mirror the friendships involving a user: requests in both directions, and accepted friends.
    suspend fun replaceFriendships(
        userId: String,
        remote: List<Friendship>,
    ) = db.withTransaction {
        val pending = pendingKeys(SyncCollection.FRIENDSHIPS, userId)
        val queued =
            db
                .friendshipDao()
                .getFriendshipsInvolving(userId)
                .filter { "${it.requesterId}_${it.receiverId}" in pending }
        db.friendshipDao().deleteFriendshipsInvolving(userId)
        db.friendshipDao().saveFriendships(
            queued + remote.filterNot { "${it.requesterId}_${it.receiverId}" in pending },
        )
    }

    // Mirror the blocks involving a user, in both directions.
    suspend fun replaceBlocks(
        userId: String,
        remote: List<Block>,
    ) = db.withTransaction {
        val pending = pendingKeys(SyncCollection.BLOCKS, userId)
        val queued =
            db
                .blockDao()
                .getBlocksInvolving(userId)
                .filter { "${it.blockerId}_${it.blockedId}" in pending }
        db.blockDao().deleteBlocksInvolving(userId)
        db.blockDao().saveBlocks(
            queued + remote.filterNot { "${it.blockerId}_${it.blockedId}" in pending },
        )
    }

    // Mirror the tokens a user published, so an advertisement can be resolved while offline.
    suspend fun replaceTokens(
        userId: String,
        remote: List<BluetoothToken>,
    ) = db.withTransaction {
        val pending = pendingKeys(SyncCollection.TOKENS, userId)
        val queued = db.bluetoothTokenDao().getTokensForUser(userId).filter { it.token in pending }
        db.bluetoothTokenDao().deleteTokensForUser(userId)
        db.bluetoothTokenDao().saveTokens(queued + remote.filterNot { it.token in pending })
    }

    /**
     * Cache one profile, unless this phone has a newer edit of it waiting to be sent.
     *
     * Returns false when nothing was written, which also happens when two accounts share a username:
     * the table has a unique index on it, and the profile already there keeps it. That is a bad
     * state to be in, but it must not stop the rest of the sync.
     */
    suspend fun cacheProfile(user: User): Boolean {
        if (isQueued(SyncCollection.USERS, user.userId, user.userId)) return false
        return runCatching { db.userDao().saveUser(user) }.isSuccess
    }

    private suspend fun pendingKeys(
        collection: SyncCollection,
        userId: String,
    ): Set<String> = pendingWriteDao.forUser(collection.name, userId).map { it.key }.toSet()

    private suspend fun isQueued(
        collection: SyncCollection,
        userId: String,
        key: String,
    ): Boolean = key in pendingKeys(collection, userId)
}
