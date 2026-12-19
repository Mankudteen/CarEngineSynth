package com.carenginesynth.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carenginesynth.app.audio.AcousticFactors
import com.carenginesynth.app.audio.AudioRouteType
import com.carenginesynth.app.audio.EngineProfile
import com.carenginesynth.app.audio.SoundDynamics
import com.carenginesynth.app.audio.SpeakerPreset
import com.carenginesynth.app.telemetry.CarBodyStyle
import com.carenginesynth.app.telemetry.DriveMode
import com.carenginesynth.app.telemetry.DriveState
import com.carenginesynth.app.telemetry.RealVehicleSpec
import com.carenginesynth.app.telemetry.TransmissionMode
import com.carenginesynth.app.telemetry.VehicleDatabase
import com.carenginesynth.app.ui.components.CarMiniThumbnail
import com.carenginesynth.app.ui.components.CarModelView
import com.carenginesynth.app.ui.components.TachometerGauge
import com.carenginesynth.app.ui.components.toBodyStyle
import com.carenginesynth.app.ui.theme.MotorsportAmber
import com.carenginesynth.app.ui.theme.MotorsportBg
import com.carenginesynth.app.ui.theme.MotorsportBorder
import com.carenginesynth.app.ui.theme.MotorsportCard
import com.carenginesynth.app.ui.theme.MotorsportCyan
import com.carenginesynth.app.ui.theme.MotorsportGreen
import com.carenginesynth.app.ui.theme.MotorsportRed
import com.carenginesynth.app.ui.theme.MotorsportSurface
import com.carenginesynth.app.ui.theme.MotorsportTextMuted
import com.carenginesynth.app.ui.theme.MotorsportTextPrimary
import kotlin.math.roundToInt

private enum class DashboardTab(val labelThai: String, val icon: ImageVector) {
    DASHBOARD("แดชบอร์ด", Icons.Default.Speed),
    SOUND("จูนเสียง", Icons.Default.Tune),
    MY_CAR("รถของฉัน & เกียร์", Icons.Default.DirectionsCar)
}

private enum class CarCategoryFilter(val labelThai: String) {
    ALL("ทั้งหมด"),
    CLASSIC("Classic 90s–14"),
    MODERN("รุ่นใหม่ 15–26"),
    EV("ไฟฟ้า EV")
}

@Composable
fun DashboardScreen(
    state: DriveState,
    onToggleEngine: () -> Unit,
    onSelectProfile: (EngineProfile) -> Unit,
    onSetDriveMode: (DriveMode) -> Unit,
    onSetTransmissionMode: (TransmissionMode) -> Unit,
    onUpdateDynamics: (SoundDynamics) -> Unit,
    onResetDynamics: () -> Unit,
    onSetThrottleSensitivity: (Float) -> Unit,
    onSetRpmScale: (Float) -> Unit,
    onResetTelemetryPeaks: () -> Unit,
    onApplyRealVehicle: (RealVehicleSpec) -> Unit,
    onSetGearCount: (Int) -> Unit,
    onSetCustomIdleRedline: (idle: Float, redline: Float) -> Unit,
    onSetGearShiftRpm: (gearNumber: Int, rpm: Float) -> Unit,
    onSetWheelSizeInches: (Float) -> Unit,
    onSetFlywheelInertia: (Float) -> Unit,
    onUpdateAcousticFactors: (AcousticFactors) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetTurboEnabled: (Boolean) -> Unit,
    onSetPopsEnabled: (Boolean) -> Unit,
    onCalibrate: () -> Unit,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onManualPedals: (gas: Float, brake: Float) -> Unit,
    onRequestLocationPermission: () -> Unit
) {
    val accent = Color(state.profile.accentHex)
    var selectedTab by remember { mutableStateOf(DashboardTab.DASHBOARD) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MotorsportBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Persistent Top Status Bar: Audio Route + GPS Badge
        TopStatusRow(state = state, onRequestLocationPermission = onRequestLocationPermission)

        // 3 Clean Motorsport Tabs: แดชบอร์ด | จูนเสียง | รถของฉัน & เกียร์
        DashboardTabBar(
            selectedTab = selectedTab,
            accent = accent,
            onSelectTab = { selectedTab = it }
        )

        // Scrollable Tab Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                DashboardTab.DASHBOARD -> {
                    DashboardTabContent(
                        state = state,
                        accent = accent,
                        onSelectProfile = onSelectProfile,
                        onSetDriveMode = onSetDriveMode,
                        onSetTransmissionMode = onSetTransmissionMode,
                        onCalibrate = onCalibrate,
                        onShiftUp = onShiftUp,
                        onShiftDown = onShiftDown,
                        onManualPedals = onManualPedals,
                        onOpenMyCarTab = { selectedTab = DashboardTab.MY_CAR }
                    )
                }

                DashboardTab.SOUND -> {
                    SoundTabContent(
                        state = state,
                        accent = accent,
                        onUpdateDynamics = onUpdateDynamics,
                        onResetDynamics = onResetDynamics,
                        onUpdateAcousticFactors = onUpdateAcousticFactors,
                        onSetVolume = onSetVolume,
                        onSetTurboEnabled = onSetTurboEnabled,
                        onSetPopsEnabled = onSetPopsEnabled
                    )
                }

                DashboardTab.MY_CAR -> {
                    MyCarAndGearboxTabContent(
                        state = state,
                        accent = accent,
                        onApplyRealVehicle = onApplyRealVehicle,
                        onSetGearCount = onSetGearCount,
                        onSetCustomIdleRedline = onSetCustomIdleRedline,
                        onSetGearShiftRpm = onSetGearShiftRpm,
                        onSetWheelSizeInches = onSetWheelSizeInches,
                        onSetFlywheelInertia = onSetFlywheelInertia,
                        onSetThrottleSensitivity = onSetThrottleSensitivity,
                        onSetRpmScale = onSetRpmScale,
                        onResetTelemetryPeaks = onResetTelemetryPeaks,
                        onCalibrate = onCalibrate
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Persistent Big Start / Stop Engine Ignition Button
        Button(
            onClick = onToggleEngine,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isRunning) MotorsportRed else MotorsportGreen
            )
        ) {
            Icon(
                imageVector = Icons.Default.PowerSettingsNew,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (state.isRunning) "ดับเครื่องยนต์ (STOP)" else "สตาร์ตเครื่องยนต์ (START)",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun DashboardTabBar(
    selectedTab: DashboardTab,
    accent: Color,
    onSelectTab: (DashboardTab) -> Unit
) {
    Surface(
        color = MotorsportSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MotorsportBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DashboardTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) },
                    color = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.75f)) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) accent else MotorsportTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tab.labelThai,
                            color = if (selected) MotorsportTextPrimary else MotorsportTextMuted,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberWheelAngleDeg(speedKmh: Float, isRunning: Boolean): Float {
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }
    val currentSpeed by rememberUpdatedState(speedKmh)
    val currentRunning by rememberUpdatedState(isRunning)

    LaunchedEffect(Unit) {
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dtSec = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (currentRunning && currentSpeed > 0.5f) {
                        wheelAngleDeg = (wheelAngleDeg + currentSpeed * 12f * dtSec) % 360f
                    }
                }
                lastFrameNs = frameNs
            }
        }
    }
    return wheelAngleDeg
}

