package com.example.spotconnect.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.remote.ReportReason
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.BlockReportUiState
import com.example.spotconnect.ui.viewmodels.ReportDraft
import com.example.spotconnect.ui.viewmodels.SafetyTarget

/**
 * Shows the block confirmation or the report dialog, whichever [state] has open.
 *
 * Stateless: the person, the chosen reason and "also block" all live in
 * [com.example.spotconnect.ui.viewmodels.BlockReportViewModel], so the dialogs survive rotation and
 * the screens that use them only forward the taps.
 */
@Composable
fun BlockReportDialogs(
    state: BlockReportUiState,
    onConfirmBlock: () -> Unit,
    onReasonSelect: (ReportReason) -> Unit,
    onAlsoBlockChange: (Boolean) -> Unit,
    onSubmitReport: () -> Unit,
    onDismiss: () -> Unit,
) {
    state.confirmingBlock?.let { target ->
        BlockConfirmDialog(target, isWorking = state.isWorking, onConfirm = onConfirmBlock, onDismiss = onDismiss)
    }
    state.report?.let { draft ->
        ReportDialog(
            draft = draft,
            isWorking = state.isWorking,
            onReasonSelect = onReasonSelect,
            onAlsoBlockChange = onAlsoBlockChange,
            onSubmit = onSubmitReport,
            onDismiss = onDismiss,
        )
    }
}

/** "Block Alex?", with what blocking does, so nobody blocks by accident. */
@Composable
fun BlockConfirmDialog(
    target: SafetyTarget,
    isWorking: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.safety_block_title, target.displayName)) },
        text = { Text(stringResource(R.string.safety_block_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isWorking) {
                Text(stringResource(R.string.safety_block), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) { Text(stringResource(R.string.safety_cancel)) }
        },
    )
}

/** A reason to pick, and whether to block the person too. Sending needs a reason. */
@Composable
fun ReportDialog(
    draft: ReportDraft,
    isWorking: Boolean,
    onReasonSelect: (ReportReason) -> Unit,
    onAlsoBlockChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = draft.target.displayName
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.safety_report_title, name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.safety_report_body))
                Column(Modifier.selectableGroup()) {
                    ReportReason.entries.forEach { reason ->
                        ChoiceRow(
                            label = stringResource(reasonLabel(reason)),
                            selected = draft.reason == reason,
                            onClick = { onReasonSelect(reason) },
                        )
                    }
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = draft.alsoBlock, role = Role.Checkbox, onValueChange = onAlsoBlockChange)
                            .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = draft.alsoBlock, onCheckedChange = null)
                    Text(stringResource(R.string.safety_report_also_block, name), modifier = Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSubmit, enabled = draft.reason != null && !isWorking) {
                Text(stringResource(R.string.safety_report_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) { Text(stringResource(R.string.safety_cancel)) }
        },
    )
}

/** One radio option; the whole row is the touch target, not only the circle. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun reasonLabel(reason: ReportReason): Int =
    when (reason) {
        ReportReason.SPAM -> R.string.safety_report_reason_spam
        ReportReason.HARASSMENT -> R.string.safety_report_reason_harassment
        ReportReason.INAPPROPRIATE_PROFILE -> R.string.safety_report_reason_inappropriate
        ReportReason.OTHER -> R.string.safety_report_reason_other
    }

@Preview(showBackground = true)
@Composable
private fun BlockConfirmDialogPreview() {
    SpotConnectTheme {
        Surface { BlockConfirmDialog(SafetyTarget("alex", "Alex"), isWorking = false, onConfirm = {}, onDismiss = {}) }
    }
}

@Preview(showBackground = true)
@Composable
private fun ReportDialogPreview() {
    SpotConnectTheme {
        Surface {
            ReportDialog(
                draft = ReportDraft(SafetyTarget("alex", "Alex"), reason = ReportReason.HARASSMENT),
                isWorking = false,
                onReasonSelect = {},
                onAlsoBlockChange = {},
                onSubmit = {},
                onDismiss = {},
            )
        }
    }
}
