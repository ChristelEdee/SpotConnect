package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

/** The cached data Home needs, kept separate from its screen and ViewModel. */
interface HomeDataSource {
    fun watchProfile(userId: String): Flow<User?>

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
) : HomeDataSource {
    override fun watchProfile(userId: String) = users.watchProfile(userId)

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
