package com.example.spotconnect.ui.history

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.EncounterSummary
import com.example.spotconnect.data.local.FriendRequestResult
import com.example.spotconnect.data.local.HistoryDataSource
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.HistoryFilter
import com.example.spotconnect.ui.viewmodels.HistoryViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The History ViewModel against a fake data source and a fake session.
 *
 * This is the pattern `ProfileViewModelTest` uses: the ViewModel takes interfaces, so nothing here
 * needs Room, Firebase or a device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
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

    private fun viewModel() = HistoryViewModel(source, session, dispatcher).also { store.put("history", it) }

    @Test
    fun signedOutMeansAnEmptyListAndNoReads() =
        runTest(dispatcher) {
            session.ids.value = null

            val viewModel = viewModel()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.isEmpty)
            assertEquals("", viewModel.uiState.query)
            assertEquals(0, source.reads)
        }

    @Test
    fun rowsCarryTheirNameAndFriendFlag() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            val rows = viewModel.uiState.days.flatMap { it.encounters }
            // The row whose profile has not synced keeps its place and reads as "Someone".
            assertEquals(listOf("John", "Someone", "Sam"), rows.map { it.displayName })
            assertEquals(listOf(false, true, false), rows.map { it.isFriend })
            assertEquals(3, rows.size)
        }

    @Test
    fun rowsAreGroupedByDay() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            assertEquals(2, viewModel.uiState.days.size)
        }

    @Test
    fun aQueryFiltersTheDaysTheViewModelAlreadyHolds() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.setQuery("john")
            advanceUntilIdle()

            val shown =
                viewModel.uiState.days
                    .single()
                    .encounters
                    .map { it.displayName }

            assertEquals("john", viewModel.uiState.query)
            assertEquals(1, viewModel.uiState.days.size)
            assertEquals(listOf("John"), shown)
        }

    @Test
    fun clearingTheQueryBringsEveryDayBack() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.setQuery("john")
            advanceUntilIdle()

            viewModel.setQuery("")
            advanceUntilIdle()

            assertEquals(2, viewModel.uiState.days.size)
        }

    @Test
    fun friendFilterCombinesWithSearch() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertTrue(vm.uiState.isLoading)
            advanceUntilIdle()
            vm.setFilter(HistoryFilter.FRIENDS)
            advanceUntilIdle()
            assertEquals(
                listOf("Someone"),
                vm.uiState.days
                    .flatMap { it.encounters }
                    .map { it.displayName },
            )
            vm.setQuery("John")
            advanceUntilIdle()
            assertTrue(vm.uiState.isEmpty)
            vm.setFilter(HistoryFilter.NOT_FRIENDS)
            advanceUntilIdle()
            assertEquals(
                "John",
                vm.uiState.days
                    .single()
                    .encounters
                    .single()
                    .displayName,
            )
        }

    @Test
    fun failedReadCanBeRetried() =
        runTest(dispatcher) {
            source.fails = true
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(false, vm.uiState.isLoading)
            assertTrue(vm.uiState.error != null)
            source.fails = false
            vm.retry()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.error)
            assertEquals(3, vm.uiState.totalEncounters)
        }

    @Test
    fun signOutClearsListQueryAndFilter() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.setQuery("John")
            vm.setFilter(HistoryFilter.FRIENDS)
            session.ids.value = null
            advanceUntilIdle()
            assertTrue(vm.uiState.isEmpty)
            assertEquals("", vm.uiState.query)
            assertEquals(HistoryFilter.ALL, vm.uiState.filter)
            assertEquals(false, vm.uiState.isLoading)
        }

    @Test
    fun profileSheetUsesRealDetailsAndSurvivesSearchChanges() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.openProfile(
                vm.uiState.days
                    .first()
                    .encounters
                    .first(),
            )
            assertEquals("john", vm.selectedProfile?.otherUserId)
            assertEquals("Hello!", vm.selectedProfile?.profile?.bio)
            assertEquals("https://example.com/john.png", vm.selectedProfile?.profile?.photoUrl)
            vm.setQuery("Sam")
            advanceUntilIdle()
            assertEquals("john", vm.selectedProfile?.otherUserId)
            vm.closeProfile()
            assertNull(vm.selectedProfile)
        }

    @Test
    fun selectedProfileUpdatesAndClosesWhenEncounterIsHidden() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.openProfile(
                vm.uiState.days
                    .first()
                    .encounters
                    .first(),
            )
            source.rows.value =
                source.rows.value.map { row ->
                    if (row.otherUserId == "john") row.copy(profile = row.profile!!.copy(bio = "Updated bio")) else row
                }
            advanceUntilIdle()
            assertEquals("Updated bio", vm.selectedProfile?.profile?.bio)
            source.rows.value = source.rows.value.filterNot { it.otherUserId == "john" }
            advanceUntilIdle()
            assertNull(vm.selectedProfile)
        }

    @Test
    fun uncachedProfileHasFallbackAndSignOutClosesSheet() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.openProfile(
                vm.uiState.days
                    .first()
                    .encounters[1],
            )
            assertEquals("Someone", vm.selectedProfile?.displayName)
            assertNull(vm.selectedProfile?.profile)
            session.ids.value = null
            advanceUntilIdle()
            assertNull(vm.selectedProfile)
        }

    @Test
    fun sendingFromHistoryShowsPendingAndIgnoresDuplicateTaps() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            val row =
                vm.uiState.days
                    .first()
                    .encounters
                    .first()
            source.sendGate = CompletableDeferred()
            vm.sendRequest(row)
            vm.sendRequest(row)
            advanceUntilIdle()
            assertEquals(1, source.sent)
            assertTrue("john" in vm.uiState.sending)
            source.sendGate!!.complete(Unit)
            advanceUntilIdle()
            assertTrue(
                vm.uiState.days
                    .first()
                    .encounters
                    .first()
                    .isPending,
            )
            assertTrue(vm.uiState.sending.isEmpty())
            vm.sendRequest(row)
            advanceUntilIdle()
            assertEquals(1, source.sent)
        }

    @Test
    fun cancelOrAcceptUpdatesHistoryWithoutLeavingScreen() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.sendRequest(
                vm.uiState.days
                    .first()
                    .encounters
                    .first(),
            )
            advanceUntilIdle()
            source.rows.value = source.rows.value.map { it.copy(isPending = false) }
            advanceUntilIdle()
            assertEquals(
                false,
                vm.uiState.days
                    .first()
                    .encounters
                    .first()
                    .isPending,
            )
            assertTrue(vm.uiState.pendingSent.isEmpty())
            source.rows.value = source.rows.value.map { if (it.otherUserId == "john") it.copy(isFriend = true) else it }
            advanceUntilIdle()
            assertTrue(
                vm.uiState.days
                    .first()
                    .encounters
                    .first()
                    .isFriend,
            )
        }

    @Test
    fun blockedSendShowsErrorAndExistingFriendsCannotBeRequestedAgain() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.sendRequest(
                vm.uiState.days
                    .first()
                    .encounters[1],
            )
            advanceUntilIdle()
            assertEquals(0, source.sent)
            source.sendResult = FriendRequestResult.BLOCKED
            vm.sendRequest(
                vm.uiState.days
                    .first()
                    .encounters
                    .first(),
            )
            advanceUntilIdle()
            assertTrue(vm.uiState.requestError != null)
            assertTrue(vm.uiState.sending.isEmpty())
            assertTrue(vm.uiState.pendingSent.isEmpty())
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("u1")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeSource : HistoryDataSource {
        var sent = 0
        var sendGate: CompletableDeferred<Unit>? = null
        var sendResult = FriendRequestResult.SENT
        var reads = 0
        var fails = false
        val rows =
            MutableStateFlow(
                listOf(
                    EncounterSummary(
                        id = "1",
                        otherName = "John",
                        time = NEWEST_DAY,
                        isFriend = false,
                        otherUserId = "john",
                        profile = User("john", "john", "John", bio = "Hello!", photoUrl = "https://example.com/john.png"),
                    ),
                    EncounterSummary(id = "2", otherName = null, time = NEWEST_DAY, isFriend = true, otherUserId = "test2"),
                    EncounterSummary(id = "3", otherName = "Sam", time = OLDER_DAY, isFriend = false, otherUserId = "sam"),
                ),
            )

        override fun watchEncounters(userId: String): Flow<List<EncounterSummary>> {
            reads++
            check(!fails)
            return rows
        }

        override suspend fun sendRequest(
            userId: String,
            otherUserId: String,
        ): FriendRequestResult {
            sent++
            sendGate?.await()
            if (sendResult == FriendRequestResult.SENT) {
                rows.value = rows.value.map { if (it.otherUserId == otherUserId) it.copy(isPending = true) else it }
            }
            return sendResult
        }

        private companion object {
            // Two fixed instants, far enough apart to land on different days in any timezone.
            const val NEWEST_DAY = 1_790_000_000_000L
            const val OLDER_DAY = 1_789_000_000_000L
        }
    }
}
