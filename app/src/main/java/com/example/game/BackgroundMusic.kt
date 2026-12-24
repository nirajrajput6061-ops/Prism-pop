package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Original procedural ambient crystal music-box soundtrack synthesized natively once into a
 * seamless looping PCM buffer (~680 KB RAM) with hardware-assisted AudioTrack looping.
 * Uses a dreamy Cmaj9 -> Am9 -> Fmaj7 -> G6 progression with soft velvet pad & bell shimmer.
 * Zero external assets, zero copyright issues, near-zero runtime CPU usage.
 */
class BackgroundMusic {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var track: AudioTrack? = null

    @Volatile
    private var pcmBuffer: ShortArray? = null

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                pausePlayback()
            } else if (shouldBePlaying) {
                resumePlayback()
            }
        }

    @Volatile
    private var shouldBePlaying: Boolean = false

    @Volatile
    private var released: Boolean = false

    fun start() {
        shouldBePlaying = true
        if (!enabled || released) return
        scope.launch {
            ensureTrackAndPlay()
        }
    }

    fun onAppForeground() {
        shouldBePlaying = true
        if (enabled && !released) {
            scope.launch { ensureTrackAndPlay() }
        }
    }

    fun onAppBackground() {
        shouldBePlaying = false
        pausePlayback()
    }

    private fun pausePlayback() {
        runCatching {
            track?.let { active ->
                if (active.state == AudioTrack.STATE_INITIALIZED &&
                    active.playState == AudioTrack.PLAYSTATE_PLAYING
                ) {
                    active.pause()
                }
            }
        }
    }

    private fun resumePlayback() {
        if (released) return
        scope.launch { ensureTrackAndPlay() }
    }

    @Synchronized
    private fun ensureTrackAndPlay() {
        if (released || !enabled || !shouldBePlaying) return
        runCatching {
            var active = track
            if (active == null || active.state != AudioTrack.STATE_INITIALIZED) {
                val samples = pcmBuffer ?: synthesizeLoop().also { pcmBuffer = it }
                val bytes = samples.size * 2
                active = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                if (active.state != AudioTrack.STATE_INITIALIZED) {
                    active.release()
                    return
                }
                active.write(samples, 0, samples.size)
                active.setLoopPoints(0, samples.size, -1)
                active.setVolume(0.32f)
                track = active
            }
            if (active.playState != AudioTrack.PLAYSTATE_PLAYING && enabled && shouldBePlaying) {
                active.play()
            }
        }
    }

    private fun synthesizeLoop(): ShortArray {
        // 8 bars at ~2s per chord = 16.0 seconds seamless ambient loop
        val durationSec = 16.0
        val total = (sampleRate * durationSec).toInt()
        val mix = FloatArray(total)

        // Warm harmonic chord progression: Cmaj9 -> Am9 -> Fmaj7 -> G6 -> Cmaj9 -> Em7 -> Fmaj7 -> G6add9
        val chords = arrayOf(
            doubleArrayOf(130.81, 196.00, 246.94, 293.66), // Cmaj9
            doubleArrayOf(110.00, 164.81, 246.94, 261.63), // Am9
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(196.00, 246.94, 293.66, 329.63), // G6
            doubleArrayOf(130.81, 196.00, 246.94, 329.63), // Cmaj7
            doubleArrayOf(164.81, 196.00, 246.94, 293.66), // Em7
            doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
            doubleArrayOf(196.00, 246.94, 329.63, 392.00), // G6/add
        )

        // Gentle sparkling music-box melody notes per chord (frequencies in Hz)
        val arpPatterns = arrayOf(
            doubleArrayOf(523.25, 659.25, 783.99, 987.77, 783.99, 659.25, 587.33, 659.25),
            doubleArrayOf(523.25, 659.25, 783.99, 880.00, 659.25, 523.25, 493.88, 523.25),
            doubleArrayOf(523.25, 659.25, 880.00, 659.25, 523.25, 440.00, 523.25, 659.25),
            doubleArrayOf(587.33, 659.25, 783.99, 987.77, 783.99, 659.25, 587.33, 493.88),
            doubleArrayOf(523.25, 783.99, 987.77, 1046.50, 987.77, 783.99, 659.25, 783.99),
            doubleArrayOf(493.88, 659.25, 783.99, 987.77, 783.99, 659.25, 587.33, 493.88),
            doubleArrayOf(440.00, 523.25, 659.25, 880.00, 783.99, 659.25, 523.25, 659.25),
            doubleArrayOf(587.33, 783.99, 880.00, 783.99, 659.25, 587.33, 493.88, 587.33),
        )

        val barSamples = total / chords.size
        val stepSamples = barSamples / 8

        // Layer 1: Soft velvet synth pad
        for (bar in chords.indices) {
            val chord = chords[bar]
            val start = bar * barSamples
            for (i in 0 until barSamples) {
                val tNorm = i.toDouble() / barSamples
                val env = (sin(PI * tNorm)).let { it * it } * 0.14
                var s = 0.0
                val timeSec = (start + i).toDouble() / sampleRate
                for (freq in chord) {
                    s += sin(2.0 * PI * freq * timeSec)
                }
                mix[start + i] += (s * env / chord.size).toFloat()
            }
        }

        // Layer 2: Crystal music-box plucked bell notes (with soft shimmer harmonic)
        val noteLen = (sampleRate * 0.85).toInt()
        for (bar in arpPatterns.indices) {
            val pattern = arpPatterns[bar]
            val barStart = bar * barSamples
            for (step in pattern.indices) {
                val freq = pattern[step]
                val offset = barStart + step * stepSamples
                var phase = 0.0
                for (i in 0 until noteLen) {
                    val idx = (offset + i) % total // wraps smoothly around loop end!
                    val t = i.toDouble() / sampleRate
                    phase += (2.0 * PI * freq) / sampleRate
                    val env = exp(-4.6 * t) * (1.0 - exp(-140.0 * t))
                    val bell = sin(phase) + 0.28 * sin(phase * 2.0) * exp(-7.5 * t) + 0.10 * sin(phase * 3.0) * exp(-12.0 * t)
                    mix[idx] += (bell * env * 0.13).toFloat()
                }
            }
        }

        // Layer 3: Gentle deep crystal bass pulse on beat 1 of each bar
        val bassLen = (sampleRate * 1.4).toInt()
        for (bar in chords.indices) {
            val bassFreq = chords[bar][0] * 0.5
            val offset = bar * barSamples
            for (i in 0 until bassLen) {
                val idx = (offset + i) % total
                val t = i.toDouble() / sampleRate
                val env = exp(-2.4 * t) * (1.0 - exp(-50.0 * t))
                mix[idx] += (sin(2.0 * PI * bassFreq * t) * env * 0.13).toFloat()
            }
        }

        // Seamless short fade at edges for zero loop click
        val fadeSamples = (sampleRate * 0.025).toInt()
        return ShortArray(total) { i ->
            val edge = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i > total - fadeSamples -> (total - i).toFloat() / fadeSamples
                else -> 1f
            }
            val sample = (mix[i] * edge).coerceIn(-0.92f, 0.92f)
            (sample * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun release() {
        released = true
        shouldBePlaying = false
        scope.cancel()
        runCatching {
            track?.let { active ->
                if (active.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    active.stop()
                }
                active.release()
            }
        }
        track = null
        pcmBuffer = null
    }
}
