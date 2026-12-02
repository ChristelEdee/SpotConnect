package com.example.spotconnect.data.local

import com.example.spotconnect.provider.AppServices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Data operations needed by the profile screen, separate from its layout. */
interface ProfileDataSource {
    fun watchProfile(userId: String): Flow<User?>

    fun watchFriendNames(userId: String): Flow<List<String>>

    fun watchDailySteps(
        userId: String,
        date: String,
    ): Flow<Int>

    suspend fun save(
        userId: String,
        name: String,
        bio: String,
        photoUrl: String?,
        dailyStepGoal: Int,
    )

    suspend fun setVisibility(
        userId: String,
        visible: Boolean,
    )

    suspend fun refresh(userId: String)
}

class RoomProfileDataSource(
    private val app: AppServices,
) : ProfileDataSource {
    override suspend fun refresh(userId: String) {
        app.remoteUsers.getUser(userId)?.let { app.cache.cacheProfile(it) }
    }

    override fun watchProfile(userId: String) = app.users.watchProfile(userId)

    override fun watchDailySteps(
        userId: String,
        date: String,
    ) = app.dailyActivity.watchActivityForDay(userId, date).map { it?.steps ?: 0 }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchFriendNames(userId: String): Flow<List<String>> =
        app.friendships.watchFriends(userId).flatMapLatest { friendships ->
            val ids = friendships.map { if (it.requesterId == userId) it.receiverId else it.requesterId }.distinct()
            app.users.watchUsers(ids).map { profiles ->
                val names = profiles.associateBy { it.userId }
                ids.map { names[it]?.displayName?.ifBlank { "SpotConnect user" } ?: "SpotConnect user" }
            }
        }

    override suspend fun save(
        userId: String,
        name: String,
        bio: String,
        photoUrl: String?,
        dailyStepGoal: Int,
    ) = app.users.updateProfile(userId, name, bio, photoUrl, dailyStepGoal)

    override suspend fun setVisibility(
        userId: String,
        visible: Boolean,
    ) = app.users.setVisibility(userId, visible)
}