@Composable
private fun LiveCarModelStageCard(
    state: DriveState,
    accent: Color,
    wheelAngleDeg: Float,
    onOpenMyCarTab: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (state.isRunning) accent.copy(alpha = 0.55f) else MotorsportBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (state.isRunning) MotorsportGreen else MotorsportTextMuted)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = state.profile.displayName,
                            color = MotorsportTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${state.profile.engineTag} • ${state.speedKmh.roundToInt()} km/h",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Active Real-Car Badge
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenMyCarTab),
                    color = MotorsportCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, MotorsportCyan.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = MotorsportCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = state.vehicleTuning.selectedVehicleName,
                            color = MotorsportCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            CarModelView(
                bodyStyle = state.profile.toBodyStyle(),
                accentColor = accent,
                isRunning = state.isRunning,
                speedKmh = state.speedKmh,
                throttle = state.throttle,
                exhaustPop = state.shiftCutActive,
                wheelAngleDeg = wheelAngleDeg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            )
        }
    }
}

@Composable
private fun DashboardTabContent(
    state: DriveState,
    accent: Color,
    onSelectProfile: (EngineProfile) -> Unit,
    onSetDriveMode: (DriveMode) -> Unit,
    onSetTransmissionMode: (TransmissionMode) -> Unit,
    onCalibrate: () -> Unit,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onManualPedals: (gas: Float, brake: Float) -> Unit,
    onOpenMyCarTab: () -> Unit
) {
    val wheelAngleDeg = rememberWheelAngleDeg(
        speedKmh = state.speedKmh,
        isRunning = state.isRunning
    )

    // Live Car Model Stage Card
    LiveCarModelStageCard(
        state = state,
        accent = accent,
        wheelAngleDeg = wheelAngleDeg,
        onOpenMyCarTab = onOpenMyCarTab
    )

    // Tachometer Gauge Card
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Current Vehicle Banner Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenMyCarTab)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MotorsportCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = state.vehicleTuning.selectedVehicleName,
                        color = MotorsportTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.vehicleTuning.gearCount == 1) {
                        "EV 1-Speed • เปลี่ยนรถ"
                    } else {
                        "${state.vehicleTuning.gearCount} เกียร์ • เปลี่ยนรถ"
                    },
                    color = MotorsportCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            TachometerGauge(
                rpm = state.rpm,
                speedKmh = state.speedKmh,
                gear = state.gear,
                throttle = state.throttle,
                longitudinalG = state.longitudinalG,
                boostPsi = state.boostPsi,
                profile = state.profile,
                transmissionMode = state.transmissionMode,
                isRunning = state.isRunning,
                shiftCutActive = state.shiftCutActive
            )
        }
    }

    // Prominent Transmission Mode Toggle: เกียร์ออโต้ (A/T) vs เกียร์ธรรมดา (M/T)
    TransmissionModeCard(
        transmissionMode = state.transmissionMode,
        onSetTransmissionMode = onSetTransmissionMode
    )

    // Drive Mode + Manual Pedals / Shift Paddles
    DriveModeCard(
        state = state,
        accent = accent,
        onSetDriveMode = onSetDriveMode,
        onCalibrate = onCalibrate,
        onShiftUp = onShiftUp,
        onShiftDown = onShiftDown,
        onManualPedals = onManualPedals
    )

    // 8 Car Model Selector
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "เลือกเสียงเครื่องยนต์ (${EngineProfile.entries.size} รุ่นรถ)",
            color = MotorsportTextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp
        )
        Text(
            text = state.profile.engineTag,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EngineProfile.entries.forEach { profile ->
            ProfileCard(
                profile = profile,
                selected = profile == state.profile,
                onClick = { onSelectProfile(profile) }
            )
        }
    }
}

