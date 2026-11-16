package com.example.spotconnect.ui.profile

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.spotconnect.R
import com.example.spotconnect.data.local.ConnectionStatus
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState

/** Shows the real relationship state and prevents duplicate connection requests. */
@Composable
fun ProfileConnectionAction(
    state: ProfileConnectionState,
    onConnect: () -> Unit,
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
    // Placeholder until blocking is implemented; disabled so it cannot imply a successful block.
    OutlinedButton(onClick = {}, enabled = false) {
        Text(stringResource(R.string.profile_block_user))
    }
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}
