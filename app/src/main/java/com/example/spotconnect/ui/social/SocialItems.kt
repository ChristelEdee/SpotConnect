package com.example.spotconnect.ui.social

import com.example.spotconnect.data.local.FriendUpdateKind

/**
 * One bar of the Social standings.
 *
 * The screen's own model: the ViewModel builds it from a
 * [com.example.spotconnect.data.local.StandingSummary], so the data layer never sees UI types.
 *
 * @property userId whose bar this is, used as the key.
 * @property displayName the name under the bar, or "Someone" while the profile hasn't synced; the
 * signed-in user's own bar is labelled "You" by the layout instead.
 * @property steps the steps over the selected period.
 * @property isSelf true for the signed-in user's own bar.
 */
data class SocialStanding(
    val userId: String,
    val displayName: String,
    val steps: Int,
    val isSelf: Boolean,
    val hasActivity: Boolean = true,
)

/**
 * One friend's update in the list under the standings.
 *
 * @property id the update's stable list key.
 * @property displayName the friend's name, or "Someone" while the profile hasn't synced.
 * @property kind what happened; it decides the sentence and what [amount] means.
 * @property dateLabel the day heading this update sits under, written day-month-year.
 */
data class FriendUpdate(
    val id: String,
    val displayName: String,
    val kind: FriendUpdateKind,
    val amount: Int,
    val dateLabel: String,
)
