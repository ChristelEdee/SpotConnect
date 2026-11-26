package com.example.spotconnect

import android.app.Application
import android.util.Log
import androidx.room.Room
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
import com.example.spotconnect.data.local.PendingWriteDao
import com.example.spotconnect.data.local.SpotConnectDatabase
import com.example.spotconnect.data.local.UserRepository
import com.example.spotconnect.data.remote.BlockRemoteSource
import com.example.spotconnect.data.remote.BluetoothTokenRemoteSource
import com.example.spotconnect.data.remote.EncounterRemoteSource
import com.example.spotconnect.data.remote.FriendshipRemoteSource
import com.example.spotconnect.data.remote.ReportRemoteSource
import com.example.spotconnect.data.remote.UserRemoteSource
import com.example.spotconnect.data.remote.UsernameClaimRemoteSource
import com.example.spotconnect.data.session.FirebaseSessionProvider
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.data.sync.DataSyncer
import com.example.spotconnect.data.sync.SyncQueue
import com.example.spotconnect.data.sync.WriteQueue
import com.example.spotconnect.provider.AppServices
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.flow.map
import com.example.spotconnect.alerts.EncounterAlert
import com.example.spotconnect.alerts.EncounterAlerts
import com.example.spotconnect.alerts.EncounterNotifier

class SpotConnectApp :
    Application(),
    AppServices {
    val db: SpotConnectDatabase by lazy {
        Room
            .databaseBuilder<SpotConnectDatabase>(this, "spotconnect.db")
            .addMigrations(
                SpotConnectDatabase.MIGRATION_1_2,
                SpotConnectDatabase.MIGRATION_2_3,
                SpotConnectDatabase.MIGRATION_3_4,
                SpotConnectDatabase.MIGRATION_4_5,
            ).build()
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
        )
    }

    // The profile of the signed-in user.
    override val users: UserRepository by lazy {
        UserRepository(db.userDao(), syncQueue, remoteUsers, remoteUsernameClaims, db)
    }

    override val encounters: EncounterRepository by lazy { EncounterRepository(db.encounterDao(), syncQueue, db.blockDao()) }

    override val dailyActivity: DailyActivityRepository by lazy { DailyActivityRepository(db.dailyActivityDao()) }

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
        )
    }

    private val tokenAdvertiser: BleTokenAdvertiser by lazy {
        BleTokenAdvertiser(this) { message -> Log.w(TAG, message) }
    }

    override val encounterAlerts: EncounterAlerts by lazy {
        EncounterAlerts(
            session = session,
            notifier =
                object : EncounterNotifier {
                    override fun notify(alert: EncounterAlert, displayName: String?) {
                        Log.i(TAG, "ALERT: met ${displayName ?: alert.otherUserId}")
                    }

                    override fun cancel(otherUserId: String) {}

                    override fun cancelAll() {}
                },
            displayNameOf = { userId ->
                users.getProfile(userId)?.displayName
                    ?: remoteUsers.getUser(userId)?.also { cache.cacheProfile(it) }?.displayName
            },
        ).also { it.start() }
    }

    private val tokenScanner: BleTokenScanner by lazy {
        BleTokenScanner(this, log = { message -> Log.w(TAG, message) })
    }

    // Keeps this phone discoverable, and looking for other phones, while somebody is signed in.
    val discovery: BleDiscovery by lazy {
        BleDiscovery(
            session = session,
            advertiser = tokenAdvertiser,
            scanner = tokenScanner,
            service = ForegroundDiscoveryService(this) { message -> Log.w(TAG, message) },
            rotateToken = { userId -> tokens.rotateToken(userId) },
            deleteTokens = { userId -> tokens.deleteTokensForUser(userId) },
            resolveToken = { token -> remoteTokens.userIdForToken(token) },
            saveEncounter = { encounter ->
                encounters.saveEncounter(encounter).also { saved ->
                    if (saved) encounterAlerts.onEncounterSaved(encounter)
                }
            },
            // Sightings that could not be resolved yet are kept in Room, so going offline loses none.
            pendingSightings = db.pendingSightingDao(),
            permissionsGranted = { BlePermissions.missing(this).isEmpty() },
            // The profile switch decides whether this phone is discoverable at all.
            watchVisible = { userId -> users.watchProfile(userId).map { profile -> profile?.visible ?: true } },
            // Someone who has hidden their profile is not recorded, even if their phone was heard.
            discoverable = { userId ->
                users.getProfile(userId)?.visible ?: remoteUsers.getUser(userId)?.visible ?: true
            },
            log = { message -> Log.i(TAG, message) },
        )
    }

    private companion object {
        const val TAG = "SpotConnectApp"
    }
}