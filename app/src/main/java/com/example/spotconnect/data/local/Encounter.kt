package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "encounter",
)
data class Encounter(
    @PrimaryKey(autoGenerate = true)
    val encounterId: Long = 0,
    val ownerId: String,
    val otherUserId: String,
    val time: Long,
    val areaName: String? = null,
)
