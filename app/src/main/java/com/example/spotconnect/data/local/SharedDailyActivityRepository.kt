package com.example.spotconnect.data.local

import androidx.room.withTransaction
import com.example.spotconnect.data.remote.SharedDailyActivityDocument
import com.example.spotconnect.data.sync.SyncQueue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Storage operations used by the activity sync, independent of Android and Firebase listeners. */
interface SharedActivitySyncStore {
    fun watchOwnDays(
        owner: String,
        start: String,
        end: String,
    ): Flow<List<DailyActivity>>

    fun watchGoal(owner: String): Flow<Int?>

    fun watchFriends(owner: String): Flow<Set<String>>

    suspend fun stageOwnDays(
        owner: String,
        days: List<DailyActivity>,
        goal: Int,
        today: String,
    )

    suspend fun retainFriends(
        owner: String,
        friends: Set<String>,
        start: String,
    )

    suspend fun replaceFriendDays(
        owner: String,
        friend: String,
        start: String,
        end: String,
        days: List<SharedDailyActivity>,
    )

    suspend fun forgetFriend(
        owner: String,
        friend: String,
    )
}

/** Queues owner-written summaries atomically and keeps downloaded friend data separate per viewer. */
class SharedDailyActivityRepository(
    private val db: SpotConnectDatabase,
    private val queue: SyncQueue,
    private val friendships: FriendshipRepository,
    private val blocks: BlockRepository,
) : SharedActivitySyncStore {
    private val dao get() = db.sharedDailyActivityDao()

    fun watchBetween(
        viewer: String,
        users: List<String>,
        start: String,
        end: String,
    ) = dao.watchBetween(viewer, users, start, end)

    override fun watchOwnDays(
        owner: String,
        start: String,
        end: String,
    ) = db.dailyActivityDao().watchActivityBetween(owner, start, end)

    override fun watchGoal(owner: String) = db.userDao().watchUser(owner).map { it?.dailyStepGoal }

    override fun watchFriends(owner: String): Flow<Set<String>> =
        combine(
            friendships.watchFriends(owner),
            blocks.watchHiddenUserIds(owner),
        ) { friends, hidden ->
            friends.map { if (it.requesterId == owner) it.receiverId else it.requesterId }.toSet() - hidden
        }

    override suspend fun stageOwnDays(
        owner: String,
        days: List<DailyActivity>,
        goal: Int,
        today: String,
    ) = db.withTransaction {
        val queued = db.pendingWriteDao().forUser(SyncCollection.SOCIAL_ACTIVITY.name, owner)
        for (day in days) {
            require(day.userId == owner)
            val cached = dao.get(owner, owner, day.date)
            val summary = sharedSummaryForDay(day, cached?.stepGoal, goal, today)
            SharedDailyActivityDocument.toDocument(summary) // Validate before creating a persistent write intent.
            val row = CachedSharedDailyActivity(owner, owner, day.date, summary.steps, summary.stepGoal)
            if (row == cached) continue
            dao.save(listOf(row))
            val previous = queued.firstOrNull { it.documentId == owner && it.relatedId == day.date }?.queuedAt ?: 0
            queue.queueUpsert(
                SyncCollection.SOCIAL_ACTIVITY,
                owner,
                owner,
                day.date,
                queuedAt = maxOf(System.currentTimeMillis(), previous + 1),
            )
        }
    }

    override suspend fun retainFriends(
        owner: String,
        friends: Set<String>,
        start: String,
    ) = dao.retainFriends(owner, friends.toList(), start)

    override suspend fun replaceFriendDays(
        owner: String,
        friend: String,
        start: String,
        end: String,
        days: List<SharedDailyActivity>,
    ) = db.withTransaction {
        require(owner != friend && days.all { it.userId == friend && it.date >= start && it.date <= end })
        dao.deleteBetween(owner, friend, start, end)
        dao.save(days.map { CachedSharedDailyActivity(owner, friend, it.date, it.steps, it.stepGoal) })
    }

    override suspend fun forgetFriend(
        owner: String,
        friend: String,
    ) {
        require(owner != friend)
        dao.deleteUser(owner, friend)
    }
}

/** Goal edits change today's progress; a previously published day's goal stays historical. */
internal fun sharedSummaryForDay(
    day: DailyActivity,
    previousGoal: Int?,
    currentGoal: Int,
    today: String,
) = SharedDailyActivity(day.userId, day.date, day.steps, if (day.date == today) currentGoal else previousGoal ?: currentGoal)
