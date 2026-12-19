package com.carenginesynth.app.audio

import com.carenginesynth.app.telemetry.TransmissionMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Lock-free, allocation-free procedural engine audio synthesizer.
 * Features:
 * - Dedicated deep sub-bass stage (0.25x & 0.5x sub-harmonics + resonant low-shelf boost)
 * - Asymmetric aggressive exhaust waveshaper driven by SoundDynamics.aggression
 * - Tone brightness filter, turbo spool/BOV + supercharger whine, overrun pops & DSG bark
 * - Cabin & playback AcousticFactors (SpeakerPreset, speedVolumeComp, cabinWarmth, revResponseSpeed)
 * Designed to run inside a dedicated low-latency AudioTrack thread.
 */
class EngineDspSynthesizer(
    private val sampleRate: Float = 44100f
) {
    private val twoPi = (2.0 * PI).toFloat()
    private val invSampleRate = 1f / sampleRate

    // Shared volatile control targets written from telemetry thread
    @Volatile var profile: EngineProfile = EngineProfile.SHELBY_GT500
    @Volatile var dynamics: SoundDynamics = EngineProfile.SHELBY_GT500.defaultDynamics
    @Volatile var acousticFactors: AcousticFactors = AcousticFactors()
    @Volatile var transmissionMode: TransmissionMode = TransmissionMode.AUTO_AT
    @Volatile var targetRpm: Float = EngineProfile.SHELBY_GT500.idleRpm
    @Volatile var targetThrottle: Float = 0f
    @Volatile var currentSpeedKmh: Float = 0f
    @Volatile var masterVolume: Float = 0.78f
    @Volatile var turboEnabled: Boolean = true
    @Volatile var popsEnabled: Boolean = true
    @Volatile var shiftCutActive: Boolean = false
    @Volatile var engineRunning: Boolean = false

    // Lock-free acoustic event counters (incremented by telemetry/UI thread, read by audio thread)
    @Volatile private var dsgBarkReqCount: Int = 0
    @Volatile private var mtPopReqCount: Int = 0
    @Volatile private var revBlipReqCount: Int = 0
    @Volatile private var revBlipStrongFlag: Boolean = false

    private var lastDsgBarkSeen: Int = 0
    private var lastMtPopSeen: Int = 0
    private var lastRevBlipSeen: Int = 0

    // Smoothed internal DSP state (audio thread only)
    private var currentRpm = EngineProfile.SHELBY_GT500.idleRpm
    private var currentThrottle = 0f
    private var prevThrottle = 0f
    private var engineEnvelope = 0f

    // Smoothed SoundDynamics & AcousticFactors parameters
    private var curSubBass = EngineProfile.SHELBY_GT500.defaultDynamics.subBass
    private var curAggression = EngineProfile.SHELBY_GT500.defaultDynamics.aggression
    private var curTone = EngineProfile.SHELBY_GT500.defaultDynamics.tone
    private var curTurboLevel = EngineProfile.SHELBY_GT500.defaultDynamics.turboLevel
    private var curPopsLevel = EngineProfile.SHELBY_GT500.defaultDynamics.popsLevel
    private var curSpeedComp = 0.35f
    private var curCabinWarmth = 0.50f
    private var curRevSpeed = 0.60f
    private var smoothedSpeedKmh = 0f

    // Oscillator phase accumulators [0, 1)
    private var phaseFund = 0f
    private var phaseSub = 0f
    private var phaseSub2 = 0f
    private var phaseH2 = 0f
    private var phaseH3 = 0f
    private var phaseH4 = 0f
    private var phaseRumble = 0f
    private var phaseTurbo = 0f
    private var phaseSc2 = 0f

    // Filter states
    private var lpState1 = 0f
    private var lpState2 = 0f
    private var bassLp1 = 0f
    private var bassLp2 = 0f
    private var subProtectHpPrevIn = 0f
    private var subProtectHpPrevOut = 0f
    private var warmthLpState = 0f
    private var warmthHpState = 0f
    private var noiseLp = 0f
    private var bovHpPrevIn = 0f
    private var bovHpPrevOut = 0f
    private var dcPrevIn = 0f
    private var dcPrevOut = 0f

    // Turbo & Blow-Off Valve (BOV)
    private var boostState = 0f
    private var bovEnvelope = 0f
    private var bovFlutterPhase = 0f

    // Pops, Bangs & DSG Exhaust Bark
    private var popEnvelope = 0f
    private var popCooldownSamples = 0
    private var popResState = 0f
    private var dsgBarkEnvelope = 0f

    // Fast deterministic noise PRNG (avoids contention/allocations)
    private var rngSeed = 0x12345678

    fun render(buffer: FloatArray) {
        val p = profile
        val dyn = dynamics
        val ac = acousticFactors
        val txMode = transmissionMode
        val vol = masterVolume.coerceIn(0f, 1f)
        val runningTarget = if (engineRunning) 1f else 0f
        val rpmCeiling = max(p.maxRpm, 12500f)
        val rpmTarget = targetRpm.coerceIn(250f, rpmCeiling)
        val thrTarget = if (shiftCutActive) 0f else targetThrottle.coerceIn(0f, 1f)
        val speedTarget = currentSpeedKmh.coerceIn(0f, 280f)

        val dynSubTarget = dyn.subBass.coerceIn(0f, 1.5f)
        val dynAggrTarget = dyn.aggression.coerceIn(0f, 1f)
        val dynToneTarget = dyn.tone.coerceIn(0f, 1f)
        val dynTurboTarget = if (turboEnabled) dyn.turboLevel.coerceIn(0f, 1f) else 0f
        val dynPopsTarget = if (popsEnabled) dyn.popsLevel.coerceIn(0f, 1f) else 0f

        val speedCompTarget = ac.speedVolumeComp.coerceIn(0f, 1f)
        val warmthTarget = ac.cabinWarmth.coerceIn(0f, 1f)
        val revSpeedTarget = ac.revResponseSpeed.coerceIn(0.05f, 1f)
        val speakerPreset = ac.speakerPreset

        // Consume lock-free acoustic event triggers once per buffer
        val dsgReq = dsgBarkReqCount
        if (dsgReq != lastDsgBarkSeen) {
            lastDsgBarkSeen = dsgReq
            if (!p.isFuturistic) {
                dsgBarkEnvelope = max(dsgBarkEnvelope, 0.72f + 0.28f * dynPopsTarget)
            }
        }

        val mtReq = mtPopReqCount
        if (mtReq != lastMtPopSeen) {
            lastMtPopSeen = mtReq
            if (!p.isFuturistic) {
                if (dynTurboTarget > 0.08f && !p.isSupercharged) {
                    bovEnvelope = max(bovEnvelope, (0.45f + boostState * 0.55f).coerceIn(0f, 1f))
                }
                if (dynPopsTarget > 0.05f) {
                    popEnvelope = max(popEnvelope, (0.75f + 0.25f * dynAggrTarget) * dynPopsTarget)
                    popCooldownSamples = (sampleRate * 0.09f).toInt()
                }
            }
        }

        val blipReq = revBlipReqCount
        if (blipReq != lastRevBlipSeen) {
            lastRevBlipSeen = blipReq
            val strong = revBlipStrongFlag
            if (!p.isFuturistic) {
                if (dynTurboTarget > 0.1f && !p.isSupercharged) {
                    bovEnvelope = max(bovEnvelope, if (strong) 0.42f else 0.20f)
                }
                if (strong && dynPopsTarget > 0.1f) {
                    popEnvelope = max(popEnvelope, 0.58f * dynPopsTarget)
                }
            }
        }

        val twoPiOverSr = twoPi * invSampleRate
        val cutoffBase = p.filterBaseHz
        val cutoffRpm = p.filterRpmFactor
        val cutoffLoad = p.filterLoadGain
        val maxCutoff = sampleRate * 0.42f

        // Speaker preset tuning:
        // STOCK_CAR: protective ~38Hz HP on sub path + punchy ~108Hz low-shelf
        // SUBWOOFER: deep ~78Hz low-shelf + extra sub headroom, no 38Hz roll-off
        // AUX_STUDIO: balanced ~95Hz flat response
        val bassCutoffHz = when (speakerPreset) {
            SpeakerPreset.STOCK_CAR -> 108f
            SpeakerPreset.SUBWOOFER -> 78f
            SpeakerPreset.AUX_STUDIO -> 95f
        }
        val bassFc = (1f - exp(-bassCutoffHz * twoPiOverSr)).coerceIn(0.004f, 0.14f)
        val subProtectHpAlpha = exp(-38f * twoPiOverSr).coerceIn(0.95f, 0.999f)
        val warmthLpFc = (1f - exp(-260f * twoPiOverSr)).coerceIn(0.01f, 0.15f)
        val warmthHpFc = (1f - exp(-120f * twoPiOverSr)).coerceIn(0.005f, 0.10f)

        val size = buffer.size
        for (i in 0 until size) {
            // Smooth parameters to avoid zipper noise
            engineEnvelope += (runningTarget - engineEnvelope) * 0.0025f
            curRevSpeed += (revSpeedTarget - curRevSpeed) * 0.002f
            val rpmAlpha = 0.0007f + curRevSpeed * 0.0030f
            currentRpm += (rpmTarget - currentRpm) * rpmAlpha
            currentThrottle += (thrTarget - currentThrottle) * 0.0045f
            smoothedSpeedKmh += (speedTarget - smoothedSpeedKmh) * 0.0005f

            curSubBass += (dynSubTarget - curSubBass) * 0.002f
            curAggression += (dynAggrTarget - curAggression) * 0.002f
            curTone += (dynToneTarget - curTone) * 0.002f
            curTurboLevel += (dynTurboTarget - curTurboLevel) * 0.002f
            curPopsLevel += (dynPopsTarget - curPopsLevel) * 0.002f
            curSpeedComp += (speedCompTarget - curSpeedComp) * 0.002f
            curCabinWarmth += (warmthTarget - curCabinWarmth) * 0.002f

            if (engineEnvelope < 0.0005f) {
                buffer[i] = 0f
                continue
            }

            val rpmNorm = ((currentRpm - p.idleRpm) / max(1f, p.redlineRpm - p.idleRpm)).coerceIn(0f, 1.2f)

            // Detect sharp throttle lift-off for Blow-Off Valve (BOV) on turbocharged engines
            val throttleDelta = prevThrottle - currentThrottle
            if (!p.isSupercharged && curTurboLevel > 0.08f && throttleDelta > 0.00075f && boostState > 0.30f) {
                if (bovEnvelope < 0.35f) {
                    bovEnvelope = (boostState * 0.92f).coerceIn(0f, 1f)
                }
            }
            prevThrottle = currentThrottle

            // Update boost / supercharger pressure state
            val boostTarget = if (curTurboLevel > 0.01f && !p.isFuturistic) {
                if (p.isSupercharged) {
                    (rpmNorm * 0.55f + currentThrottle * (0.35f + 0.65f * rpmNorm)).coerceIn(0f, 1f)
                } else {
                    (currentThrottle * rpmNorm * 1.15f).coerceIn(0f, 1f)
                }
            } else {
                0f
            }
            val boostRate = if (p.isSupercharged) {
                0.0018f
            } else if (boostTarget > boostState) {
                0.00018f
            } else {
                0.00055f
            }
            boostState += (boostTarget - boostState) * boostRate

            // Base firing frequency
            val rpmPerSec = currentRpm / 60f
            val baseFreq = max(18f, rpmPerSec * p.firingOrdersPerRev)
            val subFreq = max(28f, baseFreq * 0.5f)
            val sub2Floor = if (speakerPreset == SpeakerPreset.SUBWOOFER) 24f else 32f
            val sub2Freq = max(sub2Floor, baseFreq * 0.25f)

            // Advance oscillator phases
            phaseFund = wrapPhase(phaseFund + baseFreq * invSampleRate)
            phaseSub = wrapPhase(phaseSub + subFreq * invSampleRate)
            phaseSub2 = wrapPhase(phaseSub2 + sub2Freq * invSampleRate)
            phaseH2 = wrapPhase(phaseH2 + baseFreq * (if (p.isFuturistic) 1.5f else 2.0f) * invSampleRate)
            phaseH3 = wrapPhase(phaseH3 + baseFreq * (if (p.isFuturistic) 2.5f else 3.0f) * invSampleRate)
            phaseH4 = wrapPhase(phaseH4 + baseFreq * 4.0f * invSampleRate)
            phaseRumble = wrapPhase(phaseRumble + baseFreq * p.rumbleRatio * invSampleRate)

            // Raw white noise [-1, 1]
            val white = nextNoise()
            noiseLp += (white - noiseLp) * 0.16f

            // Dedicated 0.25x & 0.5x sub-harmonic chesty bass generator
            val sub2Wave = sin(phaseSub2 * twoPi) * 0.82f + tri(phaseSub2) * 0.18f
            val sub1Wave = sin(phaseSub * twoPi) * 0.68f + saw(phaseSub) * 0.32f
            val deepSubLayer = (sub2Wave * p.subOctaveGain + sub1Wave * p.subGain * 0.65f) * curSubBass

            val engineSample: Float
            if (p.isFuturistic) {
                val sSub = sin(phaseSub * twoPi)
                val s1 = sin(phaseFund * twoPi)
                val s2 = sin(phaseH2 * twoPi)
                val s3 = sin(phaseH3 * twoPi)
                val s4 = sin(phaseH4 * twoPi)
                val shimmer = 0.7f + 0.3f * sin(phaseRumble * twoPi * 0.5f)
                val load = 0.4f + 0.6f * currentThrottle
                val rawEv = (
                    deepSubLayer * 0.42f +
                        sSub * p.subGain +
                        s1 * p.fundamentalGain +
                        s2 * p.harmonic2Gain * load +
                        s3 * p.harmonic3Gain * shimmer * load +
                        s4 * p.harmonic4Gain * currentThrottle +
                        noiseLp * p.raspNoiseGain * (0.25f + 0.75f * currentThrottle)
                    ) * 0.38f
                val evDrive = 1.0f + curAggression * 1.15f
                engineSample = tanh(rawEv * evDrive) * 0.72f
            } else {
                val wSub = sub1Wave
                val w1 = sin(phaseFund * twoPi) * 0.52f + saw(phaseFund) * 0.48f
                val w2 = sin(phaseH2 * twoPi) * 0.58f + saw(phaseH2) * 0.42f
                val w3 = sin(phaseH3 * twoPi)
                val w4 = sin(phaseH4 * twoPi)

                val rumbleMod = if (p.rumbleDepth > 0f) {
                    val m = 0.5f + 0.5f * sin(phaseRumble * twoPi)
                    val lopeScale = (1.15f - (currentRpm / p.redlineRpm) * 0.45f).coerceIn(0.45f, 1.05f)
                    1f - p.rumbleDepth * lopeScale * (1f - m * m)
                } else {
                    1f
                }

                val cylinderStack = (
                    wSub * p.subGain * (0.65f + 0.55f * curSubBass) +
                        sub2Wave * p.subOctaveGain * curSubBass * 0.85f +
                        w1 * p.fundamentalGain +
                        w2 * p.harmonic2Gain * (0.55f + 0.45f * currentThrottle) +
                        w3 * p.harmonic3Gain * (0.40f + 0.60f * currentThrottle) +
                        w4 * p.harmonic4Gain * currentThrottle
                    ) * rumbleMod

                val rasp = (white * 0.45f + noiseLp * 0.55f) *
                    p.raspNoiseGain * (0.55f + 0.85f * curAggression) * (0.25f + 0.95f * currentThrottle)

                val drive = (p.driveBase + p.driveLoadGain * currentThrottle) * (0.65f + curAggression * 0.95f)
                val asymBias = (0.14f + 0.16f * currentThrottle) * curAggression
                val preClip = cylinderStack + rasp
                val shaped = tanh((preClip + asymBias) * drive) - tanh(asymBias * drive)
                engineSample = shaped * 0.56f
            }

            // Dynamic 2-pole lowpass filter opening with RPM + throttle + Tone control
            val toneMult = 0.45f + curTone * 1.15f
            val cutoffHz = min(
                maxCutoff,
                (cutoffBase + currentRpm * cutoffRpm + currentThrottle * cutoffLoad) * toneMult
            )
            val fc = (1f - exp(-cutoffHz * twoPiOverSr)).coerceIn(0.01f, 0.92f)
            lpState1 += (engineSample - lpState1) * fc
            lpState2 += (lpState1 - lpState2) * fc

            val dryMix = if (p.isFuturistic) {
                0.28f + curTone * 0.22f
            } else {
                0.08f + curTone * 0.20f
            }
            var out = lpState2 * (1f - dryMix) + engineSample * dryMix

            // Dedicated Low-Shelf Resonant Sub-Bass Boost Stage + SpeakerPreset shaping
            val bassIn = (engineSample * 0.65f + deepSubLayer * 0.55f) - bassLp2 * (0.28f * curSubBass.coerceAtMost(1.2f))
            bassLp1 += (bassIn - bassLp1) * bassFc
            bassLp2 += (bassLp1 - bassLp2) * bassFc

            val subBranch = if (speakerPreset == SpeakerPreset.STOCK_CAR) {
                // Protective ~38Hz high-pass keeps stock door speakers clean while boosting 60-115Hz punch
                val hp = subProtectHpAlpha * (subProtectHpPrevOut + bassLp2 - subProtectHpPrevIn)
                subProtectHpPrevIn = bassLp2
                subProtectHpPrevOut = hp
                hp
            } else {
                subProtectHpPrevIn = bassLp2
                subProtectHpPrevOut = bassLp2
                bassLp2
            }

            val presetSubMult = when (speakerPreset) {
                SpeakerPreset.STOCK_CAR -> 1.05f
                SpeakerPreset.SUBWOOFER -> 1.28f
                SpeakerPreset.AUX_STUDIO -> 0.90f
            }
            val subBoostGain = curSubBass * presetSubMult * (0.50f + 0.30f * currentThrottle)
            out += tanh(subBranch * 1.45f) * subBoostGain

            // Cabin Warmth (120–260 Hz low-mid body resonance)
            warmthLpState += (out - warmthLpState) * warmthLpFc
            warmthHpState += (warmthLpState - warmthHpState) * warmthHpFc
            val cabinBody = warmthLpState - warmthHpState
            out += cabinBody * (curCabinWarmth * 0.42f)

            // Forced Induction: Supercharger Whine OR Turbo Spool Whistle
            if (curTurboLevel > 0.01f && !p.isFuturistic && boostState > 0.02f) {
                if (p.isSupercharged) {
                    val scFreq = 880f + rpmNorm.coerceAtMost(1f) * 3900f
                    phaseTurbo = wrapPhase(phaseTurbo + scFreq * invSampleRate)
                    phaseSc2 = wrapPhase(phaseSc2 + scFreq * 1.5f * invSampleRate)
                    val whine = sin(phaseTurbo * twoPi) * 0.72f + sin(phaseSc2 * twoPi) * 0.28f
                    val scLoad = (0.22f + 0.78f * currentThrottle) * boostState
                    out += whine * scLoad * curTurboLevel * 0.14f
                } else {
                    val turboFreq = 1200f + boostState * 4400f
                    phaseTurbo = wrapPhase(phaseTurbo + turboFreq * invSampleRate)
                    val whistle = sin(phaseTurbo * twoPi)
                    out += whistle * boostState * boostState * curTurboLevel * 0.13f
                }
            }

            // Blow-Off Valve (BOV) compressor flutter / hiss
            if (bovEnvelope > 0.001f) {
                bovFlutterPhase = wrapPhase(bovFlutterPhase + 18.5f * invSampleRate)
                val flutter = 0.55f + 0.45f * sin(bovFlutterPhase * twoPi)
                val hp = 0.88f * (bovHpPrevOut + white - bovHpPrevIn)
                bovHpPrevIn = white
                bovHpPrevOut = hp
                val bovGain = max(0.35f, curTurboLevel)
                out += hp * bovEnvelope * flutter * 0.26f * bovGain
                bovEnvelope *= 0.99980f
            }

            // DSG / DCT quick exhaust bark on A/T upshifts
            if (dsgBarkEnvelope > 0.001f) {
                val barkPulse = (sin(phaseSub * twoPi) * 0.65f + noiseLp * 0.35f) * dsgBarkEnvelope
                out += tanh(barkPulse * 2.8f) * (0.28f + 0.18f * curAggression)
                dsgBarkEnvelope *= 0.9986f
            }

            // Pops & Bangs (overrun crackle when off-throttle above ~2500 RPM)
            if (curPopsLevel > 0.01f && !p.isFuturistic) {
                val isOverrun = currentThrottle < 0.08f && currentRpm > 2500f
                if (popCooldownSamples > 0) {
                    popCooldownSamples--
                } else if (isOverrun) {
                    val chance = ((currentRpm - 2400f) / p.redlineRpm).coerceIn(0f, 1f) * (0.0011f + 0.0009f * curPopsLevel)
                    if (nextUnit() < chance) {
                        popEnvelope = (0.55f + nextUnit() * 0.45f) * curPopsLevel
                        popCooldownSamples = (sampleRate * (0.045f + nextUnit() * 0.15f)).toInt()
                    }
                }
                if (shiftCutActive && txMode == TransmissionMode.MANUAL_MT && nextUnit() < 0.0024f && popCooldownSamples <= 0) {
                    popEnvelope = 0.95f * curPopsLevel
                    popCooldownSamples = (sampleRate * 0.11f).toInt()
                }
            }

            if (popEnvelope > 0.001f) {
                val crackle = (white * 0.65f + sin(phaseSub * twoPi) * 0.35f) * popEnvelope
                popResState += (crackle - popResState) * 0.22f
                out += tanh(popResState * 3.2f) * 0.44f
                popEnvelope *= 0.9989f
            }

            // DC blocker to protect speakers/subwoofers from asymmetric waveshaper offset
            val dcOut = out - dcPrevIn + 0.995f * dcPrevOut
            dcPrevIn = out
            dcPrevOut = dcOut

            // Speed-sensitive cabin noise volume compensation + final soft limiter
            val speedNorm = (smoothedSpeedKmh / 160f).coerceIn(0f, 1f)
            val speedGain = 1f + speedNorm * curSpeedComp * 0.45f
            val loadPresence = 0.56f + 0.44f * currentThrottle
            val finalSample = tanh(dcOut * 1.18f * speedGain) * vol * engineEnvelope * loadPresence * 0.88f
            buffer[i] = finalSample
        }
    }

    private fun wrapPhase(p: Float): Float {
        var v = p
        if (v >= 1f) v -= 1f
        if (v < 0f) v += 1f
        return v
    }

    private fun saw(phase: Float): Float = phase * 2f - 1f

    private fun tri(phase: Float): Float = 1f - 4f * abs(phase - 0.5f)

    private fun nextInt(): Int {
        var x = rngSeed
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rngSeed = x
        return x
    }

    private fun nextUnit(): Float = (nextInt() and 0x7FFFFFFF).toFloat() / Int.MAX_VALUE.toFloat()

    private fun nextNoise(): Float = nextUnit() * 2f - 1f

    fun triggerDsgBark() {
        dsgBarkReqCount++
    }

    fun triggerMtShiftPop() {
        mtPopReqCount++
    }

    fun triggerRevBlip(strong: Boolean = false) {
        revBlipStrongFlag = strong
        revBlipReqCount++
    }

    fun resetPopState() {
        popEnvelope = 0f
        popCooldownSamples = 0
        dsgBarkEnvelope = 0f
    }
}
