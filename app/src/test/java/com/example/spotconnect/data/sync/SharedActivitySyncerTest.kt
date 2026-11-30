package com.example.spotconnect.data.sync

import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.SharedActivitySyncStore
import com.example.spotconnect.data.local.SharedDailyActivity
import com.example.spotconnect.data.local.sharedSummaryForDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class SharedActivitySyncerTest {
    private val window = SocialActivityWindow("2026-11-01", "2026-11-30")
    private val day = SharedDailyActivity("friend", "2026-11-30", 8000, 10000)

    @Test fun publishingWaitsUntilTheOwnersProfileIsCached() =
        runTest {
            val store = FakeStore()
            store.goal.value = null
            backgroundScope.launch { syncer(store, FakeRemote()).run("me") }
            runCurrent()
            assertTrue(store.staged.isEmpty())
            store.goal.value = 9000
            runCurrent()
            assertEquals("me" to 9000, store.staged.single())
        }

    @Test fun localDaysAndGoalChangesAreStagedAndStopWhenAccountJobEnds() =
        runTest {
            val store = FakeStore()
            val remote = FakeRemote()
            val job = backgroundScope.launch { syncer(store, remote).run("me") }
            runCurrent()
            assertEquals(10000, store.staged.last().second)
            store.goal.value = 12000
            runCurrent()
            assertEquals(12000, store.staged.last().second)
            job.cancel()
            runCurrent()
            val count = store.staged.size
            store.goal.value = 5000
            runCurrent()
            assertEquals(count, store.staged.size)
        }

    @Test fun removingOrBlockingFriendStopsListenerAndDiscardsTheirCache() =
        runTest {
            val store = FakeStore()
            val remote = FakeRemote()
            remote.values.value = Result.success(listOf(day))
            backgroundScope.launch { syncer(store, remote).run("me") }
            runCurrent()
            assertEquals(listOf(day), store.cached["me" to "friend"])
            store.friends.value = emptySet()
            runCurrent()
            assertEquals(0, remote.active)
            assertTrue(store.cached.isEmpty())
            remote.values.value = Result.success(listOf(day.copy(steps = 9999)))
            runCurrent()
            assertTrue(store.cached.isEmpty())
        }

    @Test fun offlineFailureKeepsCacheAndRetries() =
        runTest {
            val store = FakeStore()
            val remote = FakeRemote()
            remote.values.value = Result.success(listOf(day))
            backgroundScope.launch { syncer(store, remote).run("me") }
            runCurrent()
            remote.values.value = Result.failure(IOException("offline"))
            runCurrent()
            assertEquals(listOf(day), store.cached["me" to "friend"])
            remote.values.value = Result.success(listOf(day.copy(steps = 9000)))
            advanceTimeBy(30_000)
            runCurrent()
            assertEquals(9000, store.cached["me" to "friend"]!!.single().steps)
        }

    @Test fun permissionFailureClearsDownloadedData() =
        runTest {
            val store = FakeStore()
            val remote = FakeRemote()
            remote.values.value = Result.success(listOf(day))
            backgroundScope.launch { syncer(store, remote).run("me") }
            runCurrent()
            remote.values.value = Result.failure(SecurityException("revoked"))
            runCurrent()
            assertTrue(store.cached.isEmpty())
        }

    @Test fun cacheWritesRemainScopedToTheViewingAccount() =
        runTest {
            val store = FakeStore()
            val remote = FakeRemote()
            remote.values.value = Result.success(listOf(day))
            val old = backgroundScope.launch { syncer(store, remote).run("first") }
            runCurrent()
            old.cancel()
            runCurrent()
            backgroundScope.launch { syncer(store, remote).run("second") }
            runCurrent()
            assertEquals(setOf("first" to "friend", "second" to "friend"), store.cached.keys)
            assertEquals(1, remote.active)
        }

    @Test fun historicalGoalIsPreservedButTodaysGoalCanChange() {
        val today = DailyActivity("me", "2026-11-30", steps = 8000, activeMinutes = 60, peopleMet = 4)
        assertEquals(12000, sharedSummaryForDay(today, 10000, 12000, "2026-11-30").stepGoal)
        assertEquals(10000, sharedSummaryForDay(today, 10000, 12000, "2026-12-01").stepGoal)
        assertEquals(12000, sharedSummaryForDay(today, null, 12000, "2026-12-01").stepGoal)
    }

    @Test fun windowIncludesTheWeekEvenWhenItStartsInThePreviousMonth() {
        val now =
            Calendar.getInstance(TimeZone.getTimeZone("America/Toronto")).apply {
                clear()
                set(2026, Calendar.DECEMBER, 1, 12, 0)
            }
        assertEquals(SocialActivityWindow("2026-11-30", "2026-12-01"), socialActivityWindow(now))
        now.set(2026, Calendar.NOVEMBER, 30)
        assertEquals(SocialActivityWindow("2026-11-01", "2026-11-30"), socialActivityWindow(now))
    }

    private fun syncer(
        store: FakeStore,
        remote: FakeRemote,
    ) = SharedActivitySyncer(
        store,
        remote::watch,
        windows = { flowOf(window) },
        accessRevoked = { it is SecurityException },
    )

    private class FakeRemote {
        val values = MutableStateFlow(Result.success(emptyList<SharedDailyActivity>()))
        var active = 0

        fun watch(
            user: String,
            start: String,
            end: String,
        ) = flow {
            active++
            try {
                values.collect { emit(it.getOrThrow()) }
            } finally {
                active--
            }
        }
    }

    private class FakeStore : SharedActivitySyncStore {
        val goal = MutableStateFlow<Int?>(10000)
        val friends = MutableStateFlow(setOf("friend"))
        val cached = mutableMapOf<Pair<String, String>, List<SharedDailyActivity>>()
        val staged = mutableListOf<Pair<String, Int>>()

        override fun watchGoal(owner: String) = goal

        override fun watchFriends(owner: String) = friends

        override fun watchOwnDays(
            owner: String,
            start: String,
            end: String,
        ) = flowOf(listOf(DailyActivity(owner, end, steps = 100)))

        override suspend fun stageOwnDays(
            owner: String,
            days: List<DailyActivity>,
            goal: Int,
            today: String,
        ) {
            staged += owner to goal
        }

        override suspend fun retainFriends(
            owner: String,
            friends: Set<String>,
            start: String,
        ) {
            cached.keys.removeAll { it.first == owner && it.second !in friends }
        }

        override suspend fun replaceFriendDays(
            owner: String,
            friend: String,
            start: String,
            end: String,
            days: List<SharedDailyActivity>,
        ) {
            cached[owner to friend] = days
        }

        override suspend fun forgetFriend(
            owner: String,
            friend: String,
        ) {
            cached.remove(owner to friend)
        }
    }
}
