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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

/** The relationship filter applied alongside the search query. */
enum class HistoryFilter { ALL, FRIENDS, NOT_FRIENDS }

/**
 * Everything the History screen shows.
 *
 * @property query what the user typed in the search field.
 * @property days the encounters to draw, grouped by day and already filtered by [query].
 */
data class HistoryUiState(
    val query: String = "",
    val days: List<HistoryDay> = emptyList(),
    val filter: HistoryFilter = HistoryFilter.ALL,
    val isLoading: Boolean = false,
    val error: String? = null,
    val totalEncounters: Int = 0,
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
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val source: HistoryDataSource,
    private val session: SessionProvider,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    var uiState by mutableStateOf(HistoryUiState(isLoading = true))
        private set
    private val criteria = MutableStateFlow("" to HistoryFilter.ALL)
    private val retryRequests = MutableStateFlow(0)
    private var profileRows by mutableStateOf<List<HistoryEncounter>>(emptyList())
    private var selectedUserId by mutableStateOf<String?>(null)

    /** The selected person's latest cached profile, even when search hides their row. */
    val selectedProfile: HistoryEncounter?
        get() = profileRows.firstOrNull { it.otherUserId == selectedUserId }

    /** Selects an account id so the sheet follows the person's latest cached details. */
    fun openProfile(encounter: HistoryEncounter) {
        if (encounter.otherUserId.isNotBlank()) selectedUserId = encounter.otherUserId
    }

    /** Clears the selection when the sheet is dismissed. */
    fun closeProfile() {
        selectedUserId = null
    }

    init {
        viewModelScope.launch {
            var previousUserId: String? = null
            combine(session.userIdFlow, retryRequests) { userId, _ -> userId }.collectLatest { userId ->
                if (userId != previousUserId) criteria.value = "" to HistoryFilter.ALL
                previousUserId = userId
                selectedUserId = null
                profileRows = emptyList()
                uiState = HistoryUiState(query = criteria.value.first, filter = criteria.value.second, isLoading = userId != null)
                if (userId == null) return@collectLatest
                try {
                    combine(source.watchEncounters(userId), criteria) { rows, selected -> rows to selected }
                        .mapLatest { (rows, selected) ->
                            withContext(worker) {
                                val encounters = rows.sortedByDescending { it.time }.map { it.toHistoryEncounter() }
                                val days = buildDays(encounters, selected.first, selected.second)
                                Triple(days, rows.size, selected) to encounters
                            }
                        }.collect { (result, encounters) ->
                            val (days, count, selected) = result
                            profileRows = encounters
                            if (encounters.none { it.otherUserId == selectedUserId }) selectedUserId = null
                            if (selected == criteria.value) {
                                uiState = uiState.copy(days = days, totalEncounters = count, isLoading = false, error = null)
                            }
                        }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(isLoading = false, error = "History could not be loaded. Please try again.")
                }
            }
        }
    }

    /** Updates the query immediately; filtering and grouping run on the worker dispatcher. */
    fun setQuery(value: String) {
        uiState = uiState.copy(query = value)
        criteria.value = value to uiState.filter
    }

    /** Filters accepted friends independently of the search query. */
    fun setFilter(value: HistoryFilter) {
        uiState = uiState.copy(filter = value)
        criteria.value = uiState.query to value
    }

    /** Restarts the Room observation after a read failure. */
    fun retry() {
        retryRequests.value += 1
    }
}

/** The days to draw for [encounters] with [query] applied. */
internal fun buildDays(
    encounters: List<HistoryEncounter>,
    query: String,
    filter: HistoryFilter = HistoryFilter.ALL,
): List<HistoryDay> =
    groupByDay(
        filterEncounters(encounters, query).filter {
            when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.FRIENDS -> it.isFriend
                HistoryFilter.NOT_FRIENDS -> !it.isFriend
            }
        },
    )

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
        otherUserId = otherUserId,
        profile = profile?.let { ProfileDetails(it.displayName, it.username, it.bio.orEmpty(), it.photoUrl) },
    )

private const val UNKNOWN_NAME = "Someone"
