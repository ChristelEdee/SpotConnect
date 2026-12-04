package com.example.spotconnect.ui.home

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.HomeDataSource
import com.example.spotconnect.data.local.MetSpot
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.HomeViewModel
import com.example.spotconnect.ui.viewmodels.lastSevenDays
import com.example.spotconnect.ui.viewmodels.startOfRecentWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val session = FakeSession()
    private val source = FakeHomeDataSource()
    private val defaults = HomeSummary(User.DEFAULT_DAILY_STEP_GOAL, 0)
    private val days =
        listOf("2026-11-10", "2026-11-11", "2026-11-12", "2026-11-13", "2026-11-14", "2026-11-15", "2026-11-16")

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() =
        HomeViewModel(
            source,
            session,
            recentWindowStart = { 1234L },
            recentDays = { days },
        ).also { store.put("home", it) }

    // Only the goal and the encounter count, so the older tests don't depend on the name or the chart.
    private fun HomeSummary.goalAndCount() = HomeSummary(stepGoal, spotsCrossedRecently)

    @Test
    fun signedOutUsesDefaultsWithoutQueryingAnAccount() =
        runTest(dispatcher) {
            session.ids.value = null
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(defaults, vm.summary.value)
            assertTrue(source.queries.isEmpty())
            assertEquals(0, source.activeProfiles)
        }

    @Test
    fun followsGoalAndEncounterChangesFromCache() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 12000)
            source.count("a").value = 4
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(12000, 4), vm.summary.value.goalAndCount())
            source.profile("a").value = user("a", 8000)
            source.count("a").value = 7
            runCurrent()
            assertEquals(HomeSummary(8000, 7), vm.summary.value.goalAndCount())
            assertEquals(listOf("a" to 1234L), source.queries)
        }

    @Test
    fun missingProfileUsesDefaultGoalWithoutLosingEncounters() =
        runTest(dispatcher) {
            source.count("a").value = 3
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(User.DEFAULT_DAILY_STEP_GOAL, 3), vm.summary.value.goalAndCount())
            source.profile("a").value = user("a", 6000)
            runCurrent()
            assertEquals(HomeSummary(6000, 3), vm.summary.value.goalAndCount())
        }

    @Test
    fun accountSwitchAndSignOutDiscardPreviousUsersNumbers() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 15000)
            source.count("a").value = 9
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(15000, 9), vm.summary.value.goalAndCount())
            session.ids.value = "b"
            runCurrent()
            assertEquals(defaults, vm.summary.value.goalAndCount())
            source.profile("a").value = user("a", 9999)
            source.count("a").value = 100
            source.profile("b").value = user("b", 5000)
            source.count("b").value = 2
            runCurrent()
            assertEquals(HomeSummary(5000, 2), vm.summary.value.goalAndCount())
            assertEquals(1, source.activeProfiles)
            session.ids.value = null
            runCurrent()
            assertEquals(defaults, vm.summary.value)
            assertEquals(0, source.activeProfiles)
            assertEquals(0, source.activeCounts)
            assertEquals(0, source.activeActivities)
        }

    @Test
    fun stopsObservingAfterLeavingAndReadsFreshCacheOnReturn() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 9000)
            val vm = viewModel()
            assertEquals(0, source.activeProfiles)
            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(1, source.activeProfiles)
            collector.cancel()
            advanceTimeBy(4999)
            runCurrent()
            assertEquals(1, source.activeProfiles)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(0, source.activeProfiles)
            assertEquals(0, source.activeCounts)
            assertEquals(0, source.activeActivities)
            assertEquals(defaults, vm.summary.value)
            source.profile("a").value = user("a", 7000)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(7000, 0), vm.summary.value.goalAndCount())
        }

    @Test
    fun showsTheProfileDisplayName() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 10000).copy(displayName = "Jane Doe")
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals("Jane Doe", vm.summary.value.displayName)
        }

    @Test
    fun blankDisplayNameFallsBackToNoName() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 10000).copy(displayName = "   ")
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertNull(vm.summary.value.displayName)
        }

    @Test
    fun weeklyStepsFillMissingDaysWithZeroInDateOrder() =
        runTest(dispatcher) {
            source.activity("a").value =
                listOf(
                    DailyActivity(userId = "a", date = days[6], steps = 8000),
                    DailyActivity(userId = "a", date = days[0], steps = 500),
                    DailyActivity(userId = "a", date = days[3], steps = 4200),
                )
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(listOf(500, 0, 0, 4200, 0, 0, 8000), vm.summary.value.weeklySteps)
            assertEquals(listOf(Triple("a", days.first(), days.last())), source.activityQueries)
        }

    @Test
    fun recentWindowStartsAtMidnightSixDaysAgoAcrossDaylightSaving() {
        val zone = TimeZone.getTimeZone("America/Toronto")
        val now =
            Calendar.getInstance(zone).apply {
                clear()
                set(2026, Calendar.MARCH, 10, 15, 30)
            }
        val originalTime = now.timeInMillis
        val expected =
            Calendar.getInstance(zone).apply {
                clear()
                set(2026, Calendar.MARCH, 4, 0, 0)
            }
        assertEquals(expected.timeInMillis, startOfRecentWindow(now))
        assertEquals(originalTime, now.timeInMillis)
    }

    @Test
    fun recentWindowCrossesYearBoundary() {
        val now =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2026, Calendar.JANUARY, 3, 23, 59)
            }
        val expected =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2025, Calendar.DECEMBER, 28, 0, 0)
            }
        assertEquals(expected.timeInMillis, startOfRecentWindow(now))
    }

    @Test
    fun lastSevenDaysEndsTodayAndCrossesYearBoundary() {
        val now =
            Calendar.getInstance().apply {
                clear()
                set(2026, Calendar.JANUARY, 3, 23, 59)
            }
        val originalTime = now.timeInMillis
        assertEquals(
            listOf("2025-12-28", "2025-12-29", "2025-12-30", "2025-12-31", "2026-01-01", "2026-01-02", "2026-01-03"),
            lastSevenDays(now),
        )
        assertEquals(originalTime, now.timeInMillis)
    }

    private fun user(
        id: String,
        goal: Int,
    ) = User(id, id, id, dailyStepGoal = goal)

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("a")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeHomeDataSource : HomeDataSource {
        private val profiles = mutableMapOf<String, MutableStateFlow<User?>>()
        private val counts = mutableMapOf<String, MutableStateFlow<Int>>()
        private val activities = mutableMapOf<String, MutableStateFlow<List<DailyActivity>>>()
        val queries = mutableListOf<Pair<String, Long>>()
        val activityQueries = mutableListOf<Triple<String, String, String>>()
        var activeProfiles = 0
        var activeCounts = 0
        var activeActivities = 0

        fun profile(id: String) = profiles.getOrPut(id) { MutableStateFlow(null) }

        fun count(id: String) = counts.getOrPut(id) { MutableStateFlow(0) }

        fun activity(id: String) = activities.getOrPut(id) { MutableStateFlow(emptyList()) }

        override fun watchSpots(userId: String): Flow<List<MetSpot>> = flowOf(emptyList())

        override fun watchProfile(userId: String): Flow<User?> =
            flow {
                activeProfiles++
                try {
                    emitAll(profile(userId))
                } finally {
                    activeProfiles--
                }
            }

        override fun watchEncounterCountSince(
            userId: String,
            since: Long,
        ): Flow<Int> =
            flow {
                queries += userId to since
                activeCounts++
                try {
                    emitAll(count(userId))
                } finally {
                    activeCounts--
                }
            }

        override fun watchDailyActivityBetween(
            userId: String,
            startDate: String,
            endDate: String,
        ): Flow<List<DailyActivity>> =
            flow {
                activityQueries += Triple(userId, startDate, endDate)
                activeActivities++
                try {
                    emitAll(activity(userId))
                } finally {
                    activeActivities--
                }
            }
    }
}
