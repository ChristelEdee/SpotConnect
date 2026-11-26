package com.example.spotconnect.ui.history

import com.example.spotconnect.ui.viewmodels.ProfileDetails

/**
 * One row of the History screen: who the user met, when, and whether they are friends already.
 *
 * The screen's own model: the ViewModel builds it from an [com.example.spotconnect.data.local.EncounterSummary],
 * adding the day label the heading groups on. The data layer never sees this type, which is what
 * keeps it free of UI concerns.
 *
 * @property id the encounter's id, used as the list key.
 * @property displayName the name to show, or "Someone" while the profile hasn't synced.
 * @property dateLabel the day heading this row sits under, written day-month-year.
 * @property isFriend true when the person is a friend already, which turns Add into Added.
 * @property otherUserId the person's account id, independent of the encounter's id.
 * @property profile details used by the avatar and read-only sheet, or null when not cached.
 */
data class HistoryEncounter(
    val id: String,
    val displayName: String,
    val dateLabel: String,
    val isFriend: Boolean,
    val otherUserId: String = "",
    val profile: ProfileDetails? = null,
    val isPending: Boolean = false,
)
