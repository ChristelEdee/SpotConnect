package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A Bluetooth identifier a user's phone advertises, so other phones can recognise it.
 *
 * Matches the BluetoothToken entity in the data model, and the `tokens` Firestore document once
 * the cloud layer exists, so another user's phone can look the token up and learn which user it
 * belongs to.
 *
 * @property token the value the phone advertises. Unique, because a lookup starts from the token.
 * @property userId the user the token belongs to.
 * @property validDate when the token stops being valid, as a UTC timestamp in milliseconds.
 *   Old tokens are rotated and replaced rather than reused.
 */
@Entity(
    tableName = "bluetooth_token",
    // A user can register more than one phone, so this is indexed but not unique.
    indices = [Index(value = ["userId"])],
)
data class BluetoothToken(
    @PrimaryKey
    val token: String,
    val userId: String,
    val validDate: Long,
)
