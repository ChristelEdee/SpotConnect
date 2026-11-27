package com.example.spotconnect.alerts

import com.example.spotconnect.data.local.Encounter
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

    private fun TestScope.newAlerts(): EncounterAlerts {
        val alerts =
            EncounterAlerts(
                session = session,
                notifier = notifier,
                displayNameOf = { userId -> if (userId == "bob") "Bob" else null },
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
    fun freshEncounter_showsCard_andNotifies() =
        runTest {
            val alerts = newAlerts()

            alerts.onEncounterSaved(meet())
            runCurrent()

            assertEquals("bob", alerts.latest.value?.otherUserId)
            assertEquals(listOf("bob" to "Bob"), notifier.posted)
        }

    @Test
    fun appOnScreen_showsCard_butNoNotification() =
        runTest {
            val alerts = newAlerts()
            alerts.isAppInForeground = true

            alerts.onEncounterSaved(meet())
            runCurrent()

            assertEquals("bob", alerts.latest.value?.otherUserId)
            assertTrue(notifier.posted.isEmpty())
        }

    @Test
    fun oldSighting_isNotAnnounced() =
        runTest {
            val alerts = newAlerts()

            alerts.onEncounterSaved(meet(time = now - EncounterAlerts.FRESH_MILLIS - 1))
            runCurrent()

            assertNull(alerts.latest.value)
            assertTrue(notifier.posted.isEmpty())
        }

    @Test
    fun dismiss_onlyHidesTheCardItWasAskedAbout() =
        runTest {
            val alerts = newAlerts()
            alerts.onEncounterSaved(meet(other = "bob", id = "first"))
            alerts.onEncounterSaved(meet(other = "cara", id = "second"))

            alerts.dismiss("first")

            assertEquals("second", alerts.latest.value?.encounterId)
        }

    @Test
    fun previousAccount_cannotOpenAProfile() =
        runTest {
            val alerts = newAlerts()

            alerts.requestProfile("old-account", "bob")

            assertNull(alerts.profileRequest.value)
        }

    @Test
    fun signingOut_clearsEverything() =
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

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("me")
        override val currentUserId: String? get() = ids.value
        override val userIdFlow: Flow<String?> = ids
    }

    private class FakeNotifier : EncounterNotifier {
        val posted = mutableListOf<Pair<String, String?>>()
        var cancelAllCalls = 0

        override fun notify(alert: EncounterAlert, displayName: String?) {
            posted += alert.otherUserId to displayName
        }

        override fun cancel(otherUserId: String) {}

        override fun cancelAll() {
            cancelAllCalls++
        }
    }
}