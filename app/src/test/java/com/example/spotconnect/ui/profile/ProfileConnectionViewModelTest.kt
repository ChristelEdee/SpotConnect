package com.example.spotconnect.ui.profile

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.ConnectionDataSource
import com.example.spotconnect.data.local.ConnectionStatus
import com.example.spotconnect.data.local.FriendRequestResult
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.ProfileConnectionViewModel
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileConnectionViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val source = FakeSource()
    private val session = FakeSession()

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = ProfileConnectionViewModel(source, session).also { store.put("connection", it) }

    @Test fun connectSendsOneRequestAndPreventsDuplicates() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showProfile("other")
            advanceUntilIdle()
            vm.connect()
            vm.connect()
            advanceUntilIdle()
            vm.connect()
            advanceUntilIdle()
            assertEquals(1, source.requests)
            assertEquals("owner" to "other", source.lastPair)
            assertEquals(ConnectionStatus.SENT, vm.uiState.status)
            assertFalse(vm.uiState.isSending)
        }

    @Test fun existingOrIncomingConnectionsCannotSendAnotherRequest() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showProfile("other")
            advanceUntilIdle()
            listOf(ConnectionStatus.CONNECTED, ConnectionStatus.RECEIVED, ConnectionStatus.SENT).forEach {
                source.status.value = it
                advanceUntilIdle()
                vm.connect()
            }
            advanceUntilIdle()
            assertEquals(0, source.requests)
        }

    @Test fun rejectedRequestShowsErrorAndCanRetry() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showProfile("other")
            advanceUntilIdle()
            source.result = FriendRequestResult.BLOCKED
            vm.connect()
            advanceUntilIdle()
            assertNotNull(vm.uiState.error)
            assertFalse(vm.uiState.isSending)
            source.result = FriendRequestResult.SENT
            vm.connect()
            advanceUntilIdle()
            assertEquals(ConnectionStatus.SENT, vm.uiState.status)
        }

    @Test fun closingProfileCancelsRequestWithoutChangingNextProfile() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.showProfile("other")
            advanceUntilIdle()
            source.gate = CompletableDeferred()
            vm.connect()
            advanceUntilIdle()
            vm.showProfile(null)
            advanceUntilIdle()
            source.gate!!.complete(Unit)
            vm.showProfile("next")
            advanceUntilIdle()
            assertEquals("next", vm.uiState.userId)
            assertEquals(ConnectionStatus.NONE, vm.uiState.status)
            assertFalse(vm.uiState.isSending)
        }

    private class FakeSession : SessionProvider {
        override val currentUserId = "owner"
        override val userIdFlow = MutableStateFlow<String?>("owner")
    }

    private class FakeSource : ConnectionDataSource {
        val status = MutableStateFlow(ConnectionStatus.NONE)
        var requests = 0
        var lastPair: Pair<String, String>? = null
        var result = FriendRequestResult.SENT
        var gate: CompletableDeferred<Unit>? = null

        override fun watchConnection(
            ownerId: String,
            otherId: String,
        ) = status

        override suspend fun connect(
            ownerId: String,
            otherId: String,
        ): FriendRequestResult {
            requests++
            lastPair = ownerId to otherId
            gate?.await()
            return result
        }
    }
}
