package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "encounter",
)
data class Encounter(
    // An id made on the phone, not by the database, so an encounter can be saved before the
    // server is reachable and keeps the same id once it is. It is also the Firestore document id.
    @PrimaryKey
    val encounterId: String = UUID.randomUUID().toString(),
    val ownerId: String,
    val otherUserId: String,
    val time: Long,
    val areaName: String? = null,
)
