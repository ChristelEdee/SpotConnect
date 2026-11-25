package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.BlockReportDataSource
import com.example.spotconnect.data.local.BlockResult
import com.example.spotconnect.data.local.BlockedUser
import com.example.spotconnect.data.remote.ReportReason
import com.example.spotconnect.data.remote.ReportResult
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The person a block or report is about, with the name to show while asking. */
data class SafetyTarget(
    val userId: String,
    val displayName: String,
)

/**
 * A report being filled in.
 *
 * @property reason the reason picked so far, or null until the user picks one.
 * @property alsoBlock whether sending the report blocks the person too; on by default.
 */
data class ReportDraft(
    val target: SafetyTarget,
    val reason: ReportReason? = null,
    val alsoBlock: Boolean = true,
)

/**
 * Everything the block and report flows show.
 *
 * @property blockedUsers who the signed-in user blocked, for the list on Profile.
 * @property showingBlockedUsers whether Profile's blocked users sheet is open.
 * @property confirmingBlock the person the block dialog is asking about, or null when it is closed.
 * @property report the report dialog's contents, or null when it is closed.
 * @property isWorking true while a block, unblock or report is being saved.
 * @property message a short result to show once, such as "Alex is blocked."
 */
data class BlockReportUiState(
    val blockedUsers: List<BlockedUser> = emptyList(),
    val showingBlockedUsers: Boolean = false,
    val confirmingBlock: SafetyTarget? = null,
    val report: ReportDraft? = null,
    val isWorking: Boolean = false,
    val message: String? = null,
)

/**
 * The state and the work behind blocking, unblocking and reporting.
 *
 * History uses it for the card menu and the profile sheet, and Profile uses it for the blocked users
 * list. The dialogs only draw [uiState] and report taps, so they can be previewed and this can be
 * tested without Compose. Blocking always asks first, because it ends any connection between the
 * two users.
 *
 * @param source blocks, unblocks and reports.
 * @param session who is signed in; nothing happens without someone signed in.
 */
class BlockReportViewModel(
    private val source: BlockReportDataSource,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(BlockReportUiState())
        private set

    init {
        viewModelScope.launch {
            session.userIdFlow.collectLatest { userId ->
                // A different account never sees the previous one's list or a half-finished dialog.
                uiState = BlockReportUiState()
                if (userId == null) return@collectLatest
                try {
                    source.watchBlockedUsers(userId).collect { uiState = uiState.copy(blockedUsers = it) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(message = "Blocked users could not be loaded.")
                }
            }
        }
    }

    /** Opens or closes the blocked users list on Profile. */
    fun showBlockedUsers(show: Boolean) {
        uiState = uiState.copy(showingBlockedUsers = show)
    }

    /** Opens the block confirmation for [target]. */
    fun askToBlock(target: SafetyTarget) {
        uiState = uiState.copy(confirmingBlock = target, report = null)
    }

    /** Opens the report dialog for [target], with no reason picked yet. */
    fun askToReport(target: SafetyTarget) {
        uiState = uiState.copy(report = ReportDraft(target), confirmingBlock = null)
    }

    fun selectReason(reason: ReportReason) {
        val draft = uiState.report ?: return
        uiState = uiState.copy(report = draft.copy(reason = reason))
    }

    fun setAlsoBlock(alsoBlock: Boolean) {
        val draft = uiState.report ?: return
        uiState = uiState.copy(report = draft.copy(alsoBlock = alsoBlock))
    }

    /** Closes whichever dialog is open without doing anything. Ignored while saving. */
    fun dismiss() {
        if (uiState.isWorking) return
        uiState = uiState.copy(confirmingBlock = null, report = null)
    }

    /**
     * Blocks the person the confirmation is about.
     *
     * @param onBlocked runs once the block is saved, so the caller can close a sheet that shows them.
     */
    fun confirmBlock(onBlocked: (userId: String) -> Unit = {}) {
        val owner = session.currentUserId ?: return
        val target = uiState.confirmingBlock ?: return
        if (uiState.isWorking) return
        uiState = uiState.copy(isWorking = true)
        viewModelScope.launch {
            val message =
                try {
                    val result = source.block(owner, target.userId)
                    if (result != BlockResult.CANNOT_BLOCK_SELF) onBlocked(target.userId)
                    blockMessage(target, result)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    "${target.displayName} could not be blocked. Please try again."
                }
            uiState = uiState.copy(isWorking = false, confirmingBlock = null, message = message)
        }
    }

    /**
     * Sends the report being filled in, and blocks the person too when [ReportDraft.alsoBlock] is on.
     *
     * @param onBlocked runs once a block is saved, the same as for [confirmBlock].
     */
    fun submitReport(onBlocked: (userId: String) -> Unit = {}) {
        val owner = session.currentUserId ?: return
        val draft = uiState.report ?: return
        val reason = draft.reason ?: return
        if (uiState.isWorking) return
        uiState = uiState.copy(isWorking = true)
        viewModelScope.launch {
            val target = draft.target
            val message =
                try {
                    val sent = source.report(owner, target.userId, reason)
                    if (draft.alsoBlock) {
                        source.block(owner, target.userId)
                        onBlocked(target.userId)
                    }
                    when {
                        sent == ReportResult.QUEUED -> "Report saved. It will be sent when you're back online."
                        draft.alsoBlock -> "Thanks for the report. ${target.displayName} is blocked."
                        else -> "Thanks for the report."
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The report dialog stays open with the reason still picked, so retrying is one tap.
                    uiState = uiState.copy(isWorking = false, message = "The report could not be sent. Please try again.")
                    return@launch
                }
            uiState = uiState.copy(isWorking = false, report = null, message = message)
        }
    }

    /** Removes the block on [user]. Any old connection stays gone; they have to meet again. */
    fun unblock(user: BlockedUser) {
        val owner = session.currentUserId ?: return
        if (uiState.isWorking) return
        val name = user.displayName ?: UNKNOWN_NAME
        uiState = uiState.copy(isWorking = true)
        viewModelScope.launch {
            val message =
                try {
                    source.unblock(owner, user.userId)
                    "$name is unblocked."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    "$name could not be unblocked. Please try again."
                }
            uiState = uiState.copy(isWorking = false, message = message)
        }
    }

    /** Forgets [message] once it was shown, unless a newer one replaced it meanwhile. */
    fun clearMessage(message: String) {
        if (uiState.message == message) uiState = uiState.copy(message = null)
    }
}

private fun blockMessage(
    target: SafetyTarget,
    result: BlockResult,
): String =
    when (result) {
        BlockResult.BLOCKED -> "${target.displayName} is blocked."
        BlockResult.ALREADY_BLOCKED -> "${target.displayName} is already blocked."
        BlockResult.CANNOT_BLOCK_SELF -> "You can't block yourself."
    }

private const val UNKNOWN_NAME = "Someone"
