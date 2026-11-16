package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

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
 * @property id the update's own id, used as the list key and to remember a cheer.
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
 * double and the sample data below can be replaced without touching the screen.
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

/**
 * Fixed sample standings and updates, used until friends' activity can be read.
 *
 * Friends' steps cannot come from the app yet: `dailyActivity` stays on each phone and the
 * Firestore rules only let its owner read it (see docs/firestore-schema.md). Once friends can read
 * each other's daily totals, a Room-backed source replaces this one in `SocialScreen` and nothing
 * else changes.
 *
 * @param now the current time, so the updates land on today and yesterday.
 */
class SampleSocialDataSource(
    private val now: () -> Long = System::currentTimeMillis,
) : SocialDataSource {
    override fun watchStandings(
        userId: String,
        period: StandingsPeriod,
    ): Flow<List<StandingSummary>> {
        // Week and month totals are rough multiples of a day so the bars change between periods.
        val factor =
            when (period) {
                StandingsPeriod.TODAY -> 1
                StandingsPeriod.THIS_WEEK -> 6
                StandingsPeriod.THIS_MONTH -> 25
            }
        val standings =
            sampleDailySteps.map { (name, steps) ->
                StandingSummary(userId = "sample-$name", displayName = name, steps = steps * factor, isSelf = false)
            } + StandingSummary(userId = userId, displayName = null, steps = SAMPLE_OWN_STEPS * factor, isSelf = true)
        return flowOf(standings)
    }

    override fun watchFriendUpdates(userId: String): Flow<List<FriendUpdateSummary>> {
        val time = now()
        return flowOf(
            listOf(
                FriendUpdateSummary("1", "John", FriendUpdateKind.WALKED_STEPS, 6500, time - 20 * MINUTE),
                FriendUpdateSummary("2", "Eli", FriendUpdateKind.REACHED_STEP_GOAL, 10000, time - 45 * MINUTE),
                FriendUpdateSummary("3", "Joan", FriendUpdateKind.MET_SPOTS, 4, time - 90 * MINUTE),
                FriendUpdateSummary("4", "Jeff", FriendUpdateKind.WALKED_STEPS, 12000, time - DAY),
                FriendUpdateSummary("5", "Joan", FriendUpdateKind.MET_SPOTS, 1, time - DAY - 3 * HOUR),
            ),
        )
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val DAY = 24 * HOUR
        const val SAMPLE_OWN_STEPS = 5400

        // Today's steps per sample friend.
        val sampleDailySteps =
            listOf(
                "Jeff" to 12450,
                "Eli" to 10100,
                "John" to 8200,
                "Joan" to 6900,
                "Sam" to 3100,
                "Riley" to 1800,
            )
    }
}
