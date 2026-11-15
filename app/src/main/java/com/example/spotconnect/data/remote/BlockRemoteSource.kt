package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Block
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * The `blocks/{blockerId}_{blockedId}` documents.
 *
 * Blocks are read in both directions, because a block hides both users from each other. Either
 * participant may read a block, but only the blocker may create or delete it, which the rules
 * enforce. A block is never updated.
 */
class BlockRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    // The users this user blocked.
    fun watchBlockedUserIds(blockerId: String): Flow<List<String>> =
        watchBlockDocuments("blockerId", blockerId).map { blocks -> blocks.map { it.blockedId } }

    // The users who blocked this user.
    fun watchBlockersOf(blockedId: String): Flow<List<String>> =
        watchBlockDocuments("blockedId", blockedId).map { blocks -> blocks.map { it.blockerId } }

    // Every block involving this user, in both directions. Used to fill the Room cache.
    fun watchBlocksInvolving(userId: String): Flow<List<Block>> =
        combine(
            watchBlockDocuments("blockerId", userId),
            watchBlockDocuments("blockedId", userId),
        ) { made, received -> made + received }

    // Everyone this user must not see, whichever side made the block.
    fun watchHiddenUserIds(userId: String): Flow<Set<String>> =
        combine(
            watchBlockedUserIds(userId),
            watchBlockersOf(userId),
        ) { blocked, blockers -> (blocked + blockers).toSet() }

    // Check if either user blocked the other.
    suspend fun isBlockedBetween(
        userA: String,
        userB: String,
    ): Boolean = getBlock(userA, userB) != null || getBlock(userB, userA) != null

    // Save a block made by this user.
    suspend fun saveBlock(block: Block) {
        document(block.blockerId, block.blockedId)
            .set(BlockDocument.toDocument(block).withServerUpdateTime())
            .awaitCompletion()
    }

    // Remove a block, which only the user who made it can do.
    suspend fun deleteBlock(
        blockerId: String,
        blockedId: String,
    ) {
        document(blockerId, blockedId).delete().awaitCompletion()
    }

    // Delete every block involving a user, in both directions.
    // Used when the user deletes their account.
    suspend fun deleteBlocksInvolving(userId: String) {
        val asBlocker =
            firestore
                .collection(BlockDocument.COLLECTION)
                .whereEqualTo("blockerId", userId)
                .get()
                .awaitResult()
        val asBlocked =
            firestore
                .collection(BlockDocument.COLLECTION)
                .whereEqualTo("blockedId", userId)
                .get()
                .awaitResult()
        val documents = asBlocker.documents + asBlocked.documents
        if (documents.isEmpty()) return

        val batch = firestore.batch()
        documents.forEach { batch.delete(it.reference) }
        batch.commit().awaitCompletion()
    }

    private suspend fun getBlock(
        blockerId: String,
        blockedId: String,
    ): Block? {
        val snapshot = document(blockerId, blockedId).get().awaitResult()
        if (!snapshot.exists()) return null
        return snapshot.data?.let { BlockDocument.fromDocument(it) }
    }

    // Both directions of a block are one query on the field that holds the user id.
    private fun watchBlockDocuments(
        field: String,
        userId: String,
    ): Flow<List<Block>> =
        callbackFlow {
            val registration =
                firestore
                    .collection(BlockDocument.COLLECTION)
                    .whereEqualTo(field, userId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        val blocks =
                            snapshot
                                ?.documents
                                ?.mapNotNull { document -> document.data?.let { BlockDocument.fromDocument(it) } }
                                .orEmpty()
                        trySend(blocks)
                    }
            awaitClose { registration.remove() }
        }

    private fun document(
        blockerId: String,
        blockedId: String,
    ) = firestore.collection(BlockDocument.COLLECTION).document(BlockDocument.documentId(blockerId, blockedId))
}
