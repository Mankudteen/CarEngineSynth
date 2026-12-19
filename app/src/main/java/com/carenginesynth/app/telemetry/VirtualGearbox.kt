package com.carenginesynth.app.telemetry

import com.carenginesynth.app.audio.EngineProfile
import kotlin.math.PI
import kotlin.math.abs

enum class ShiftEvent {
    NONE,
    UPSHIFT_AT,
    UPSHIFT_MT,
    DOWNSHIFT_AT,
    DOWNSHIFT_MT
}

/**
 * Virtual multi-speed sport gearbox supporting 1 (EV direct), 4, 5, 6, 7, and 8 speeds,
 * distinct A/T (DCT/DSG) vs M/T (Mechanical Clutch) behaviors, per-gear shift RPMs,
 * wheel size tire circumference, and flywheel inertia.
 */
class VirtualGearbox {
    var gear: Int = 0
        private set
    var rpm: Float = EngineProfile.SHELBY_GT500.idleRpm
        private set
    var speedKmh: Float = 0f
        private set
    var shiftCutTimer: Float = 0f
        private set
    var boostPsi: Float = 0f
        private set

    private var shiftCooldown = 0f
    private var revMatchBlip = 0f
    private var pendingShiftEvent: ShiftEvent = ShiftEvent.NONE

    val isShiftCutActive: Boolean
        get() = shiftCutTimer > 0f

    fun consumeShiftEvent(): ShiftEvent {
        val ev = pendingShiftEvent
        pendingShiftEvent = ShiftEvent.NONE
        return ev
    }

    fun reset(profile: EngineProfile, tuning: VehicleTuningConfig? = null) {
        gear = 0
        speedKmh = 0f
        rpm = tuning?.customIdleRpm ?: profile.idleRpm
        shiftCutTimer = 0f
        shiftCooldown = 0f
        revMatchBlip = 0f
        boostPsi = 0f
        pendingShiftEvent = ShiftEvent.NONE
    }

    fun clampGear(maxGearCount: Int) {
        val maxG = maxGearCount.coerceIn(1, 8)
        if (gear > maxG) gear = maxG
    }

    fun shiftUp(
        profile: EngineProfile,
        mode: TransmissionMode = TransmissionMode.MANUAL_MT,
        tuning: VehicleTuningConfig = VehicleTuningConfig()
    ) {
        val maxGear = tuning.gearCount.coerceIn(1, 8)
        if (maxGear == 1) {
            if (gear == 0) gear = 1
            return
        }
        if (gear < maxGear) {
            gear++
            if (gear > 1) {
                if (mode == TransmissionMode.MANUAL_MT) {
                    shiftCutTimer = MT_SHIFT_CUT_SEC
                    shiftCooldown = 0.42f
                    pendingShiftEvent = ShiftEvent.UPSHIFT_MT
                } else {
                    shiftCutTimer = AT_SHIFT_CUT_SEC
                    shiftCooldown = 0.28f
                    pendingShiftEvent = ShiftEvent.UPSHIFT_AT
                }
            }
        }
        val redline = tuning.customRedlineRpm
        if (rpm > redline + 500f) rpm = redline * 0.74f
    }

    fun shiftDown(
        profile: EngineProfile,
        mode: TransmissionMode = TransmissionMode.MANUAL_MT,
        tuning: VehicleTuningConfig = VehicleTuningConfig()
    ) {
        if (tuning.gearCount <= 1) {
            if (speedKmh < 2f) gear = 0
            return
        }
        if (gear > 0) {
            gear--
            if (gear >= 1 && speedKmh > 10f) {
                if (mode == TransmissionMode.MANUAL_MT) {
                    revMatchBlip = 0.36f
                    shiftCooldown = 0.34f
                    pendingShiftEvent = ShiftEvent.DOWNSHIFT_MT
                } else {
                    revMatchBlip = 0.16f
                    shiftCooldown = 0.28f
                    pendingShiftEvent = ShiftEvent.DOWNSHIFT_AT
                }
            }
        }
    }

