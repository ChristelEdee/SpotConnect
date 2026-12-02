package com.example.spotconnect.data.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The detector makes the number move straight away (issue #75), and the counter stays the truth: a
 * step is never counted twice, and the shown total never jumps backwards while the counter catches up.
 */
class LiveStepTotalTest {
    private fun counted(
        steps: Int,
        date: String = MONDAY,
        countedSince: Long? = null,
    ) = StepTrackingState(date = date, stepsToday = steps, lastCounterValue = 0, countedSince = countedSince)

    @Test
    fun detectedStepsShowBeforeTheCounterReportsThem() {
        val live = LiveStepTotal(counted(100))

        assertEquals(101, live.onDetected(MONDAY)?.steps)
        assertEquals(102, live.onDetected(MONDAY)?.steps)
    }

    @Test
    fun theCounterCatchingUpDoesNotCountTheStepsTwice() {
        val live = LiveStepTotal(counted(100))
        repeat(3) { live.onDetected(MONDAY) }

        // The counter reports the same three steps.
        assertEquals(103, live.onCounted(counted(103)).steps)
        assertEquals(104, live.onDetected(MONDAY)?.steps)
    }

    @Test
    fun aCounterThatCatchesUpInPartsNeverGoesBackwards() {
        val live = LiveStepTotal(counted(100))
        repeat(5) { live.onDetected(MONDAY) }

        assertEquals(105, live.onCounted(counted(102)).steps)
        assertEquals(105, live.onCounted(counted(105)).steps)
        assertEquals(107, live.onCounted(counted(107)).steps)
    }

    @Test
    fun stepsTakenWhileTheAppWasClosedUseUpPendingStepsToo() {
        val live = LiveStepTotal(counted(100))
        live.onDetected(MONDAY)

        // The first reading after opening includes 50 steps from before plus the one just detected.
        assertEquals(151, live.onCounted(counted(151)).steps)
    }

    @Test
    fun nothingIsDetectedBeforeTodaysFirstCount() {
        val fresh = LiveStepTotal()
        val yesterday = LiveStepTotal(counted(9_000, date = SUNDAY))

        assertNull(fresh.onDetected(MONDAY))
        assertNull(yesterday.onDetected(MONDAY))
    }

    @Test
    fun aNewDayDropsTheDetectedStepsFromBefore() {
        val live = LiveStepTotal(counted(9_000, date = SUNDAY))
        live.onDetected(SUNDAY)

        assertEquals(20, live.onCounted(counted(20, date = MONDAY)).steps)
    }

    @Test
    fun countedSinceFollowsTheCounter() {
        val live = LiveStepTotal()

        assertEquals(NOON, live.onCounted(counted(0, countedSince = NOON)).countedSince)
        assertEquals(NOON, live.onDetected(MONDAY)?.countedSince)
    }

    private companion object {
        const val SUNDAY = "2026-11-22"
        const val MONDAY = "2026-11-23"
        const val NOON = 1_795_953_600_000L
    }
}
