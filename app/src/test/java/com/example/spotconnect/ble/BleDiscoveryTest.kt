package com.example.spotconnect.ble

import com.example.spotconnect.data.local.BluetoothToken
import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BleDiscoveryTest {
    private val session = FakeSession()
    private val advertiser = FakeAdvertiser()
    private val scanner = FakeScanner()
    private val service = FakeService()

    private val encounters = mutableListOf<Encounter>()
    private val resolvedTokens = mutableListOf<String>()
    private val knownTokens = mutableMapOf<String, String>()
    private val deletedUsers = mutableListOf<String>()

    private var permissionsGranted = true
    private var issued = 0
    private val visibility = MutableStateFlow(true)
    private val hiddenUsers = mutableSetOf<String>()

    private fun TestScope.discovery(): BleDiscovery =
        BleDiscovery(
            session = session,
            advertiser = advertiser,
            scanner = scanner,
            service = service,
            rotateToken = { userId ->
                issued += 1
                // Distinct from the tokens the tests deliver, so "this is my own token" is testable.
                val bytes = ByteArray(SpotAdvertisements.TOKEN_BYTES) { (issued + 90).toByte() }
                BluetoothToken(SpotAdvertisements.encode(bytes), userId, testScheduler.currentTime + TOKEN_LIFETIME)
            },
            deleteTokens = { userId -> deletedUsers += userId },
            resolveToken = { token ->
                resolvedTokens += token
                knownTokens[token]
            },
            saveEncounter = { encounter ->
                encounters += encounter
                true
            },
            permissionsGranted = { permissionsGranted },
            watchVisible = { visibility },
            discoverable = { userId -> userId !in hiddenUsers },
            log = {},
            clock = { testScheduler.currentTime },
            scope = backgroundScope,
        )

    @Test
    fun signingInStartsAdvertisingScanningAndTheService() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            assertEquals(1, issued)
            assertTrue(discovery.isRunning)
            assertEquals(1, advertiser.starts)
            assertTrue(advertiser.isRunning)
            assertEquals(1, scanner.starts)
            assertTrue(scanner.isRunning)
            assertEquals(1, service.starts)
        }

    @Test
    fun signingOutStopsEverythingAndDeletesThatUsersTokens() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            session.ids.value = null
            runCurrent()

            assertFalse(discovery.isRunning)
            assertNull(discovery.advertisedToken)
            assertEquals(1, advertiser.stops)
            assertEquals(1, scanner.stops)
            assertEquals(1, service.stops)
            assertEquals(listOf("a"), deletedUsers)
        }

    @Test
    fun waitsForPermissionsAndStartsAsSoonAsTheyAreGranted() =
        runTest {
            permissionsGranted = false
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            assertEquals(0, issued)
            assertFalse(discovery.isRunning)
            assertEquals(0, service.starts)

            permissionsGranted = true
            discovery.recheckPermissions()
            runCurrent()

            assertEquals(1, issued)
            assertTrue(discovery.isRunning)
            assertEquals(1, service.starts)
            assertEquals(1, advertiser.starts)
            assertEquals(1, scanner.starts)
        }

    @Test
    fun recordsAnEncounterForAnotherUsersTokenAndIgnoresItsOwn() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 1 }
            knownTokens[SpotAdvertisements.encode(other)] = "b"
            scanner.deliver(other)
            runCurrent()

            assertEquals(listOf("a" to "b"), encounters.map { it.ownerId to it.otherUserId })

            // Its own advertisement is not an encounter, even if the phone ever heard it.
            val own = SpotAdvertisements.decode(requireNotNull(discovery.advertisedToken))
            scanner.deliver(requireNotNull(own))
            runCurrent()

            assertEquals(1, encounters.size)
        }

    @Test
    fun looksATokenUpOnceWhileItStaysRecent() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 2 }
            knownTokens[SpotAdvertisements.encode(other)] = "c"
            scanner.deliver(other)
            scanner.deliver(other)
            runCurrent()

            assertEquals(1, resolvedTokens.size)
        }

    @Test
    fun retriesASightingThatCouldNotBeResolved() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 3 }
            val token = SpotAdvertisements.encode(other)
            scanner.deliver(other)
            runCurrent()
            assertTrue(encounters.isEmpty())

            // The token only reaches the cloud a moment later.
            knownTokens[token] = "d"
            advanceTimeBy(RETRY_DELAY_MILLIS + 1)
            runCurrent()

            assertEquals(listOf("a" to "d"), encounters.map { it.ownerId to it.otherUserId })
        }

    @Test
    fun rotatesTheAdvertisedTokenBeforeItExpires() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()
            assertEquals(1, issued)

            advanceTimeBy(TOKEN_LIFETIME - ROTATE_MARGIN_MILLIS)
            runCurrent()

            assertEquals(2, issued)
            assertEquals(2, advertiser.starts)
            assertEquals(1, scanner.starts)
            assertTrue(discovery.isRunning)
        }

    @Test
    fun hidingTheProfileStopsDiscoveryAndShowingItAgainRestarts() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()
            assertTrue(discovery.isRunning)

            visibility.value = false
            runCurrent()

            assertFalse(discovery.isRunning)
            assertNull(discovery.advertisedToken)
            assertEquals(1, advertiser.stops)
            assertEquals(1, scanner.stops)
            assertEquals(1, service.stops)

            visibility.value = true
            runCurrent()

            assertTrue(discovery.isRunning)
            assertEquals(2, advertiser.starts)
            assertEquals(2, issued)
        }

    @Test
    fun doesNotRecordAHiddenNeighbour() =
        runTest {
            session.ids.value = "a"
            hiddenUsers += "b"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 5 }
            knownTokens[SpotAdvertisements.encode(other)] = "b"
            scanner.deliver(other)
            runCurrent()

            assertTrue(encounters.isEmpty())
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("a")

        override val currentUserId: String?
            get() = ids.value

        override val userIdFlow = ids
    }

    private class FakeAdvertiser : TokenAdvertiser {
        var starts = 0
        var stops = 0
        var token: ByteArray? = null

        override var isRunning: Boolean = false
            private set

        override fun start(token: ByteArray) {
            starts += 1
            this.token = token
            isRunning = true
        }

        override fun stop() {
            stops += 1
            isRunning = false
        }
    }

    private class FakeScanner : TokenScanner {
        var starts = 0
        var stops = 0

        override var isRunning: Boolean = false
            private set

        private var onToken: ((ByteArray) -> Unit)? = null

        override fun start(onToken: (ByteArray) -> Unit) {
            starts += 1
            this.onToken = onToken
            isRunning = true
        }

        override fun stop() {
            stops += 1
            isRunning = false
            onToken = null
        }

        fun deliver(token: ByteArray) {
            onToken?.invoke(token)
        }
    }

    private class FakeService : DiscoveryService {
        var starts = 0
        var stops = 0

        override fun start() {
            starts += 1
        }

        override fun stop() {
            stops += 1
        }
    }

    private companion object {
        const val TOKEN_LIFETIME = 24L * 60L * 60L * 1000L
        const val ROTATE_MARGIN_MILLIS = 60L * 60L * 1000L
        const val RETRY_DELAY_MILLIS = 60L * 1000L
    }
}
