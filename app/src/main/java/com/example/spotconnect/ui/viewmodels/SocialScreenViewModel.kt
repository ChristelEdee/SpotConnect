package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.FriendUpdateSummary
import com.example.spotconnect.data.local.SocialDataSource
import com.example.spotconnect.data.local.StandingSummary
import com.example.spotconnect.data.local.StandingsPeriod
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.social.FriendUpdate
import com.example.spotconnect.ui.social.SocialStanding
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** One day's group of friends' updates: the heading and what happened on it. */
data class FriendUpdateDay(
    val dateLabel: String,
    val updates: List<FriendUpdate>,
)

/**
 * Everything the Social screen shows.
 *
 * @property period the stretch of time the standings cover, picked with the chips.
 * @property standings everyone in the standings, most steps first.
 * @property updateDays the friends' updates, grouped by day, newest first.
 * @property cheered the ids of the updates the user has cheered.
 */
data class SocialUiState(
    val period: StandingsPeriod = StandingsPeriod.TODAY,
    val standings: List<SocialStanding> = emptyList(),
    val updateDays: List<FriendUpdateDay> = emptyList(),
    val cheered: Set<String> = emptySet(),
) {
    /** True when there is somebody besides the user to compete with. */
    val hasFriends: Boolean
        get() = standings.any { !it.isSelf }

    /** Who has the most steps, or null when nobody is in the standings. */
    val leader: SocialStanding?
        get() = standings.firstOrNull()

    /** How many steps the leader is ahead of second place; 0 with fewer than two people. */
    val leadBy: Int
        get() = if (standings.size < 2) 0 else standings[0].steps - standings[1].steps
}

/**
 * The state and the work behind the Social screen.
 *
 * The screen only draws [uiState] and reports taps, the same split as the History screen, so the
 * layout can be previewed with fixed data and this can be tested without Compose. Changing the
 * period asks [source] for that period's standings; the updates do not depend on it.
 *
 * Cheers are kept here only: there is nowhere to send them yet, so they last as long as the screen.
 *
 * @param source the standings and the updates to show.
 * @param session who is signed in; signed out means an empty screen rather than a stale one.
 */
class SocialViewModel(
    private val source: SocialDataSource,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(SocialUiState())
        private set

    private val period = MutableStateFlow(StandingsPeriod.TODAY)

    init {
        viewModelScope.launch {
            session.userIdFlow.collectLatest { userId ->
                // A different account never inherits the previous one's friends, not even for a frame.
                uiState = SocialUiState(period = period.value)
                if (userId == null) return@collectLatest

                coroutineScope {
                    launch {
                        period.collectLatest { selected ->
                            source.watchStandings(userId, selected).collect { standings ->
                                uiState = uiState.copy(standings = rankStandings(standings))
                            }
                        }
                    }
                    launch {
                        source.watchFriendUpdates(userId).collect { updates ->
                            uiState = uiState.copy(updateDays = groupUpdatesByDay(updates))
                        }
                    }
                }
            }
        }
    }

    /** Shows the standings for [value]; the bars update when the source answers. */
    fun selectPeriod(value: StandingsPeriod) {
        period.value = value
        uiState = uiState.copy(period = value)
    }

    /** Cheers the update with [id], or takes the cheer back if it was already given. */
    fun toggleCheer(id: String) {
        val cheered = uiState.cheered
        uiState = uiState.copy(cheered = if (id in cheered) cheered - id else cheered + id)
    }
}

/** [standings] as bars, most steps first; ties keep the order they arrived in. */
internal fun rankStandings(standings: List<StandingSummary>): List<SocialStanding> =
    standings
        .sortedByDescending { it.steps }
        .map {
            SocialStanding(
                userId = it.userId,
                displayName = it.displayName ?: UNKNOWN_NAME,
                steps = it.steps,
                isSelf = it.isSelf,
            )
        }

/** [updates] grouped under their day heading, keeping the newest-first order they arrived in. */
internal fun groupUpdatesByDay(updates: List<FriendUpdateSummary>): List<FriendUpdateDay> =
    updates
        .map {
            FriendUpdate(
                id = it.id,
                displayName = it.displayName ?: UNKNOWN_NAME,
                kind = it.kind,
                amount = it.amount,
                dateLabel = dayLabel(it.time),
            )
        }.groupBy { it.dateLabel }
        .map { (dateLabel, onDate) -> FriendUpdateDay(dateLabel, onDate) }

private const val UNKNOWN_NAME = "Someone"
