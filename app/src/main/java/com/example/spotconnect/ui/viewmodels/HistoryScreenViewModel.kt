package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.EncounterSummary
import com.example.spotconnect.data.local.HistoryDataSource
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.history.HistoryEncounter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One day's group in the list: the heading and the encounters that happened on it.
 *
 * The list is grouped before it is drawn so the screen emits two items per day — a heading and its
 * cards — instead of deciding grouping while it lays out.
 */
data class HistoryDay(
    val dateLabel: String,
    val encounters: List<HistoryEncounter>,
)

/**
 * Everything the History screen shows.
 *
 * @property query what the user typed in the search field.
 * @property days the encounters to draw, grouped by day and already filtered by [query].
 */
data class HistoryUiState(
    val query: String = "",
    val days: List<HistoryDay> = emptyList(),
) {
    /** True when there is nothing to draw, whether the user has no history or the search missed. */
    val isEmpty: Boolean
        get() = days.isEmpty()
}

/**
 * The state and the work behind the History screen.
 *
 * The screen only draws [uiState] and reports taps, so the layout can be previewed with fixed data
 * and this can be tested without Compose. The list comes from [HistoryDataSource], which already
 * leaves out anyone hidden by a block, and is rebuilt whenever the cache changes or the user types.
 *
 * The query lives here rather than in the composition, so it survives rotation; it is deliberately
 * not restored after the process is killed, which only costs the user a retype.
 *
 * @param source the encounters to show, already filtered by blocks.
 * @param session who is signed in; signed out means an empty screen rather than a stale list.
 */
class HistoryViewModel(
    private val source: HistoryDataSource,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(HistoryUiState())
        private set

    /** The whole list for the signed-in user; the query only shapes what is shown. */
    private var encounters: List<HistoryEncounter> = emptyList()

    init {
        viewModelScope.launch {
            session.userIdFlow.collectLatest { userId ->
                // A different account never inherits the previous one's rows, not even for a frame.
                encounters = emptyList()
                uiState = uiState.copy(days = emptyList())
                if (userId == null) return@collectLatest

                source.watchEncounters(userId).collect { summaries ->
                    encounters = summaries.map { it.toHistoryEncounter() }
                    uiState = uiState.copy(days = buildDays(encounters, uiState.query))
                }
            }
        }
    }

    /** Applies [value] as the search text, re-filtering the list that is already cached. */
    fun setQuery(value: String) {
        uiState = uiState.copy(query = value, days = buildDays(encounters, value))
    }
}

/** The days to draw for [encounters] with [query] applied. */
internal fun buildDays(
    encounters: List<HistoryEncounter>,
    query: String,
): List<HistoryDay> = groupByDay(filterEncounters(encounters, query))

/**
 * The encounters whose person matches [query], in the order they arrived.
 *
 * Matching is a case-insensitive "contains" on the display name against the trimmed query, which is
 * what the screen has always done; an empty query keeps everything. Nobody is dropped for having no
 * name yet — they are shown as [UNKNOWN_NAME] before this runs.
 */
internal fun filterEncounters(
    encounters: List<HistoryEncounter>,
    query: String,
): List<HistoryEncounter> {
    val needle = query.trim()
    if (needle.isEmpty()) return encounters
    return encounters.filter { it.displayName.contains(needle, ignoreCase = true) }
}

/** Groups [encounters] by their day heading, keeping the order they arrived in. */
internal fun groupByDay(encounters: List<HistoryEncounter>): List<HistoryDay> =
    encounters
        .groupBy { it.dateLabel }
        .map { (dateLabel, onDate) -> HistoryDay(dateLabel, onDate) }

/** Writes the time the way the mock-up does: day-month-year. */
internal fun dayLabel(time: Long): String = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(time))

private fun EncounterSummary.toHistoryEncounter() =
    HistoryEncounter(
        id = id,
        displayName = otherName ?: UNKNOWN_NAME,
        dateLabel = dayLabel(time),
        isFriend = isFriend,
    )

private const val UNKNOWN_NAME = "Someone"
