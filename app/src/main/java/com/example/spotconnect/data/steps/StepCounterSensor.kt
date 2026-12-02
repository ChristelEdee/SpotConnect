package com.example.spotconnect.data.steps

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Where steps come from. [StepCounterRepository] depends on this rather than on [StepCounterSensor],
 * so the counting can be tested without a phone.
 */
interface StepSource {
    /** False when the phone has no step counter, so nothing can be counted. */
    val isAvailable: Boolean

    /** The counter's total since the phone was turned on, each time it changes. */
    fun counterReadings(): Flow<Long>

    /**
     * One emission per step, as soon as it is detected. Empty on phones without a step detector.
     * It is faster than the counter but not exact, so it is only used to show steps early.
     */
    fun detectedSteps(): Flow<Unit>
}

/**
 * Reads the phone's step sensors: the step counter (Sensor.TYPE_STEP_COUNTER), which is exact, and
 * the step detector (Sensor.TYPE_STEP_DETECTOR), which reports each step with less delay.
 *
 * Many phones only report the counter after several steps or a few seconds, which made Home look
 * stuck (issue #75). Both need the ACTIVITY_RECOGNITION permission on Android 10+, otherwise they
 * simply send nothing. Each sensor is only listened to while its flow is collected.
 */
class StepCounterSensor(
    context: Context,
) : StepSource {
    private val sensorManager: SensorManager? = context.getSystemService(SensorManager::class.java)
    private val stepCounter: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetector: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    /** False on phones (and most emulators) that have no step counter. */
    override val isAvailable: Boolean
        get() = stepCounter != null

    override fun counterReadings(): Flow<Long> = listen(stepCounter) { event -> event.values[0].toLong().coerceAtLeast(0L) }

    override fun detectedSteps(): Flow<Unit> = listen(stepDetector) { }

    private fun <T> listen(
        sensor: Sensor?,
        read: (SensorEvent) -> T,
    ): Flow<T> {
        val manager = sensorManager ?: return emptyFlow()
        if (sensor == null) return emptyFlow()

        return callbackFlow {
            val listener =
                object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        trySend(read(event))
                    }

                    override fun onAccuracyChanged(
                        sensor: Sensor?,
                        accuracy: Int,
                    ) = Unit
                }

            // A report latency of 0 asks the phone not to batch steps while the screen shows them.
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI, NO_BATCHING)
            awaitClose { manager.unregisterListener(listener) }
        }
    }

    private companion object {
        const val NO_BATCHING = 0
    }
}
