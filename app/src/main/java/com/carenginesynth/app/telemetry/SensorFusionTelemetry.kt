package com.carenginesynth.app.telemetry

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Complementary Sensor Fusion combining:
 * - High-rate longitudinal linear acceleration (~50 Hz) for instant throttle response
 * - GPS speed (~1 Hz) to anchor velocity and prevent accelerometer drift
 * - Configurable throttleSensitivity (0.5x..2.5x) for exact vehicle pedal matching
 */
class SensorFusionTelemetry(
    private val context: Context
) : SensorEventListener, LocationListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var activeSensor: Sensor? = null
    private var isUsingRawAccel = false

    // Raw sensor buffers
    private val gravityEstimate = FloatArray(3)
    private val baselineBias = FloatArray(3)
    private val lastLinear = FloatArray(3)

    // Forward axis unit vector in phone coordinates (default: -Z when upright on dash mount)
    private val forwardAxis = floatArrayOf(0f, 0f, -1f)
    private var hasCalibratedForwardAxis = false

    // Vehicle matching sensitivity (0.5f..2.5f)
    @Volatile var throttleSensitivity: Float = 1.0f
        private set

    // Outputs read at 60 Hz by the telemetry loop
    @Volatile var fusedSpeedKmh: Float = 0f
        private set
    @Volatile var gpsSpeedKmh: Float = 0f
        private set
    @Volatile var rawAccelMs2: Float = 0f
        private set
    @Volatile var estimatedThrottle: Float = 0f
        private set
    @Volatile var longitudinalG: Float = 0f
        private set
    @Volatile var isCalibrated: Boolean = false
        private set
    @Volatile var isGpsLocked: Boolean = false
        private set

    private var lastGpsTimestampMs: Long = 0L
    private var lastSensorTimestampNs: Long = 0L
    private var filteredAccelMs2: Float = 0f

    fun setThrottleSensitivity(sensitivity: Float) {
        throttleSensitivity = sensitivity.coerceIn(0.5f, 2.5f)
    }

    fun start() {
        val linear = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        if (linear != null) {
            activeSensor = linear
            isUsingRawAccel = false
        } else {
            activeSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            isUsingRawAccel = true
        }

        activeSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        startGpsUpdatesIfPermitted()
    }

    @SuppressLint("MissingPermission")
    fun startGpsUpdatesIfPermitted() {
        val fine = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            isGpsLocked = false
            return
        }

        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    250L,
                    0f,
                    this,
                    Looper.getMainLooper()
                )
            }
        } catch (_: SecurityException) {
            isGpsLocked = false
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        try {
            locationManager.removeUpdates(this)
        } catch (_: SecurityException) {
            // Permission revoked
        }
        lastSensorTimestampNs = 0L
    }

    /**
     * Call once while parked/stationary. Zeroes sensor bias and resets
     * forward axis learning so the next acceleration defines "forward".
     */
    fun calibrate() {
        baselineBias[0] = lastLinear[0]
        baselineBias[1] = lastLinear[1]
        baselineBias[2] = lastLinear[2]
        filteredAccelMs2 = 0f
        rawAccelMs2 = 0f
        longitudinalG = 0f
        estimatedThrottle = 0f
        if (gpsSpeedKmh < 3f) {
            fusedSpeedKmh = 0f
        }
        forwardAxis[0] = 0f
        forwardAxis[1] = 0f
        forwardAxis[2] = -1f
        hasCalibratedForwardAxis = false
        isCalibrated = true
    }

    override fun onSensorChanged(event: SensorEvent) {
        val dt = if (lastSensorTimestampNs == 0L) {
            0.02f
        } else {
            ((event.timestamp - lastSensorTimestampNs) / 1_000_000_000f).coerceIn(0.002f, 0.1f)
        }
        lastSensorTimestampNs = event.timestamp

        val ax: Float
        val ay: Float
        val az: Float
        if (isUsingRawAccel) {
            val alpha = 0.85f
            gravityEstimate[0] = alpha * gravityEstimate[0] + (1f - alpha) * event.values[0]
            gravityEstimate[1] = alpha * gravityEstimate[1] + (1f - alpha) * event.values[1]
            gravityEstimate[2] = alpha * gravityEstimate[2] + (1f - alpha) * event.values[2]
            ax = event.values[0] - gravityEstimate[0]
            ay = event.values[1] - gravityEstimate[1]
            az = event.values[2] - gravityEstimate[2]
        } else {
            ax = event.values[0]
            ay = event.values[1]
            az = event.values[2]
        }

        lastLinear[0] = ax
        lastLinear[1] = ay
        lastLinear[2] = az

        val cx = ax - baselineBias[0]
        val cy = ay - baselineBias[1]
        val cz = az - baselineBias[2]

        val mag = sqrt(cx * cx + cy * cy + cz * cz)

        // When GPS confirms vehicle is pulling away, learn the phone's mounting axis
        if (!hasCalibratedForwardAxis && mag > 1.2f && gpsSpeedKmh > 5f) {
            forwardAxis[0] = cx / mag
            forwardAxis[1] = cy / mag
            forwardAxis[2] = cz / mag
            hasCalibratedForwardAxis = true
        }

        val rawLongAccel = if (hasCalibratedForwardAxis) {
            cx * forwardAxis[0] + cy * forwardAxis[1] + cz * forwardAxis[2]
        } else {
            val projected = cx * forwardAxis[0] + cy * forwardAxis[1] + cz * forwardAxis[2]
            if (abs(projected) > mag * 0.45f) projected else mag * 0.65f
        }

        rawAccelMs2 = rawLongAccel

        // Deadzone to reject potholes and engine idle vibration
        val deadzoned = when {
            abs(rawLongAccel) < 0.22f -> 0f
            rawLongAccel > 0f -> rawLongAccel - 0.22f
            else -> rawLongAccel + 0.22f
        }

        // Lowpass filter for smooth, meaty pedal feel
        filteredAccelMs2 += (deadzoned - filteredAccelMs2) * 0.24f
        longitudinalG = filteredAccelMs2 / 9.80665f

        // Complementary fusion: accelerometer for instant speed delta + GPS to eliminate drift
        val gpsAgeMs = System.currentTimeMillis() - lastGpsTimestampMs
        val gpsFresh = isGpsLocked && gpsAgeMs < 3500L

        val predictedSpeed = (fusedSpeedKmh + filteredAccelMs2 * dt * 3.6f).coerceIn(0f, 280f)
        fusedSpeedKmh = if (gpsFresh) {
            predictedSpeed * 0.88f + gpsSpeedKmh * 0.12f
        } else {
            if (abs(filteredAccelMs2) < 0.1f) {
                (predictedSpeed * 0.992f).let { if (it < 1.2f) 0f else it }
            } else {
                predictedSpeed
            }
        }

        // Estimate throttle [0..1] scaled by vehicle-matching throttleSensitivity
        val sens = throttleSensitivity.coerceIn(0.5f, 2.5f)
        val accelThrottle = ((filteredAccelMs2 / 3.4f) * sens).coerceIn(0f, 1f)
        val cruiseLoad = ((fusedSpeedKmh / 140f) * (0.70f + 0.30f * sens)).coerceIn(0f, 0.42f)
        val targetThrottle = if (filteredAccelMs2 < -0.55f) {
            0f // braking / engine braking -> trigger overrun pops
        } else {
            maxOf(accelThrottle, cruiseLoad)
        }
        estimatedThrottle += (targetThrottle - estimatedThrottle) * 0.28f
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No action required
    }

    override fun onLocationChanged(location: Location) {
        lastGpsTimestampMs = System.currentTimeMillis()
        isGpsLocked = true
        val rawKmh = if (location.hasSpeed()) location.speed * 3.6f else 0f
        gpsSpeedKmh = if (rawKmh < 2.0f) 0f else rawKmh.coerceAtMost(280f)
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
        // Kept for compatibility with older Android APIs
    }

    override fun onProviderEnabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            startGpsUpdatesIfPermitted()
        }
    }

    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            isGpsLocked = false
        }
    }
}
