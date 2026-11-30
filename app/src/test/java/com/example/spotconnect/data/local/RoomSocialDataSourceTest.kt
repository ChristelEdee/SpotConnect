package com.example.spotconnect.data.local

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class RoomSocialDataSourceTest {
    private fun now() =
        Calendar.getInstance(TimeZone.getTimeZone("America/Toronto")).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 30, 12, 0)
        }

    @Test fun dateRangesUseTodayMondayAndFirstOfMonth() {
        assertEquals("2026-11-30" to "2026-11-30", socialPeriodRange(StandingsPeriod.TODAY, now()))
        val sunday = now().apply { set(Calendar.DAY_OF_MONTH, 29) }
        assertEquals("2026-11-23" to "2026-11-29", socialPeriodRange(StandingsPeriod.THIS_WEEK, sunday))
        assertEquals("2026-11-01" to "2026-11-30", socialPeriodRange(StandingsPeriod.THIS_MONTH, now()))
    }

    @Test fun missingFriendActivityIsNotInventedZeroProgress() {
        val standings = realStandings("me", setOf("friend"), emptyList(), emptyList(), emptyList())
        assertFalse(standings.single { !it.isSelf }.hasActivity)
        assertTrue(standings.single { it.isSelf }.hasActivity)
    }

    @Test fun totalsIgnoreAnotherViewersCacheAndUnrelatedUsers() {
        val rows =
            listOf(
                CachedSharedDailyActivity("me", "friend", "2026-11-30", 200, 10000),
                CachedSharedDailyActivity("otherViewer", "friend", "2026-11-30", 90000, 10000),
                CachedSharedDailyActivity("me", "stranger", "2026-11-30", 90000, 10000),
            )
        val standings =
            realStandings(
                "me",
                setOf("friend"),
                emptyList(),
                rows,
                listOf(DailyActivity("me", "2026-11-30", steps = 50), DailyActivity("stranger", "2026-11-30", steps = 500)),
            )
        assertEquals(200, standings.single { !it.isSelf }.steps)
        assertEquals(50, standings.single { it.isSelf }.steps)
    }

    @Test fun updatesAreStableDailySnapshotsWithRealGoalThresholds() {
        val days =
            listOf(
                CachedSharedDailyActivity("me", "friend", "2026-11-29", 5000, 10000),
                CachedSharedDailyActivity("me", "friend", "2026-11-30", 12000, 10000),
                CachedSharedDailyActivity("me", "friend", "2026-11-28", 0, 10000),
                CachedSharedDailyActivity("otherViewer", "friend", "2026-11-30", 99999, 10000),
            )
        val profiles = listOf(User("friend", "alex", "Alex"))
        val updates = realFriendUpdates("me", setOf("friend"), profiles, days)
        assertEquals(3, updates.size)
        assertEquals(1, updates.count { it.kind == FriendUpdateKind.REACHED_STEP_GOAL })
        assertEquals(0, updates.count { it.kind == FriendUpdateKind.MET_SPOTS })
        assertEquals("Alex", updates.first().displayName)
        val changed =
            realFriendUpdates(
                "me",
                setOf("friend"),
                profiles,
                days.map {
                    if (it.date == "2026-11-30") it.copy(steps = 13000) else it
                },
            )
        assertEquals(updates.map { it.id }, changed.map { it.id })
    }

    @Test fun flowsFollowCacheUpdatesPeriodSelectionAndFriendRemoval() =
        runTest {
            val reader = FakeReader()
            val dates = MutableStateFlow(now())
            val source = RoomSocialDataSource(reader, { dates }, StandardTestDispatcher(testScheduler))
            var standings = emptyList<StandingSummary>()
            var updates = emptyList<FriendUpdateSummary>()
            backgroundScope.launch { source.watchStandings("me", StandingsPeriod.THIS_MONTH).collect { standings = it } }
            backgroundScope.launch { source.watchFriendUpdates("me").collect { updates = it } }
            runCurrent()
            assertFalse(standings.single { !it.isSelf }.hasActivity)
            reader.shared.value = listOf(CachedSharedDailyActivity("me", "friend", "2026-11-30", 12000, 10000))
            runCurrent()
            assertEquals(12000, standings.single { !it.isSelf }.steps)
            assertEquals(2, updates.size)
            reader.friends.value = emptySet()
            runCurrent()
            assertTrue(standings.all { it.isSelf })
            assertTrue(updates.isEmpty())
        }

    @Test fun sumsSaturateInsteadOfOverflowing() {
        val days =
            listOf(
                CachedSharedDailyActivity("me", "friend", "2026-11-29", Int.MAX_VALUE, 10000),
                CachedSharedDailyActivity("me", "friend", "2026-11-30", Int.MAX_VALUE, 10000),
            )
        assertEquals(Int.MAX_VALUE, realStandings("me", setOf("friend"), emptyList(), days, emptyList()).last().steps)
    }

    private class FakeReader : SocialActivityReader {
        val friends = MutableStateFlow(setOf("friend"))
        val shared = MutableStateFlow(emptyList<CachedSharedDailyActivity>())

        override fun watchFriends(owner: String) = friends

        override fun watchProfiles(ids: List<String>) = MutableStateFlow(listOf(User("friend", "alex", "Alex")))

        override fun watchOwn(
            owner: String,
            start: String,
            end: String,
        ) = MutableStateFlow(listOf(DailyActivity(owner, end, steps = 50)))

        override fun watchShared(
            owner: String,
            friends: List<String>,
            start: String,
            end: String,
        ) = shared.map { rows ->
            rows.filter { it.viewerId == owner && it.userId in friends && it.date >= start && it.date <= end }
        }
    }
}
