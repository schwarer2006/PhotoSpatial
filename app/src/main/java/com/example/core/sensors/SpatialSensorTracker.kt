package com.example.core.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import com.example.core.domain.model.SpatialOrientationSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Hardware-aware IMU sensor tracker capturing quaternion, precise event.timestamp,
 * and display-rotation-corrected Euler orientation from TYPE_ROTATION_VECTOR
 * (or TYPE_GAME_ROTATION_VECTOR fallback).
 */
class SpatialSensorTracker(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext

    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private val rotationSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

    val isAvailable: Boolean = rotationSensor != null

    private val _orientation = MutableStateFlow(
        SpatialOrientationSample(sensorAvailable = isAvailable),
    )
    val orientation: StateFlow<SpatialOrientationSample> = _orientation.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val eulerAngles = FloatArray(3)
    private val quaternion = FloatArray(4)

    fun start() {
        val sensor = rotationSensor ?: return
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR ||
            event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR
        ) {
            SensorManager.getQuaternionFromVector(quaternion, event.values)
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

            @Suppress("DEPRECATION")
            val displayRotation = windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            val (axisX, axisY, rotationDeg) = when (displayRotation) {
                Surface.ROTATION_90 -> Triple(SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, 90)
                Surface.ROTATION_180 -> Triple(SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, 180)
                Surface.ROTATION_270 -> Triple(SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, 270)
                else -> Triple(SensorManager.AXIS_X, SensorManager.AXIS_Y, 0)
            }

            val remappedOk = SensorManager.remapCoordinateSystem(
                rotationMatrix,
                axisX,
                axisY,
                remappedMatrix,
            )
            SensorManager.getOrientation(if (remappedOk) remappedMatrix else rotationMatrix, eulerAngles)

            val yawDeg = (Math.toDegrees(eulerAngles[0].toDouble()) * 10.0).roundToInt() / 10f
            val pitchDeg = (Math.toDegrees(eulerAngles[1].toDouble()) * 10.0).roundToInt() / 10f
            val rollDeg = (Math.toDegrees(eulerAngles[2].toDouble()) * 10.0).roundToInt() / 10f

            _orientation.value = SpatialOrientationSample(
                qw = quaternion[0],
                qx = quaternion[1],
                qy = quaternion[2],
                qz = quaternion[3],
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                rollDeg = rollDeg,
                sensorAvailable = true,
                sensorTimestampNs = event.timestamp,
                wallClockMs = System.currentTimeMillis(),
                displayRotationDeg = rotationDeg,
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
