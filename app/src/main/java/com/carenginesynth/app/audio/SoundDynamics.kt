package com.carenginesynth.app.audio

/**
 * Per-car customizable sound dynamics controls.
 *
 * - [subBass]: 0.0f..1.5f (default ~1.1f for deep aggressive low-end growl)
 * - [aggression]: 0.0f..1.0f (asymmetric exhaust saturation & raw rasp)
 * - [tone]: 0.0f..1.0f (exhaust filter brightness; 0 = deep/dark, 1 = bright/raw)
 * - [turboLevel]: 0.0f..1.0f (turbo spool + BOV or supercharger whine)
 * - [popsLevel]: 0.0f..1.0f (overrun crackle & shift-cut bangs)
 */
data class SoundDynamics(
    val subBass: Float = 1.10f,
    val aggression: Float = 0.72f,
    val tone: Float = 0.55f,
    val turboLevel: Float = 0.50f,
    val popsLevel: Float = 0.65f
) {
    fun clamped(): SoundDynamics = copy(
        subBass = subBass.coerceIn(0f, 1.5f),
        aggression = aggression.coerceIn(0f, 1f),
        tone = tone.coerceIn(0f, 1f),
        turboLevel = turboLevel.coerceIn(0f, 1f),
        popsLevel = popsLevel.coerceIn(0f, 1f)
    )
}

enum class SpeakerPreset(val labelThai: String) {
    STOCK_CAR("ลำโพงเดิมรถ"),
    SUBWOOFER("มีซับวูฟเฟอร์"),
    AUX_STUDIO("AUX / หูฟัง")
}

/**
 * Cabin & playback environment acoustic factors.
 *
 * - [speakerPreset]: Tailors sub-bass roll-off & punch for stock door speakers vs subwoofer vs AUX
 * - [speedVolumeComp]: 0.0f..1.0f auto-compensates cabin road/wind noise as speed rises
 * - [cabinWarmth]: 0.0f..1.0f low-mid body resonance inside the car cabin
 * - [revResponseSpeed]: 0.05f..1.0f RPM smoothing responsiveness in the DSP
 */
data class AcousticFactors(
    val speakerPreset: SpeakerPreset = SpeakerPreset.STOCK_CAR,
    val speedVolumeComp: Float = 0.35f,
    val cabinWarmth: Float = 0.50f,
    val revResponseSpeed: Float = 0.60f
) {
    fun clamped(): AcousticFactors = copy(
        speedVolumeComp = speedVolumeComp.coerceIn(0f, 1f),
        cabinWarmth = cabinWarmth.coerceIn(0f, 1f),
        revResponseSpeed = revResponseSpeed.coerceIn(0.05f, 1f)
    )
}
