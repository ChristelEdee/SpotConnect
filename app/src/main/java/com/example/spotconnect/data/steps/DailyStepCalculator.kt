package com.example.spotconnect.data.steps

/**
 * What the step counter remembers between two sensor readings.
 *
 * @property date the local day (yyyy-MM-dd) that [stepsToday] belongs to.
 * @property stepsToday steps counted so far on [date]. Never negative.
 * @property lastCounterValue the last raw value from the phone's step counter, which is the
 * total number of steps since the phone was last turned on.
 * @property countedSince when today's count started part-way through the day (milliseconds since
 * the epoch), because the steps before it couldn't be known; null when it covers the whole day.
 */
data class StepTrackingState(
    val date: String,
    val stepsToday: Int,
    val lastCounterValue: Long,
    val countedSince: Long? = null,
)

/**
 * Turns raw step counter readings into a daily step count.
 *
 * Android's step counter (Sensor.TYPE_STEP_COUNTER) only gives the total number of steps since
 * the phone was turned on, so the daily count is built from the difference between readings:
 * - The very first reading has nothing to compare with. If the phone was turned on today, every
 *   step on the counter was taken today, so they all count. Otherwise some may be from earlier
 *   days, so counting starts at 0 and [StepTrackingState.countedSince] records when.
 * - If the counter goes down, the phone was restarted and the counter started again from 0.
 * - When the date changes, the count starts again from 0 (the day resets at midnight local time).
 *
 * The sensor keeps counting while the app is closed, so those steps are added the next time the
 * app reads the sensor, on the day the app is opened.
 */
object DailyStepCalculator {
    /**
     * @param bootedToday whether the phone was turned on today, so its counter only holds today's steps.
     * @param now the current time, recorded as [StepTrackingState.countedSince] when counting starts part-way.
     */
    fun update(
        previous: StepTrackingState?,
        counterValue: Long,
        today: String,
        bootedToday: Boolean = false,
        now: Long = 0L,
    ): StepTrackingState {
        if (previous == null) {
            return if (bootedToday) {
                StepTrackingState(date = today, stepsToday = counterValue.toSteps(), lastCounterValue = counterValue)
            } else {
                StepTrackingState(date = today, stepsToday = 0, lastCounterValue = counterValue, countedSince = now)
            }
        }

        val newSteps =
            if (counterValue >= previous.lastCounterValue) {
                counterValue - previous.lastCounterValue
            } else {
                // The phone was restarted, so every step on the counter is new.
                counterValue
            }
        val sameDay = previous.date == today
        val stepsBefore = if (sameDay) previous.stepsToday.toLong() else 0L

        return StepTrackingState(
            date = today,
            stepsToday = (stepsBefore + newSteps).toSteps(),
            lastCounterValue = counterValue,
            // A new day is counted from its first reading, so it is no longer partial.
            countedSince = if (sameDay) previous.countedSince else null,
        )
    }

    private fun Long.toSteps(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}
