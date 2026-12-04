package com.example.spotconnect.ble

import com.example.spotconnect.data.local.BluetoothToken
import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.PendingSighting
import com.example.spotconnect.data.local.PendingSightingDao
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.location.SpotLocation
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
    private val spotFixes = mutableListOf<SpotLocation?>()
    private val resolvedTokens = mutableListOf<String>()
    private val knownTokens = mutableMapOf<String, String>()
    private val deletedUsers = mutableListOf<String>()

    private var permissionsGranted = true
    private var fix: SpotLocation? = null
    private var issued = 0
    private val visibility = MutableStateFlow(true)
    private val hiddenUsers = mutableSetOf<String>()
    private val pendingSightings = FakePendingSightings()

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
            saveEncounter = { encounter, fix ->
                encounters += encounter
                spotFixes += fix
                true
            },
            locate = { fix },
            pendingSightings = pendingSightings,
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

    @Test
    fun keepsAnUnresolvedSightingAcrossARestartAndRecordsItAtTheTimeItWasHeard() =
        runTest {
            session.ids.value = "a"
            val first = discovery()
            first.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 6 }
            val token = SpotAdvertisements.encode(other)
            val heardAt = testScheduler.currentTime
            scanner.deliver(other)
            runCurrent()
            assertEquals(listOf(token), pendingSightings.rows.map { it.token })

            // The app is closed while offline, and opened again once the token resolves.
            first.stop()
            runCurrent()
            advanceTimeBy(HOUR)
            knownTokens[token] = "e"
            val second = discovery()
            second.start()
            advanceTimeBy(RETRY_DELAY_MILLIS + 1)
            runCurrent()

            assertEquals(listOf("a" to "e"), encounters.map { it.ownerId to it.otherUserId })
            assertEquals(heardAt, encounters.single().time)
            assertTrue(pendingSightings.rows.isEmpty())
        }

    @Test
    fun dropsASightingThatIsTooOldToResolve() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            scanner.deliver(ByteArray(SpotAdvertisements.TOKEN_BYTES) { 7 })
            runCurrent()
            assertEquals(1, pendingSightings.rows.size)

            advanceTimeBy(DAY + RETRY_DELAY_MILLIS)
            runCurrent()

            assertTrue(pendingSightings.rows.isEmpty())
            assertTrue(encounters.isEmpty())
        }

    @Test
    fun signingOutDeletesThatUsersPendingSightings() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            scanner.deliver(ByteArray(SpotAdvertisements.TOKEN_BYTES) { 8 })
            runCurrent()
            assertEquals(1, pendingSightings.rows.size)

            session.ids.value = null
            runCurrent()

            assertTrue(pendingSightings.rows.isEmpty())
        }

    @Test
    fun keepsOnlyTheNewestSightingsWhileOffline() =
        runTest {
            session.ids.value = "a"
            val discovery = discovery()
            discovery.start()
            runCurrent()

            repeat(MAX_PENDING + 1) { index ->
                scanner.deliver(ByteArray(SpotAdvertisements.TOKEN_BYTES) { position -> if (position == 0) index.toByte() else 9 })
                advanceTimeBy(1)
                runCurrent()
            }

            assertEquals(MAX_PENDING, pendingSightings.rows.size)
            // The very first one heard is the one that made room.
            val oldest = SpotAdvertisements.encode(ByteArray(SpotAdvertisements.TOKEN_BYTES) { position -> if (position == 0) 0 else 9 })
            assertFalse(pendingSightings.rows.any { it.token == oldest })
        }

    @Test
    fun aKeptSightingPinsWhereItWasHeardNotWhereItResolved() =
        runTest {
            session.ids.value = "a"
            fix = SpotLocation(45.5, -73.6)
            val first = discovery()
            first.start()
            runCurrent()

            val other = ByteArray(SpotAdvertisements.TOKEN_BYTES) { 6 }
            val token = SpotAdvertisements.encode(other)
            scanner.deliver(other)
            runCurrent()
            assertEquals(45.5, pendingSightings.rows.single().latitude!!, 0.0)

            // Closed while offline, moved somewhere else, then the token resolves.
            first.stop()
            runCurrent()
            fix = SpotLocation(48.4, -89.2)
            knownTokens[token] = "f"
            val second = discovery()
            second.start()
            advanceTimeBy(RETRY_DELAY_MILLIS + 1)
            runCurrent()

            val spot = spotFixes.single()
            assertEquals(45.5, spot!!.latitude, 0.0)
            assertEquals(-73.6, spot.longitude, 0.0)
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

    /** The pending_sighting table, with the same rules as the Room queries. */
    private class FakePendingSightings : PendingSightingDao {
        val rows = mutableListOf<PendingSighting>()

        override suspend fun save(sighting: PendingSighting) {
            if (rows.none { it.ownerId == sighting.ownerId && it.token == sighting.token }) rows += sighting
        }

        override suspend fun allForOwner(ownerId: String) = rows.filter { it.ownerId == ownerId }.sortedBy { it.seenAt }

        override suspend fun delete(
            ownerId: String,
            token: String,
        ) {
            rows.removeAll { it.ownerId == ownerId && it.token == token }
        }

        override suspend fun deleteOlderThan(cutoff: Long) {
            rows.removeAll { it.seenAt < cutoff }
        }

        override suspend fun keepNewest(
            ownerId: String,
            keep: Int,
        ) {
            val dropped = rows.filter { it.ownerId == ownerId }.sortedByDescending { it.seenAt }.drop(keep)
            rows.removeAll(dropped.toSet())
        }

        override suspend fun deleteForOwner(ownerId: String) {
            rows.removeAll { it.ownerId == ownerId }
        }
    }

    private companion object {
        const val TOKEN_LIFETIME = 24L * 60L * 60L * 1000L
        const val HOUR = 60L * 60L * 1000L
        const val DAY = 24L * HOUR
        const val MAX_PENDING = 64
        const val ROTATE_MARGIN_MILLIS = 60L * 60L * 1000L
        const val RETRY_DELAY_MILLIS = 60L * 1000L
    }
}
