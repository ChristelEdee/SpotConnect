package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// In-memory stand-ins for the Room DAOs, shared by the data layer tests. Each answers the same
// question as its query, so a repository can be tested on the JVM without a database.

internal class FakeEncounterDao : EncounterDao {
    val rows = mutableListOf<Encounter>()

    override suspend fun saveEncounter(encounter: Encounter) {
        rows += encounter
    }

    override suspend fun hasMetSince(
        ownerId: String,
        otherUserId: String,
        since: Long,
    ) = rows.any { it.ownerId == ownerId && it.otherUserId == otherUserId && it.time >= since }

    override suspend fun hasEverMet(
        ownerId: String,
        otherUserId: String,
    ) = rows.any { it.ownerId == ownerId && it.otherUserId == otherUserId }

    override fun watchAllEncounters(ownerId: String): Flow<List<Encounter>> = flowOf(rows.filter { it.ownerId == ownerId })

    override fun watchEncountersSince(
        ownerId: String,
        since: Long,
    ): Flow<List<Encounter>> = flowOf(rows.filter { it.ownerId == ownerId && it.time >= since })

    override fun watchEncounterCountSince(
        ownerId: String,
        since: Long,
    ): Flow<Int> = flowOf(rows.count { it.ownerId == ownerId && it.time >= since })

    override suspend fun deleteEncounter(
        encounterId: String,
        ownerId: String,
    ) {
        rows.removeAll { it.encounterId == encounterId && it.ownerId == ownerId }
    }

    override suspend fun getEncountersFor(ownerId: String) = rows.filter { it.ownerId == ownerId }

    override suspend fun getEncounter(
        encounterId: String,
        ownerId: String,
    ) = rows.firstOrNull { it.encounterId == encounterId && it.ownerId == ownerId }

    override suspend fun getEncountersWith(
        ownerId: String,
        otherUserId: String,
    ) = rows.filter { it.ownerId == ownerId && it.otherUserId == otherUserId }

    override suspend fun saveEncounters(encounters: List<Encounter>) {
        rows += encounters
    }

    override suspend fun deleteEncountersFor(ownerId: String) {
        rows.removeAll { it.ownerId == ownerId }
    }

    override suspend fun deleteAllEncountersWith(
        ownerId: String,
        otherUserId: String,
    ) {
        rows.removeAll { it.ownerId == ownerId && it.otherUserId == otherUserId }
    }
}

internal class FakeBlockDao : BlockDao {
    val rows = mutableListOf<Block>()

    override suspend fun saveBlock(block: Block) {
        rows += block
    }

    override suspend fun getBlock(
        blockerId: String,
        blockedId: String,
    ) = rows.firstOrNull { it.blockerId == blockerId && it.blockedId == blockedId }

    override suspend fun getBlocksInvolving(userId: String) = rows.filter { it.blockerId == userId || it.blockedId == userId }

    override suspend fun saveBlocks(blocks: List<Block>) {
        rows += blocks
    }

    override suspend fun isBlockedBetween(
        userA: String,
        userB: String,
    ) = rows.any { (it.blockerId == userA && it.blockedId == userB) || (it.blockerId == userB && it.blockedId == userA) }

    override fun watchBlockedIds(blockerId: String): Flow<List<String>> =
        flowOf(rows.filter { it.blockerId == blockerId }.map { it.blockedId })

    override fun watchBlockersOf(blockedId: String): Flow<List<String>> =
        flowOf(rows.filter { it.blockedId == blockedId }.map { it.blockerId })

    override suspend fun deleteBlock(
        blockerId: String,
        blockedId: String,
    ) {
        rows.removeAll { it.blockerId == blockerId && it.blockedId == blockedId }
    }

    override suspend fun deleteBlocksInvolving(userId: String) {
        rows.removeAll { it.blockerId == userId || it.blockedId == userId }
    }
}

internal class FakePendingWriteDao : PendingWriteDao {
    val rows = mutableListOf<PendingWrite>()

    override suspend fun save(write: PendingWrite) {
        rows.removeAll { it.collection == write.collection && it.key == write.key }
        rows += write
    }

    override suspend fun allForUser(userId: String) = rows.filter { it.userId == userId }.sortedBy { it.queuedAt }

    override suspend fun forUser(
        collection: String,
        userId: String,
    ) = rows.filter { it.collection == collection && it.userId == userId }

    override suspend fun delete(write: PendingWrite) {
        rows.remove(write)
    }

    override suspend fun deleteIfUnchanged(
        collection: String,
        documentId: String,
        relatedId: String,
        userId: String,
        operation: PendingOperation,
        queuedAt: Long,
    ): Int {
        val before = rows.size
        rows.removeAll {
            it.collection == collection &&
                it.documentId == documentId &&
                it.relatedId == relatedId &&
                it.userId == userId &&
                it.operation == operation &&
                it.queuedAt == queuedAt
        }
        return before - rows.size
    }
}

internal class FakeFriendshipDao : FriendshipDao {
    // A flow, so watchFriends updates the way a Room query would when a block deletes a row.
    val rows = MutableStateFlow<List<Friendship>>(emptyList())

    private fun between(
        a: String,
        b: String,
    ): (Friendship) -> Boolean = { (it.requesterId == a && it.receiverId == b) || (it.requesterId == b && it.receiverId == a) }

    override suspend fun saveFriendship(friendship: Friendship): Long {
        rows.value =
            rows.value.filterNot { it.requesterId == friendship.requesterId && it.receiverId == friendship.receiverId } + friendship
        return 1
    }

    override suspend fun getFriendshipsInvolving(userId: String) = rows.value.filter { it.requesterId == userId || it.receiverId == userId }

    override suspend fun saveFriendships(friendships: List<Friendship>) {
        friendships.forEach { saveFriendship(it) }
    }

    override suspend fun deleteFriendshipsInvolving(userId: String) {
        rows.value = rows.value.filterNot { it.requesterId == userId || it.receiverId == userId }
    }

    override suspend fun getFriendshipBetween(
        userA: String,
        userB: String,
    ) = rows.value.firstOrNull(between(userA, userB))

    override suspend fun updateStatus(
        requesterId: String,
        receiverId: String,
        status: FriendshipStatus,
    ) {
        rows.value =
            rows.value.map {
                if (it.requesterId == requesterId && it.receiverId == receiverId) it.copy(status = status) else it
            }
    }

    override suspend fun deleteFriendship(
        requesterId: String,
        receiverId: String,
    ) {
        rows.value = rows.value.filterNot { it.requesterId == requesterId && it.receiverId == receiverId }
    }

    override suspend fun deleteFriendshipBetween(
        userA: String,
        userB: String,
    ) {
        rows.value = rows.value.filterNot(between(userA, userB))
    }

    override fun watchIncomingRequests(userId: String): Flow<List<Friendship>> =
        rows.map { all -> all.filter { it.receiverId == userId && it.status == FriendshipStatus.PENDING } }

    override fun watchOutgoingRequests(userId: String): Flow<List<Friendship>> =
        rows.map { all -> all.filter { it.requesterId == userId && it.status == FriendshipStatus.PENDING } }

    override fun watchFriends(userId: String): Flow<List<Friendship>> =
        rows.map { all ->
            all.filter { (it.requesterId == userId || it.receiverId == userId) && it.status == FriendshipStatus.ACCEPTED }
        }
}
