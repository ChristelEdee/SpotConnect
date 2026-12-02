package com.example.spotconnect.ui.social

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.FriendRequestAction
import com.example.spotconnect.data.local.FriendRequests
import com.example.spotconnect.data.local.FriendRequestsRepository
import com.example.spotconnect.data.local.PendingFriendRequest
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.FriendRequestsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendRequestsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val session = FakeSession()
    private val repository = FakeRepository()

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = FriendRequestsViewModel(repository, session).also { store.put("requests", it) }

    @Test fun countIncludesIncomingOnlyAndFollowsLiveChanges() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertTrue(vm.uiState.isLoading)
            advanceUntilIdle()
            assertEquals(2, vm.uiState.incomingCount)
            assertEquals(1, vm.uiState.sentCount)
            repository.rows.value = FriendRequests()
            advanceUntilIdle()
            assertEquals(0, vm.uiState.incomingCount)
            assertEquals(0, vm.uiState.sentCount)
            assertFalse(vm.uiState.isLoading)
        }

    @Test fun acceptDeclineAndCancelUseCorrectActionsAndRemoveRows() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.accept(vm.uiState.requests.incoming[0])
            vm.decline(vm.uiState.requests.incoming[1])
            vm.cancel(
                vm.uiState.requests.outgoing
                    .single(),
            )
            advanceUntilIdle()
            assertEquals(
                listOf(FriendRequestAction.ACCEPT, FriendRequestAction.DECLINE, FriendRequestAction.CANCEL),
                repository.calls.map {
                    it.second
                },
            )
            assertTrue(
                vm.uiState.requests.incoming
                    .isEmpty(),
            )
            assertTrue(
                vm.uiState.requests.outgoing
                    .isEmpty(),
            )
            assertTrue(vm.uiState.busy.isEmpty())
        }

    @Test fun duplicateTapsAreIgnoredWhileRequestIsBusy() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            val row =
                vm.uiState.requests.incoming
                    .first()
            repository.gate = CompletableDeferred()
            vm.accept(row)
            vm.decline(row)
            advanceUntilIdle()
            assertEquals(1, repository.calls.size)
            assertTrue(row.key in vm.uiState.busy)
            repository.gate!!.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.uiState.busy.isEmpty())
        }

    @Test fun failedActionKeepsRowAndCanRetry() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            val row =
                vm.uiState.requests.incoming
                    .first()
            repository.failAction = true
            vm.accept(row)
            advanceUntilIdle()
            assertNotNull(vm.uiState.actionErrors[row.key])
            assertTrue(row in vm.uiState.requests.incoming)
            assertTrue(vm.uiState.busy.isEmpty())
            repository.failAction = false
            vm.accept(row)
            advanceUntilIdle()
            assertNull(vm.uiState.actionErrors[row.key])
            assertFalse(row in vm.uiState.requests.incoming)
        }

    @Test fun failedObservationCanRetry() =
        runTest(dispatcher) {
            repository.failRead = true
            val vm = viewModel()
            advanceUntilIdle()
            assertNotNull(vm.uiState.error)
            assertFalse(vm.uiState.isLoading)
            repository.failRead = false
            vm.retry()
            advanceUntilIdle()
            assertNull(vm.uiState.error)
            assertEquals(2, vm.uiState.incomingCount)
        }

    @Test fun signOutClearsRowsAndCancelsPendingActions() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            repository.gate = CompletableDeferred()
            vm.accept(
                vm.uiState.requests.incoming
                    .first(),
            )
            advanceUntilIdle()
            session.ids.value = null
            advanceUntilIdle()
            repository.gate!!.complete(Unit)
            advanceUntilIdle()
            assertEquals(0, vm.uiState.incomingCount)
            assertTrue(
                vm.uiState.requests.outgoing
                    .isEmpty(),
            )
            assertTrue(vm.uiState.busy.isEmpty())
            assertEquals(0, repository.completed)
        }

    @Test fun cannotAcceptSentRequestOrCancelReceivedRequest() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            vm.accept(
                vm.uiState.requests.outgoing
                    .single(),
            )
            vm.cancel(
                vm.uiState.requests.incoming
                    .first(),
            )
            advanceUntilIdle()
            assertTrue(repository.calls.isEmpty())
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("owner")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeRepository : FriendRequestsRepository {
        val rows =
            MutableStateFlow(
                FriendRequests(
                    incoming = listOf(PendingFriendRequest("alice", "owner", 2), PendingFriendRequest("bob", "owner", 1)),
                    outgoing = listOf(PendingFriendRequest("owner", "sam", 3)),
                ),
            )
        val calls = mutableListOf<Pair<String, FriendRequestAction>>()
        var gate: CompletableDeferred<Unit>? = null
        var failRead = false
        var failAction = false
        var completed = 0

        override fun watchRequests(userId: String) = rows.also { check(!failRead) }

        override suspend fun respond(
            userId: String,
            request: PendingFriendRequest,
            action: FriendRequestAction,
        ) {
            calls += request.key to action
            gate?.await()
            check(!failAction)
            completed++
            rows.value =
                FriendRequests(
                    rows.value.incoming.filterNot { it.key == request.key },
                    rows.value.outgoing.filterNot { it.key == request.key },
                )
        }
    }
}