    fun updateAutoSensor(
        dt: Float,
        fusedSpeedKmh: Float,
        throttle: Float,
        profile: EngineProfile,
        transmissionMode: TransmissionMode,
        rpmScale: Float = 1.0f,
        tuning: VehicleTuningConfig = VehicleTuningConfig()
    ) {
        speedKmh = fusedSpeedKmh.coerceIn(0f, 280f)
        tickTimers(dt, transmissionMode)

        val maxGear = tuning.gearCount.coerceIn(1, 8)
        val idleRpm = tuning.customIdleRpm.coerceIn(500f, 2000f)
        val redlineRpm = tuning.customRedlineRpm.coerceAtLeast(idleRpm + 1500f)
        val maxRpm = redlineRpm + 500f
        val inertiaScale = (1.45f - tuning.flywheelInertia.coerceIn(0.1f, 1.0f) * 0.90f).coerceIn(0.45f, 1.45f)

        if (gear > maxGear) gear = maxGear

        if (speedKmh < 3.0f) {
            gear = 0
            val targetRpm = idleRpm + throttle * ((redlineRpm - idleRpm) * 0.56f)
            rpm += (targetRpm - rpm) * (dt * 7.5f * inertiaScale).coerceIn(0f, 1f)
            updateBoost(dt, throttle, profile, idleRpm, redlineRpm)
            return
        }

        if (gear == 0) gear = 1

        // 1-speed EV direct drive mode
        if (maxGear == 1) {
            val evTarget = (idleRpm + (speedKmh / 180f) * (redlineRpm - idleRpm) * rpmScale.coerceIn(0.7f, 1.4f))
                .coerceIn(idleRpm, maxRpm)
            rpm += (evTarget - rpm) * (dt * 9.5f * inertiaScale).coerceIn(0f, 1f)
            updateBoost(dt, throttle, profile, idleRpm, redlineRpm)
            return
        }

        val wheelCircumference = tireCircumferenceMeters(tuning.wheelSizeInches)
        val effectiveFinal = tuning.finalDrive * profile.gearRatioScale * rpmScale.coerceIn(0.7f, 1.4f)
        val speedMs = speedKmh / 3.6f
        val wheelRpm = (speedMs / wheelCircumference) * 60f
        val currentRatio = ratioForGear(gear, tuning)
        val mechanicalRpm = wheelRpm * currentRatio * effectiveFinal

        if (shiftCooldown <= 0f) {
            val perGearShiftTarget = shiftRpmForGear(gear, tuning, idleRpm, redlineRpm)
            if (transmissionMode == TransmissionMode.AUTO_AT) {
                // Sport DCT/DSG throttle-adaptive shift schedule anchored to per-gear shift RPM
                val upshiftPoint = (idleRpm + (perGearShiftTarget - idleRpm) * (0.56f + throttle * 0.44f))
                    .coerceIn(idleRpm + 800f, redlineRpm)
                val downshiftPoint = idleRpm + (redlineRpm - idleRpm) * (0.20f + throttle * 0.16f)

                if (gear < maxGear && mechanicalRpm > upshiftPoint) {
                    gear++
                    shiftCutTimer = AT_SHIFT_CUT_SEC
                    shiftCooldown = 0.34f
                    pendingShiftEvent = ShiftEvent.UPSHIFT_AT
                } else if (gear > 1 && (mechanicalRpm < downshiftPoint || (throttle > 0.82f && mechanicalRpm < redlineRpm * 0.48f))) {
                    gear--
                    revMatchBlip = 0.16f
                    shiftCooldown = 0.34f
                    pendingShiftEvent = ShiftEvent.DOWNSHIFT_AT
                }
            } else {
                // Authentic M/T shift rhythm in Auto Sensor mode using per-gear shift RPM
                val upshiftPoint = (idleRpm + (perGearShiftTarget - idleRpm) * (0.76f + throttle * 0.24f))
                    .coerceIn(idleRpm + 900f, redlineRpm)
                val downshiftPoint = idleRpm + (redlineRpm - idleRpm) * 0.27f

                if (gear < maxGear && mechanicalRpm > upshiftPoint) {
                    gear++
                    shiftCutTimer = MT_SHIFT_CUT_SEC
                    shiftCooldown = 0.52f
                    pendingShiftEvent = ShiftEvent.UPSHIFT_MT
                } else if (gear > 1 && mechanicalRpm < downshiftPoint) {
                    gear--
                    revMatchBlip = 0.36f
                    shiftCooldown = 0.42f
                    pendingShiftEvent = ShiftEvent.DOWNSHIFT_MT
                }
            }
        }

        val postGearRpm = wheelRpm * ratioForGear(gear, tuning) * effectiveFinal
        val blipRpm = if (transmissionMode == TransmissionMode.MANUAL_MT) revMatchBlip * 2100f else revMatchBlip * 1200f
        val smoothedTarget = if (shiftCutTimer > 0f && transmissionMode == TransmissionMode.MANUAL_MT) {
            (postGearRpm * 0.94f).coerceIn(idleRpm, maxRpm)
        } else {
            (postGearRpm + blipRpm).coerceIn(idleRpm, maxRpm)
        }

        val baseResponse = when {
            shiftCutTimer > 0f && transmissionMode == TransmissionMode.MANUAL_MT -> 13.5f
            smoothedTarget > rpm -> 10.5f
            else -> 6.8f
        }
        rpm += (smoothedTarget - rpm) * (dt * baseResponse * inertiaScale).coerceIn(0f, 1f)
        updateBoost(dt, throttle, profile, idleRpm, redlineRpm)
    }

