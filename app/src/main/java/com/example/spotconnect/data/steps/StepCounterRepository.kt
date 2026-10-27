package com.example.spotconnect.data.steps

import android.content.Context
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.DailyActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Used as the owner of the daily activity until the user is signed in. */
const val LOCAL_USER_ID = "local-user"

/**
 * Today's step count for one user.
 *
 * Combines the step counter sensor, the saved [StepTrackingState] and the local database: every
 * new count is saved in the DailyActivity table (one row per user per day).
 */
class StepCounterRepository(
    private val sensor: StepCounterSensor,
    private val store: StepTrackingStore,
    private val dailyActivityRepository: DailyActivityRepository,
    private val userId: String,
    private val today: () -> String = ::currentLocalDate,
) {
    val isSensorAvailable: Boolean
        get() = sensor.isAvailable

    /** Steps already counted today, available right away without waiting for the sensor. */
    fun lastKnownStepsToday(): Int = store.load()?.takeIf { it.date == today() }?.stepsToday ?: 0

    /**
     * Today's step count, updated while the flow is collected. It starts with the last known count
     * and then follows the sensor.
     */
    fun todaySteps(): Flow<Int> =
        sensor
            .readings()
            .map { counterValue ->
                val date = today()
                val state = DailyStepCalculator.update(store.load(), counterValue, date)
                store.save(state)
                saveSteps(date = date, steps = state.stepsToday)
                state.stepsToday
            }.onStart { emit(lastKnownStepsToday()) }
            .distinctUntilChanged()

    // Only the steps change, so the day's other numbers (active minutes, people met) are kept.
    private suspend fun saveSteps(
        date: String,
        steps: Int,
    ) {
        val day = dailyActivityRepository.getActivityForDay(userId, date) ?: DailyActivity(userId = userId, date = date)
        dailyActivityRepository.saveActivity(day.copy(steps = steps))
    }

    companion object {
        fun create(
            context: Context,
            userId: String,
        ): StepCounterRepository {
            val app = context.applicationContext as SpotConnectApp
            return StepCounterRepository(
                sensor = StepCounterSensor(context),
                store = StepTrackingStore(context),
                dailyActivityRepository = DailyActivityRepository(app.db.dailyActivityDao()),
                userId = userId,
            )
        }
    }
}

/** Today's date in the phone's time zone, in the same yyyy-MM-dd format as DailyActivity.date. */
fun currentLocalDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
