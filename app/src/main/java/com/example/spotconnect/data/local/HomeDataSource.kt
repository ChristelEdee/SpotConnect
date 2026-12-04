package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The cached data Home needs, kept separate from its screen and ViewModel. */
interface HomeDataSource {
    fun watchProfile(userId: String): Flow<User?>

    /**
     * Where the user met somebody, newest first, for the map.
     *
     * No default implementation: a source that forgets this would compile and quietly show an empty
     * map, which is exactly the kind of silence a privacy screen must not have.
     */
    fun watchSpots(userId: String): Flow<List<MetSpot>>

    fun watchEncounterCountSince(
        userId: String,
        since: Long,
    ): Flow<Int>

    fun watchDailyActivityBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<DailyActivity>>
}

/** Uses the same Room-backed repositories as the other screens. */
class RoomHomeDataSource(
    private val users: UserRepository,
    private val encounters: EncounterRepository,
    private val dailyActivity: DailyActivityRepository,
    private val blocks: BlockRepository,
    private val metSpots: MetSpotRepository,
) : HomeDataSource {
    override fun watchProfile(userId: String) = users.watchProfile(userId)

    override fun watchSpots(userId: String) =
        combine(
            metSpots.watchSpots(userId),
            blocks.watchHiddenUserIds(userId),
        ) { spots, hidden -> spots.filterNot { it.otherUserId in hidden } }

    override fun watchEncounterCountSince(
        userId: String,
        since: Long,
    ) = encounters.watchVisibleEncounterCountSince(userId, since, blocks.watchHiddenUserIds(userId))

    override fun watchDailyActivityBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ) = dailyActivity.watchActivityBetween(userId, startDate, endDate)
}
