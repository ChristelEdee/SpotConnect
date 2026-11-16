package com.example.spotconnect.ui.history

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.spotconnect.R
import com.example.spotconnect.ui.theme.SpotConnectTheme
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
 */
@Composable
fun HistoryContent(
    state: HistoryUiState,
    modifier: Modifier = Modifier,
    onQueryChange: (String) -> Unit = {},
    onAddClick: (HistoryEncounter) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        HistorySearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )

        if (state.isEmpty) {
            Text(
                text = stringResource(R.string.history_empty),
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
                        HistoryDateHeader(date = day.dateLabel)
                    }
                    items(items = day.encounters, key = { it.id }) { encounter ->
                        EncounterCard(
                            encounter = encounter,
                            onAddClick = { onAddClick(encounter) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The centred day heading between groups.
 *
 * It stays in this file because the screen is its only user; a second screen wanting the same
 * heading is the moment to move it next to the search bar.
 */
@Composable
private fun HistoryDateHeader(
    date: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = date,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 4.dp)
                .semantics { heading() },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
