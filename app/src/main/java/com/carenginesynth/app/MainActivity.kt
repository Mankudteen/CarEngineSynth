package com.carenginesynth.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.carenginesynth.app.service.EngineAudioService
import com.carenginesynth.app.telemetry.DriveState
import com.carenginesynth.app.ui.DashboardScreen
import com.carenginesynth.app.ui.theme.CarEngineSynthTheme

class MainActivity : ComponentActivity() {

    private var engineService: EngineAudioService? by mutableStateOf(null)
    private var isBound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as EngineAudioService.LocalBinder
            engineService = binder.getService()
            isBound = true
            engineService?.refreshLocationPermission()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            engineService = null
            isBound = false
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        engineService?.refreshLocationPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestInitialPermissions()

        val serviceIntent = Intent(this, EngineAudioService::class.java)
        startService(serviceIntent)
        bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)

        setContent {
            CarEngineSynthTheme {
                val service = engineService
                if (service != null) {
                    val state by service.state.collectAsState()
                    DashboardScreen(
                        state = state,
                        onToggleEngine = { service.toggleEngine() },
                        onSelectProfile = { service.selectProfile(it) },
                        onSetDriveMode = { service.setDriveMode(it) },
                        onSetTransmissionMode = { service.setTransmissionMode(it) },
                        onUpdateDynamics = { service.updateDynamics(it) },
                        onResetDynamics = { service.resetDynamicsForCurrentProfile() },
                        onSetThrottleSensitivity = { service.setThrottleSensitivity(it) },
                        onSetRpmScale = { service.setRpmScale(it) },
                        onResetTelemetryPeaks = { service.resetTelemetryPeaks() },
                        onApplyRealVehicle = { service.applyRealVehicle(it) },
                        onSetGearCount = { service.setGearCount(it) },
                        onSetCustomIdleRedline = { idle, redline -> service.setCustomIdleRedline(idle, redline) },
                        onSetGearShiftRpm = { gearNum, rpm -> service.setGearShiftRpm(gearNum, rpm) },
                        onSetWheelSizeInches = { service.setWheelSizeInches(it) },
                        onSetFlywheelInertia = { service.setFlywheelInertia(it) },
                        onUpdateAcousticFactors = { service.updateAcousticFactors(it) },
                        onSetVolume = { service.setVolume(it) },
                        onSetTurboEnabled = { service.setTurboEnabled(it) },
                        onSetPopsEnabled = { service.setPopsEnabled(it) },
                        onCalibrate = { service.calibrateSensors() },
                        onShiftUp = { service.shiftUp() },
                        onShiftDown = { service.shiftDown() },
                        onManualPedals = { gas, brake -> service.setManualPedals(gas, brake) },
                        onRequestLocationPermission = { requestLocationPermission() }
                    )
                } else {
                    DashboardScreen(
                        state = DriveState(),
                        onToggleEngine = {},
                        onSelectProfile = {},
                        onSetDriveMode = {},
                        onSetTransmissionMode = {},
                        onUpdateDynamics = {},
                        onResetDynamics = {},
                        onSetThrottleSensitivity = {},
                        onSetRpmScale = {},
                        onResetTelemetryPeaks = {},
                        onApplyRealVehicle = {},
                        onSetGearCount = {},
                        onSetCustomIdleRedline = { _, _ -> },
                        onSetGearShiftRpm = { _, _ -> },
                        onSetWheelSizeInches = {},
                        onSetFlywheelInertia = {},
                        onUpdateAcousticFactors = {},
                        onSetVolume = {},
                        onSetTurboEnabled = {},
                        onSetPopsEnabled = {},
                        onCalibrate = {},
                        onShiftUp = {},
                        onShiftDown = {},
                        onManualPedals = { _, _ -> },
                        onRequestLocationPermission = { requestLocationPermission() }
                    )
                }
            }
        }
    }

    private fun requestInitialPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.ACCESS_FINE_LOCATION
            needed += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun requestLocationPermission() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    override fun onDestroy() {
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
        super.onDestroy()
    }
}
