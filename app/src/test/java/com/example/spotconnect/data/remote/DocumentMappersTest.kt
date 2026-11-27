package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Block
import com.example.spotconnect.data.local.BluetoothToken
import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.Friendship
import com.example.spotconnect.data.local.FriendshipStatus
import com.example.spotconnect.data.local.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the document mappers.
 *
 * The mappers are plain functions over maps, so they run on the JVM without Firebase or a device.
 * What matters is that a record survives a round trip unchanged, and that a document the app can't
 * use maps to null instead of to a half-filled record.
 */
class DocumentMappersTest {
    // users

    @Test
    fun userSurvivesARoundTrip() {
        val user =
            User(
                userId = "uid-1",
                username = "lea",
                displayName = "Léa",
                age = 21,
                photoUrl = "https://example.test/lea.png",
                bio = "Walks a lot",
                visible = false,
                dailyStepGoal = 8000,
            )

        assertEquals(user, UserDocument.fromDocument("uid-1", UserDocument.toDocument(user)))
        assertEquals("uid-1", UserDocument.documentId("uid-1"))
    }

    @Test
    fun optionalUserFieldsAreOmittedRatherThanWrittenAsNull() {
        val document = UserDocument.toDocument(User(userId = "uid-1", username = "lea", displayName = "Lea"))

        assertFalse(document.containsKey("age"))
        assertFalse(document.containsKey("photoUrl"))
        assertFalse(document.containsKey("bio"))
        assertTrue(document.containsKey("visible"))
        assertTrue(document.containsKey("dailyStepGoal"))
        assertTrue(document.containsKey("onboarded"))
    }

    @Test
    fun userWithoutAUsernameOrDisplayNameIsUnreadable() {
        assertNull(UserDocument.fromDocument("uid-1", mapOf("displayName" to "Lea")))
        assertNull(UserDocument.fromDocument("uid-1", mapOf("username" to "lea")))
        assertNull(UserDocument.fromDocument("uid-1", mapOf("username" to "   ", "displayName" to "Lea")))
    }

    @Test
    fun userFallsBackToDefaultsWhenOptionalFieldsAreMissing() {
        val user = UserDocument.fromDocument("uid-1", mapOf("username" to "lea", "displayName" to "Lea"))

        assertEquals(true, user?.visible)
        assertEquals(User.DEFAULT_DAILY_STEP_GOAL, user?.dailyStepGoal)
        assertNull(user?.age)
    }

    @Test
    fun numbersAreReadWhateverWidthFirestoreReturns() {
        val document =
            mapOf(
                "username" to "lea",
                "displayName" to "Lea",
                "age" to 30.0,
                "dailyStepGoal" to 12_000.0,
            )

        val user = UserDocument.fromDocument("uid-1", document)

        assertEquals(30, user?.age)
        assertEquals(12_000, user?.dailyStepGoal)
    }

    @Test
    fun aNewProfileHasNotFinishedOnboarding() {
        val user = User(userId = "uid-1", username = "lea", displayName = "Lea")

        assertFalse(user.onboarded)
    }

    @Test
    fun aDocumentWrittenBeforeOnboardingExistedCountsAsOnboarded() {
        val user = UserDocument.fromDocument("uid-1", mapOf("username" to "lea", "displayName" to "Lea"))

        assertEquals(true, user?.onboarded)
    }

    @Test
    fun onboardingSurvivesARoundTrip() {
        val user = User(userId = "uid-1", username = "lea", displayName = "Lea", onboarded = true)

        assertEquals(user, UserDocument.fromDocument("uid-1", UserDocument.toDocument(user)))
    }

    // encounters

    @Test
    fun encounterSurvivesARoundTrip() {
        val encounter =
            Encounter(
                encounterId = "enc-1",
                ownerId = "uid-1",
                otherUserId = "uid-2",
                time = 1_700_000_000_000,
                areaName = "Library",
            )

        assertEquals(encounter, EncounterDocument.fromDocument("enc-1", EncounterDocument.toDocument(encounter)))
        assertEquals("enc-1", EncounterDocument.documentId(encounter))
        assertEquals("enc-1", EncounterDocument.documentId("enc-1"))
        assertEquals("users/uid-1/encounters", EncounterDocument.collectionPath("uid-1"))
    }

    @Test
    fun encounterWithoutATimeIsUnreadable() {
        assertNull(
            EncounterDocument.fromDocument(
                "enc-1",
                mapOf("ownerId" to "uid-1", "otherUserId" to "uid-2"),
            ),
        )
    }

