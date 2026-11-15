package com.example.spotconnect.data.local

import kotlinx.coroutines.flow.Flow

/** The cached data Home needs, kept separate from its screen and ViewModel. */
interface HomeDataSource {
    fun watchProfile(userId: String): Flow<User?>

    fun watchEncounterCountSince(
        userId: String,
        since: Long,
    ): Flow<Int>
}

/** Uses the same Room-backed repositories as the other screens. */
class RoomHomeDataSource(
    private val users: UserRepository,
    private val encounters: EncounterRepository,
) : HomeDataSource {
    override fun watchProfile(userId: String) = users.watchProfile(userId)

    override fun watchEncounterCountSince(
        userId: String,
        since: Long,
    ) = encounters.watchEncounterCountSince(userId, since)
}
