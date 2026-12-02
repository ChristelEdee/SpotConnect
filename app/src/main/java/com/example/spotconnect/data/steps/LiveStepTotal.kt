package com.example.spotconnect.data.steps

/**
 * Today's step count as a screen should show it.
 *
 * @property countedSince when the count started part-way through the day, or null when it covers
 * the whole day; see [StepTrackingState.countedSince].
 */
data class TodaySteps(
    val steps: Int,
    val countedSince: Long? = null,
)

/**
 * Combines the exact counter with the faster step detector, so the number moves as soon as the user
 * walks without ever counting a step twice.
 *
 * The counter's total is the truth and the only thing saved. A detected step the counter hasn't
 * reported yet is shown on top as pending; when the counter's next reading arrives, the steps it adds
 * use up the pending ones first. If the detector saw more steps than the counter ever reports, the
 * extra stays on screen only until the day changes or the screen is closed, and is never saved.
 *
 * Detected steps are ignored until a count for today exists, because they can't be added to a total
 * that isn't known yet.
 */
class LiveStepTotal(
    start: StepTrackingState? = null,
) {
    private var date: String? = start?.date
    private var confirmed: Int = start?.stepsToday ?: 0
    private var countedSince: Long? = start?.countedSince
    private var pending: Int = 0

    private val total: TodaySteps
        get() = TodaySteps(steps = (confirmed.toLong() + pending).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), countedSince = countedSince)

    /** A counter reading was turned into [state]. */
    fun onCounted(state: StepTrackingState): TodaySteps {
        pending =
            if (state.date == date) {
                // The counter's new steps include the detected ones it just caught up with.
                (pending - (state.stepsToday - confirmed).coerceAtLeast(0)).coerceAtLeast(0)
            } else {
                0
            }
        date = state.date
        confirmed = state.stepsToday
        countedSince = state.countedSince
        return total
    }

    /** The detector saw a step on [today]. Returns the new total, or null while there is no count for today. */
    fun onDetected(today: String): TodaySteps? {
        if (date != today) return null
        pending++
        return total
    }
}
