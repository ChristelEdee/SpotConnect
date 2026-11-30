package com.example.spotconnect.ui.social

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.spotconnect.data.local.FriendUpdateKind
import com.example.spotconnect.data.local.FriendUpdateSummary
import com.example.spotconnect.data.local.StandingSummary
import com.example.spotconnect.data.local.StandingsPeriod
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.ui.components.DayHeader
import com.example.spotconnect.ui.components.HalftoneBackground
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.SocialUiState
import com.example.spotconnect.ui.viewmodels.groupUpdatesByDay
import com.example.spotconnect.ui.viewmodels.rankStandings

/**
 * The Social screen, drawn from [state] alone.
 *
 * This is the stateless half: the period, the standings, the updates and the taps all arrive as
 * parameters, so a preview can render the screen — loaded or with no friends yet — without a
 * ViewModel or a signed-in user. [SocialScreen] supplies the state and the actions.
 *
 * Top to bottom, as in the mock-up: the period chips, the standings chart and who is winning, then
 * the friends' updates grouped by day.
 *
 * @param onPeriodSelect reports a tap on one of the period chips.
 * @param onRetry retries a failed cache observation.
 */
@Composable
fun SocialContent(
    state: SocialUiState,
    modifier: Modifier = Modifier,
    onPeriodSelect: (StandingsPeriod) -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val topBarInset = LocalTopBarInset.current
    Box(modifier = modifier.fillMaxSize()) {
        HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.35f)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, top = 16.dp + topBarInset, end = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "periods") {
                PeriodChips(selected = state.period, onSelect = onPeriodSelect)
            }
            item(key = "title") {
                Text(
                    text = stringResource(standingsTitle(state.period)),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.isLoading) {
                item(key = "loading") { CircularProgressIndicator() }
            }
            state.error?.let { error ->
                item(key = "error") {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.requests_retry)) }
                }
            }
            if (state.availableStandings.any { !it.isSelf }) {
                item(key = "chart") {
                    StandingsChart(standings = state.availableStandings, modifier = Modifier.padding(top = 8.dp))
                }
                item(key = "leader") {
                    LeaderText(state = state)
                }
            } else if (state.hasFriends) {
                item(key = "waiting") { EmptyText(stringResource(R.string.social_waiting_activity)) }
            } else if (!state.isLoading && state.error == null) {
                item(key = "no-friends") {
                    EmptyText(text = stringResource(R.string.social_no_friends))
                }
            }

            item(key = "divider") {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 2.dp,
                    color = MaterialTheme.colorScheme.primaryContainer,
                )
            }

            if (state.updateDays.isEmpty() && !state.isLoading && state.error == null) {
                item(key = "no-updates") {
                    EmptyText(text = stringResource(R.string.social_no_updates))
                }
            } else {
                state.updateDays.forEach { day ->
                    item(key = "day-${day.dateLabel}") {
                        DayHeader(date = day.dateLabel)
                    }
                    items(items = day.updates, key = { it.id }) { update ->
                        FriendUpdateCard(
                            update = update,
                        )
                    }
                }
            }
        }
    }
}

/** Today / This week / This month, sharing the width evenly so all three fit on a phone. */
@Composable
private fun PeriodChips(
    selected: StandingsPeriod,
    onSelect: (StandingsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StandingsPeriod.entries.forEach { period ->
            FilterChip(
                selected = period == selected,
                onClick = { onSelect(period) },
                // The default selected colours put green text on green; these keep the label readable.
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                label = {
                    Text(
                        text = stringResource(periodLabel(period)),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** "Jeff is winning by 2,350 steps!", with the number in green as on the Home screen. */
@Composable
private fun LeaderText(
    state: SocialUiState,
    modifier: Modifier = Modifier,
) {
    val leader = state.leader ?: return
    val lead = formatSteps(state.leadBy)
    val text =
        when {
            state.leadBy == 0 -> stringResource(R.string.social_leader_tied)
            leader.isSelf -> stringResource(R.string.social_leader_lead_you, lead)
            else -> stringResource(R.string.social_leader_lead, leader.displayName, lead)
        }

    Text(
        text = highlighted(text, lead, MaterialTheme.colorScheme.primary),
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun EmptyText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun periodLabel(period: StandingsPeriod): Int =
    when (period) {
        StandingsPeriod.TODAY -> R.string.social_period_today
        StandingsPeriod.THIS_WEEK -> R.string.social_period_week
        StandingsPeriod.THIS_MONTH -> R.string.social_period_month
    }

private fun standingsTitle(period: StandingsPeriod): Int =
    when (period) {
        StandingsPeriod.TODAY -> R.string.social_standings_today
        StandingsPeriod.THIS_WEEK -> R.string.social_standings_week
        StandingsPeriod.THIS_MONTH -> R.string.social_standings_month
    }

@Preview(showBackground = true, heightDp = 1000)
@Preview(showBackground = true, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SocialContentPreview() {
    SpotConnectTheme {
        Surface {
            SocialContent(
                state =
                    SocialUiState(
                        standings = rankStandings(previewStandings),
                        updateDays = groupUpdatesByDay(previewUpdates),
                    ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SocialContentNoFriendsPreview() {
    SpotConnectTheme {
        Surface {
            SocialContent(state = SocialUiState(standings = rankStandings(previewStandings.filter { it.isSelf })))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SocialContentWaitingPreview() {
    SpotConnectTheme {
        Surface {
            SocialContent(
                state =
                    SocialUiState(
                        standings = rankStandings(listOf(StandingSummary("friend", "Eli", 0, false, hasActivity = false))),
                    ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SocialContentErrorPreview() {
    SpotConnectTheme {
        Surface {
            SocialContent(state = SocialUiState(error = "Progress could not be loaded. Please try again."))
        }
    }
}

/** Sample people for the previews only. */
private val previewStandings =
    listOf(
        StandingSummary("1", "Jeff", 12450, isSelf = false),
        StandingSummary("2", "Eli", 10100, isSelf = false),
        StandingSummary("3", "John", 8200, isSelf = false),
        StandingSummary("me", null, 5400, isSelf = true),
        StandingSummary("4", "Joan", 6900, isSelf = false),
        StandingSummary("5", "ThirtyCharacterDisplayNameTest", 3100, isSelf = false),
    )

/** Sample updates for the previews only, newest first, on 30 and 29 September 2026. */
private val previewUpdates =
    listOf(
        FriendUpdateSummary("1", "John", FriendUpdateKind.WALKED_STEPS, 6500, 1790784000000),
        FriendUpdateSummary("2", "Eli", FriendUpdateKind.REACHED_STEP_GOAL, 10000, 1790780000000),
        FriendUpdateSummary("3", "Joan", FriendUpdateKind.MET_SPOTS, 4, 1790776000000),
        FriendUpdateSummary("4", "Name with spaces", FriendUpdateKind.MET_SPOTS, 1, 1790690000000),
    )