    fun updateManualPedal(
        dt: Float,
        gasPedal: Float,
        brakePedal: Float,
        profile: EngineProfile,
        transmissionMode: TransmissionMode,
        rpmScale: Float = 1.0f,
        tuning: VehicleTuningConfig = VehicleTuningConfig()
    ) {
        tickTimers(dt, transmissionMode)
        val gas = gasPedal.coerceIn(0f, 1f)
        val brake = brakePedal.coerceIn(0f, 1f)

        val maxGear = tuning.gearCount.coerceIn(1, 8)
        val idleRpm = tuning.customIdleRpm.coerceIn(500f, 2000f)
        val redlineRpm = tuning.customRedlineRpm.coerceAtLeast(idleRpm + 1500f)
        val maxRpm = redlineRpm + 500f
        val inertiaScale = (1.45f - tuning.flywheelInertia.coerceIn(0.1f, 1.0f) * 0.90f).coerceIn(0.45f, 1.45f)

        if (gear > maxGear) gear = maxGear

        if (gear == 0) {
            // Free-rev in Neutral
            val targetRpm = idleRpm + gas * (redlineRpm * 0.96f - idleRpm)
            val rate = (if (targetRpm > rpm) 9.0f else 4.2f) * inertiaScale
            rpm += (targetRpm - rpm) * (dt * rate).coerceIn(0f, 1f)
            speedKmh = (speedKmh - (brake * 42f + 2.5f) * dt).coerceAtLeast(0f)
            if (speedKmh < 0.2f) speedKmh = 0f
            updateBoost(dt, gas, profile, idleRpm, redlineRpm)
            return
        }

        // 1-speed EV direct drive in manual pedal mode
        if (maxGear == 1) {
            val accelKmhPerSec = (gas * 32f) - (brake * 56f) - (speedKmh * speedKmh * 0.0010f) - (if (gas < 0.05f) 7.5f else 0f)
            speedKmh = (speedKmh + accelKmhPerSec * dt).coerceIn(0f, 240f)
            val evTarget = (idleRpm + (speedKmh / 180f) * (redlineRpm - idleRpm) * rpmScale.coerceIn(0.7f, 1.4f))
                .coerceIn(idleRpm, maxRpm)
            rpm += (evTarget - rpm) * (dt * 10.5f * inertiaScale).coerceIn(0f, 1f)
            updateBoost(dt, gas, profile, idleRpm, redlineRpm)
            return
        }

        val wheelCircumference = tireCircumferenceMeters(tuning.wheelSizeInches)
        val effectiveFinal = tuning.finalDrive * profile.gearRatioScale * rpmScale.coerceIn(0.7f, 1.4f)
        val ratio = ratioForGear(gear, tuning)

        val accelKmhPerSec = (gas * ratio * 13.5f) - (brake * 54f) - (speedKmh * speedKmh * 0.0011f) - (if (gas < 0.05f) 4.8f * ratio * 0.45f else 0f)
        val effectiveAccel = if (shiftCutTimer > 0f) {
            if (transmissionMode == TransmissionMode.MANUAL_MT) -3.4f else -1.2f
        } else {
            accelKmhPerSec
        }
        speedKmh = (speedKmh + effectiveAccel * dt).coerceIn(0f, 260f)

        val speedMs = speedKmh / 3.6f
        val wheelRpm = (speedMs / wheelCircumference) * 60f
        val gearRpm = wheelRpm * ratio * effectiveFinal

        if (transmissionMode == TransmissionMode.AUTO_AT && shiftCooldown <= 0f) {
            val perGearShiftTarget = shiftRpmForGear(gear, tuning, idleRpm, redlineRpm)
            val upshiftPoint = (idleRpm + (perGearShiftTarget - idleRpm) * (0.58f + gas * 0.42f))
                .coerceIn(idleRpm + 800f, redlineRpm)
            val downshiftPoint = idleRpm + (redlineRpm - idleRpm) * (0.20f + gas * 0.14f)

            if (gear < maxGear && gearRpm > upshiftPoint && gas > 0.08f) {
                gear++
                shiftCutTimer = AT_SHIFT_CUT_SEC
                shiftCooldown = 0.34f
                pendingShiftEvent = ShiftEvent.UPSHIFT_AT
            } else if (gear > 1 && gearRpm < downshiftPoint && speedKmh > 6f) {
                gear--
                revMatchBlip = 0.16f
                shiftCooldown = 0.32f
                pendingShiftEvent = ShiftEvent.DOWNSHIFT_AT
            }
        } else if (transmissionMode == TransmissionMode.MANUAL_MT) {
            if (gear > 1 && speedKmh < 3.5f && brake > 0.1f) {
                gear = 1
            }
        }

        val postGearRpm = wheelRpm * ratioForGear(gear, tuning) * effectiveFinal
        val clutchFloor = if (speedKmh < 12f) idleRpm + gas * 1900f else idleRpm
        val blipRpm = if (transmissionMode == TransmissionMode.MANUAL_MT) revMatchBlip * 2100f else revMatchBlip * 1200f

        val targetRpm = if (shiftCutTimer > 0f && transmissionMode == TransmissionMode.MANUAL_MT) {
            maxOf(postGearRpm * 0.92f, idleRpm)
        } else {
            maxOf(postGearRpm, clutchFloor) + blipRpm
        }

        val clamped = targetRpm.coerceIn(idleRpm, maxRpm)
        val baseResp = when {
            shiftCutTimer > 0f && transmissionMode == TransmissionMode.MANUAL_MT -> 14.0f
            clamped > rpm -> 11.5f
            else -> 6.8f
        }
        rpm += (clamped - rpm) * (dt * baseResp * inertiaScale).coerceIn(0f, 1f)

        // Bounce crisply off rev limiter in M/T mode
        if (rpm >= redlineRpm && gas > 0.85f && transmissionMode == TransmissionMode.MANUAL_MT) {
            rpm = redlineRpm - (abs(rpm - redlineRpm) * 0.5f + 185f)
        }

        updateBoost(dt, gas, profile, idleRpm, redlineRpm)
    }

