package com.example.spotconnect.ui.social

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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

/**
 * Draws requests from supplied state, with all mutations delegated to the ViewModel.
 *
 * Incoming and sent requests are kept apart (issue #74, from beta feedback): each section has its own
 * coloured heading with a count and a line saying who has to answer, the heading stays at the top
 * while its section scrolls past, and sent cards are outlined and marked as waiting instead of filled
 * like the incoming cards that need an answer.
 */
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
        stickyHeader(key = "incoming-title") { RequestSectionHeading(RequestSection.INCOMING, state.incomingCount) }
        if (state.requests.incoming.isEmpty() && !state.isLoading && state.error == null) {
            item(key = "incoming-empty") { Text(stringResource(R.string.requests_no_incoming)) }
        }
        items(state.requests.incoming, key = { "incoming-${it.key}" }) { request ->
            FriendRequestCard(
                request = request,
                section = RequestSection.INCOMING,
                busy = request.key in state.busy,
                error = state.actionErrors[request.key],
                onAccept = { onAccept(request) },
                onDecline = { onDecline(request) },
            )
        }
        stickyHeader(key = "outgoing-title") { RequestSectionHeading(RequestSection.SENT, state.sentCount) }
        if (state.requests.outgoing.isEmpty() && !state.isLoading && state.error == null) {
            item(key = "outgoing-empty") { Text(stringResource(R.string.requests_no_sent)) }
        }
        items(state.requests.outgoing, key = { "outgoing-${it.key}" }) { request ->
            FriendRequestCard(
                request = request,
                section = RequestSection.SENT,
                busy = request.key in state.busy,
                error = state.actionErrors[request.key],
                onCancel = { onCancel(request) },
            )
        }
    }
}

/** The two halves of the Requests tab: requests the user has to answer, and ones they are waiting on. */
private enum class RequestSection(
    @param:StringRes val title: Int,
    @param:StringRes val hint: Int,
    @param:DrawableRes val icon: Int,
) {
    INCOMING(R.string.requests_incoming, R.string.requests_incoming_hint, R.drawable.ic_inbox),
    SENT(R.string.requests_sent, R.string.requests_sent_hint, R.drawable.ic_schedule),
}

/**
 * A section's title, its count and who has to answer, on a coloured band: strong for the requests
 * that need an answer, quiet for the ones waiting on someone else. TalkBack reads the band as one
 * heading, so swiping by headings jumps between the two sections.
 *
 * The band stays at the top while its section scrolls, so it is painted on the page's background
 * to keep cards from showing through around its rounded corners.
 */
@Composable
private fun RequestSectionHeading(
    section: RequestSection,
    count: Int,
) {
    val colors = MaterialTheme.colorScheme
    val incoming = section == RequestSection.INCOMING
    Box(Modifier.fillMaxWidth().background(colors.background).padding(top = 8.dp, bottom = 4.dp)) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (incoming) colors.primaryContainer else colors.surfaceContainerHighest,
            contentColor = if (incoming) colors.onPrimaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(section.icon), contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(section.title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(section.hint), style = MaterialTheme.typography.bodyMedium)
                }
                if (count > 0) {
                    RequestCount(
                        count = count,
                        color = if (incoming) colors.primary else colors.onSurfaceVariant,
                        contentColor = if (incoming) colors.onPrimary else colors.surfaceContainerHighest,
                    )
                }
            }
        }
    }
}

/** How many requests a section holds, read out as "2 requests" rather than a bare number. */
@Composable
private fun RequestCount(
    count: Int,
    color: Color,
    contentColor: Color,
) {
    val description = pluralStringResource(R.plurals.requests_count, count, count)
    Surface(
        shape = CircleShape,
        color = color,
        contentColor = contentColor,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Text(
            count.toString(),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/**
 * Shows the other person's cached identity and the actions allowed for this direction. Incoming
 * cards are filled because they need an answer; sent cards are outlined and say they are waiting.
 */
@Composable
private fun FriendRequestCard(
    request: PendingFriendRequest,
    section: RequestSection,
    busy: Boolean,
    error: String?,
    onAccept: () -> Unit = {},
    onDecline: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    val profile = request.profile
    val name = profile?.displayName?.ifBlank { null } ?: stringResource(R.string.requests_unknown_person)
    val incoming = section == RequestSection.INCOMING
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (incoming) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        border = if (incoming) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfilePhoto(ProfileDetails(name, profile?.username.orEmpty(), photoUrl = profile?.photoUrl), Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    profile?.username?.let { Text("@$it", style = MaterialTheme.typography.bodySmall) }
                    if (!incoming) WaitingLabel(Modifier.padding(top = 4.dp))
                }
            }
            // Wraps the buttons onto a second line at large font sizes instead of squeezing them.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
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

/** Marks a sent request as waiting on the other person, with the same clock as its section heading. */
@Composable
private fun WaitingLabel(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_schedule),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.requests_waiting),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val previewRequests =
    FriendRequestsUiState(
        requests =
            FriendRequests(
                incoming =
                    listOf(
                        PendingFriendRequest("alex", "me", 1, User("alex", "alex", "Alex Morgan")),
                        PendingFriendRequest("jo", "me", 2, User("jo", "jo_walks", "Jo Tremblay")),
                    ),
                outgoing = listOf(PendingFriendRequest("me", "sam", 3, User("sam", "sam", "Sam"))),
            ),
        isLoading = false,
    )

/** The preview's page background, which the pinned section headings are painted on. */
@Composable
private fun RequestsPreviewFrame(content: @Composable () -> Unit) {
    SpotConnectTheme { Surface(color = MaterialTheme.colorScheme.background, content = content) }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun PendingRequestsPreview() {
    RequestsPreviewFrame { FriendRequestsContent(previewRequests) }
}

@Preview(showBackground = true, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PendingRequestsDarkPreview() {
    RequestsPreviewFrame { FriendRequestsContent(previewRequests) }
}

@Preview(showBackground = true, heightDp = 800, fontScale = 2f)
@Composable
private fun PendingRequestsLargeTextPreview() {
    RequestsPreviewFrame { FriendRequestsContent(previewRequests) }
}

@Preview(showBackground = true)
@Composable
private fun EmptyRequestsPreview() {
    RequestsPreviewFrame { FriendRequestsContent(FriendRequestsUiState(isLoading = false)) }
}

@Preview(showBackground = true)
@Composable
private fun RequestsErrorPreview() {
    RequestsPreviewFrame {
        FriendRequestsContent(FriendRequestsUiState(isLoading = false, error = "Requests could not be loaded. Please try again."))
    }
}

@Preview(showBackground = true)
@Composable
private fun RequestsLoadingPreview() {
    RequestsPreviewFrame { FriendRequestsContent(FriendRequestsUiState()) }
}
