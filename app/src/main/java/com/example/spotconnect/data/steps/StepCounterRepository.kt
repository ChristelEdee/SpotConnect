package com.example.spotconnect.data.steps

import android.content.Context
import android.os.SystemClock
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.DailyActivityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Today's step count for one user.
 *
 * Combines the step sensors, the saved [StepTrackingState] and the local database: every new counter
 * reading is saved in the DailyActivity table (one row per user per day). Detected steps only change
 * what is on screen until the counter confirms them; see [LiveStepTotal].
 *
 * @param bootTime when the phone was last turned on, in milliseconds since the epoch.
 * @param startOfToday local midnight today, in milliseconds since the epoch.
 */
class StepCounterRepository(
    private val sensor: StepSource,
    private val store: StepStateStore,
    private val dailyActivityRepository: DailyActivityRepository,
    private val userId: String,
    private val today: () -> String = ::currentLocalDate,
    private val now: () -> Long = System::currentTimeMillis,
    private val bootTime: () -> Long = { System.currentTimeMillis() - SystemClock.elapsedRealtime() },
    private val startOfToday: () -> Long = ::localMidnight,
) {
    val isSensorAvailable: Boolean
        get() = sensor.isAvailable

    /** Today's count as last saved, right away without the sensor; null when nothing was counted today yet. */
    fun lastKnownToday(): TodaySteps? = store.load()?.takeIf { it.date == today() }?.let { TodaySteps(it.stepsToday, it.countedSince) }

    /**
     * Today's step count, updated while the flow is collected. It starts with the last known count,
     * or null until the first counter reading of the day arrives, and then follows the sensors.
     */
    fun todaySteps(): Flow<TodaySteps?> =
        flow {
            emit(lastKnownToday())
            val live = LiveStepTotal(store.load()?.takeIf { it.date == today() })
            merge(
                sensor.counterReadings().map { StepEvent.Counted(it) },
                sensor.detectedSteps().map { StepEvent.Detected },
            ).collect { event ->
                when (event) {
                    is StepEvent.Counted -> emit(live.onCounted(count(event.counterValue)))
                    StepEvent.Detected -> live.onDetected(today())?.let { emit(it) }
                }
            }
        }.distinctUntilChanged()

    private suspend fun count(counterValue: Long): StepTrackingState {
        val date = today()
        val state =
            DailyStepCalculator.update(
                previous = store.load(),
                counterValue = counterValue,
                today = date,
                bootedToday = bootTime() >= startOfToday(),
                now = now(),
            )
        store.save(state)
        saveSteps(date = date, steps = state.stepsToday)
        return state
    }

    // Only the steps change, so the day's other numbers (active minutes, people met) are kept.
    private suspend fun saveSteps(
        date: String,
        steps: Int,
    ) {
        val day = dailyActivityRepository.getActivityForDay(userId, date) ?: DailyActivity(userId = userId, date = date)
        dailyActivityRepository.saveActivity(day.copy(steps = steps))
    }

    private sealed interface StepEvent {
        data class Counted(
            val counterValue: Long,
        ) : StepEvent

        data object Detected : StepEvent
    }

    companion object {
        fun create(
            context: Context,
            userId: String,
        ): StepCounterRepository {
            val app = context.applicationContext as SpotConnectApp
            return StepCounterRepository(
                sensor = StepCounterSensor(context),
                store = StepTrackingStore(context, userId),
                dailyActivityRepository = DailyActivityRepository(app.db.dailyActivityDao()),
                userId = userId,
            )
        }
    }
}

/** Today's date in the phone's time zone, in the same yyyy-MM-dd format as DailyActivity.date. */
fun currentLocalDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/** Midnight at the start of today in the phone's time zone, in milliseconds since the epoch. */
fun localMidnight(): Long =
    Calendar
        .getInstance()
        .apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
