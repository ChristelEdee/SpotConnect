package com.example.spotconnect

import android.app.Application
import android.util.Log
import androidx.room.Room
import com.example.spotconnect.alerts.AndroidEncounterNotifier
import com.example.spotconnect.alerts.EncounterAlerts
import com.example.spotconnect.ble.BleDiscovery
import com.example.spotconnect.ble.BlePermissions
import com.example.spotconnect.ble.BleTokenAdvertiser
import com.example.spotconnect.ble.BleTokenScanner
import com.example.spotconnect.ble.ForegroundDiscoveryService
import com.example.spotconnect.data.local.BlockRepository
import com.example.spotconnect.data.local.BluetoothTokenRepository
import com.example.spotconnect.data.local.CacheMirror
import com.example.spotconnect.data.local.DailyActivityRepository
import com.example.spotconnect.data.local.EncounterRepository
import com.example.spotconnect.data.local.FriendshipRepository
import com.example.spotconnect.data.local.MetSpotRepository
import com.example.spotconnect.data.local.NotificationRepository
import com.example.spotconnect.data.local.PendingWriteDao
import com.example.spotconnect.data.local.SharedDailyActivityRepository
import com.example.spotconnect.data.local.SpotConnectDatabase
import com.example.spotconnect.data.local.SpotLocationDatabase
import com.example.spotconnect.data.local.UserRepository
import com.example.spotconnect.data.remote.BlockRemoteSource
import com.example.spotconnect.data.remote.BluetoothTokenRemoteSource
import com.example.spotconnect.data.remote.EncounterRemoteSource
import com.example.spotconnect.data.remote.FriendshipRemoteSource
import com.example.spotconnect.data.remote.ReportRemoteSource
import com.example.spotconnect.data.remote.SharedDailyActivityRemoteSource
import com.example.spotconnect.data.remote.UserRemoteSource
import com.example.spotconnect.data.remote.UsernameClaimRemoteSource
import com.example.spotconnect.data.session.FirebaseSessionProvider
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.data.sync.DataSyncer
import com.example.spotconnect.data.sync.SharedActivitySyncer
import com.example.spotconnect.data.sync.SyncQueue
import com.example.spotconnect.data.sync.WriteQueue
import com.example.spotconnect.location.AndroidSpotLocator
import com.example.spotconnect.location.MapTiles
import com.example.spotconnect.location.SpotLocator
import com.example.spotconnect.provider.AppServices
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SpotConnectApp :
    Application(),
    AppServices {
    override fun onCreate() {
        super.onCreate()
        // osmdroid's User-Agent and tile cache are process-wide: settle them once, before any map.
        MapTiles.configure(this)
        // Spots expire after a day. A new spot trims the table when it is written; this covers a
        // phone that is not meeting anybody, which would otherwise keep its last meeting place.
        appScope.launch {
            runCatching { metSpots.prune() }
                .onFailure { error -> Log.w(TAG, "could not prune old spots", error) }
        }
    }

    val db: SpotConnectDatabase by lazy {
        Room
            .databaseBuilder<SpotConnectDatabase>(this, "spotconnect.db")
            .addMigrations(
                SpotConnectDatabase.MIGRATION_1_2,
                SpotConnectDatabase.MIGRATION_2_3,
                SpotConnectDatabase.MIGRATION_3_4,
                SpotConnectDatabase.MIGRATION_4_5,
                SpotConnectDatabase.MIGRATION_5_6,
                SpotConnectDatabase.MIGRATION_6_7,
                SpotConnectDatabase.MIGRATION_7_8,
                SpotConnectDatabase.MIGRATION_8_9,
                // The spots move to their own file, which no backup includes.
                SpotConnectDatabase.migration9To10(
                    getDatabasePath(SpotLocationDatabase.NAME),
                ),
            ).build()
    }

    /**
     * Where the user met people, and the fixes of sightings still waiting to resolve.
     *
     * Kept in its own database because Auto Backup and device transfer exclude that file (see
     * `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`), so location never leaves
     * the phone through a backup.
     */
    val spotsDb: SpotLocationDatabase by lazy {
        Room.databaseBuilder<SpotLocationDatabase>(this, SpotLocationDatabase.NAME).build()
    }

    // Who is signed in, shared by everything that needs a user id.
    override val session: SessionProvider by lazy { FirebaseSessionProvider() }

    // The shared backend. Room stays the cache; these sources are the only code that talks to it.
    val firestore: FirebaseFirestore by lazy { Firebase.firestore }

    override val remoteUsers: UserRemoteSource by lazy { UserRemoteSource(firestore) }

    val remoteEncounters: EncounterRemoteSource by lazy { EncounterRemoteSource(firestore) }

    val remoteFriendships: FriendshipRemoteSource by lazy { FriendshipRemoteSource(firestore) }

    val remoteBlocks: BlockRemoteSource by lazy { BlockRemoteSource(firestore) }

    val remoteTokens: BluetoothTokenRemoteSource by lazy { BluetoothTokenRemoteSource(firestore) }
    val remoteSharedActivity: SharedDailyActivityRemoteSource by lazy { SharedDailyActivityRemoteSource(firestore) }

    override val reports: ReportRemoteSource by lazy { ReportRemoteSource(firestore) }

    val remoteUsernameClaims: UsernameClaimRemoteSource by lazy { UsernameClaimRemoteSource(firestore) }

    // The local changes waiting to reach the cloud.
    val pendingWrites: PendingWriteDao by lazy { db.pendingWriteDao() }

    val syncQueue: SyncQueue by lazy { SyncQueue(pendingWrites) }

    // Writes cloud snapshots into Room.
    override val cache: CacheMirror by lazy { CacheMirror(db, pendingWrites) }

    // Sends the queued local changes to Firestore.
    val writeQueue: WriteQueue by lazy {
        WriteQueue(
            pendingWriteDao = pendingWrites,
            userDao = db.userDao(),
            encounterDao = db.encounterDao(),
            friendshipDao = db.friendshipDao(),
            blockDao = db.blockDao(),
            tokenDao = db.bluetoothTokenDao(),
            remoteUsers = remoteUsers,
            remoteEncounters = remoteEncounters,
            remoteFriendships = remoteFriendships,
            remoteBlocks = remoteBlocks,
            remoteTokens = remoteTokens,
            sharedActivityDao = db.sharedDailyActivityDao(),
            remoteSharedActivity = remoteSharedActivity,
        )
    }

    // The profile of the signed-in user.
    override val users: UserRepository by lazy {
        UserRepository(db.userDao(), syncQueue, remoteUsers, remoteUsernameClaims, db)
    }

    override val encounters: EncounterRepository by lazy {
        EncounterRepository(
            encounterDao = db.encounterDao(),
            syncQueue = syncQueue,
            blockDao = db.blockDao(),
            // A spot is only ever a local row, so it goes when its encounter goes.
            deleteSpot = { encounterId, ownerId -> metSpots.deleteForEncounter(encounterId, ownerId) },
        )
    }

    // Where the user met somebody, kept in Room on this phone and never queued for Firestore.
    override val metSpots: MetSpotRepository by lazy { MetSpotRepository(spotsDb.metSpotDao()) }

    override val spotLocator: SpotLocator by lazy { AndroidSpotLocator(this) }

    // Finishing an encounter must not wait on the radio, so the fix and the write happen here rather
    // than in the Bluetooth callback.
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val dailyActivity: DailyActivityRepository by lazy { DailyActivityRepository(db.dailyActivityDao()) }

    override val sharedActivity: SharedDailyActivityRepository by lazy {
        SharedDailyActivityRepository(db, syncQueue, friendships, blocks)
    }

    override val blocks: BlockRepository by lazy { BlockRepository(db.blockDao(), db.friendshipDao(), syncQueue) }

    override val friendships: FriendshipRepository by lazy {
        FriendshipRepository(db.friendshipDao(), encounters, blocks, syncQueue)
    }

    override val tokens: BluetoothTokenRepository by lazy { BluetoothTokenRepository(db.bluetoothTokenDao(), syncQueue) }

    // Follows the signed-in user: fills the cache, and sends what they changed.
    override val sync: DataSyncer by lazy {
        DataSyncer(
            session = session,
            cache = cache,
            userDao = db.userDao(),
            users = remoteUsers,
            encounters = remoteEncounters,
            friendships = remoteFriendships,
            blocks = remoteBlocks,
            tokens = remoteTokens,
            writeQueue = writeQueue,
            sharedActivity =
                SharedActivitySyncer(
                    store = sharedActivity,
                    watchRemote = remoteSharedActivity::watchBetween,
                    onError = { userId, error -> Log.w(TAG, "Activity sync for $userId failed", error) },
                ),
        )
    }

    private val tokenAdvertiser: BleTokenAdvertiser by lazy {
        BleTokenAdvertiser(this) { message -> Log.w(TAG, message) }
    }

    override val encounterAlerts: EncounterAlerts by lazy {
        EncounterAlerts(
            session = session,
            notifier = AndroidEncounterNotifier(this),
            profileOf = { userId ->
                users.getProfile(userId) ?: remoteUsers.getUser(userId)?.also { cache.cacheProfile(it) }
            },
        ).also { it.start() }
    }

    private val tokenScanner: BleTokenScanner by lazy {
        BleTokenScanner(this, log = { message -> Log.w(TAG, message) })
    }

    // Keeps this phone discoverable, and looking for other phones, while somebody is signed in.
    override val discovery: BleDiscovery by lazy {
        BleDiscovery(
            session = session,
            advertiser = tokenAdvertiser,
            scanner = tokenScanner,
            service = ForegroundDiscoveryService(this) { message -> Log.w(TAG, message) },
            rotateToken = { userId -> tokens.rotateToken(userId) },
            deleteTokens = { userId -> tokens.deleteTokensForUser(userId) },
            resolveToken = { token -> remoteTokens.userIdForToken(token) },
            saveEncounter = { encounter, spottedAt ->
                val saved =
                    encounters.saveEncounter(encounter).also { result ->
                        if (result) encounterAlerts.onEncounterSaved(encounter)
                    }
                // Only a saved encounter gets a fix, so the cooldown keeps this to one per person per
                // half hour, and a blocked pair never produces a pin. A missing permission or no fix
                // simply means no spot, never a guessed one.
                if (saved) {
                    appScope.launch {
                        val fix = spottedAt ?: spotLocator.currentLocation()
                        runCatching { metSpots.recordSpot(encounter, fix) }
                            .onFailure { error -> Log.w(TAG, "could not record the spot for an encounter", error) }
                    }
                }
                saved
            },
            // Sightings that could not be resolved yet are kept in Room, so going offline loses none.
            // The fix is taken while the phone is still where the token was heard, and travels with
            // a sighting that has to be retried later.
            locate = { spotLocator.currentLocation() },
            pendingSightings = spotsDb.pendingSightingDao(),
            permissionsGranted = { BlePermissions.missingForDiscovery(this).isEmpty() },
            // The profile switch decides whether this phone is discoverable at all.
            watchVisible = { userId -> users.watchProfile(userId).map { profile -> profile?.visible ?: true } },
            // Someone who has hidden their profile is not recorded, even if their phone was heard.
            discoverable = { userId ->
                users.getProfile(userId)?.visible ?: remoteUsers.getUser(userId)?.visible ?: true
            },
            log = { message -> Log.i(TAG, message) },
        )
    }

    override val notifications: NotificationRepository by lazy {
        NotificationRepository(db.encounterDao(), db.friendshipDao(), db.dismissedNotificationDao())
    }

    private companion object {
        const val TAG = "SpotConnectApp"
    }
}