    @Test
    fun encounterAreaIsOptional() {
        val document =
            mapOf(
                "ownerId" to "uid-1",
                "otherUserId" to "uid-2",
                "time" to 1_700_000_000_000L,
            )

        assertNull(EncounterDocument.fromDocument("enc-1", document)?.areaName)
    }

    // friendships

    @Test
    fun friendshipSurvivesARoundTrip() {
        val friendship =
            Friendship(
                requesterId = "uid-1",
                receiverId = "uid-2",
                status = FriendshipStatus.ACCEPTED,
                createdAt = 42,
            )

        assertEquals(friendship, FriendshipDocument.fromDocument(FriendshipDocument.toDocument(friendship)))
        assertEquals("uid-1_uid-2", FriendshipDocument.documentId(friendship))
        assertEquals("uid-1_uid-2", FriendshipDocument.documentId("uid-1", "uid-2"))
    }

    @Test
    fun friendshipWritesTheStatusAsItsName() {
        val document =
            FriendshipDocument.toDocument(
                Friendship(requesterId = "a", receiverId = "b", status = FriendshipStatus.PENDING, createdAt = 1),
            )

        assertEquals("PENDING", document["status"])
    }

    @Test
    fun unknownFriendshipStatusIsUnreadable() {
        val document =
            mapOf(
                "requesterId" to "uid-1",
                "receiverId" to "uid-2",
                "status" to "ARCHIVED",
                "createdAt" to 42,
            )

        // A newer version of the app may write a status this build doesn't know; it must not be
        // guessed at.
        assertNull(FriendshipDocument.fromDocument(document))
    }

    // blocks

    @Test
    fun blockSurvivesARoundTrip() {
        val block = Block(blockerId = "uid-1", blockedId = "uid-2", createdAt = 7)

        assertEquals(block, BlockDocument.fromDocument(BlockDocument.toDocument(block)))
        assertEquals("uid-1_uid-2", BlockDocument.documentId(block))
    }

    @Test
    fun blockWithoutTheBlockedUserIsUnreadable() {
        assertNull(BlockDocument.fromDocument(mapOf("blockerId" to "uid-1", "createdAt" to 7)))
    }

    // reports

    @Test
    fun reportSurvivesARoundTrip() {
        val report = Report(reporterId = "uid-1", reportedId = "uid-2", reason = ReportReason.HARASSMENT, createdAt = 7)

        val document = ReportDocument.toDocument(report)

        assertEquals("HARASSMENT", document["reason"])
        assertEquals(report, ReportDocument.fromDocument(document))
    }

    @Test
    fun reportWithAnUnknownReasonIsUnreadable() {
        val document = ReportDocument.toDocument(Report("uid-1", "uid-2", ReportReason.SPAM, 7)) + ("reason" to "BORING")

        assertNull(ReportDocument.fromDocument(document))
    }

    // tokens

    @Test
    fun tokenSurvivesARoundTrip() {
        val token = BluetoothToken(token = "abc123", userId = "uid-1", validDate = 1_700_000_000_000)

        assertEquals(token, BluetoothTokenDocument.fromDocument("abc123", BluetoothTokenDocument.toDocument(token)))
        assertEquals("abc123", BluetoothTokenDocument.documentId(token))
    }

    @Test
    fun tokenWithoutAnExpiryIsUnreadable() {
        assertNull(BluetoothTokenDocument.fromDocument("abc123", mapOf("userId" to "uid-1")))
    }

    // daily activity

    @Test
    fun dailyActivitySurvivesARoundTrip() {
        val activity =
            DailyActivity(
                userId = "uid-1",
                date = "2026-11-15",
                steps = 1234,
                activeMinutes = 30,
                peopleMet = 2,
            )

        assertEquals(
            activity,
            DailyActivityDocument.fromDocument("uid-1", "2026-11-15", DailyActivityDocument.toDocument(activity)),
        )
        assertEquals("2026-11-15", DailyActivityDocument.documentId(activity))
        assertEquals("users/uid-1/dailyActivity", DailyActivityDocument.collectionPath("uid-1"))
    }

    @Test
    fun dailyActivityFallsBackToZero() {
        val activity = DailyActivityDocument.fromDocument("uid-1", "2026-11-15", emptyMap())

        assertEquals(DailyActivity(userId = "uid-1", date = "2026-11-15"), activity)
    }
}