@Composable
private fun SoundTabContent(
    state: DriveState,
    accent: Color,
    onUpdateDynamics: (SoundDynamics) -> Unit,
    onResetDynamics: () -> Unit,
    onUpdateAcousticFactors: (AcousticFactors) -> Unit,
    onSetVolume: (Float) -> Unit,
    onSetTurboEnabled: (Boolean) -> Unit,
    onSetPopsEnabled: (Boolean) -> Unit
) {
    // Master Volume & Quick FX Card
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ความดังเสียงเครื่องยนต์ (เล่นคลอเพลงได้)",
                        color = MotorsportTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "${(state.volume * 100).roundToInt()}%",
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Slider(
                value = state.volume,
                onValueChange = onSetVolume,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = MotorsportBorder
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FxSwitch(
                    label = "เทอร์โบ/ซูเปอร์ชาร์จ",
                    checked = state.turboEnabled,
                    accent = MotorsportCyan,
                    onCheckedChange = onSetTurboEnabled
                )
                FxSwitch(
                    label = "ท่อตด ปุ้งปั้ง",
                    checked = state.popsEnabled,
                    accent = MotorsportAmber,
                    onCheckedChange = onSetPopsEnabled
                )
            }
        }
    }

    // Sound Dynamics Tuner Card (5 live sliders + Reset)
    SoundDynamicsTunerCard(
        profile = state.profile,
        dynamics = state.dynamics,
        accent = accent,
        onUpdateDynamics = onUpdateDynamics,
        onResetDynamics = onResetDynamics
    )

    // Cabin Acoustic Factors Card
    AcousticFactorsCard(
        factors = state.acousticFactors,
        accent = accent,
        onUpdateAcousticFactors = onUpdateAcousticFactors
    )
}

@Composable
private fun MyCarAndGearboxTabContent(
    state: DriveState,
    accent: Color,
    onApplyRealVehicle: (RealVehicleSpec) -> Unit,
    onSetGearCount: (Int) -> Unit,
    onSetCustomIdleRedline: (idle: Float, redline: Float) -> Unit,
    onSetGearShiftRpm: (gearNumber: Int, rpm: Float) -> Unit,
    onSetWheelSizeInches: (Float) -> Unit,
    onSetFlywheelInertia: (Float) -> Unit,
    onSetThrottleSensitivity: (Float) -> Unit,
    onSetRpmScale: (Float) -> Unit,
    onResetTelemetryPeaks: () -> Unit,
    onCalibrate: () -> Unit
) {
    // 1. ค้นหารุ่นรถปัจจุบันของคุณ (My Car Search — 57 real cars 1990s–2026)
    MyCarSearchCard(
        state = state,
        selectedVehicle = state.selectedRealVehicle,
        selectedVehicleName = state.vehicleTuning.selectedVehicleName,
        accent = accent,
        onApplyRealVehicle = onApplyRealVehicle
    )

    // 2. ตั้งค่าเกียร์และรอบเชิงลึก (Deep Gearbox & Per-Gear RPM Tuning)
    DeepGearboxTuningCard(
        state = state,
        accent = accent,
        onSetGearCount = onSetGearCount,
        onSetCustomIdleRedline = onSetCustomIdleRedline,
        onSetGearShiftRpm = onSetGearShiftRpm,
        onSetWheelSizeInches = onSetWheelSizeInches,
        onSetFlywheelInertia = onSetFlywheelInertia
    )

    // 3. เช็ครอบรถ & จูนคันเร่ง (Car RPM & Throttle Check/Tuner)
    CarRpmThrottleTunerCard(
        state = state,
        accent = accent,
        onSetThrottleSensitivity = onSetThrottleSensitivity,
        onSetRpmScale = onSetRpmScale,
        onResetTelemetryPeaks = onResetTelemetryPeaks,
        onCalibrate = onCalibrate
    )
}

