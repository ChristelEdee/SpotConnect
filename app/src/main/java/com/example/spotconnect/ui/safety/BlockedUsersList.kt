package com.example.spotconnect.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.local.BlockedUser
import com.example.spotconnect.ui.components.DefaultAvatar
import com.example.spotconnect.ui.theme.SpotConnectTheme

/**
 * The people the user blocked, each with an Unblock button. Shown in a sheet from Profile.
 *
 * Stateless: [users] and [isWorking] come from the ViewModel, and the taps go back to it.
 */
@Composable
fun BlockedUsersList(
    users: List<BlockedUser>,
    isWorking: Boolean,
    onUnblock: (BlockedUser) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.safety_blocked_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.safety_blocked_body), color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (users.isEmpty()) {
            Text(
                stringResource(R.string.safety_blocked_empty),
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(users, key = { it.userId }) { user ->
                    BlockedUserRow(user, isWorking = isWorking, onUnblock = { onUnblock(user) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BlockedUserRow(
    user: BlockedUser,
    isWorking: Boolean,
    onUnblock: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DefaultAvatar()
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(user.displayName ?: stringResource(R.string.safety_unknown_name), style = MaterialTheme.typography.titleMedium)
            user.username?.let { Text("@$it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        OutlinedButton(onClick = onUnblock, enabled = !isWorking) { Text(stringResource(R.string.safety_unblock)) }
    }
}

@Preview(showBackground = true)
@Composable
private fun BlockedUsersListPreview() {
    SpotConnectTheme {
        Surface {
            BlockedUsersList(
                users =
                    listOf(
                        BlockedUser("1", "Alex Morgan", "alexmorgan"),
                        BlockedUser("2", null, null),
                    ),
                isWorking = false,
                onUnblock = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BlockedUsersListEmptyPreview() {
    SpotConnectTheme { Surface { BlockedUsersList(users = emptyList(), isWorking = false, onUnblock = {}) } }
}
