package com.example.spotconnect

import android.app.Application
import androidx.room.Room
import com.example.spotconnect.data.local.BlockRepository
import com.example.spotconnect.data.local.BluetoothTokenRepository
import com.example.spotconnect.data.local.CacheMirror
import com.example.spotconnect.data.local.EncounterRepository
import com.example.spotconnect.data.local.FriendshipRepository
import com.example.spotconnect.data.local.PendingWriteDao
import com.example.spotconnect.data.local.SpotConnectDatabase
import com.example.spotconnect.data.local.UserRepository
import com.example.spotconnect.data.remote.BlockRemoteSource
import com.example.spotconnect.data.remote.BluetoothTokenRemoteSource
import com.example.spotconnect.data.remote.EncounterRemoteSource
import com.example.spotconnect.data.remote.FriendshipRemoteSource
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

    override val encounters: EncounterRepository by lazy { EncounterRepository(db.encounterDao(), syncQueue) }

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
}