@Composable
private fun MyCarSearchCard(
    state: DriveState,
    selectedVehicle: RealVehicleSpec?,
    selectedVehicleName: String,
    accent: Color,
    onApplyRealVehicle: (RealVehicleSpec) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf(CarCategoryFilter.ALL) }
    var listExpanded by remember { mutableStateOf(true) }
    val wheelAngleDeg = rememberWheelAngleDeg(
        speedKmh = state.speedKmh,
        isRunning = state.isRunning
    )

    val filteredVehicles = remember(query, categoryFilter) {
        val base = VehicleDatabase.search(query)
        when (categoryFilter) {
            CarCategoryFilter.ALL -> base
            CarCategoryFilter.CLASSIC -> base.filter { it.category.contains("Classic", ignoreCase = true) }
            CarCategoryFilter.MODERN -> base.filter {
                !it.category.contains("Classic", ignoreCase = true) &&
                    !it.category.contains("EV", ignoreCase = true)
            }
            CarCategoryFilter.EV -> base.filter { it.category.contains("EV", ignoreCase = true) }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MotorsportCyan.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { listExpanded = !listExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MotorsportCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ค้นหารุ่นรถปัจจุบันของคุณ (1990s–2026)",
                            color = MotorsportTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "กำลังใช้: $selectedVehicleName",
                            color = MotorsportCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (listExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MotorsportTextMuted
                )
            }

            // Selected Real Car Live Preview Stage
            Surface(
                color = MotorsportCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MotorsportCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CarModelView(
                        bodyStyle = selectedVehicle?.bodyStyle ?: CarBodyStyle.SEDAN,
                        accentColor = MotorsportCyan,
                        isRunning = state.isRunning,
                        speedKmh = state.speedKmh,
                        throttle = state.throttle,
                        exhaustPop = state.shiftCutActive,
                        wheelAngleDeg = wheelAngleDeg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    )
                    if (selectedVehicle != null) {
                        Text(
                            text = "${selectedVehicle.drivetrainTag} • ล้อ ${selectedVehicle.wheelSizeInches.roundToInt()}\" • Redline ${selectedVehicle.redlineRpm.roundToInt()} RPM",
                            color = MotorsportTextMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(visible = listExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Search Input
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        placeholder = {
                            Text(
                                text = "ค้นหาเช่น Kia Rio, เกีย, Civic FD, Vios, D-Max, BYD...",
                                color = MotorsportTextMuted,
                                fontSize = 12.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MotorsportCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "ล้างคำค้นหา",
                                        tint = MotorsportTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MotorsportCyan,
                            unfocusedBorderColor = MotorsportBorder,
                            focusedTextColor = MotorsportTextPrimary,
                            unfocusedTextColor = MotorsportTextPrimary,
                            cursorColor = MotorsportCyan,
                            focusedContainerColor = MotorsportCard,
                            unfocusedContainerColor = MotorsportCard
                        )
                    )

                    // Category Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CarCategoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = categoryFilter == filter,
                                onClick = { categoryFilter = filter },
                                label = {
                                    Text(
                                        text = filter.labelThai,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MotorsportCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = MotorsportCyan
                                )
                            )
                        }
                    }

                    Text(
                        text = "พบ ${filteredVehicles.size} รุ่น (แตะเพื่อตั้งค่าเกียร์, รอบตัด, ล้อ และคันเร่งอัตโนมัติ)",
                        color = MotorsportTextMuted,
                        fontSize = 10.sp
                    )

                    // Scrollable Vehicle List (bounded height inside outer scroll)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (filteredVehicles.isEmpty()) {
                            Text(
                                text = "ไม่พบรุ่นรถที่ค้นหา ลองพิมพ์ยี่ห้อหรือชื่อรุ่นสั้นๆ",
                                color = MotorsportTextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            filteredVehicles.forEach { spec ->
                                val isSelected = selectedVehicle?.id == spec.id
                                VehicleSpecRow(
                                    spec = spec,
                                    selected = isSelected,
                                    accent = accent,
                                    onClick = { onApplyRealVehicle(spec) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleSpecRow(
    spec: RealVehicleSpec,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val borderColor = if (selected) accent else MotorsportBorder
    val bgColor = if (selected) accent.copy(alpha = 0.16f) else MotorsportCard
    val modeColor = if (spec.transmissionMode == TransmissionMode.AUTO_AT) MotorsportCyan else MotorsportAmber

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CarMiniThumbnail(
                bodyStyle = spec.bodyStyle,
                accentColor = if (selected) accent else MotorsportCyan,
                modifier = Modifier.size(width = 62.dp, height = 28.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.displayTitle,
                    color = MotorsportTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${spec.drivetrainTag} • ล้อ ${spec.wheelSizeInches.roundToInt()}\" • Redline ${spec.redlineRpm.roundToInt()}",
                    color = MotorsportTextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = modeColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, modeColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (spec.gearCount == 1) {
                            "EV 1-SPD"
                        } else {
                            "${spec.gearCount}G ${spec.transmissionMode.shortBadge}"
                        },
                        color = modeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeepGearboxTuningCard(
    state: DriveState,
    accent: Color,
    onSetGearCount: (Int) -> Unit,
    onSetCustomIdleRedline: (idle: Float, redline: Float) -> Unit,
    onSetGearShiftRpm: (gearNumber: Int, rpm: Float) -> Unit,
    onSetWheelSizeInches: (Float) -> Unit,
    onSetFlywheelInertia: (Float) -> Unit
) {
    val tuning = state.vehicleTuning
    var expanded by remember { mutableStateOf(true) }
    val gearOptions = listOf(4, 5, 6, 7, 8, 1)

    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (expanded) accent.copy(alpha = 0.55f) else MotorsportBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ตั้งค่าเกียร์และรอบเชิงลึก (Deep Gearbox)",
                            color = MotorsportTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (tuning.gearCount == 1) "EV 1-Speed" else "${tuning.gearCount} เกียร์"} • Idle ${tuning.customIdleRpm.roundToInt()} • Redline ${tuning.customRedlineRpm.roundToInt()} • ล้อ ${tuning.wheelSizeInches.roundToInt()}\"",
                            color = MotorsportTextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MotorsportTextMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MotorsportBorder)

                    // Gear Count Selector (4 / 5 / 6 / 7 / 8 / EV)
                    Text(
                        text = "จำนวนเกียร์ (Gear Count)",
                        color = MotorsportTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        gearOptions.forEach { count ->
                            val selected = tuning.gearCount == count
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetGearCount(count) },
                                color = if (selected) accent.copy(alpha = 0.22f) else MotorsportCard,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MotorsportBorder
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (count == 1) "EV" else "${count}G",
                                        color = if (selected) accent else MotorsportTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // Idle RPM & Redline RPM
                    DynamicsSliderRow(
                        label = "รอบเดินเบา (Idle RPM)",
                        value = tuning.customIdleRpm,
                        valueRange = 500f..1500f,
                        valueText = "${tuning.customIdleRpm.roundToInt()} RPM",
                        accent = MotorsportGreen,
                        onValueChange = { newIdle ->
                            onSetCustomIdleRedline(newIdle, tuning.customRedlineRpm)
                        }
                    )

                    DynamicsSliderRow(
                        label = "รอบตัด Redline สูงสุด",
                        value = tuning.customRedlineRpm,
                        valueRange = 4000f..12000f,
                        valueText = "${tuning.customRedlineRpm.roundToInt()} RPM",
                        accent = MotorsportRed,
                        onValueChange = { newRedline ->
                            onSetCustomIdleRedline(tuning.customIdleRpm, newRedline)
                        }
                    )

                    // Per-Gear Shift RPM Sliders
                    if (tuning.gearShiftRpms.isNotEmpty()) {
                        HorizontalDivider(color = MotorsportBorder)
                        Text(
                            text = "รอบเปลี่ยนเกียร์แต่ละเกียร์ (Per-Gear Shift RPM)",
                            color = MotorsportAmber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val minShift = (tuning.customIdleRpm + 1000f).coerceAtMost(tuning.customRedlineRpm - 300f)
                        val maxShift = tuning.customRedlineRpm.coerceAtLeast(minShift + 200f)
                        tuning.gearShiftRpms.forEachIndexed { index, shiftRpm ->
                            val gearNum = index + 1
                            DynamicsSliderRow(
                                label = "เกียร์ $gearNum → ${gearNum + 1}",
                                value = shiftRpm,
                                valueRange = minShift..maxShift,
                                valueText = "${shiftRpm.roundToInt()} RPM",
                                accent = MotorsportAmber,
                                onValueChange = { newRpm -> onSetGearShiftRpm(gearNum, newRpm) }
                            )
                        }
                    }

                    HorizontalDivider(color = MotorsportBorder)

                    // Wheel Size (14"–22")
                    DynamicsSliderRow(
                        label = "ขนาดล้อแม็ก/ยาง (Wheel Size)",
                        value = tuning.wheelSizeInches,
                        valueRange = 14f..22f,
                        valueText = "${String.format("%.0f", tuning.wheelSizeInches)} นิ้ว",
                        accent = MotorsportCyan,
                        onValueChange = { onSetWheelSizeInches(it.roundToInt().toFloat()) }
                    )

                    // Flywheel Inertia (0.10..1.00)
                    val inertiaLabel = when {
                        tuning.flywheelInertia < 0.35f -> "เบา/กวาดรอบไว"
                        tuning.flywheelInertia > 0.70f -> "หนัก/แรงบิดหนืด"
                        else -> "สมดุล"
                    }
                    DynamicsSliderRow(
                        label = "น้ำหนักฟลายวีล (Flywheel Inertia)",
                        value = tuning.flywheelInertia,
                        valueRange = 0.10f..1.00f,
                        valueText = "${String.format("%.2f", tuning.flywheelInertia)} ($inertiaLabel)",
                        accent = accent,
                        onValueChange = onSetFlywheelInertia
                    )
                }
            }
        }
    }
}

@Composable
private fun AcousticFactorsCard(
    factors: AcousticFactors,
    accent: Color,
    onUpdateAcousticFactors: (AcousticFactors) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Speaker,
                    contentDescription = null,
                    tint = MotorsportCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ปัจจัยระบบเสียงในห้องโดยสาร (Acoustic Factors)",
                        color = MotorsportTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ปรับจูนให้เข้ากับลำโพงรถและเสียงลม/ถนนจริง",
                        color = MotorsportTextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Speaker Preset Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpeakerPreset.entries.forEach { preset ->
                    val selected = factors.speakerPreset == preset
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateAcousticFactors(factors.copy(speakerPreset = preset)) },
                        color = if (selected) MotorsportCyan.copy(alpha = 0.2f) else MotorsportCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MotorsportCyan else MotorsportBorder
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.labelThai,
                                color = if (selected) MotorsportCyan else MotorsportTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            DynamicsSliderRow(
                label = "ชดเชยเสียงลม/ถนนตามความเร็ว (Speed Vol)",
                value = factors.speedVolumeComp,
                valueRange = 0f..1f,
                valueText = "${(factors.speedVolumeComp * 100).roundToInt()}%",
                accent = MotorsportCyan,
                onValueChange = { onUpdateAcousticFactors(factors.copy(speedVolumeComp = it)) }
            )

            DynamicsSliderRow(
                label = "ความอุ่นโทนห้องโดยสาร (Cabin Warmth)",
                value = factors.cabinWarmth,
                valueRange = 0f..1f,
                valueText = "${(factors.cabinWarmth * 100).roundToInt()}%",
                accent = MotorsportAmber,
                onValueChange = { onUpdateAcousticFactors(factors.copy(cabinWarmth = it)) }
            )

            DynamicsSliderRow(
                label = "ความไวการตอบสนองรอบ (Rev Response)",
                value = factors.revResponseSpeed,
                valueRange = 0f..1f,
                valueText = "${(factors.revResponseSpeed * 100).roundToInt()}%",
                accent = accent,
                onValueChange = { onUpdateAcousticFactors(factors.copy(revResponseSpeed = it)) }
            )
        }
    }
}

@Composable
private fun TransmissionModeCard(
    transmissionMode: TransmissionMode,
    onSetTransmissionMode: (TransmissionMode) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "โหมดระบบเกียร์ (Transmission)",
                    color = MotorsportTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Text(
                    text = if (transmissionMode == TransmissionMode.AUTO_AT) {
                        "DSG/DCT เปลี่ยนไวคม"
                    } else {
                        "ตัดคลัตช์ + Rev-Match"
                    },
                    color = if (transmissionMode == TransmissionMode.AUTO_AT) MotorsportCyan else MotorsportAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TransmissionOptionButton(
                    label = TransmissionMode.AUTO_AT.labelThai,
                    sublabel = "เปลี่ยนเกียร์อัตโนมัติ",
                    selected = transmissionMode == TransmissionMode.AUTO_AT,
                    selectedColor = MotorsportCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onSetTransmissionMode(TransmissionMode.AUTO_AT) }
                )
                TransmissionOptionButton(
                    label = TransmissionMode.MANUAL_MT.labelThai,
                    sublabel = "สับเกียร์เอง / ลากรอบ",
                    selected = transmissionMode == TransmissionMode.MANUAL_MT,
                    selectedColor = MotorsportAmber,
                    modifier = Modifier.weight(1f),
                    onClick = { onSetTransmissionMode(TransmissionMode.MANUAL_MT) }
                )
            }
        }
    }
}

@Composable
private fun TransmissionOptionButton(
    label: String,
    sublabel: String,
    selected: Boolean,
    selectedColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) selectedColor.copy(alpha = 0.18f) else MotorsportCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) selectedColor else MotorsportBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = if (selected) selectedColor else MotorsportTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                color = if (selected) MotorsportTextPrimary.copy(alpha = 0.85f) else MotorsportTextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SoundDynamicsTunerCard(
    profile: EngineProfile,
    dynamics: SoundDynamics,
    accent: Color,
    onUpdateDynamics: (SoundDynamics) -> Unit,
    onResetDynamics: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "จูนมิติเสียงเครื่องยนต์ (Sound Dynamics)",
                        color = MotorsportTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ปรับเฉพาะรุ่น ${profile.displayName} แบบเรียลไทม์",
                        color = MotorsportTextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            HorizontalDivider(color = MotorsportBorder)
            Spacer(modifier = Modifier.height(2.dp))

            DynamicsSliderRow(
                label = "เบสโทนต่ำ (Sub-Bass)",
                value = dynamics.subBass,
                valueRange = 0f..1.5f,
                valueText = "${(dynamics.subBass * 100).roundToInt()}%",
                accent = MotorsportRed,
                onValueChange = { onUpdateDynamics(dynamics.copy(subBass = it)) }
            )
            DynamicsSliderRow(
                label = "ความดุดัน (Aggression)",
                value = dynamics.aggression,
                valueRange = 0f..1f,
                valueText = "${(dynamics.aggression * 100).roundToInt()}%",
                accent = accent,
                onValueChange = { onUpdateDynamics(dynamics.copy(aggression = it)) }
            )
            DynamicsSliderRow(
                label = "โทนเสียง (Tone)",
                value = dynamics.tone,
                valueRange = 0f..1f,
                valueText = "${(dynamics.tone * 100).roundToInt()}%",
                accent = MotorsportAmber,
                onValueChange = { onUpdateDynamics(dynamics.copy(tone = it)) }
            )
            DynamicsSliderRow(
                label = if (profile.isSupercharged) {
                    "ซูเปอร์ชาร์จ/เทอร์โบ (Turbo/SC)"
                } else {
                    "เทอร์โบ/ซูเปอร์ชาร์จ (Turbo/SC)"
                },
                value = dynamics.turboLevel,
                valueRange = 0f..1f,
                valueText = "${(dynamics.turboLevel * 100).roundToInt()}%",
                accent = MotorsportCyan,
                onValueChange = { onUpdateDynamics(dynamics.copy(turboLevel = it)) }
            )
            DynamicsSliderRow(
                label = "ท่อตดปุ้งปั้ง (Pops & Bangs)",
                value = dynamics.popsLevel,
                valueRange = 0f..1f,
                valueText = "${(dynamics.popsLevel * 100).roundToInt()}%",
                accent = MotorsportAmber,
                onValueChange = { onUpdateDynamics(dynamics.copy(popsLevel = it)) }
            )

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onResetDynamics,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MotorsportBorder)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = MotorsportTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "รีเซ็ตเสียงเดิม (${profile.displayName})",
                    color = MotorsportTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CarRpmThrottleTunerCard(
    state: DriveState,
    accent: Color,
    onSetThrottleSensitivity: (Float) -> Unit,
    onSetRpmScale: (Float) -> Unit,
    onResetTelemetryPeaks: () -> Unit,
    onCalibrate: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (expanded) MotorsportCyan.copy(alpha = 0.55f) else MotorsportBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = MotorsportCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "เช็ครอบรถ & จูนคันเร่ง (RPM / Throttle)",
                            color = MotorsportTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ไวคันเร่ง ${String.format("%.2fx", state.throttleSensitivity)} • สเกลรอบ ${String.format("%.2fx", state.rpmScale)} • Peak ${state.peakRpm.roundToInt()} RPM",
                            color = MotorsportTextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MotorsportTextMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MotorsportBorder)

                    // Live Telemetry Readout Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryCell(
                            label = "รอบจำลอง",
                            value = "${state.rpm.roundToInt()}",
                            unit = "RPM",
                            valueColor = accent,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "คันเร่ง",
                            value = "${(state.throttle * 100).roundToInt()}%",
                            unit = "THR",
                            valueColor = MotorsportAmber,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "แรง G ปัจจุบัน",
                            value = String.format("%+.2f", state.longitudinalG),
                            unit = "G",
                            valueColor = MotorsportCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryCell(
                            label = "GPS ความเร็ว",
                            value = "${state.gpsSpeedKmh.roundToInt()}",
                            unit = "km/h",
                            valueColor = MotorsportGreen,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "Peak G",
                            value = String.format("%.2f", state.peakG),
                            unit = "MAX G",
                            valueColor = MotorsportRed,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryCell(
                            label = "Peak RPM",
                            value = "${state.peakRpm.roundToInt()}",
                            unit = "MAX",
                            valueColor = MotorsportAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Vehicle-matching Sliders
                    DynamicsSliderRow(
                        label = "ความไวคันเร่ง (Throttle Sensitivity)",
                        value = state.throttleSensitivity,
                        valueRange = 0.5f..2.5f,
                        valueText = String.format("%.2fx", state.throttleSensitivity),
                        accent = MotorsportAmber,
                        onValueChange = onSetThrottleSensitivity
                    )

                    DynamicsSliderRow(
                        label = "สเกลรอบ/อัตราทด (RPM Scale)",
                        value = state.rpmScale,
                        valueRange = 0.7f..1.4f,
                        valueText = String.format("%.2fx", state.rpmScale),
                        accent = MotorsportCyan,
                        onValueChange = onSetRpmScale
                    )

                    // Action Buttons: Reset Peak + Calibrate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onResetTelemetryPeaks,
                            modifier = Modifier
                                .weight(0.45f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MotorsportBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = MotorsportTextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "รีเซ็ต Peak",
                                color = MotorsportTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onCalibrate,
                            modifier = Modifier
                                .weight(0.55f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.isCalibrated) MotorsportGreen else MotorsportAmber
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.CenterFocusStrong,
                                contentDescription = null,
                                tint = if (state.isCalibrated) MotorsportGreen else MotorsportAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Calibrate ตอนจอดนิ่ง",
                                color = MotorsportTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    unit: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MotorsportCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = MotorsportTextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
            Text(
                text = unit,
                color = MotorsportTextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DynamicsSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = MotorsportTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MotorsportBorder
            )
        )
    }
}

@Composable
private fun TopStatusRow(
    state: DriveState,
    onRequestLocationPermission: () -> Unit
) {
    val route = state.audioRoute
    val routeIcon = when (route.type) {
        AudioRouteType.BLUETOOTH_A2DP -> Icons.Default.BluetoothAudio
        AudioRouteType.WIRED_AUX -> Icons.Default.Cable
        AudioRouteType.USB_AUDIO -> Icons.Default.Usb
        AudioRouteType.SPEAKER -> Icons.Default.Speaker
    }
    val routeColor = if (route.isLowLatency) MotorsportCyan else MotorsportAmber

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            color = MotorsportSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, routeColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(routeIcon, contentDescription = null, tint = routeColor, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = route.labelThai,
                        color = MotorsportTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = route.latencyBadge,
                        color = routeColor,
                        fontSize = 10.sp
                    )
                }
            }
        }

        val gpsColor = when {
            state.isGpsLocked -> MotorsportGreen
            state.hasLocationPermission -> MotorsportAmber
            else -> MotorsportRed
        }
        Surface(
            color = MotorsportSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, gpsColor.copy(alpha = 0.5f)),
            modifier = Modifier.clickable {
                if (!state.hasLocationPermission) onRequestLocationPermission()
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (state.isGpsLocked) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                    contentDescription = null,
                    tint = gpsColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = when {
                        state.isGpsLocked -> "GPS"
                        state.hasLocationPermission -> "หา GPS"
                        else -> "เปิด GPS"
                    },
                    color = gpsColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DriveModeCard(
    state: DriveState,
    accent: Color,
    onSetDriveMode: (DriveMode) -> Unit,
    onCalibrate: () -> Unit,
    onShiftUp: () -> Unit,
    onShiftDown: () -> Unit,
    onManualPedals: (gas: Float, brake: Float) -> Unit
) {
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MotorsportSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MotorsportBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DriveMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.driveMode == mode,
                        onClick = { onSetDriveMode(mode) },
                        label = {
                            Text(
                                text = if (mode == DriveMode.AUTO_SENSOR) "Auto Sensor" else "คันเร่งจำลอง",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent
                        )
                    )
                }
            }

            if (state.driveMode == DriveMode.AUTO_SENSOR) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onCalibrate,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (state.isCalibrated) MotorsportGreen else MotorsportAmber)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            tint = if (state.isCalibrated) MotorsportGreen else MotorsportAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isCalibrated) "Calibrate แล้ว (กดตั้งใหม่ได้)" else "Calibrate ตอนจอดนิ่ง",
                            color = MotorsportTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = "วางมือถือบนแท่นจับในรถแล้วกด Calibrate 1 ครั้ง ระบบจะจับแรง G ร่วมกับ GPS ทันที",
                    color = MotorsportTextMuted,
                    fontSize = 11.sp
                )
            } else {
                // Manual Demo Pedals (press & hold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.36f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (brakePressed) MotorsportRed else MotorsportCard)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        brakePressed = true
                                        onManualPedals(if (gasPressed) 1f else 0f, 1f)
                                        tryAwaitRelease()
                                        brakePressed = false
                                        onManualPedals(if (gasPressed) 1f else 0f, 0f)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "เบรก",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.64f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (gasPressed) accent else MotorsportCard)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        gasPressed = true
                                        onManualPedals(1f, if (brakePressed) 1f else 0f)
                                        tryAwaitRelease()
                                        gasPressed = false
                                        onManualPedals(0f, if (brakePressed) 1f else 0f)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "กดค้างเพื่อเหยียบคันเร่ง",
                            color = if (gasPressed) MotorsportBg else MotorsportTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Shift paddles shown in Manual Pedal mode OR M/T transmission mode
            if (state.driveMode == DriveMode.MANUAL_PEDAL || state.transmissionMode == TransmissionMode.MANUAL_MT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onShiftDown,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MotorsportAmber.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "เกียร์ลง (-)",
                            color = MotorsportTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    OutlinedButton(
                        onClick = onShiftUp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "เกียร์ขึ้น (+)",
                            color = MotorsportTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: EngineProfile,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(profile.accentHex)
    Card(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accent.copy(alpha = 0.16f) else MotorsportSurface
        ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MotorsportBorder
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = profile.displayName,
                    color = MotorsportTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(0.5.dp, accent.copy(alpha = 0.5f))
            ) {
                Text(
                    text = profile.engineTag,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            CarMiniThumbnail(
                bodyStyle = profile.toBodyStyle(),
                accentColor = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = profile.subtitleThai,
                color = MotorsportTextMuted,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Redline ${profile.redlineRpm.roundToInt()} RPM",
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun FxSwitch(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = MotorsportTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.width(6.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MotorsportBg,
                checkedTrackColor = accent,
                uncheckedTrackColor = MotorsportCard
            )
        )
    }
}
