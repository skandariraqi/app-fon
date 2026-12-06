package com.example.service

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.math.abs

data class CompassState(
    val azimuthDegrees: Float = 0f,
    val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
    val hasCompassSensor: Boolean = true,
    val isReceivingData: Boolean = false
) {
    val needsCalibration: Boolean
        get() = hasCompassSensor && isReceivingData &&
            (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW)
}

object CompassMath {
    /**
     * Normalizes any angle in degrees to [0, 360).
     */
    fun normalizeDegrees(angle: Float): Float {
        val mod = angle % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    /**
     * Shortest signed angular delta from [fromDeg] to [toDeg] in [-180, 180].
     * Positive means turn clockwise (right); negative means turn counter-clockwise (left).
     */
    fun shortestAngleDelta(fromDeg: Float, toDeg: Float): Float {
        return ((toDeg - fromDeg + 540f) % 360f) - 180f
    }

    /**
     * Smooth low-pass filter on a circular 0..360 degree heading without 359->0 wrap jumps.
     */
    fun lowPassFilterAngle(currentDeg: Float, targetDeg: Float, alpha: Float = 0.16f): Float {
        val delta = shortestAngleDelta(currentDeg, targetDeg)
        return normalizeDegrees(currentDeg + alpha * delta)
    }

    /**
     * Checks if user heading [azimuthDeg] is aligned with [targetBearingDeg] within [toleranceDeg].
     */
    fun isAligned(azimuthDeg: Float, targetBearingDeg: Float, toleranceDeg: Float = 5f): Boolean {
        return abs(shortestAngleDelta(azimuthDeg, targetBearingDeg)) <= toleranceDeg
    }
}

/**
 * Lifecycle-aware live compass state backed by Android SensorManager.
 * Prefers TYPE_ROTATION_VECTOR (fused gyro+accel+mag) and falls back to ACCELEROMETER + MAGNETIC_FIELD.
 * Applies true-north magnetic declination via GeomagneticField for accurate Qibla/Mosque bearings.
 */
@Composable
fun rememberCompassState(
    latitude: Double,
    longitude: Double
): CompassState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var compassState by remember { mutableStateOf(CompassState()) }

    val declination = remember(latitude, longitude) {
        try {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                0f,
                System.currentTimeMillis()
            ).declination
        } catch (_: Exception) {
            0f
        }
    }

    DisposableEffect(context, lifecycleOwner, declination) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            compassState = CompassState(hasCompassSensor = false)
            return@DisposableEffect onDispose {}
        }

        val rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val useRotationVector = rotationVectorSensor != null
        val canUseFallback = accelerometer != null && magnetometer != null

        if (!useRotationVector && !canUseFallback) {
            compassState = CompassState(hasCompassSensor = false)
            return@DisposableEffect onDispose {}
        }

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeomagnetic = false
        var smoothedAzimuth: Float? = null
        var latestAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                var rawMagneticAzimuth: Float? = null

                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        rawMagneticAzimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val alpha = 0.8f
                        gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
                        gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
                        gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        val alpha = 0.8f
                        geomagnetic[0] = alpha * geomagnetic[0] + (1 - alpha) * event.values[0]
                        geomagnetic[1] = alpha * geomagnetic[1] + (1 - alpha) * event.values[1]
                        geomagnetic[2] = alpha * geomagnetic[2] + (1 - alpha) * event.values[2]
                        hasGeomagnetic = true
                    }
                }

                if (!useRotationVector && hasGravity && hasGeomagnetic) {
                    if (SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        rawMagneticAzimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                    }
                }

                rawMagneticAzimuth?.let { magDeg ->
                    val trueNorthAzimuth = CompassMath.normalizeDegrees(magDeg + declination)
                    val filtered = smoothedAzimuth?.let { prev ->
                        CompassMath.lowPassFilterAngle(prev, trueNorthAzimuth, alpha = 0.18f)
                    } ?: trueNorthAzimuth
                    smoothedAzimuth = filtered

                    compassState = CompassState(
                        azimuthDegrees = filtered,
                        accuracy = latestAccuracy,
                        hasCompassSensor = true,
                        isReceivingData = true
                    )
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD || sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    latestAccuracy = accuracy
                    compassState = compassState.copy(accuracy = accuracy)
                }
            }
        }

        fun registerSensors() {
            if (useRotationVector) {
                sensorManager.registerListener(listener, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
                // Also listen to magnetometer accuracy updates if available
                magnetometer?.let {
                    sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
                }
            } else {
                sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregisterSensors() {
            sensorManager.unregisterListener(listener)
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensors()
                Lifecycle.Event.ON_PAUSE -> unregisterSensors()
                else -> Unit
            }
        }

        registerSensors()
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregisterSensors()
        }
    }

    return compassState
}
