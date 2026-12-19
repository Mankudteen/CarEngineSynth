package com.carenginesynth.app.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AudioRouteType {
    USB_AUDIO,
    WIRED_AUX,
    BLUETOOTH_A2DP,
    SPEAKER
}

data class AudioRouteInfo(
    val type: AudioRouteType = AudioRouteType.SPEAKER,
    val labelThai: String = "ลำโพงมือถือ",
    val deviceName: String = "",
    val latencyBadge: String = "ดีเลย์ต่ำ (~20–40 ms)",
    val isLowLatency: Boolean = true
)

class AudioOutputMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _routeFlow = MutableStateFlow(detectActiveRoute())
    val routeFlow: StateFlow<AudioRouteInfo> = _routeFlow.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _routeFlow.value = detectActiveRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _routeFlow.value = detectActiveRoute()
        }
    }

    fun start() {
        _routeFlow.value = detectActiveRoute()
        audioManager.registerAudioDeviceCallback(callback, mainHandler)
    }

    fun stop() {
        try {
            audioManager.unregisterAudioDeviceCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
    }

    fun detectActiveRoute(): AudioRouteInfo {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val usb = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usb != null) {
            return AudioRouteInfo(
                type = AudioRouteType.USB_AUDIO,
                labelThai = "USB Audio / Android Auto",
                deviceName = usb.productName?.toString().orEmpty(),
                latencyBadge = "ไวมาก (< 30 ms)",
                isLowLatency = true
            )
        }

        val wired = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                it.type == AudioDeviceInfo.TYPE_AUX_LINE
        }
        if (wired != null) {
            return AudioRouteInfo(
                type = AudioRouteType.WIRED_AUX,
                labelThai = "สาย AUX / Line-Out",
                deviceName = wired.productName?.toString().orEmpty(),
                latencyBadge = "ไวมาก (< 30 ms)",
                isLowLatency = true
            )
        }

        val bt = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        if (bt != null) {
            return AudioRouteInfo(
                type = AudioRouteType.BLUETOOTH_A2DP,
                labelThai = "Bluetooth",
                deviceName = bt.productName?.toString().orEmpty(),
                latencyBadge = "ดีเลย์ ~150–250 ms",
                isLowLatency = false
            )
        }

        return AudioRouteInfo(
            type = AudioRouteType.SPEAKER,
            labelThai = "ลำโพงมือถือ",
            deviceName = "",
            latencyBadge = "โหมดทดสอบ (~25 ms)",
            isLowLatency = true
        )
    }
}
