package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffectsPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 44100

    fun playSonarPing(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            playTone(durationMs = 440) { progress ->
                val t = progress * 0.44
                val f1 = 880.0 + (1320.0 - 880.0) * (progress / 0.36).coerceAtMost(1.0)
                val f2 = 587.33 + (880.0 - 587.33) * (progress / 0.40).coerceAtMost(1.0)
                val env = (progress / 0.05).coerceAtMost(1.0) * exp(-5.2 * progress)
                val wave = 0.55 * sin(2.0 * PI * f1 * t) + 0.35 * triangleWave(f2 * t)
                (wave * env * 0.32 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
    }

    fun playMessageChime(enabled: Boolean, isIncoming: Boolean) {
        if (!enabled) return
        scope.launch {
            val startFreq = if (isIncoming) 659.25 else 523.25
            val endFreq = if (isIncoming) 783.99 else 659.25
            playTone(durationMs = 200) { progress ->
                val t = progress * 0.20
                val freq = startFreq + (endFreq - startFreq) * (progress / 0.55).coerceAtMost(1.0)
                val env = (progress / 0.08).coerceAtMost(1.0) * exp(-6.0 * progress)
                val wave = sin(2.0 * PI * freq * t)
                (wave * env * 0.24 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
    }

    private fun triangleWave(cycles: Double): Double {
        val frac = cycles - kotlin.math.floor(cycles)
        return 4.0 * kotlin.math.abs(frac - 0.5) - 1.0
    }

    private fun playTone(durationMs: Int, sampleGenerator: (progress: Double) -> Short) {
        val numSamples = (sampleRate * durationMs) / 1000
        if (numSamples <= 0) return
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            buffer[i] = sampleGenerator(i.toDouble() / numSamples)
        }

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
        } catch (_: Throwable) {
            // Audio playback is optional; ignore if device audio is unavailable (e.g., Robolectric JVM)
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
