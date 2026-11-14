package com.example.spotconnect

import android.app.Application
import androidx.room.Room
import com.example.spotconnect.data.local.SpotConnectDatabase

class SpotConnectApp : Application() {
    val db: SpotConnectDatabase by lazy {
        Room
            .databaseBuilder<SpotConnectDatabase>(this, "spotconnect.db")
            .addMigrations(SpotConnectDatabase.MIGRATION_1_2)
            .build()
    }
}
