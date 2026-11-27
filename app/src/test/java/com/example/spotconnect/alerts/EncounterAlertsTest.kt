package com.example.spotconnect.alerts

import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EncounterAlertsTest {
    private val session = FakeSession()
    private val notifier = FakeNotifier()
    private val now = 1_000_000L
    private val bob = User(userId = "bob", username = "bob", displayName = "Bob", photoUrl = "https://example.com/bob.jpg")

    private fun TestScope.newAlerts(): EncounterAlerts {
        val alerts =
            EncounterAlerts(
                session = session,
                notifier = notifier,
                profileOf = { userId -> if (userId == "bob") bob else null },
                clock = { now },
                scope = backgroundScope,
            )
        alerts.start()
        runCurrent()
        return alerts
    }

    private fun meet(
        other: String = "bob",
        time: Long = now,
        id: String = "e-$other",
    ) = Encounter(encounterId = id, ownerId = "me", otherUserId = other, time = time)

    @Test
    fun freshEncounterShowsTheCardAndNotifiesWithNameAndPicture() =
        runTest {
            val alerts = newAlerts()

            alerts.onEncounterSaved(meet())
            runCurrent()

            assertEquals("bob", alerts.latest.value?.otherUserId)
            assertEquals(listOf(Posted("bob", "Bob", "https://example.com/bob.jpg")), notifier.posted)
        }

    @Test
    fun unknownProfileStillNotifiesWithoutNameOrPicture() =
        runTest {
            val alerts = newAlerts()

            alerts.onEncounterSaved(meet(other = "stranger"))
            runCurrent()

            assertEquals(listOf(Posted("stranger", null, null)), notifier.posted)
        }

    @Test
    fun oldSightingIsNotAnnounced() =
        runTest {
            val alerts = newAlerts()

            alerts.onEncounterSaved(meet(time = now - EncounterAlerts.FRESH_MILLIS - 1))
            runCurrent()

            assertNull(alerts.latest.value)
            assertTrue(notifier.posted.isEmpty())
        }

    @Test
    fun dismissOnlyHidesTheCardItWasAskedAbout() =
        runTest {
            val alerts = newAlerts()
            alerts.onEncounterSaved(meet(other = "bob", id = "first"))
            alerts.onEncounterSaved(meet(other = "cara", id = "second"))

            alerts.dismiss("first")

            assertEquals("second", alerts.latest.value?.encounterId)
        }

    @Test
    fun signingOutClearsTheCardAndTheNotifications() =
        runTest {
            val alerts = newAlerts()
            alerts.onEncounterSaved(meet())
            alerts.requestProfile("me", "bob")
            runCurrent()

            session.ids.value = null
            runCurrent()

            assertNull(alerts.latest.value)
            assertNull(alerts.profileRequest.value)
            assertEquals(1, notifier.cancelAllCalls)
        }

    private data class Posted(
        val otherUserId: String,
        val displayName: String?,
        val photoUrl: String?,
    )

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("me")
        override val currentUserId: String? get() = ids.value
        override val userIdFlow: Flow<String?> = ids
    }

    private class FakeNotifier : EncounterNotifier {
        val posted = mutableListOf<Posted>()
        var cancelAllCalls = 0

        override fun notify(
            alert: EncounterAlert,
            displayName: String?,
            photoUrl: String?,
        ) {
            posted += Posted(alert.otherUserId, displayName, photoUrl)
        }

        override fun cancel(otherUserId: String) {}

        override fun cancelAll() {
            cancelAllCalls++
        }
    }
}
