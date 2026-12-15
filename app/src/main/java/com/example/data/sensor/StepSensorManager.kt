package com.example.data.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.background.TrackingStore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class StepSensorManager(context: Context) {
    private val appContext = context.applicationContext
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val stepCounterSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private val stepDetectorSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    val hasHardwareStepSensor: Boolean
        get() = stepCounterSensor != null || stepDetectorSensor != null

    /**
     * Foreground fallback listener when the background service is paused.
     * Uses TrackingStore's shared boot-step baseline to avoid double-counting.
     */
    fun observeStepIncrements(trackingStore: TrackingStore): Flow<Int> = callbackFlow {
        val manager = sensorManager
        val activeSensor = stepCounterSensor ?: stepDetectorSensor
        if (manager == null || activeSensor == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val value = event?.values?.firstOrNull() ?: return
                val delta = when (activeSensor.type) {
                    Sensor.TYPE_STEP_COUNTER -> trackingStore.recordHardwareBootStepCounter(value.toInt())
                    Sensor.TYPE_STEP_DETECTOR -> trackingStore.recordStepDetectorIncrement(value.toInt().coerceAtLeast(1))
                    else -> 0
                }
                if (delta > 0) {
                    trySend(delta)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = manager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_NORMAL)
        if (!registered) {
            close()
            return@callbackFlow
        }

        awaitClose {
            manager.unregisterListener(listener)
        }
    }
}
