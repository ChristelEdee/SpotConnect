package com.example.spotconnect.ui.home

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.HomeDataSource
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.HomeViewModel
import com.example.spotconnect.ui.viewmodels.startOfRecentWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = HomeViewModel(source, session) { 1234L }.also { store.put("home", it) }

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
            assertEquals(HomeSummary(12000, 4), vm.summary.value)
            source.profile("a").value = user("a", 8000)
            source.count("a").value = 7
            runCurrent()
            assertEquals(HomeSummary(8000, 7), vm.summary.value)
            assertEquals(listOf("a" to 1234L), source.queries)
        }

    @Test
    fun missingProfileUsesDefaultGoalWithoutLosingEncounters() =
        runTest(dispatcher) {
            source.count("a").value = 3
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(User.DEFAULT_DAILY_STEP_GOAL, 3), vm.summary.value)
            source.profile("a").value = user("a", 6000)
            runCurrent()
            assertEquals(HomeSummary(6000, 3), vm.summary.value)
        }

    @Test
    fun accountSwitchAndSignOutDiscardPreviousUsersNumbers() =
        runTest(dispatcher) {
            source.profile("a").value = user("a", 15000)
            source.count("a").value = 9
            val vm = viewModel()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(15000, 9), vm.summary.value)
            session.ids.value = "b"
            runCurrent()
            assertEquals(defaults, vm.summary.value)
            source.profile("a").value = user("a", 9999)
            source.count("a").value = 100
            source.profile("b").value = user("b", 5000)
            source.count("b").value = 2
            runCurrent()
            assertEquals(HomeSummary(5000, 2), vm.summary.value)
            assertEquals(1, source.activeProfiles)
            session.ids.value = null
            runCurrent()
            assertEquals(defaults, vm.summary.value)
            assertEquals(0, source.activeProfiles)
            assertEquals(0, source.activeCounts)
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
            assertEquals(defaults, vm.summary.value)
            source.profile("a").value = user("a", 7000)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.summary.collect {} }
            runCurrent()
            assertEquals(HomeSummary(7000, 0), vm.summary.value)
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
        val queries = mutableListOf<Pair<String, Long>>()
        var activeProfiles = 0
        var activeCounts = 0

        fun profile(id: String) = profiles.getOrPut(id) { MutableStateFlow(null) }

        fun count(id: String) = counts.getOrPut(id) { MutableStateFlow(0) }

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
    }
}
