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
) : HomeDataSource {
    override fun watchProfile(userId: String) = users.watchProfile(userId)

    override fun watchEncounterCountSince(
        userId: String,
        since: Long,
    ) = encounters.watchEncounterCountSince(userId, since)

    override fun watchDailyActivityBetween(
        userId: String,
        startDate: String,
        endDate: String,
    ) = dailyActivity.watchActivityBetween(userId, startDate, endDate)
}
