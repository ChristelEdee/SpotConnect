package com.example.spotconnect.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Where the user was when they met somebody new.
 *
 * This table is deliberately local only. It is never put on the sync queue, never written to
 * Firestore, and nothing here is ever sent anywhere: the map on Home is drawn from this phone's copy
 * alone (see `docs/nearby-spots.md`). [Encounter.areaName] is not used for it, because that field
 * travels to the cloud with the encounter.
 *
 * One spot per encounter, keyed by the encounter's id, so the 30-minute per-pair cooldown that
 * [EncounterRepository.saveEncounter] applies also limits how often a fix is taken.
 *
 * @property encounterId the encounter this fix belongs to; deleting the encounter deletes the spot.
 * @property ownerId the signed-in user who was there, so another account never reads it.
 * @property otherUserId the person they met, so blocking somebody also removes their meeting place
 *   from the map instead of leaving it behind in History's blind spot.
 * @property latitude where the phone was, in degrees.
 * @property longitude where the phone was, in degrees.
 * @property time the encounter's time, used to pick the newest spot to centre the map on.
 */
@Entity(
    tableName = "met_spot",
    indices = [Index(value = ["ownerId"])],
)
data class MetSpot(
    @PrimaryKey val encounterId: String,
    val ownerId: String,
    // Rows written before blocking reached the map have no name here; they stay visible.
    @ColumnInfo(defaultValue = "")
    val otherUserId: String,
    val latitude: Double,
    val longitude: Double,
    val time: Long,
)
