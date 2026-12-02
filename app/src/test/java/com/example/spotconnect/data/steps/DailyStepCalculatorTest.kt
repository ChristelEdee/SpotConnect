package com.example.spotconnect.data.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The daily activity rules from section A.2: one count per day, never negative, and the day resets
 * at midnight local time. The counter is the phone's total since it was turned on, so the daily
 * count is built from the difference between readings.
 */
class DailyStepCalculatorTest {
    @Test
    fun aFirstReadingOnAPhoneTurnedOnTodayCountsEveryStepOnIt() {
        val state = DailyStepCalculator.update(previous = null, counterValue = 5_000, today = MONDAY, bootedToday = true, now = NOON)

        // Issue #75: this used to show 0 until the next step.
        assertEquals(5_000, state.stepsToday)
        assertNull(state.countedSince)
        assertEquals(5_000, state.lastCounterValue)
    }

    @Test
    fun aFirstReadingOnAnOlderBootStartsAtZeroAndSaysSince() {
        val state = DailyStepCalculator.update(previous = null, counterValue = 5_000, today = MONDAY, bootedToday = false, now = NOON)

        // Some of those 5,000 steps may be from earlier days, so none of them are claimed.
        assertEquals(0, state.stepsToday)
        assertEquals(NOON, state.countedSince)
        assertEquals(MONDAY, state.date)
    }

    @Test
    fun aPartialDayStaysPartialUntilMidnight() {
        val partial = StepTrackingState(date = MONDAY, stepsToday = 300, lastCounterValue = 5_300, countedSince = NOON)

        val later = DailyStepCalculator.update(partial, counterValue = 5_500, today = MONDAY)
        val nextDay = DailyStepCalculator.update(later, counterValue = 5_600, today = TUESDAY)

        assertEquals(NOON, later.countedSince)
        assertNull(nextDay.countedSince)
    }

    @Test
    fun readingsTheSameDayAddUp() {
        val first = DailyStepCalculator.update(null, counterValue = 5_000, today = MONDAY, bootedToday = false)
        val second = DailyStepCalculator.update(first, counterValue = 5_300, today = MONDAY)
        val third = DailyStepCalculator.update(second, counterValue = 6_000, today = MONDAY)

        assertEquals(300, second.stepsToday)
        assertEquals(1_000, third.stepsToday)
    }

    @Test
    fun theCountStartsAgainAtMidnight() {
        val evening = StepTrackingState(date = MONDAY, stepsToday = 9_000, lastCounterValue = 20_000)

        val morning = DailyStepCalculator.update(evening, counterValue = 20_250, today = TUESDAY)

        // Only the steps since the last reading count for the new day.
        assertEquals(250, morning.stepsToday)
        assertEquals(TUESDAY, morning.date)
    }

    @Test
    fun aRestartedPhoneCountsEveryStepOnTheNewCounter() {
        val before = StepTrackingState(date = MONDAY, stepsToday = 4_000, lastCounterValue = 30_000)

        val after = DailyStepCalculator.update(before, counterValue = 120, today = MONDAY)

        assertEquals(4_120, after.stepsToday)
        assertEquals(120, after.lastCounterValue)
    }

    @Test
    fun theSameReadingTwiceAddsNothing() {
        val state = StepTrackingState(date = MONDAY, stepsToday = 700, lastCounterValue = 8_000)

        assertEquals(700, DailyStepCalculator.update(state, counterValue = 8_000, today = MONDAY).stepsToday)
    }

    @Test
    fun theCountIsNeverNegativeAndNeverOverflows() {
        val corrupted = StepTrackingState(date = MONDAY, stepsToday = -50, lastCounterValue = 100)
        val huge = StepTrackingState(date = MONDAY, stepsToday = Int.MAX_VALUE - 1, lastCounterValue = 0)

        assertEquals(0, DailyStepCalculator.update(corrupted, counterValue = 100, today = MONDAY).stepsToday)
        assertEquals(Int.MAX_VALUE, DailyStepCalculator.update(huge, counterValue = 1_000, today = MONDAY).stepsToday)
    }

    private companion object {
        const val MONDAY = "2026-11-23"
        const val TUESDAY = "2026-11-24"
        const val NOON = 1_795_953_600_000L
    }
}
