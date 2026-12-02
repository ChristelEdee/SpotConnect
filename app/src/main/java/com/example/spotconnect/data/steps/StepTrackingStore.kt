package com.example.spotconnect.data.steps

import android.content.Context
import androidx.core.content.edit

/** Where [StepTrackingState] is kept between app launches. */
interface StepStateStore {
    fun load(): StepTrackingState?

    fun save(state: StepTrackingState)
}

/**
 * Saves the [StepTrackingState] on the phone, so the daily count survives the app being closed.
 *
 * The raw counter value is a detail of how steps are counted, so it lives here and not in the
 * DailyActivity table. The daily step total itself is saved in the database.
 *
 * Each account has its own file. With one shared file, a second account on the same phone started
 * from the first account's count and was credited with their steps.
 */
class StepTrackingStore(
    context: Context,
    userId: String,
) : StepStateStore {
    private val prefs = context.getSharedPreferences("${PREFS_NAME}_$userId", Context.MODE_PRIVATE)

    override fun load(): StepTrackingState? {
        val date = prefs.getString(KEY_DATE, null) ?: return null
        return StepTrackingState(
            date = date,
            stepsToday = prefs.getInt(KEY_STEPS_TODAY, 0),
            lastCounterValue = prefs.getLong(KEY_LAST_COUNTER_VALUE, 0L),
            countedSince = prefs.getLong(KEY_COUNTED_SINCE, NOT_PARTIAL).takeIf { it != NOT_PARTIAL },
        )
    }

    override fun save(state: StepTrackingState) {
        prefs.edit {
            putString(KEY_DATE, state.date)
            putInt(KEY_STEPS_TODAY, state.stepsToday)
            putLong(KEY_LAST_COUNTER_VALUE, state.lastCounterValue)
            putLong(KEY_COUNTED_SINCE, state.countedSince ?: NOT_PARTIAL)
        }
    }

    private companion object {
        const val PREFS_NAME = "step_tracking"
        const val KEY_DATE = "date"
        const val KEY_STEPS_TODAY = "steps_today"
        const val KEY_LAST_COUNTER_VALUE = "last_counter_value"
        const val KEY_COUNTED_SINCE = "counted_since"
        const val NOT_PARTIAL = -1L
    }
}
