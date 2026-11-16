package com.example.spotconnect.ui.social

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.FriendUpdateKind
import com.example.spotconnect.data.local.FriendUpdateSummary
import com.example.spotconnect.data.local.SampleSocialDataSource
import com.example.spotconnect.data.local.SocialDataSource
import com.example.spotconnect.data.local.StandingSummary
import com.example.spotconnect.data.local.StandingsPeriod
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.SocialViewModel
import com.example.spotconnect.ui.viewmodels.dayLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The Social ViewModel against a fake data source and a fake session, the same way the History
 * ViewModel is tested: nothing here needs Room, Firebase or a device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val session = FakeSession()
    private val source = FakeSource()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = SocialViewModel(source, session).also { store.put("social", it) }

    @Test
    fun signedOutMeansAnEmptyScreenAndNoReads() =
        runTest(dispatcher) {
            session.ids.value = null

            val viewModel = viewModel()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.standings.isEmpty())
            assertTrue(viewModel.uiState.updateDays.isEmpty())
            assertFalse(viewModel.uiState.hasFriends)
            assertNull(viewModel.uiState.leader)
            assertTrue(source.standingReads.isEmpty())
        }

    @Test
    fun standingsAreRankedWithTheLeadOverSecondPlace() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            val state = viewModel.uiState
            // Unsynced names read as "Someone" and keep their place.
            assertEquals(listOf("Jeff", "Someone", "Eli"), state.standings.map { it.displayName })
            assertEquals("Jeff", state.leader?.displayName)
            assertEquals(1000, state.leadBy)
            assertTrue(state.hasFriends)
            assertTrue(state.standings.single { it.userId == "a" }.isSelf)
        }

    @Test
    fun onlyTheUserMeansNoFriendsAndNoLead() =
        runTest(dispatcher) {
            source.standings = listOf(StandingSummary("a", null, 4000, isSelf = true))

            val viewModel = viewModel()
            advanceUntilIdle()

            assertFalse(viewModel.uiState.hasFriends)
            assertEquals(0, viewModel.uiState.leadBy)
        }

    @Test
    fun choosingAPeriodAsksForThatPeriod() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.selectPeriod(StandingsPeriod.THIS_MONTH)
            advanceUntilIdle()

            assertEquals(StandingsPeriod.THIS_MONTH, viewModel.uiState.period)
            assertEquals(listOf(StandingsPeriod.TODAY, StandingsPeriod.THIS_MONTH), source.standingReads)
        }

    @Test
    fun updatesAreGroupedByDayNewestFirst() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            val days = viewModel.uiState.updateDays
            assertEquals(listOf(dayLabel(TODAY), dayLabel(YESTERDAY)), days.map { it.dateLabel })
            assertEquals(listOf("1", "2"), days[0].updates.map { it.id })
            assertEquals(listOf("3"), days[1].updates.map { it.id })
            assertEquals("Someone", days[1].updates.single().displayName)
        }

    @Test
    fun cheeringTwiceTakesTheCheerBack() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.toggleCheer("1")
            assertEquals(setOf("1"), viewModel.uiState.cheered)

            viewModel.toggleCheer("1")
            assertTrue(viewModel.uiState.cheered.isEmpty())
        }

    @Test
    fun signingOutClearsTheScreenAndTheCheers() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.toggleCheer("1")

            session.ids.value = null
            advanceUntilIdle()

            assertTrue(viewModel.uiState.standings.isEmpty())
            assertTrue(viewModel.uiState.updateDays.isEmpty())
            assertTrue(viewModel.uiState.cheered.isEmpty())
        }

    @Test
    fun sampleSourceIncludesTheUserAndScalesWithThePeriod() =
        runTest(dispatcher) {
            val sample = SampleSocialDataSource(now = { TODAY })

            val today = sample.watchStandings("me", StandingsPeriod.TODAY).first()
            val month = sample.watchStandings("me", StandingsPeriod.THIS_MONTH).first()

            assertEquals(1, today.count { it.isSelf && it.userId == "me" })
            assertTrue(month.sumOf { it.steps } > today.sumOf { it.steps })
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("a")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeSource : SocialDataSource {
        val standingReads = mutableListOf<StandingsPeriod>()

        var standings =
            listOf(
                StandingSummary("b", "Eli", 9000, isSelf = false),
                StandingSummary("a", null, 9500, isSelf = true),
                StandingSummary("c", "Jeff", 10500, isSelf = false),
            )

        override fun watchStandings(
            userId: String,
            period: StandingsPeriod,
        ): Flow<List<StandingSummary>> {
            standingReads += period
            return flowOf(standings)
        }

        override fun watchFriendUpdates(userId: String): Flow<List<FriendUpdateSummary>> =
            flowOf(
                listOf(
                    FriendUpdateSummary("1", "John", FriendUpdateKind.WALKED_STEPS, 6500, TODAY),
                    FriendUpdateSummary("2", "Eli", FriendUpdateKind.REACHED_STEP_GOAL, 10000, TODAY - 1),
                    FriendUpdateSummary("3", null, FriendUpdateKind.MET_SPOTS, 2, YESTERDAY),
                ),
            )
    }

    private companion object {
        // Noon on 30 September 2026 and the day before, in UTC; far enough from midnight for any zone
        // within ±11 h to keep them on different days.
        const val TODAY = 1790769600000L
        const val YESTERDAY = TODAY - 24 * 60 * 60 * 1000L
    }
}
