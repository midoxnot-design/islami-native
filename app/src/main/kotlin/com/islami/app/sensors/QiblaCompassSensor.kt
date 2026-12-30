package com.islami.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Native compass heading provider using TYPE_ROTATION_VECTOR with automatic fallback
 * to accelerometer + magnetometer fusion on devices without a gyroscope.
 */
class QiblaCompassSensor(
    context: Context,
    private val onHeadingChanged: (azimuthDeg: Float) -> Unit
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMag = false
    private var smoothedAzimuth: Float? = null

    val isAvailable: Boolean
        get() = rotationSensor != null || (accelSensor != null && magSensor != null)

    fun start() {
        val sm = sensorManager ?: return
        if (rotationSensor != null) {
            sm.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val rawDeg: Float = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                val rotMat = FloatArray(9)
                val orientation = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                SensorManager.getOrientation(rotMat, orientation)
                ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
            }
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, gravity, 0, 3)
                hasGravity = true
                if (!hasMag) return
                computeAccelMagAzimuth() ?: return
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                hasMag = true
                if (!hasGravity) return
                computeAccelMagAzimuth() ?: return
            }
            else -> return
        }

        val prev = smoothedAzimuth
        val next = if (prev == null) {
            rawDeg
        } else {
            val delta = ((rawDeg - prev + 540f) % 360f) - 180f
            ((prev + delta * 0.22f) + 360f) % 360f
        }
        smoothedAzimuth = next
        onHeadingChanged(next)
    }

    private fun computeAccelMagAzimuth(): Float? {
        val r = FloatArray(9)
        val i = FloatArray(9)
        if (!SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) return null
        val o = FloatArray(3)
        SensorManager.getOrientation(r, o)
        return ((Math.toDegrees(o[0].toDouble()).toFloat()) + 360f) % 360f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
