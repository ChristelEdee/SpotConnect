package com.example.spotconnect.layout

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.spotconnect.R

/**
 * The confirmation shown when back would leave the app.
 *
 * Back from the tabs is not an ordinary step backwards: there is nothing underneath them, so the
 * app closes and the session goes with it. Rather than let that happen silently, the user is told
 * what going back costs, and only the confirmed answer ends the session and returns to Log In.
 *
 * The buttons name their outcome instead of saying yes and no, because "Log out" is the thing being
 * agreed to, and "Stay" is the safe way out.
 *
 * @param onConfirm the user accepted: sign out and return to the sign-in gate.
 * @param onDismiss the user chose to stay, or dismissed the dialog by tapping outside it.
 */
@Composable
fun LogOutPrompt(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_out_prompt_title)) },
        text = { Text(stringResource(R.string.log_out_prompt_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.log_out_prompt_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.log_out_prompt_cancel)) }
        },
    )
}
