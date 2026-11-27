package com.example.spotconnect.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.local.ConnectionStatus
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.viewmodels.EncounterAlertCardState
import com.example.spotconnect.ui.viewmodels.ProfileConnectionState
import com.example.spotconnect.ui.viewmodels.ProfileDetails
import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import com.example.spotconnect.alerts.EncounterAlert
import com.example.spotconnect.ui.theme.SpotConnectTheme

@Composable
fun EncounterAlertCard(
    state: EncounterAlertCardState,
    connection: ProfileConnectionState,
    onViewProfile: () -> Unit,
    onAddFriend: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
) {
    val name = state.profile?.displayName?.takeIf { it.isNotBlank() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfilePhoto(
                    profile = state.profile ?: ProfileDetails(displayName = name.orEmpty()),
                    modifier = Modifier.size(48.dp),
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text =
                            stringResource(R.string.encounter_alert_card_heading) + " · " +
                                    DateUtils.getRelativeTimeSpanString(state.alert.time, now, DateUtils.MINUTE_IN_MILLIS),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.encounter_alert_card_title,
                                name ?: stringResource(R.string.encounter_alert_card_someone),
                            ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onViewProfile) {
                    Text(stringResource(R.string.encounter_alert_view_profile))
                }
                Button(
                    onClick = onAddFriend,
                    enabled = !connection.isLoading && !connection.isSending && connection.status == ConnectionStatus.NONE,
                ) {
                    Text(stringResource(addFriendLabel(connection)))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.encounter_alert_dismiss))
                }
            }
            connection.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun addFriendLabel(connection: ProfileConnectionState): Int =
    when {
        connection.isSending -> R.string.profile_connection_sending
        connection.isLoading -> R.string.profile_connection_loading
        connection.status == ConnectionStatus.CONNECTED -> R.string.profile_connection_connected
        connection.status == ConnectionStatus.SENT -> R.string.profile_connection_sent
        connection.status == ConnectionStatus.RECEIVED -> R.string.profile_connection_received
        else -> R.string.encounter_alert_add_friend
    }

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EncounterAlertCardPreview() {
    SpotConnectTheme {
        EncounterAlertCard(
            state =
                EncounterAlertCardState(
                    alert = EncounterAlert("e1", "me", "alex", time = 0L),
                    profile = ProfileDetails("Alex Morgan", "alexmorgan", "Out for a run."),
                ),
            connection = ProfileConnectionState(userId = "alex", isLoading = false),
            onViewProfile = {},
            onAddFriend = {},
            onDismiss = {},
            now = 2 * 60 * 1000L,
            modifier = Modifier.padding(16.dp),
        )
    }
}