    private fun ratioForGear(gearNumber: Int, tuning: VehicleTuningConfig): Float {
        val maxGear = tuning.gearCount.coerceIn(1, 8)
        val idx = (gearNumber - 1).coerceIn(0, maxGear - 1)
        val ratios = if (tuning.gearRatios.size == maxGear) {
            tuning.gearRatios
        } else {
            defaultRatiosForGearCount(maxGear)
        }
        return ratios[idx]
    }

    private fun shiftRpmForGear(
        gearNumber: Int,
        tuning: VehicleTuningConfig,
        idleRpm: Float,
        redlineRpm: Float
    ): Float {
        val idx = gearNumber - 1
        val raw = tuning.gearShiftRpms.getOrNull(idx) ?: (redlineRpm * 0.88f)
        return raw.coerceIn(idleRpm + 700f, redlineRpm)
    }

    private fun tireCircumferenceMeters(wheelSizeInches: Float): Float {
        val rimMeters = wheelSizeInches.coerceIn(14f, 22f) * 0.0254f
        val overallDiameterMeters = rimMeters + 0.21f
        return (PI * overallDiameterMeters).toFloat()
    }

    private fun tickTimers(dt: Float, mode: TransmissionMode) {
        if (shiftCutTimer > 0f) shiftCutTimer = (shiftCutTimer - dt).coerceAtLeast(0f)
        if (shiftCooldown > 0f) shiftCooldown = (shiftCooldown - dt).coerceAtLeast(0f)
        val blipDecay = if (mode == TransmissionMode.MANUAL_MT) 1.55f else 2.2f
        if (revMatchBlip > 0f) revMatchBlip = (revMatchBlip - dt * blipDecay).coerceAtLeast(0f)
    }

