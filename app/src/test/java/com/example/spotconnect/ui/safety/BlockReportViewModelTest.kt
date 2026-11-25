package com.example.spotconnect.ui.safety

import androidx.lifecycle.ViewModelStore
import com.example.spotconnect.data.local.BlockReportDataSource
import com.example.spotconnect.data.local.BlockResult
import com.example.spotconnect.data.local.BlockedUser
import com.example.spotconnect.data.remote.ReportReason
import com.example.spotconnect.data.remote.ReportResult
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.viewmodels.BlockReportViewModel
import com.example.spotconnect.ui.viewmodels.SafetyTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
 * The block and report ViewModel against a fake data source and session, the same way the other
 * ViewModels are tested: nothing here needs Room, Firebase or a device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BlockReportViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = ViewModelStore()
    private val session = FakeSession()
    private val source = FakeSource()
    private val alex = SafetyTarget(userId = "b", displayName = "Alex")

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun cleanup() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel() = BlockReportViewModel(source, session).also { store.put("safety", it) }

    @Test
    fun signedOutMeansNoListAndNothingHappens() =
        runTest(dispatcher) {
            session.ids.value = null
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToBlock(alex)
            viewModel.confirmBlock()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.blockedUsers.isEmpty())
            assertTrue(source.blocked.isEmpty())
        }

    @Test
    fun theBlockedListFollowsTheSignedInUser() =
        runTest(dispatcher) {
            source.blockedBy["a"] = listOf(BlockedUser("b", "Alex", "alex"))
            val viewModel = viewModel()
            advanceUntilIdle()
            assertEquals(listOf("b"), viewModel.uiState.blockedUsers.map { it.userId })

            session.ids.value = "z"
            advanceUntilIdle()

            assertTrue(viewModel.uiState.blockedUsers.isEmpty())
        }

    @Test
    fun blockingAsksBeforeDoingAnything() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToBlock(alex)
            advanceUntilIdle()

            assertEquals(alex, viewModel.uiState.confirmingBlock)
            assertTrue(source.blocked.isEmpty())
        }

    @Test
    fun confirmingBlocksClosesTheDialogAndSaysSo() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            val closed = mutableListOf<String>()

            viewModel.askToBlock(alex)
            viewModel.confirmBlock(onBlocked = { closed += it })
            assertTrue(viewModel.uiState.isWorking)
            advanceUntilIdle()

            assertEquals(listOf("a" to "b"), source.blocked)
            assertEquals(listOf("b"), closed)
            assertNull(viewModel.uiState.confirmingBlock)
            assertFalse(viewModel.uiState.isWorking)
            assertEquals("Alex is blocked.", viewModel.uiState.message)
            // The blocked list updates from the data source, not by guessing.
            assertEquals(listOf("b"), viewModel.uiState.blockedUsers.map { it.userId })
        }

    @Test
    fun blockingSomeoneAlreadyBlockedSaysSo() =
        runTest(dispatcher) {
            source.blockResult = BlockResult.ALREADY_BLOCKED
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToBlock(alex)
            viewModel.confirmBlock()
            advanceUntilIdle()

            assertEquals("Alex is already blocked.", viewModel.uiState.message)
        }

    @Test
    fun aFailedBlockReportsTheErrorAndDoesNotCloseAnything() =
        runTest(dispatcher) {
            source.failBlock = true
            val viewModel = viewModel()
            advanceUntilIdle()
            val closed = mutableListOf<String>()

            viewModel.askToBlock(alex)
            viewModel.confirmBlock(onBlocked = { closed += it })
            advanceUntilIdle()

            assertTrue(closed.isEmpty())
            assertEquals("Alex could not be blocked. Please try again.", viewModel.uiState.message)
            assertFalse(viewModel.uiState.isWorking)
        }

    @Test
    fun aReportNeedsAReason() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToReport(alex)
            viewModel.submitReport()
            advanceUntilIdle()

            assertTrue(source.reports.isEmpty())
            assertEquals(alex, viewModel.uiState.report?.target)
        }

    @Test
    fun aReportAlsoBlocksByDefault() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToReport(alex)
            viewModel.selectReason(ReportReason.HARASSMENT)
            viewModel.submitReport()
            advanceUntilIdle()

            assertEquals(listOf(Triple("a", "b", ReportReason.HARASSMENT)), source.reports)
            assertEquals(listOf("a" to "b"), source.blocked)
            assertNull(viewModel.uiState.report)
            assertEquals("Thanks for the report. Alex is blocked.", viewModel.uiState.message)
        }

    @Test
    fun aReportCanBeSentWithoutBlocking() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToReport(alex)
            viewModel.selectReason(ReportReason.SPAM)
            viewModel.setAlsoBlock(false)
            viewModel.submitReport()
            advanceUntilIdle()

            assertEquals(1, source.reports.size)
            assertTrue(source.blocked.isEmpty())
            assertEquals("Thanks for the report.", viewModel.uiState.message)
        }

    @Test
    fun anOfflineReportSaysItWillBeSentLater() =
        runTest(dispatcher) {
            source.reportResult = ReportResult.QUEUED
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToReport(alex)
            viewModel.selectReason(ReportReason.OTHER)
            viewModel.submitReport()
            advanceUntilIdle()

            assertEquals("Report saved. It will be sent when you're back online.", viewModel.uiState.message)
        }

    @Test
    fun aFailedReportKeepsTheDialogOpenWithTheReason() =
        runTest(dispatcher) {
            source.failReport = true
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToReport(alex)
            viewModel.selectReason(ReportReason.HARASSMENT)
            viewModel.submitReport()
            advanceUntilIdle()

            assertEquals(ReportReason.HARASSMENT, viewModel.uiState.report?.reason)
            assertTrue(source.blocked.isEmpty())
            assertEquals("The report could not be sent. Please try again.", viewModel.uiState.message)
        }

    @Test
    fun unblockingRemovesTheBlock() =
        runTest(dispatcher) {
            source.blockedBy["a"] = listOf(BlockedUser("b", "Alex", "alex"))
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.unblock(viewModel.uiState.blockedUsers.single())
            advanceUntilIdle()

            assertEquals(listOf("a" to "b"), source.unblocked)
            assertTrue(viewModel.uiState.blockedUsers.isEmpty())
            assertEquals("Alex is unblocked.", viewModel.uiState.message)
        }

    @Test
    fun openingOneDialogClosesTheOtherAndDismissClosesBoth() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.askToBlock(alex)
            viewModel.askToReport(alex)
            assertNull(viewModel.uiState.confirmingBlock)

            viewModel.dismiss()
            assertNull(viewModel.uiState.report)
        }

    @Test
    fun aMessageIsOnlyClearedIfItIsStillTheCurrentOne() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.askToBlock(alex)
            viewModel.confirmBlock()
            advanceUntilIdle()

            viewModel.clearMessage("an older message")
            assertEquals("Alex is blocked.", viewModel.uiState.message)

            viewModel.clearMessage("Alex is blocked.")
            assertNull(viewModel.uiState.message)
        }

    @Test
    fun theBlockedUsersSheetOpensAndCloses() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.showBlockedUsers(true)
            assertTrue(viewModel.uiState.showingBlockedUsers)

            viewModel.showBlockedUsers(false)
            assertFalse(viewModel.uiState.showingBlockedUsers)
        }

    private class FakeSession : SessionProvider {
        val ids = MutableStateFlow<String?>("a")
        override val currentUserId get() = ids.value
        override val userIdFlow = ids
    }

    private class FakeSource : BlockReportDataSource {
        val blockedBy = mutableMapOf<String, List<BlockedUser>>()
        private val changes = MutableStateFlow(0)
        val blocked = mutableListOf<Pair<String, String>>()
        val unblocked = mutableListOf<Pair<String, String>>()
        val reports = mutableListOf<Triple<String, String, ReportReason>>()
        var blockResult = BlockResult.BLOCKED
        var reportResult = ReportResult.SENT
        var failBlock = false
        var failReport = false

        override fun watchBlockedUsers(ownerId: String): Flow<List<BlockedUser>> = changes.map { blockedBy[ownerId].orEmpty() }

        override suspend fun block(
            ownerId: String,
            otherId: String,
        ): BlockResult {
            if (failBlock) error("offline")
            blocked += ownerId to otherId
            blockedBy[ownerId] = blockedBy[ownerId].orEmpty() + BlockedUser(otherId, null, null)
            changes.value++
            return blockResult
        }

        override suspend fun unblock(
            ownerId: String,
            otherId: String,
        ) {
            unblocked += ownerId to otherId
            blockedBy[ownerId] = blockedBy[ownerId].orEmpty().filterNot { it.userId == otherId }
            changes.value++
        }

        override suspend fun report(
            ownerId: String,
            otherId: String,
            reason: ReportReason,
        ): ReportResult {
            if (failReport) error("rejected")
            reports += Triple(ownerId, otherId, reason)
            return reportResult
        }
    }
}
