package com.example.spotconnect.data.local

import androidx.room.Entity

/** A change the app made on this phone that the cloud doesn't have yet. */
enum class PendingOperation { UPSERT, DELETE }

/** The collections the queue knows how to push. */
enum class SyncCollection {
    USERS,
    ENCOUNTERS,
    FRIENDSHIPS,
    BLOCKS,
    TOKENS,
    SOCIAL_ACTIVITY,
}

/**
 * One local change waiting to reach Firestore.
 *
 * A write is queued after it is saved in Room, so a change made offline is never lost: the sync that
 * mirrors the cloud into the cache leaves queued rows alone, and [com.example.spotconnect.data.sync.WriteQueue]
 * drains the queue as soon as the phone is online again.
 *
 * [documentId] and [relatedId] together are the row's key: an encounter and a token use the document
 * id alone, and a friendship or a block uses the two user ids, which is also how the Firestore
 * document id is built.
 */
@Entity(
    tableName = "pending_write",
    primaryKeys = ["collection", "documentId", "relatedId"],
)
data class PendingWrite(
    val collection: String,
    val documentId: String,
    val relatedId: String = "",
    /** The signed-in user the change belongs to, so one account never drains another's queue. */
    val userId: String,
    val operation: PendingOperation,
    val queuedAt: Long,
) {
    /** The key the cache compares a row against: `documentId` or `documentId_relatedId`. */
    val key: String
        get() = if (relatedId.isEmpty()) documentId else "${documentId}_$relatedId"
}
