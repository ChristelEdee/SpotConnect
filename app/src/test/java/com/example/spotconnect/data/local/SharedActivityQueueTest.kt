package com.example.spotconnect.data.local

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SharedActivityQueueTest {
    @Test fun acknowledgementCannotDeleteANewerQueuedDailyTotal() =
        runTest {
            val dao = FakePendingWriteDao()
            val old = PendingWrite(SyncCollection.SOCIAL_ACTIVITY.name, "me", "2026-11-30", "me", PendingOperation.UPSERT, 100)
            dao.save(old)
            dao.save(old.copy(queuedAt = 101))
            assertEquals(0, dao.deleteIfUnchanged(old.collection, old.documentId, old.relatedId, old.userId, old.operation, old.queuedAt))
            assertEquals(101L, dao.rows.single().queuedAt)
            assertEquals(1, dao.deleteIfUnchanged(old.collection, old.documentId, old.relatedId, old.userId, old.operation, 101))
        }
}
