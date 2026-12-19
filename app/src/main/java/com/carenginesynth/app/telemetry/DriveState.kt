package com.carenginesynth.app.telemetry

import com.carenginesynth.app.audio.AcousticFactors
import com.carenginesynth.app.audio.AudioRouteInfo
import com.carenginesynth.app.audio.EngineProfile
import com.carenginesynth.app.audio.SoundDynamics

enum class DriveMode(val labelThai: String) {
    AUTO_SENSOR("Auto Sensor (จับแรง G + GPS)"),
    MANUAL_PEDAL("คันเร่งจำลอง (ทดลองเสียง)")
}

enum class TransmissionMode(val labelThai: String, val shortBadge: String) {
    AUTO_AT("เกียร์ออโต้ (A/T)", "A/T"),
    MANUAL_MT("เกียร์ธรรมดา (M/T)", "M/T")
}

data class VehicleTuningConfig(
    val selectedVehicleName: String = "Default Sport 6-Speed",
    val gearCount: Int = 6, // 1 (EV), 4, 5, 6, 7, 8
    val gearRatios: List<Float> = listOf(3.36f, 2.12f, 1.48f, 1.15f, 0.94f, 0.78f),
    val finalDrive: Float = 3.55f,
    val customIdleRpm: Float = EngineProfile.SHELBY_GT500.idleRpm,
    val customRedlineRpm: Float = EngineProfile.SHELBY_GT500.redlineRpm,
    val gearShiftRpms: List<Float> = listOf(6100f, 6400f, 6700f, 7000f, 7200f),
    val wheelSizeInches: Float = 17f,
    val flywheelInertia: Float = 0.50f
)

data class DriveState(
    val isRunning: Boolean = false,
    val rpm: Float = EngineProfile.SHELBY_GT500.idleRpm,
    val speedKmh: Float = 0f,
    val gear: Int = 0, // 0 = Neutral (N), 1..gearCount = Forward gears
    val throttle: Float = 0f,
    val longitudinalG: Float = 0f,
    val boostPsi: Float = 0f,
    val shiftCutActive: Boolean = false,
    val driveMode: DriveMode = DriveMode.AUTO_SENSOR,
    val transmissionMode: TransmissionMode = TransmissionMode.AUTO_AT,
    val autoShift: Boolean = true,
    val profile: EngineProfile = EngineProfile.SHELBY_GT500,
    val dynamics: SoundDynamics = EngineProfile.SHELBY_GT500.defaultDynamics,
    val acousticFactors: AcousticFactors = AcousticFactors(),
    val vehicleTuning: VehicleTuningConfig = VehicleTuningConfig(),
    val selectedRealVehicle: RealVehicleSpec? = null,
    val volume: Float = 0.78f,
    val turboEnabled: Boolean = true,
    val popsEnabled: Boolean = true,
    val throttleSensitivity: Float = 1.0f, // 0.5f..2.5f
    val rpmScale: Float = 1.0f, // 0.7f..1.4f
    val peakG: Float = 0f,
    val peakRpm: Float = EngineProfile.SHELBY_GT500.idleRpm,
    val peakSpeedKmh: Float = 0f,
    val gpsSpeedKmh: Float = 0f,
    val rawAccelMs2: Float = 0f,
    val isCalibrated: Boolean = false,
    val isGpsLocked: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val audioRoute: AudioRouteInfo = AudioRouteInfo()
)
