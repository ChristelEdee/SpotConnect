package com.example.spotconnect.data.steps

/**
 * What the step counter remembers between two sensor readings.
 *
 * @property date the local day (yyyy-MM-dd) that [stepsToday] belongs to.
 * @property stepsToday steps counted so far on [date]. Never negative.
 * @property lastCounterValue the last raw value from the phone's step counter, which is the
 * total number of steps since the phone was last turned on.
 */
data class StepTrackingState(
    val date: String,
    val stepsToday: Int,
    val lastCounterValue: Long,
)

/**
 * Turns raw step counter readings into a daily step count.
 *
 * Android's step counter (Sensor.TYPE_STEP_COUNTER) only gives the total number of steps since
 * the phone was turned on, so the daily count is built from the difference between readings:
 * - The very first reading only sets the starting point, because we can't know when those
 *   earlier steps happened.
 * - If the counter goes down, the phone was restarted and the counter started again from 0.
 * - When the date changes, the count starts again from 0 (the day resets at midnight local time).
 *
 * The sensor keeps counting while the app is closed, so those steps are added the next time the
 * app reads the sensor, on the day the app is opened.
 */
object DailyStepCalculator {
    fun update(
        previous: StepTrackingState?,
        counterValue: Long,
        today: String,
    ): StepTrackingState {
        if (previous == null) {
            return StepTrackingState(date = today, stepsToday = 0, lastCounterValue = counterValue)
        }

        val newSteps =
            if (counterValue >= previous.lastCounterValue) {
                counterValue - previous.lastCounterValue
            } else {
                // The phone was restarted, so every step on the counter is new.
                counterValue
            }
        val stepsBefore = if (previous.date == today) previous.stepsToday.toLong() else 0L
        val stepsToday = (stepsBefore + newSteps).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        return StepTrackingState(date = today, stepsToday = stepsToday, lastCounterValue = counterValue)
    }
}
