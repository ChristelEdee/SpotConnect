package com.example.spotconnect.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.data.local.FriendRequests
import com.example.spotconnect.data.local.PendingFriendRequest
import com.example.spotconnect.data.local.User
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.FriendRequestsUiState
import com.example.spotconnect.ui.viewmodels.ProfileDetails

/** Draws requests from supplied state, with all mutations delegated to the ViewModel. */
@Composable
fun FriendRequestsContent(
    state: FriendRequestsUiState,
    modifier: Modifier = Modifier,
    onAccept: (PendingFriendRequest) -> Unit = {},
    onDecline: (PendingFriendRequest) -> Unit = {},
    onCancel: (PendingFriendRequest) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 16.dp + LocalTopBarInset.current, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.isLoading) {
            item(key = "loading") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
            }
        }
        state.error?.let { message ->
            item(key = "error") {
                Column {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.requests_retry)) }
                }
            }
        }
        item(key = "incoming-title") { RequestSectionHeading(stringResource(R.string.requests_incoming)) }
        if (state.requests.incoming.isEmpty() && !state.isLoading && state.error == null) {
            item(key = "incoming-empty") { Text(stringResource(R.string.requests_no_incoming)) }
        }
        items(state.requests.incoming, key = { "incoming-${it.key}" }) { request ->
            FriendRequestCard(
                request = request,
                incoming = true,
                busy = request.key in state.busy,
                error = state.actionErrors[request.key],
                onAccept = { onAccept(request) },
                onDecline = { onDecline(request) },
            )
        }
        item(key = "outgoing-title") { RequestSectionHeading(stringResource(R.string.requests_sent)) }
        if (state.requests.outgoing.isEmpty() && !state.isLoading && state.error == null) {
            item(key = "outgoing-empty") { Text(stringResource(R.string.requests_no_sent)) }
        }
        items(state.requests.outgoing, key = { "outgoing-${it.key}" }) { request ->
            FriendRequestCard(
                request = request,
                incoming = false,
                busy = request.key in state.busy,
                error = state.actionErrors[request.key],
                onCancel = { onCancel(request) },
            )
        }
    }
}

/** Marks each request list's title for accessibility navigation. */
@Composable
private fun RequestSectionHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
}

/** Shows the other person's cached identity and the actions allowed for this direction. */
@Composable
private fun FriendRequestCard(
    request: PendingFriendRequest,
    incoming: Boolean,
    busy: Boolean,
    error: String?,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val profile = request.profile
    val name = profile?.displayName?.ifBlank { null } ?: stringResource(R.string.requests_unknown_person)
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfilePhoto(ProfileDetails(name, profile?.username.orEmpty(), photoUrl = profile?.photoUrl), Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    profile?.username?.let { Text("@$it", style = MaterialTheme.typography.bodySmall) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (incoming) {
                    Button(onClick = onAccept, enabled = !busy) { Text(stringResource(R.string.requests_accept)) }
                    OutlinedButton(onClick = onDecline, enabled = !busy) { Text(stringResource(R.string.requests_decline)) }
                } else {
                    OutlinedButton(onClick = onCancel, enabled = !busy) { Text(stringResource(R.string.requests_cancel)) }
                }
                if (busy) CircularProgressIndicator(Modifier.size(24.dp))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PendingRequestsPreview() {
    SpotConnectTheme {
        Surface {
            FriendRequestsContent(
                FriendRequestsUiState(
                    requests =
                        FriendRequests(
                            incoming = listOf(PendingFriendRequest("alex", "me", 1, User("alex", "alex", "Alex Morgan"))),
                            outgoing = listOf(PendingFriendRequest("me", "sam", 2, User("sam", "sam", "Sam"))),
                        ),
                    isLoading = false,
                ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyRequestsPreview() {
    SpotConnectTheme { Surface { FriendRequestsContent(FriendRequestsUiState(isLoading = false)) } }
}

@Preview(showBackground = true)
@Composable
private fun RequestsErrorPreview() {
    SpotConnectTheme {
        Surface {
            FriendRequestsContent(
                FriendRequestsUiState(isLoading = false, error = "Requests could not be loaded. Please try again."),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RequestsLoadingPreview() {
    SpotConnectTheme { Surface { FriendRequestsContent(FriendRequestsUiState()) } }
}
