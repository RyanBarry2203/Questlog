package com.ryanbarry.questlog.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/** The sensor data the app uses. An interface so ViewModel tests can use a fake with no hardware. */
interface DeviceSensors {
    val hasAccelerometer: Boolean
    val hasLightSensor: Boolean

    /** Emits once per detected shake. Empty if there is no accelerometer. */
    fun shakeEvents(): Flow<Unit>

    /** Emits the ambient light in lux. Empty if there is no light sensor. */
    fun lightLux(): Flow<Float>
}

/**
 * Android Sensor Framework implementation. Each flow registers its listener when collection starts
 * and unregisters it in awaitClose when collection stops, so a sensor is only on while a screen is
 * actually collecting it (screens collect with the lifecycle, so leaving the app turns sensors off).
 */
class AndroidDeviceSensors(context: Context) : DeviceSensors {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    override val hasAccelerometer: Boolean get() = accelerometer != null
    override val hasLightSensor: Boolean get() = lightSensor != null

    override fun shakeEvents(): Flow<Unit> {
        val sensor = accelerometer ?: return emptyFlow()
        return callbackFlow {
            val detector = ShakeDetector()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    // event.timestamp is in nanoseconds.
                    if (detector.onReading(x, y, z, event.timestamp / 1_000_000)) trySend(Unit)
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }

    override fun lightLux(): Flow<Float> {
        val sensor = lightSensor ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(event.values[0])
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }
}
