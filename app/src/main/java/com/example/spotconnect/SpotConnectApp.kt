package com.example.spotconnect

import android.app.Application
import androidx.room.Room
import com.example.spotconnect.data.local.SpotConnectDatabase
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
}
