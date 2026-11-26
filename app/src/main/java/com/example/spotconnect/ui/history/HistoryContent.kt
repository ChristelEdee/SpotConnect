package com.example.spotconnect.ui.history

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.ui.components.DayHeader
import com.example.spotconnect.ui.components.HalftoneBackground
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.HistoryFilter
import com.example.spotconnect.ui.viewmodels.HistoryUiState
import com.example.spotconnect.ui.viewmodels.buildDays
import com.example.spotconnect.ui.viewmodels.groupByDay

/**
 * The History screen, drawn from [state] alone.
 *
 * This is the stateless half: the search text, the days and the taps all arrive as parameters, so a
 * preview or a screenshot test can render the screen — loaded, empty or searching — without a
 * ViewModel, Room or a signed-in user. [HistoryScreen] supplies the state and the actions.
 *
 * @param onQueryChange reports edits to the search field.
 * @param onAddClick reports a card's Add button; the friend cards do not offer it.
 * @param onBlockClick reports Block picked from a card's menu.
 * @param onReportClick reports Report picked from a card's menu.
 */
@Composable
fun HistoryContent(
    state: HistoryUiState,
    modifier: Modifier = Modifier,
    onQueryChange: (String) -> Unit = {},
    onFilterChange: (HistoryFilter) -> Unit = {},
    onRetry: () -> Unit = {},
    onAddClick: (HistoryEncounter) -> Unit = {},
    onProfileClick: (HistoryEncounter) -> Unit = {},
    onBlockClick: (HistoryEncounter) -> Unit = {},
    onReportClick: (HistoryEncounter) -> Unit = {},
) {
    // This screen keeps its search bar fixed, so it is inset for the bar rather than scrolling
    // under it; the list below it is the part that scrolls.
    val topBarInset = LocalTopBarInset.current
    Box(modifier = modifier.fillMaxSize()) {
        HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.35f)
        Column(modifier = Modifier.fillMaxSize().padding(start = 24.dp, top = topBarInset, end = 24.dp)) {
            HistorySearchBar(
                query = state.query,
                onQueryChange = onQueryChange,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            state.requestError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onFilterChange(filter) },
                        label = {
                            Text(
                                stringResource(
                                    when (filter) {
                                        HistoryFilter.ALL -> R.string.history_filter_all
                                        HistoryFilter.FRIENDS -> R.string.history_filter_friends
                                        HistoryFilter.NOT_FRIENDS -> R.string.history_filter_not_friends
                                    },
                                ),
                            )
                        },
                    )
                }
            }
            if (state.isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(stringResource(R.string.history_retry)) }
            }
            if (state.isEmpty && !state.isLoading && state.error == null) {
                Text(
                    text =
                        stringResource(
                            if (state.query.isNotBlank() || state.filter != HistoryFilter.ALL) {
                                R.string.history_no_matches
                            } else {
                                R.string.history_empty
                            },
                        ),
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.days.forEach { day ->
                        item(key = day.dateLabel) {
                            DayHeader(date = day.dateLabel)
                        }
                        items(items = day.encounters, key = { it.id }) { encounter ->
                            EncounterCard(
                                encounter = encounter,
                                onAddClick = { onAddClick(encounter) },
                                isSending = encounter.otherUserId in state.sending,
                                pendingOverride = encounter.otherUserId in state.pendingSent,
                                onProfileClick = { onProfileClick(encounter) },
                                onBlockClick = { onBlockClick(encounter) },
                                onReportClick = { onReportClick(encounter) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HistoryContentPreview() {
    SpotConnectTheme {
        Surface {
            HistoryContent(state = HistoryUiState(days = groupByDay(previewEncounters)))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryContentEmptyPreview() {
    SpotConnectTheme {
        Surface {
            HistoryContent(state = HistoryUiState())
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryContentLoadingPreview() {
    SpotConnectTheme { Surface { HistoryContent(HistoryUiState(isLoading = true)) } }
}

@Preview(showBackground = true)
@Composable
private fun HistoryContentErrorPreview() {
    SpotConnectTheme { Surface { HistoryContent(HistoryUiState(error = "History could not be loaded. Please try again.")) } }
}

@Preview(showBackground = true)
@Composable
private fun HistoryContentNoMatchesPreview() {
    SpotConnectTheme { Surface { HistoryContent(HistoryUiState(query = "No matching name")) } }
}

@Preview(showBackground = true)
@Composable
private fun HistoryContentSearchingPreview() {
    SpotConnectTheme {
        Surface {
            HistoryContent(
                state =
                    HistoryUiState(
                        query = "John",
                        days = buildDays(previewEncounters, "John"),
                    ),
            )
        }
    }
}

/** Sample rows for the previews only, newest day first. */
private val previewEncounters =
    listOf(
        HistoryEncounter(id = "1", displayName = "John", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "2", displayName = "Test2", dateLabel = "30-09-2026", isFriend = true),
        HistoryEncounter(id = "3", displayName = "LongTestUser", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "4", displayName = "Name with spaces", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "5", displayName = "John", dateLabel = "29-09-2026", isFriend = false),
        HistoryEncounter(id = "6", displayName = "Test2", dateLabel = "29-09-2026", isFriend = true),
        HistoryEncounter(id = "7", displayName = "LongTestUser", dateLabel = "29-09-2026", isFriend = false),
        HistoryEncounter(id = "8", displayName = "ThirtyCharacterDisplayNameTest", dateLabel = "28-09-2026", isFriend = false),
        HistoryEncounter(id = "9", displayName = "Sam", dateLabel = "28-09-2026", isFriend = true),
    )
