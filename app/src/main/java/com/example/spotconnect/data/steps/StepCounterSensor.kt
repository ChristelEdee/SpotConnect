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
 * Reads the phone's built-in step counter (Sensor.TYPE_STEP_COUNTER).
 *
 * The sensor gives the total number of steps since the phone was turned on. It needs the
 * ACTIVITY_RECOGNITION permission on Android 10+, otherwise it simply sends no readings.
 */
class StepCounterSensor(
    context: Context,
) {
    private val sensorManager: SensorManager? = context.getSystemService(SensorManager::class.java)
    private val stepCounter: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    /** False on phones (and most emulators) that have no step counter. */
    val isAvailable: Boolean
        get() = stepCounter != null

    /**
     * Raw step counter readings. The sensor is only listened to while this flow is collected,
     * and it is unregistered as soon as collection stops.
     */
    fun readings(): Flow<Long> {
        val manager = sensorManager ?: return emptyFlow()
        val sensor = stepCounter ?: return emptyFlow()

        return callbackFlow {
            val listener =
                object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        trySend(event.values[0].toLong().coerceAtLeast(0L))
                    }

                    override fun onAccuracyChanged(
                        sensor: Sensor?,
                        accuracy: Int,
                    ) = Unit
                }

            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { manager.unregisterListener(listener) }
        }
    }
}
