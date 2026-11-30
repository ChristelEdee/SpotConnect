package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

/** The stretch of time the Social standings add steps up over. */
enum class StandingsPeriod { TODAY, THIS_WEEK, THIS_MONTH }

/**
 * One person in the Social standings: the signed-in user or one of their friends.
 *
 * @property userId whose steps these are, used as the key.
 * @property displayName the name to show, or null while the profile hasn't synced.
 * @property steps the steps counted over the period that was asked for.
 * @property isSelf true for the signed-in user's own row.
 */
data class StandingSummary(
    val userId: String,
    val displayName: String?,
    val steps: Int,
    val isSelf: Boolean,
    val hasActivity: Boolean = true,
)

/** What a friend did that is worth showing on the Social screen. */
enum class FriendUpdateKind {
    /** [FriendUpdateSummary.amount] is the steps walked. */
    WALKED_STEPS,

    /** The friend reached their daily step goal; [FriendUpdateSummary.amount] is that goal. */
    REACHED_STEP_GOAL,

    /** [FriendUpdateSummary.amount] is how many new Spots they met. */
    MET_SPOTS,
}

/**
 * One friend's update, as the data layer describes it.
 *
 * @property id the update's own id, used as the stable list key.
 * @property displayName the friend's name, or null while their profile hasn't synced.
 * @property kind what happened; it decides what [amount] means.
 * @property time when it happened, used for the day heading.
 */
data class FriendUpdateSummary(
    val id: String,
    val displayName: String?,
    val kind: FriendUpdateKind,
    val amount: Int,
    val time: Long,
)

/**
 * What the Social screen shows: the standings and the friends' updates.
 *
 * The screen depends on this rather than on repositories, so its ViewModel can be driven by a test
 * double without opening a database or Firebase connection.
 */
interface SocialDataSource {
    /** [userId] and their friends with their steps over [period], in any order. */
    fun watchStandings(
        userId: String,
        period: StandingsPeriod,
    ): Flow<List<StandingSummary>>

    /** The updates from [userId]'s friends, newest first. */
    fun watchFriendUpdates(userId: String): Flow<List<FriendUpdateSummary>>
}
