package com.example.spotconnect.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.local.ConnectionStatus
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState

/**
 * The actions under another person's profile: Connect, which shows the real relationship and
 * prevents duplicate requests, then Block and Report.
 *
 * @param onBlock opens the block confirmation; nothing is blocked until the user confirms.
 * @param onReport opens the report dialog.
 */
@Composable
fun ProfileConnectionAction(
    state: ProfileConnectionState,
    onConnect: () -> Unit,
    onBlock: () -> Unit = {},
    onReport: () -> Unit = {},
) {
    Button(
        onClick = onConnect,
        enabled = !state.isLoading && !state.isSending && state.status == ConnectionStatus.NONE,
    ) {
        Text(
            stringResource(
                when {
                    state.isSending -> R.string.profile_connection_sending
                    state.isLoading -> R.string.profile_connection_loading
                    state.status == ConnectionStatus.CONNECTED -> R.string.profile_connection_connected
                    state.status == ConnectionStatus.SENT -> R.string.profile_connection_sent
                    state.status == ConnectionStatus.RECEIVED -> R.string.profile_connection_received
                    else -> R.string.profile_connection_connect
                },
            ),
        )
    }
    if (state.status == ConnectionStatus.RECEIVED) {
        Text(stringResource(R.string.profile_connection_received_help))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBlock) {
            Text(stringResource(R.string.safety_block), color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = onReport) {
            Text(stringResource(R.string.safety_report))
        }
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