    private fun updateBoost(
        dt: Float,
        throttle: Float,
        profile: EngineProfile,
        idleRpm: Float,
        redlineRpm: Float
    ) {
        if (profile.turboDefaultGain <= 0.01f) {
            boostPsi = 0f
            return
        }
        val rpmNorm = ((rpm - idleRpm) / (redlineRpm - idleRpm).coerceAtLeast(500f)).coerceIn(0f, 1f)
        val targetPsi = throttle * rpmNorm * 19.5f * (profile.turboDefaultGain + 0.35f).coerceAtMost(1.15f)
        val rate = if (profile.isSupercharged) 9.5f else if (targetPsi > boostPsi) 3.8f else 7.2f
        boostPsi += (targetPsi - boostPsi) * (dt * rate).coerceIn(0f, 1f)
    }

    companion object {
        const val AT_SHIFT_CUT_SEC = 0.075f // ~75ms sport DCT/DSG shift
        const val MT_SHIFT_CUT_SEC = 0.220f // ~220ms mechanical clutch shift

        fun defaultRatiosForGearCount(count: Int): List<Float> = when (count) {
            1 -> listOf(1.60f)
            4 -> listOf(2.85f, 1.56f, 1.00f, 0.71f)
            5 -> listOf(3.55f, 2.02f, 1.35f, 1.00f, 0.78f)
            6 -> listOf(3.36f, 2.12f, 1.48f, 1.15f, 0.94f, 0.78f)
            7 -> listOf(3.85f, 2.52f, 1.78f, 1.35f, 1.08f, 0.88f, 0.72f)
            else -> listOf(4.70f, 2.95f, 1.98f, 1.46f, 1.21f, 1.00f, 0.82f, 0.67f)
        }

        fun defaultShiftRpmsForGearCount(count: Int, idleRpm: Float, redlineRpm: Float): List<Float> {
            val shifts = (count - 1).coerceAtLeast(0)
            if (shifts == 0) return emptyList()
            val minShift = (idleRpm + (redlineRpm - idleRpm) * 0.78f).coerceIn(idleRpm + 700f, redlineRpm)
            val maxShift = (redlineRpm * 0.96f).coerceIn(minShift, redlineRpm)
            return List(shifts) { idx ->
                val t = if (shifts == 1) 0.5f else idx.toFloat() / (shifts - 1).toFloat()
                val raw = minShift + t * (maxShift - minShift)
                (Math.round(raw / 50f) * 50f).coerceIn(idleRpm + 700f, redlineRpm)
            }
        }
    }
}
