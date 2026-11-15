package com.example.spotconnect.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.Calendar

/**
 * The Home numbers that come from the database, read from the Room cache.
 *
 * The step goal is the signed-in user's own setting. "Recently" means the last seven days,
 * including today, counted from the cached encounters.
 */
@Composable
fun rememberHomeSummary(): HomeSummary {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as SpotConnectApp }
    val userId by app.session.userIdFlow.collectAsStateWithLifecycle(initialValue = app.session.currentUserId)

    val profileFlow: Flow<User?> =
        remember(userId) {
            userId?.let { app.users.watchProfile(it) } ?: flowOf(null)
        }
    val profile by profileFlow.collectAsStateWithLifecycle(null)

    val peopleMetFlow: Flow<Int> =
        remember(userId) {
            userId?.let { app.encounters.watchEncounterCountSince(it, startOfRecentWindow()) } ?: flowOf(0)
        }
    val peopleMetRecently by peopleMetFlow.collectAsStateWithLifecycle(0)

    return HomeSummary(
        stepGoal = profile?.dailyStepGoal ?: User.DEFAULT_DAILY_STEP_GOAL,
        spotsCrossedRecently = peopleMetRecently,
    )
}

// Midnight six days ago, so the window covers seven days including today.
private fun startOfRecentWindow(): Long =
    Calendar
        .getInstance()
        .apply {
            add(Calendar.DAY_OF_YEAR, -RECENT_DAYS + 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

private const val RECENT_DAYS = 7
