package com.example.spotconnect.data.steps

import android.content.Context
import androidx.core.content.edit

/**
 * Saves the [StepTrackingState] on the phone, so the daily count survives the app being closed.
 *
 * The raw counter value is a detail of how steps are counted, so it lives here and not in the
 * DailyActivity table. The daily step total itself is saved in the database.
 */
class StepTrackingStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StepTrackingState? {
        val date = prefs.getString(KEY_DATE, null) ?: return null
        return StepTrackingState(
            date = date,
            stepsToday = prefs.getInt(KEY_STEPS_TODAY, 0),
            lastCounterValue = prefs.getLong(KEY_LAST_COUNTER_VALUE, 0L),
        )
    }

    fun save(state: StepTrackingState) {
        prefs.edit {
            putString(KEY_DATE, state.date)
            putInt(KEY_STEPS_TODAY, state.stepsToday)
            putLong(KEY_LAST_COUNTER_VALUE, state.lastCounterValue)
        }
    }

    private companion object {
        const val PREFS_NAME = "step_tracking"
        const val KEY_DATE = "date"
        const val KEY_STEPS_TODAY = "steps_today"
        const val KEY_LAST_COUNTER_VALUE = "last_counter_value"
    }
}
