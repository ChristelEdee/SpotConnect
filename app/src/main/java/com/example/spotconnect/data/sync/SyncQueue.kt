package com.example.spotconnect.data.sync

import com.example.spotconnect.data.local.PendingOperation
import com.example.spotconnect.data.local.PendingWrite
import com.example.spotconnect.data.local.PendingWriteDao
import com.example.spotconnect.data.local.SyncCollection

/**
 * Records the changes the app makes on this phone, so they can be sent to Firestore later.
 *
 * Repositories queue a change right after saving it in Room. The queue is what makes the app
 * offline-first: if the phone has no connection, the change stays here and is sent when the write
 * queue drains, and the cache keeps the local version in the meantime.
 */
class SyncQueue(
    private val pendingWriteDao: PendingWriteDao,
) {
    /** A row was created or edited. */
    suspend fun queueUpsert(
        collection: SyncCollection,
        userId: String,
        documentId: String,
        relatedId: String = "",
        queuedAt: Long = System.currentTimeMillis(),
    ) = queue(PendingOperation.UPSERT, collection, userId, documentId, relatedId, queuedAt)

    /** A row was removed. The keys are enough: the local row is already gone. */
    suspend fun queueDelete(
        collection: SyncCollection,
        userId: String,
        documentId: String,
        relatedId: String = "",
        queuedAt: Long = System.currentTimeMillis(),
    ) = queue(PendingOperation.DELETE, collection, userId, documentId, relatedId, queuedAt)

    // Queuing the same row twice replaces the earlier intent, which is what "created then deleted"
    // should mean.
    private suspend fun queue(
        operation: PendingOperation,
        collection: SyncCollection,
        userId: String,
        documentId: String,
        relatedId: String,
        queuedAt: Long,
    ) {
        pendingWriteDao.save(
            PendingWrite(
                collection = collection.name,
                documentId = documentId,
                relatedId = relatedId,
                userId = userId,
                operation = operation,
                queuedAt = queuedAt,
            ),
        )
    }
}
