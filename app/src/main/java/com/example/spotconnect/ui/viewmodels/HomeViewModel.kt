package com.example.spotconnect.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.HomeDataSource
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import com.example.spotconnect.ui.home.HomeSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Observes Home's cached goal and recent encounters for the signed-in account. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    source: HomeDataSource,
    session: SessionProvider,
    recentWindowStart: () -> Long = { startOfRecentWindow() },
    recentDays: () -> List<String> = { lastSevenDays() },
) : ViewModel() {
    private val emptySummary = HomeSummary(User.DEFAULT_DAILY_STEP_GOAL, 0)

    /** Database observations stop when Home has no active UI collectors. */
    val summary =
        session.userIdFlow
            .onStart { emit(session.currentUserId) }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) {
                    flowOf(emptySummary)
                } else {
                    val days = recentDays()
                    combine(
                        source.watchProfile(userId).onStart { emit(null) },
                        source
                            .watchEncounterCountSince(userId, recentWindowStart())
                            .onStart { emit(0) },
                        source
                            .watchDailyActivityBetween(userId, days.first(), days.last())
                            .onStart { emit(emptyList()) },
                        // Local only: these never came from the cloud and are never sent to it.
                        source.watchSpots(userId).onStart { emit(emptyList()) },
                    ) { profile, count, activity, spots ->
                        val stepsByDate = activity.associate { it.date to it.steps }
                        HomeSummary(
                            stepGoal = profile?.dailyStepGoal ?: User.DEFAULT_DAILY_STEP_GOAL,
                            spotsCrossedRecently = count,
                            displayName = profile?.displayName?.takeIf { it.isNotBlank() },
                            weeklySteps = days.map { stepsByDate[it] ?: 0 },
                            metSpots = spots,
                        )
                    }.onStart { emit(emptySummary) }
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5000, replayExpirationMillis = 0),
                initialValue = emptySummary,
            )
}

/** Midnight six days ago, preserving the existing seven-day encounter window. */
internal fun startOfRecentWindow(now: Calendar = Calendar.getInstance()): Long =
    (now.clone() as Calendar)
        .apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

/** The last seven dates as "yyyy-MM-dd", oldest first and ending today. */
internal fun lastSevenDays(now: Calendar = Calendar.getInstance()): List<String> {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val day = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
    return List(7) {
        format.format(day.time).also { day.add(Calendar.DAY_OF_YEAR, 1) }
    }
}
