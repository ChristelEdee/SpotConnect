package com.example.spotconnect.ble

import com.example.spotconnect.data.local.BluetoothToken
import com.example.spotconnect.data.local.Encounter
import com.example.spotconnect.data.local.PendingSighting
import com.example.spotconnect.data.local.PendingSightingDao
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.location.SpotLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps this phone discoverable, and looking for other phones, for exactly as long as somebody is
 * signed in and their profile is visible.
 *
 * Signing in starts advertising this user's token and scanning for other people's; signing out
 * stops both and deletes the tokens that were published for that user, so a phone that is logged
 * out neither broadcasts nor listens. Turning the profile's visibility switch off stops discovery
 * the same way, and turning it back on starts it again, because [watchVisible] is collected next to
 * the signed-in user. Nothing here is driven by a screen, so it keeps running in the background and
 * with the screen off, kept alive by [TokenForegroundService].
 *
 * A sighting is only ever a token: the user behind it comes from [resolveToken], a user who has
 * hidden their profile is not recorded at all, and the encounter is stored through [saveEncounter],
 * which applies the per-pair cooldown and skips blocked pairs. A token that cannot be resolved yet,
 * offline for example, is kept in [pendingSightings] and retried, so it still becomes an encounter
 * at the time it was heard, even after the app was closed in between. The fix taken at hearing time
 * is kept with it, so a sighting retried in another place still pins the meeting where it happened.
 *
 * The class has no Android dependency so the whole lifecycle can be unit tested; the platform
 * pieces are behind [TokenAdvertiser], [TokenScanner] and [DiscoveryService].
 */
