package com.example.spotconnect.data.steps

import com.example.spotconnect.data.local.DailyActivity
import com.example.spotconnect.data.local.DailyActivityDao
import com.example.spotconnect.data.local.DailyActivityRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The step count from the sensors to the screen and the database, with fake sensors (issue #75).
 * Each case reads the flow the Home screen collects.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StepCounterRepositoryTest {
    private val sensor = FakeSource()
    private val store = FakeStore()
    private val dao = FakeDailyActivityDao()
    private var bootedToday = false

    private fun repository() =
        StepCounterRepository(
            sensor = sensor,
            store = store,
            dailyActivityRepository = DailyActivityRepository(dao),
            userId = "a",
            today = { MONDAY },
            now = { NOON },
            bootTime = { if (bootedToday) MIDNIGHT + 1 else MIDNIGHT - 1 },
            startOfToday = { MIDNIGHT },
        )

    /** Collects what Home would show, until the test ends. */
    private fun TestScope.watch(): MutableList<TodaySteps?> {
        val shown = mutableListOf<TodaySteps?>()
        backgroundScope.launch { repository().todaySteps().collect { shown += it } }
        runCurrent()
        return shown
    }

    @Test
    fun aFreshInstallWaitsInsteadOfShowingZero() =
        runTest {
            val shown = watch()

            assertEquals(listOf<TodaySteps?>(null), shown)
            assertNull(repository().lastKnownToday())
        }

    @Test
    fun theFirstReadingAfterATodayBootShowsTheWholeDay() =
        runTest {
            bootedToday = true
            val shown = watch()

            sensor.counter.emit(4_200)
            runCurrent()

            assertEquals(TodaySteps(4_200), shown.last())
            assertEquals(4_200, dao.days.getValue(MONDAY).steps)
        }

    @Test
    fun theFirstReadingOnAnOlderBootIsMarkedAsPartial() =
        runTest {
            val shown = watch()

            sensor.counter.emit(90_000)
            runCurrent()

            assertEquals(TodaySteps(0, countedSince = NOON), shown.last())
        }

    @Test
    fun detectedStepsShowAtOnceButOnlyCountedStepsAreSaved() =
        runTest {
            store.state = StepTrackingState(MONDAY, stepsToday = 100, lastCounterValue = 1_000)
            val shown = watch()
            assertEquals(TodaySteps(100), shown.single())

            sensor.detector.emit(Unit)
            sensor.detector.emit(Unit)
            runCurrent()
            assertEquals(TodaySteps(102), shown.last())
            // Nothing is saved for a step only the detector saw.
            assertNull(dao.days[MONDAY])

            sensor.counter.emit(1_002)
            runCurrent()
            assertEquals(TodaySteps(102), shown.last())
            assertEquals(102, dao.days.getValue(MONDAY).steps)
        }

    @Test
    fun closingAndReopeningNeverCountsAStepTwice() =
        runTest {
            store.state = StepTrackingState(MONDAY, stepsToday = 100, lastCounterValue = 1_000)
            watch()
            sensor.detector.emit(Unit)
            sensor.counter.emit(1_001)
            runCurrent()

            // Home is closed and opened again; the counter re-sends its current value.
            val reopened = watch()
            sensor.counter.emit(1_001)
            runCurrent()

            assertEquals(TodaySteps(101), reopened.last())
            assertEquals(101, dao.days.getValue(MONDAY).steps)
        }

    @Test
    fun otherNumbersForTheDayAreKept() =
        runTest {
            store.state = StepTrackingState(MONDAY, stepsToday = 0, lastCounterValue = 1_000)
            dao.days[MONDAY] = DailyActivity(userId = "a", date = MONDAY, activeMinutes = 30, peopleMet = 2)
            watch()

            sensor.counter.emit(1_050)
            runCurrent()

            assertEquals(DailyActivity("a", MONDAY, steps = 50, activeMinutes = 30, peopleMet = 2), dao.days[MONDAY])
        }

    private class FakeSource : StepSource {
        val counter = MutableSharedFlow<Long>()
        val detector = MutableSharedFlow<Unit>()
        override val isAvailable = true

        override fun counterReadings(): Flow<Long> = counter

        override fun detectedSteps(): Flow<Unit> = detector
    }

    private class FakeStore : StepStateStore {
        var state: StepTrackingState? = null

        override fun load() = state

        override fun save(state: StepTrackingState) {
            this.state = state
        }
    }

    private class FakeDailyActivityDao : DailyActivityDao {
        val days = mutableMapOf<String, DailyActivity>()

        override suspend fun saveActivity(activity: DailyActivity) {
            days[activity.date] = activity
        }

        override suspend fun getActivityForDay(
            userId: String,
            date: String,
        ) = days[date]

        override fun watchActivityForDay(
            userId: String,
            date: String,
        ): Flow<DailyActivity?> = flowOf(days[date])

        override fun watchActivityBetween(
            userId: String,
            startDate: String,
            endDate: String,
        ): Flow<List<DailyActivity>> = flowOf(days.values.toList())
    }

    private companion object {
        const val MONDAY = "2026-11-23"
        const val MIDNIGHT = 1_795_910_400_000L
        const val NOON = MIDNIGHT + 12 * 60 * 60 * 1000L
    }
}
