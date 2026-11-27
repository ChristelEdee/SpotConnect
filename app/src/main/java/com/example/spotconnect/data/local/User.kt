package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

// https://developer.android.com/training/data-storage/room

/**
 * One SpotConnect account, as kept on the phone.
 *
 * Matches the User entity in the data model, and the fields of the `users` Firestore document
 * once the cloud layer exists.
 *
 * @property userId the id of the user. Once the account is in the cloud this is the Firebase uid.
 * @property username the handle the user is known by. Unique across all users.
 * @property age null until the user fills in their profile.
 * @property photoUrl a public HTTPS image URL, or null when no picture is set.
 * @property bio null until the user writes one.
 * @property visible false when the user doesn't want to be discoverable by other users.
 * @property dailyStepGoal the number of steps the Home screen counts up to.
 * @property onboarded false until the user has finished the welcome pages once.
 */
@Entity(
    tableName = "user",
    // Two users can't share a username.
    indices = [Index(value = ["username"], unique = true)],
)
data class User(
    @PrimaryKey
    val userId: String,
    val username: String,
    val displayName: String,
    val age: Int? = null,
    val photoUrl: String? = null,
    val bio: String? = null,
    val visible: Boolean = true,
    val dailyStepGoal: Int = DEFAULT_DAILY_STEP_GOAL,

    // A new profile starts before the welcome pages. The column default only applies to rows that
    // already existed when the column was added, which are accounts that predate onboarding.
    @ColumnInfo(defaultValue = "0")
    val onboarded: Boolean = false,
) {
    companion object {
        const val DEFAULT_DAILY_STEP_GOAL = 10000
    }
}