class BleDiscovery(
    private val session: SessionProvider,
    private val advertiser: TokenAdvertiser,
    private val scanner: TokenScanner,
    private val service: DiscoveryService,
    private val rotateToken: suspend (userId: String) -> BluetoothToken,
    private val deleteTokens: suspend (userId: String) -> Unit,
    private val resolveToken: suspend (token: String) -> String?,
    // The second argument is the fix taken when the token was heard, for a sighting that had to be
    // retried; null when the encounter is being saved right away.
    private val saveEncounter: suspend (Encounter, SpotLocation?) -> Boolean,
    private val locate: suspend () -> SpotLocation? = { null },
    private val pendingSightings: PendingSightingDao,
    private val permissionsGranted: () -> Boolean,
    private val watchVisible: (userId: String) -> Flow<Boolean> = { flowOf(true) },
    private val discoverable: suspend (userId: String) -> Boolean = { true },
    private val log: (String) -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val lock = Mutex()

    private var collector: Job? = null
    private var rotation: Job? = null
    private var retries: Job? = null

    private var activeUserId: String? = null
    private var currentToken: BluetoothToken? = null

    // Tokens already resolved, so a phone seen every few seconds costs one lookup, not one per packet.
    private val resolved = HashMap<String, Resolution>()
    private val inFlight = HashSet<String>()

    /** The token this phone is advertising right now, or null when discovery is stopped. */
    @Volatile
    var advertisedToken: String? = null
        private set

    /** Whether this phone is currently advertising, scanning and holding its service open. */
    @Volatile
    var isRunning: Boolean = false
        private set

    /** Follows the signed-in user and their visibility, and starts or stops discovery with them. */
    fun start() {
        if (collector?.isActive == true) return
        collector =
            scope.launch {
                session.userIdFlow.collectLatest { userId ->
                    if (userId == null) {
                        apply(userId, visible = true)
                        return@collectLatest
                    }
                    // The profile switch drives discovery for as long as this user is signed in.
                    watchVisible(userId).collectLatest { visible -> apply(userId, visible) }
                }
            }
    }

    /**
     * Applies the current session again without waiting for the next sign-in, for example after
     * the user grants a Bluetooth permission by hand, turns the profile back on, or the service is
     * recreated after a process death.
     */
    fun recheckPermissions() {
        scope.launch {
            val userId = session.currentUserId ?: return@launch
            apply(userId, watchVisible(userId).first())
        }
    }

    /** Stops discovery and the session observer. */
    fun stop() {
        collector?.cancel()
        collector = null
        scope.launch {
            lock.withLock {
                stopDiscovery()
                activeUserId = null
            }
        }
    }

    private suspend fun apply(
        userId: String?,
        visible: Boolean,
    ): Unit =
        lock.withLock {
            val previous = activeUserId
            // Nothing to do when the same user is still signed in and the wanted state is the
            // state discovery is already in.
            if (userId == previous && (userId == null || isRunning == visible)) return@withLock

            stopDiscovery()
            activeUserId = userId

            // Somebody else, or nobody, is signed in now: what the previous user heard stays theirs,
            // so it is deleted rather than resolved under another account.
            if (previous != null && previous != userId) {
                runCatching { pendingSightings.deleteForOwner(previous) }
            }

            if (userId == null) {
                // A phone that is logged out must stop broadcasting, so its tokens go too.
                previous?.let { signedOutUser -> runCatching { deleteTokens(signedOutUser) } }
                return@withLock
            }

            if (!visible) {
                log("the profile is hidden, so discovery stays off")
                return@withLock
            }

            if (!permissionsGranted()) {
                log("signed in, but the Bluetooth permissions are not granted yet")
                return@withLock
            }

            val token = runCatching { rotateToken(userId) }.getOrNull()
            if (token == null) {
                log("could not issue a token for the signed-in user")
                return@withLock
            }
            val bytes = SpotAdvertisements.decode(token.token)
            if (bytes == null) {
                log("the stored token is not a valid Base64url value")
                return@withLock
            }

            currentToken = token
            advertisedToken = token.token

            // Set before the service starts: its restart path checks this to avoid starting twice.
            isRunning = true
            advertiser.start(bytes)
            scanner.start { scanned -> scope.launch { onSighting(scanned) } }
            service.start()

            rotation = scope.launch { rotateBeforeExpiry() }
            retries = scope.launch { retryPending() }
        }

    private fun stopDiscovery() {
        rotation?.cancel()
        rotation = null
        retries?.cancel()
        retries = null

        // Only touch the platform when something was actually started, so a sign-out does not
        // stop a service that was never running.
        if (isRunning) {
            advertiser.stop()
            scanner.stop()
            service.stop()
        }

        isRunning = false
        currentToken = null
        advertisedToken = null
        synchronized(resolved) { resolved.clear() }
        synchronized(inFlight) { inFlight.clear() }
    }

    /** Keeps a live token advertised: the cloud stops resolving one at [BluetoothToken.validDate]. */
    private suspend fun rotateBeforeExpiry() {
        while (true) {
            delay(ROTATE_CHECK_MILLIS)
            val token = currentToken ?: continue
            if (token.validDate - clock() > ROTATE_MARGIN_MILLIS) continue

            val userId = activeUserId ?: continue
            lock.withLock {
                // Another sign-in, sign-out or visibility change may have happened meanwhile.
                if (activeUserId != userId || currentToken?.token != token.token) return@withLock

                val fresh = runCatching { rotateToken(userId) }.getOrNull() ?: return@withLock
                val bytes = SpotAdvertisements.decode(fresh.token) ?: return@withLock

                currentToken = fresh
                advertisedToken = fresh.token
                // Advertising the new token in place: no need to touch scanning or the service.
                advertiser.start(bytes)
            }
        }
    }

    private suspend fun onSighting(bytes: ByteArray) {
        val owner = activeUserId ?: return
        if (!SpotAdvertisements.fitsScanResponse(bytes.size)) return
        if (bytes.size != SpotAdvertisements.TOKEN_BYTES) return

        val token = SpotAdvertisements.encode(bytes)
        if (token == advertisedToken) return

        val now = clock()
        val cached = synchronized(resolved) { resolved[token] }
        if (cached != null && cached.validUntil > now) {
            val other = cached.userId
            if (cached.isDiscoverable && other != null) recordEncounter(owner, other, now)
            return
        }
        synchronized(resolved) { resolved.remove(token) }

        // One lookup per token at a time: a phone advertises many times a second.
        synchronized(inFlight) {
            if (!inFlight.add(token)) return
        }
        try {
            val other = runCatching { resolveToken(token) }.getOrNull()
            if (other == null) {
                synchronized(resolved) {
                    resolved[token] = Resolution(userId = null, validUntil = now + UNKNOWN_TOKEN_MILLIS, isDiscoverable = false)
                }
                // Offline, or a token that has not reached the cloud yet: keep it and try again.
                keepForRetry(owner, token, now)
                return
            }

            // A user who has hidden their profile is not recorded, even if their phone was heard
            // before the switch was turned off.
            val isDiscoverable = runCatching { discoverable(other) }.getOrDefault(true)
            synchronized(resolved) {
                resolved[token] = Resolution(userId = other, validUntil = now + KNOWN_TOKEN_MILLIS, isDiscoverable = isDiscoverable)
            }
            if (isDiscoverable) recordEncounter(owner, other, now)
        } finally {
            synchronized(inFlight) { inFlight.remove(token) }
        }
    }

    /**
     * Retries the sightings that could not be resolved, for as long as their token can still resolve.
     *
     * The sightings live in Room, so this also picks up the ones heard before the app was closed. A
     * sighting stays queued until its token resolves or it is too old; a lookup that fails again
     * leaves it where it is.
     */
    private suspend fun retryPending() {
        while (true) {
            delay(RETRY_MILLIS)
            val owner = activeUserId ?: continue
            val batch =
                runCatching {
                    pendingSightings.deleteOlderThan(clock() - PENDING_LIFETIME_MILLIS)
                    pendingSightings.allForOwner(owner)
                }.getOrDefault(emptyList())

            for (sighting in batch) {
                val other = runCatching { resolveToken(sighting.token) }.getOrNull() ?: continue

                val isDiscoverable = runCatching { discoverable(other) }.getOrDefault(true)
                synchronized(resolved) {
                    resolved[sighting.token] =
                        Resolution(
                            userId = other,
                            validUntil = clock() + KNOWN_TOKEN_MILLIS,
                            isDiscoverable = isDiscoverable,
                        )
                }
                if (isDiscoverable) recordEncounter(owner, other, sighting.seenAt, sighting.spottedAt())
                runCatching { pendingSightings.delete(owner, sighting.token) }
            }
        }
    }

    private suspend fun recordEncounter(
        ownerId: String,
        otherUserId: String,
        seenAt: Long,
        spottedAt: SpotLocation? = null,
    ) {
        if (otherUserId == ownerId) return
        // A false result means the pair already met inside the cooldown, which is expected.
        runCatching {
            saveEncounter(Encounter(ownerId = ownerId, otherUserId = otherUserId, time = seenAt), spottedAt)
        }.onFailure { error -> log("could not save an encounter: ${error.javaClass.simpleName}") }
    }

    private suspend fun keepForRetry(
        ownerId: String,
        token: String,
        seenAt: Long,
    ) {
        // The fix is taken now, while the phone is still where the token was heard: a sighting
        // retried from another place must not pin that place.
        val fix = runCatching { locate() }.getOrNull()
        runCatching {
            pendingSightings.save(
                PendingSighting(
                    ownerId = ownerId,
                    token = token,
                    seenAt = seenAt,
                    latitude = fix?.latitude,
                    longitude = fix?.longitude,
                ),
            )
            pendingSightings.keepNewest(ownerId, MAX_PENDING)
        }.onFailure { error -> log("could not keep a sighting to retry: ${error.javaClass.simpleName}") }
    }

    /** The fix stored with a sighting, when one was taken, as a point on the map. */
    private fun PendingSighting.spottedAt(): SpotLocation? {
        val latitude = latitude ?: return null
        val longitude = longitude ?: return null
        return SpotLocation(latitude, longitude)
    }

    /** A token already looked up, and whether the user behind it may still be recorded. */
    private data class Resolution(
        val userId: String?,
        val validUntil: Long,
        val isDiscoverable: Boolean,
    )

    private companion object {
        /** How often a token close to expiry is checked, so a long session keeps advertising. */
        const val ROTATE_CHECK_MILLIS = 15 * 60 * 1000L

        /** Rotate once a token has less than this left, instead of waiting for it to lapse. */
        const val ROTATE_MARGIN_MILLIS = 60 * 60 * 1000L

        const val RETRY_MILLIS = 12 * 1000L

        /**
         * A sighting older than this can't resolve any more: tokens are valid for a day and the
         * other phone replaces its token by then, so it is dropped.
         */
        const val PENDING_LIFETIME_MILLIS = 24 * 60 * 60 * 1000L
        const val MAX_PENDING = 64

        const val KNOWN_TOKEN_MILLIS = 10 * 60 * 1000L

        /** Short, so a token published moments later is picked up by the next sighting. */
        const val UNKNOWN_TOKEN_MILLIS = 2 * 60 * 1000L
    }
}
