package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.SharedDailyActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedDailyActivityDocumentTest {
    @Test fun roundTripContainsOnlyShareableFields() {
        val day = SharedDailyActivity("alice", "2026-11-30", 8150, 10000)
        val document = SharedDailyActivityDocument.toDocument(day)
        assertEquals(setOf("date", "steps", "stepGoal"), document.keys)
        assertEquals(day, SharedDailyActivityDocument.fromDocument("alice", day.date, document))
    }

    @Test fun documentPathDeterminesTheOwner() {
        val document = mapOf("userId" to "spoofed", "date" to "2026-11-30", "steps" to 12L, "stepGoal" to 10000L)
        assertEquals("alice", SharedDailyActivityDocument.fromDocument("alice", "2026-11-30", document)?.userId)
    }

    @Test fun malformedDataIsNotDisplayedAsZero() {
        val valid = mapOf<String, Any?>("date" to "2026-11-30", "steps" to 12L, "stepGoal" to 10000L)
        listOf(-1, 1.5, Double.NaN, Long.MAX_VALUE, "12").forEach {
            assertNull(SharedDailyActivityDocument.fromDocument("alice", "2026-11-30", valid + ("steps" to it)))
        }
        assertNull(SharedDailyActivityDocument.fromDocument("alice", "2026-11-30", valid - "steps"))
        assertNull(SharedDailyActivityDocument.fromDocument("alice", "2026-11-30", valid + ("stepGoal" to 0)))
        assertNull(SharedDailyActivityDocument.fromDocument("alice", "2026-11-29", valid))
        assertNull(SharedDailyActivityDocument.fromDocument("alice", "2026-02-30", valid + ("date" to "2026-02-30")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeStepsCannotBePublished() {
        SharedDailyActivityDocument.toDocument(SharedDailyActivity("alice", "2026-11-30", -1, 10000))
    }
}
