package com.carenginesynth.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency AudioTrack driver that plays synthesized engine audio over
 * AUX, USB Audio, Bluetooth A2DP, and Android Auto.
 *
 * Intentionally does NOT request exclusive audio focus so engine sound can
 * layer smoothly on top of Spotify / YouTube Music / navigation prompts.
 */
class EngineAudioPlayer(
    val synthesizer: EngineDspSynthesizer = EngineDspSynthesizer(SAMPLE_RATE.toFloat())
) {
    private val isPlaying = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (isPlaying.getAndSet(true)) return

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        ).coerceAtLeast(FRAME_SIZE * Float.SIZE_BYTES * 2)

        val bufferBytes = maxOf(minBufBytes, FRAME_SIZE * Float.SIZE_BYTES * 3)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        audioTrack = track
        synthesizer.engineRunning = true
        track.play()

        renderThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val pcm = FloatArray(FRAME_SIZE)
            while (isPlaying.get()) {
                synthesizer.render(pcm)
                val written = track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    break
                }
            }
        }, "EngineAudioRenderThread").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        synthesizer.engineRunning = false
        if (!isPlaying.getAndSet(false)) return

        renderThread?.let { t ->
            try {
                t.join(400)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        renderThread = null

        audioTrack?.let { track ->
            try {
                track.pause()
                track.flush()
                track.stop()
            } catch (_: IllegalStateException) {
                // Track already stopped
            } finally {
                track.release()
            }
        }
        audioTrack = null
    }

    companion object {
        const val SAMPLE_RATE = 44100
        const val FRAME_SIZE = 512 // ~11.6 ms per render chunk
    }
}
