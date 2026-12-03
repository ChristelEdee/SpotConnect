package com.example.spotconnect.ui.notifications

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.R
import com.example.spotconnect.data.local.NotificationItem
import com.example.spotconnect.data.local.NotificationKind
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.ProfileDetails

/**
 * The bell in the top bar: a badge with the number of new items, and a panel anchored under it.
 * The panel closes on an outside tap or Back, which DropdownMenu handles.
 */
@Composable
fun NotificationsButton(modifier: Modifier = Modifier) {
    // Previews have no app services, so they get the plain bell.
    if (LocalInspectionMode.current) {
        BellIcon(count = 0, onClick = {}, modifier = modifier)
        return
    }
    val viewModel = notificationsViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        BellIcon(count = state.items.size, onClick = { open = true })
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 280.dp, max = 360.dp),
        ) {
            NotificationsPanel(
                state = state,
                onDismiss = viewModel::dismiss,
                onClearAll = viewModel::clearAll,
            )
        }
    }
}

@Composable
private fun BellIcon(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description =
        if (count == 0) {
            stringResource(R.string.notifications_bell)
        } else {
            pluralStringResource(R.plurals.notifications_bell_unread, count, count)
        }
    IconButton(onClick = onClick, modifier = modifier) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    // The number is already in the bell's description, so TalkBack skips the badge.
                    Badge(modifier = Modifier.clearAndSetSemantics {}) {
                        Text(if (count > 9) "9+" else count.toString())
                    }
                }
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_bell),
                contentDescription = description,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** The panel's content: title, Clear all, then the rows, or the loading, error or empty state. */
@Composable
fun NotificationsPanel(
    state: NotificationsUiState,
    onDismiss: (NotificationItem) -> Unit,
    onClearAll: () -> Unit,
    now: Long = System.currentTimeMillis(),
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.notifications_title),
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .weight(1f)
                        .semantics { heading() },
            )
            if (state.items.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(stringResource(R.string.notifications_clear_all))
                }
            }
        }
        when {
            state.isLoading -> {
                CircularProgressIndicator(modifier = Modifier.padding(16.dp).size(24.dp))
            }
            state.hasError -> {
                Text(
                    text = stringResource(R.string.notifications_error),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            state.items.isEmpty() -> {
                Text(
                    text = stringResource(R.string.notifications_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            else -> {
                Text(
                    text = stringResource(R.string.notifications_recently_connected),
                    style = MaterialTheme.typography.labelLarge,
                    modifier =
                        Modifier
                            .padding(vertical = 8.dp)
                            .semantics { heading() },
                )
                state.items.forEach { item ->
                    NotificationRow(item = item, now = now, onDismiss = { onDismiss(item) })
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    now: Long,
    onDismiss: () -> Unit,
) {
    val name = item.displayName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.notifications_someone)
    val text =
        when (item.kind) {
            NotificationKind.MET -> stringResource(R.string.notifications_met, name)
            NotificationKind.NEW_FRIEND -> stringResource(R.string.notifications_new_friend, name)
        }
    val time = DateUtils.getRelativeTimeSpanString(item.time, now, DateUtils.MINUTE_IN_MILLIS).toString()
    val dismissLabel = stringResource(R.string.notifications_dismiss, name)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfilePhoto(
            profile = ProfileDetails(displayName = name, photoUrl = item.photoUrl),
            modifier = Modifier.size(36.dp),
        )
        // The text and time are read together by TalkBack.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .semantics(mergeDescendants = true) {},
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = time,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDismiss) {
            Text(
                text = "✕",
                modifier = Modifier.clearAndSetSemantics { contentDescription = dismissLabel },
            )
        }
    }
}

@Composable
private fun notificationsViewModel(): NotificationsViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    NotificationsViewModel(
                        session = services.session,
                        notifications = services.notifications,
                        hiddenUserIds = services.blocks::watchHiddenUserIds,
                        profileOf = services.users::getProfile,
                    ) as T
            }
        }
    return viewModel(factory = factory)
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun NotificationsPanelPreview() {
    SpotConnectTheme {
        Surface {
            NotificationsPanel(
                state =
                    NotificationsUiState(
                        isLoading = false,
                        items =
                            listOf(
                                NotificationItem("met:1", NotificationKind.MET, "alex", time = 0L, displayName = "Alex Morgan"),
                                NotificationItem("friend:a:b", NotificationKind.NEW_FRIEND, "sam", time = 0L, displayName = "Sam"),
                            ),
                    ),
                onDismiss = {},
                onClearAll = {},
                now = 5 * 60 * 1000L,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NotificationsPanelEmptyPreview() {
    SpotConnectTheme {
        Surface {
            NotificationsPanel(state = NotificationsUiState(isLoading = false), onDismiss = {}, onClearAll = {})
        }
    }
}
