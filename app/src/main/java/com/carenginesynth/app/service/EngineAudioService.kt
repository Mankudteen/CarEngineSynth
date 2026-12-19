package com.carenginesynth.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.carenginesynth.app.MainActivity
import com.carenginesynth.app.R
import com.carenginesynth.app.audio.AcousticFactors
import com.carenginesynth.app.audio.AudioOutputMonitor
import com.carenginesynth.app.audio.EngineAudioPlayer
import com.carenginesynth.app.audio.EngineProfile
import com.carenginesynth.app.audio.SoundDynamics
import com.carenginesynth.app.telemetry.DriveMode
import com.carenginesynth.app.telemetry.DriveState
import com.carenginesynth.app.telemetry.RealVehicleSpec
import com.carenginesynth.app.telemetry.SensorFusionTelemetry
import com.carenginesynth.app.telemetry.ShiftEvent
import com.carenginesynth.app.telemetry.TransmissionMode
import com.carenginesynth.app.telemetry.VehicleTuningConfig
import com.carenginesynth.app.telemetry.VirtualGearbox
import java.util.EnumMap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class EngineAudioService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): EngineAudioService = this@EngineAudioService
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var audioPlayer: EngineAudioPlayer
    private lateinit var audioOutputMonitor: AudioOutputMonitor
    private lateinit var telemetry: SensorFusionTelemetry
    private val gearbox = VirtualGearbox()

    // Per-profile customized SoundDynamics
    private val profileDynamics = EnumMap<EngineProfile, SoundDynamics>(EngineProfile::class.java).apply {
        EngineProfile.entries.forEach { put(it, it.defaultDynamics) }
    }

    private val _state = MutableStateFlow(DriveState())
    val state: StateFlow<DriveState> = _state.asStateFlow()

    @Volatile private var manualGasPedal: Float = 0f
    @Volatile private var manualBrakePedal: Float = 0f

    // Peak telemetry trackers
    @Volatile private var peakG: Float = 0f
    @Volatile private var peakRpm: Float = EngineProfile.SHELBY_GT500.idleRpm
    @Volatile private var peakSpeedKmh: Float = 0f

    private var loopJob: Job? = null
    private var isForegroundStarted = false

    override fun onCreate() {
        super.onCreate()
        audioPlayer = EngineAudioPlayer()
        audioOutputMonitor = AudioOutputMonitor(this)
        telemetry = SensorFusionTelemetry(this)

        createNotificationChannel()
        audioOutputMonitor.start()
        telemetry.start()

        val snap = _state.value
        val initialDynamics = profileDynamics[snap.profile] ?: snap.profile.defaultDynamics
        audioPlayer.synthesizer.apply {
            profile = snap.profile
            dynamics = initialDynamics
            acousticFactors = snap.acousticFactors
            transmissionMode = snap.transmissionMode
        }

        _state.update {
            it.copy(
                dynamics = initialDynamics,
                audioRoute = audioOutputMonitor.routeFlow.value,
                hasLocationPermission = hasLocationPermission()
            )
        }

        // Observe audio route changes (Bluetooth / AUX / USB / Speaker)
        serviceScope.launch {
            audioOutputMonitor.routeFlow.collect { route ->
                _state.update { it.copy(audioRoute = route) }
            }
        }

        startTelemetryLoop()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ENGINE) {
            stopEngine()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    fun refreshLocationPermission() {
        val granted = hasLocationPermission()
        _state.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            telemetry.startGpsUpdatesIfPermitted()
            if (isForegroundStarted) {
                promoteToForegroundSafely()
            }
        }
    }

    fun toggleEngine() {
        if (_state.value.isRunning) {
            stopEngine()
        } else {
            startEngine()
        }
    }

    fun startEngine() {
        if (_state.value.isRunning) return
        promoteToForegroundSafely()
        val snap = _state.value
        val profile = snap.profile
        val dyn = profileDynamics[profile] ?: profile.defaultDynamics
        gearbox.reset(profile, snap.vehicleTuning)
        audioPlayer.synthesizer.apply {
            this.profile = profile
            this.dynamics = dyn
            this.acousticFactors = snap.acousticFactors
            this.transmissionMode = snap.transmissionMode
            targetRpm = snap.vehicleTuning.customIdleRpm
            targetThrottle = 0f
            masterVolume = snap.volume
            turboEnabled = snap.turboEnabled
            popsEnabled = snap.popsEnabled
        }
        audioPlayer.start()
        _state.update {
            it.copy(
                isRunning = true,
                rpm = snap.vehicleTuning.customIdleRpm,
                gear = 0,
                speedKmh = 0f,
                dynamics = dyn
            )
        }
    }

    fun stopEngine() {
        if (!_state.value.isRunning) return
        audioPlayer.stop()
        manualGasPedal = 0f
        manualBrakePedal = 0f
        _state.update {
            it.copy(
                isRunning = false,
                throttle = 0f,
                boostPsi = 0f,
                rpm = it.vehicleTuning.customIdleRpm,
                shiftCutActive = false
            )
        }
        if (isForegroundStarted) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
    }

    fun selectProfile(profile: EngineProfile) {
        val dyn = profileDynamics[profile] ?: profile.defaultDynamics
        audioPlayer.synthesizer.profile = profile
        audioPlayer.synthesizer.dynamics = dyn
        audioPlayer.synthesizer.resetPopState()

        _state.update { current ->
            // If no specific real vehicle is locked in, sync idle/redline/shift points to the chosen engine profile
            val updatedTuning = if (current.selectedRealVehicle == null) {
                current.vehicleTuning.copy(
                    customIdleRpm = profile.idleRpm,
                    customRedlineRpm = profile.redlineRpm,
                    gearShiftRpms = VirtualGearbox.defaultShiftRpmsForGearCount(
                        current.vehicleTuning.gearCount,
                        profile.idleRpm,
                        profile.redlineRpm
                    )
                )
            } else {
                current.vehicleTuning
            }
            current.copy(
                profile = profile,
                dynamics = dyn,
                vehicleTuning = updatedTuning
            )
        }

        if (isForegroundStarted) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotification(profile.displayName))
        }
    }

    fun updateDynamics(dynamics: SoundDynamics) {
        val clamped = dynamics.clamped()
        val currentProfile = _state.value.profile
        profileDynamics[currentProfile] = clamped
        audioPlayer.synthesizer.dynamics = clamped
        _state.update { it.copy(dynamics = clamped) }
    }

    fun resetDynamicsForCurrentProfile() {
        val currentProfile = _state.value.profile
        val defaults = currentProfile.defaultDynamics
        profileDynamics[currentProfile] = defaults
        audioPlayer.synthesizer.dynamics = defaults
        _state.update { it.copy(dynamics = defaults) }
    }

    fun applyRealVehicle(spec: RealVehicleSpec) {
        val tuning = VehicleTuningConfig(
            selectedVehicleName = spec.displayTitle,
            gearCount = spec.gearCount,
            gearRatios = spec.gearRatios,
            finalDrive = spec.finalDrive,
            customIdleRpm = spec.idleRpm,
            customRedlineRpm = spec.redlineRpm,
            gearShiftRpms = spec.shiftRpms,
            wheelSizeInches = spec.wheelSizeInches,
            flywheelInertia = spec.flywheelInertia
        )
        val clampedSens = spec.defaultThrottleSensitivity.coerceIn(0.5f, 2.5f)
        telemetry.setThrottleSensitivity(clampedSens)
        audioPlayer.synthesizer.transmissionMode = spec.transmissionMode
        gearbox.clampGear(spec.gearCount)

        _state.update {
            it.copy(
                selectedRealVehicle = spec,
                vehicleTuning = tuning,
                transmissionMode = spec.transmissionMode,
                autoShift = (spec.transmissionMode == TransmissionMode.AUTO_AT),
                throttleSensitivity = clampedSens
            )
        }
    }

    fun setGearCount(count: Int) {
        val validCount = when {
            count <= 1 -> 1
            count <= 4 -> 4
            count >= 8 -> 8
            else -> count
        }
        gearbox.clampGear(validCount)
        _state.update { current ->
            val t = current.vehicleTuning
            val newRatios = VirtualGearbox.defaultRatiosForGearCount(validCount)
            val newShifts = VirtualGearbox.defaultShiftRpmsForGearCount(
                validCount,
                t.customIdleRpm,
                t.customRedlineRpm
            )
            current.copy(
                vehicleTuning = t.copy(
                    gearCount = validCount,
                    gearRatios = newRatios,
                    gearShiftRpms = newShifts
                )
            )
        }
    }

    fun setCustomIdleRedline(idle: Float, redline: Float) {
        val clampedIdle = idle.coerceIn(500f, 2000f)
        val clampedRedline = redline.coerceIn(clampedIdle + 1500f, 12000f)
        _state.update { current ->
            val t = current.vehicleTuning
            val adjustedShifts = t.gearShiftRpms.map { s ->
                s.coerceIn(clampedIdle + 700f, clampedRedline)
            }
            current.copy(
                vehicleTuning = t.copy(
                    customIdleRpm = clampedIdle,
                    customRedlineRpm = clampedRedline,
                    gearShiftRpms = adjustedShifts
                )
            )
        }
    }

    fun setGearShiftRpm(gearNumber: Int, rpm: Float) {
        _state.update { current ->
            val t = current.vehicleTuning
            val idx = gearNumber - 1
            if (idx !in t.gearShiftRpms.indices) return@update current
            val clamped = rpm.coerceIn(t.customIdleRpm + 700f, t.customRedlineRpm)
            val updated = t.gearShiftRpms.toMutableList().apply { this[idx] = clamped }
            current.copy(vehicleTuning = t.copy(gearShiftRpms = updated))
        }
    }

    fun setWheelSizeInches(inches: Float) {
        val clamped = inches.coerceIn(14f, 22f)
        _state.update { current ->
            current.copy(vehicleTuning = current.vehicleTuning.copy(wheelSizeInches = clamped))
        }
    }

    fun setFlywheelInertia(inertia: Float) {
        val clamped = inertia.coerceIn(0.1f, 1.0f)
        _state.update { current ->
            current.copy(vehicleTuning = current.vehicleTuning.copy(flywheelInertia = clamped))
        }
    }

    fun updateAcousticFactors(factors: AcousticFactors) {
        val clamped = factors.clamped()
        audioPlayer.synthesizer.acousticFactors = clamped
        _state.update { it.copy(acousticFactors = clamped) }
    }

    fun setDriveMode(mode: DriveMode) {
        manualGasPedal = 0f
        manualBrakePedal = 0f
        val snap = _state.value
        gearbox.reset(snap.profile, snap.vehicleTuning)
        _state.update { it.copy(driveMode = mode, gear = 0, speedKmh = 0f, throttle = 0f) }
    }

    fun setTransmissionMode(mode: TransmissionMode) {
        audioPlayer.synthesizer.transmissionMode = mode
        _state.update {
            it.copy(
                transmissionMode = mode,
                autoShift = (mode == TransmissionMode.AUTO_AT)
            )
        }
    }

    fun setAutoShift(enabled: Boolean) {
        setTransmissionMode(if (enabled) TransmissionMode.AUTO_AT else TransmissionMode.MANUAL_MT)
    }

    fun setThrottleSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.5f, 2.5f)
        telemetry.setThrottleSensitivity(clamped)
        _state.update { it.copy(throttleSensitivity = clamped) }
    }

    fun setRpmScale(scale: Float) {
        val clamped = scale.coerceIn(0.7f, 1.4f)
        _state.update { it.copy(rpmScale = clamped) }
    }

    fun resetTelemetryPeaks() {
        val snap = _state.value
        peakG = 0f
        peakRpm = if (snap.isRunning) gearbox.rpm else snap.vehicleTuning.customIdleRpm
        peakSpeedKmh = 0f
        _state.update {
            it.copy(
                peakG = 0f,
                peakRpm = peakRpm,
                peakSpeedKmh = 0f
            )
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        audioPlayer.synthesizer.masterVolume = clamped
        _state.update { it.copy(volume = clamped) }
    }

    fun setTurboEnabled(enabled: Boolean) {
        audioPlayer.synthesizer.turboEnabled = enabled
        _state.update { it.copy(turboEnabled = enabled) }
    }

    fun setPopsEnabled(enabled: Boolean) {
        audioPlayer.synthesizer.popsEnabled = enabled
        _state.update { it.copy(popsEnabled = enabled) }
    }

    fun setManualPedals(gas: Float, brake: Float) {
        manualGasPedal = gas.coerceIn(0f, 1f)
        manualBrakePedal = brake.coerceIn(0f, 1f)
    }

    fun shiftUp() {
        val snap = _state.value
        gearbox.shiftUp(snap.profile, snap.transmissionMode, snap.vehicleTuning)
        if (snap.isRunning) {
            dispatchShiftEvent(gearbox.consumeShiftEvent())
        } else {
            gearbox.consumeShiftEvent()
        }
    }

    fun shiftDown() {
        val snap = _state.value
        gearbox.shiftDown(snap.profile, snap.transmissionMode, snap.vehicleTuning)
        if (snap.isRunning) {
            val ev = gearbox.consumeShiftEvent()
            if (ev != ShiftEvent.NONE) {
                dispatchShiftEvent(ev)
            } else {
                audioPlayer.synthesizer.triggerRevBlip(strong = snap.transmissionMode == TransmissionMode.MANUAL_MT)
            }
        } else {
            gearbox.consumeShiftEvent()
        }
    }

    fun calibrateSensors() {
        telemetry.calibrate()
        _state.update { it.copy(isCalibrated = true) }
    }

    private fun dispatchShiftEvent(event: ShiftEvent) {
        when (event) {
            ShiftEvent.UPSHIFT_AT -> audioPlayer.synthesizer.triggerDsgBark()
            ShiftEvent.UPSHIFT_MT -> audioPlayer.synthesizer.triggerMtShiftPop()
            ShiftEvent.DOWNSHIFT_AT -> audioPlayer.synthesizer.triggerRevBlip(strong = false)
            ShiftEvent.DOWNSHIFT_MT -> audioPlayer.synthesizer.triggerRevBlip(strong = true)
            ShiftEvent.NONE -> Unit
        }
    }

    private fun startTelemetryLoop() {
        loopJob?.cancel()
        loopJob = serviceScope.launch {
            var lastTickNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                lastTickNs = nowNs

                val snap = _state.value
                val profile = snap.profile
                val tuning = snap.vehicleTuning
                val activeThrottle: Float

                if (snap.driveMode == DriveMode.AUTO_SENSOR) {
                    activeThrottle = telemetry.estimatedThrottle
                    gearbox.updateAutoSensor(
                        dt = dt,
                        fusedSpeedKmh = telemetry.fusedSpeedKmh,
                        throttle = activeThrottle,
                        profile = profile,
                        transmissionMode = snap.transmissionMode,
                        rpmScale = snap.rpmScale,
                        tuning = tuning
                    )
                } else {
                    val effectiveGas = (manualGasPedal * snap.throttleSensitivity).coerceIn(0f, 1f)
                    activeThrottle = effectiveGas
                    gearbox.updateManualPedal(
                        dt = dt,
                        gasPedal = effectiveGas,
                        brakePedal = manualBrakePedal,
                        profile = profile,
                        transmissionMode = snap.transmissionMode,
                        rpmScale = snap.rpmScale,
                        tuning = tuning
                    )
                }

                val shiftEv = gearbox.consumeShiftEvent()
                if (snap.isRunning && shiftEv != ShiftEvent.NONE) {
                    dispatchShiftEvent(shiftEv)
                }

                val liveRpm = if (snap.isRunning) gearbox.rpm else tuning.customIdleRpm
                val liveG = telemetry.longitudinalG
                if (abs(liveG) > peakG) peakG = abs(liveG)
                if (liveRpm > peakRpm) peakRpm = liveRpm
                if (gearbox.speedKmh > peakSpeedKmh) peakSpeedKmh = gearbox.speedKmh

                // Feed DSP synthesizer
                audioPlayer.synthesizer.apply {
                    this.profile = profile
                    this.transmissionMode = snap.transmissionMode
                    this.acousticFactors = snap.acousticFactors
                    this.currentSpeedKmh = gearbox.speedKmh
                    targetRpm = liveRpm
                    targetThrottle = if (snap.isRunning) activeThrottle else 0f
                    shiftCutActive = snap.isRunning && gearbox.isShiftCutActive
                }

                _state.update {
                    it.copy(
                        rpm = liveRpm,
                        speedKmh = gearbox.speedKmh,
                        gear = gearbox.gear,
                        throttle = if (snap.isRunning) activeThrottle else 0f,
                        longitudinalG = liveG,
                        boostPsi = if (snap.isRunning) gearbox.boostPsi else 0f,
                        shiftCutActive = snap.isRunning && gearbox.isShiftCutActive,
                        peakG = peakG,
                        peakRpm = peakRpm,
                        peakSpeedKmh = peakSpeedKmh,
                        gpsSpeedKmh = telemetry.gpsSpeedKmh,
                        rawAccelMs2 = telemetry.rawAccelMs2,
                        isCalibrated = telemetry.isCalibrated,
                        isGpsLocked = telemetry.isGpsLocked
                    )
                }

                delay(16L) // ~60 Hz
            }
        }
    }

    private fun promoteToForegroundSafely() {
        val notification = buildNotification(_state.value.profile.displayName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            if (hasLocationPermission()) {
                fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
            startForeground(NOTIFICATION_ID, notification, fgsType)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            if (hasLocationPermission()) {
                fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
            startForeground(NOTIFICATION_ID, notification, fgsType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundStarted = true
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(profileName: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, EngineAudioService::class.java).apply {
            action = ACTION_STOP_ENGINE
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText("โปรไฟล์เสียง: $profileName")
            .setSmallIcon(R.drawable.ic_engine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notification_action_stop), stopPending)
            .build()
    }

    override fun onDestroy() {
        loopJob?.cancel()
        audioPlayer.stop()
        telemetry.stop()
        audioOutputMonitor.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "car_engine_synth_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP_ENGINE = "com.carenginesynth.app.ACTION_STOP_ENGINE"
    }
}
