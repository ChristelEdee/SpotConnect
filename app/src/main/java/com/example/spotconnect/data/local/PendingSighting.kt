package com.example.spotconnect.data.local

import androidx.room.Entity

/**
 * A token this phone heard over Bluetooth but could not turn into a user yet.
 *
 * Resolving a token needs Firestore, so a sighting made offline, or before the other phone's token
 * reached the cloud, is kept here and retried. Keeping it in Room rather than in memory means it
 * survives the app being closed; it becomes an encounter at [seenAt], not at the time it resolves.
 *
 * Keyed by owner and token, so hearing the same phone again keeps the first sighting.
 *
 * @property ownerId the signed-in user who heard the token, so another account never records it.
 * @property token the Base64url token as it is stored in `tokens/{token}`.
 * @property seenAt when the token was first heard.
 */
@Entity(
    tableName = "pending_sighting",
    primaryKeys = ["ownerId", "token"],
)
data class PendingSighting(
    val ownerId: String,
    val token: String,
    val seenAt: Long,
)
