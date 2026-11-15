package com.example.spotconnect

import android.app.Application
import androidx.room.Room
import com.example.spotconnect.data.local.BlockRepository
import com.example.spotconnect.data.local.BluetoothTokenRepository
import com.example.spotconnect.data.local.EncounterRepository
import com.example.spotconnect.data.local.FriendshipRepository
import com.example.spotconnect.data.local.SpotConnectDatabase
import com.example.spotconnect.data.local.UserRepository
import com.example.spotconnect.data.session.FirebaseSessionProvider
import com.example.spotconnect.data.session.SessionProvider

class SpotConnectApp : Application() {
    val db: SpotConnectDatabase by lazy {
        Room
            .databaseBuilder<SpotConnectDatabase>(this, "spotconnect.db")
            .addMigrations(SpotConnectDatabase.MIGRATION_1_2)
            .build()
    }

    // Who is signed in, shared by everything that needs a user id.
    val session: SessionProvider by lazy { FirebaseSessionProvider() }

    // The profile of the signed-in user.
    val users: UserRepository by lazy { UserRepository(db.userDao()) }

    val encounters: EncounterRepository by lazy { EncounterRepository(db.encounterDao()) }

    val blocks: BlockRepository by lazy { BlockRepository(db.blockDao(), db.friendshipDao()) }

    val friendships: FriendshipRepository by lazy {
        FriendshipRepository(db.friendshipDao(), encounters, blocks)
    }

    val tokens: BluetoothTokenRepository by lazy { BluetoothTokenRepository(db.bluetoothTokenDao()) }
}
