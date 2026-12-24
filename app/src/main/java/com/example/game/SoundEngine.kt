package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Zero-asset procedural crystal synthesizer using Android AudioTrack PCM playback.
 * Pre-synthesizes common waveforms once, debounces rapid triggers so sounds never overlap
 * excessively, caps concurrent native AudioTracks, and always releases inside finally blocks.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val trackSemaphore = Semaphore(permits = 3)
    private val lastPlayedMs = HashMap<String, Long>()

    @Volatile
    var enabled: Boolean = true

    // Cached static PCM waveforms — synthesized lazily once off the main thread
    private val buttonPcm: ShortArray by lazy {
        val pop = tone(freqStart = 590.0, freqEnd = 820.0, durationMs = 52, volume = 0.22f, decay = 9.0)
        val ping = tone(freqStart = 1180.0, freqEnd = 1080.0, durationMs = 45, volume = 0.08f, decay = 14.0)
        mix(pop, ping)
    }
    private val pickupPcm: ShortArray by lazy {
        tone(freqStart = 460.0, freqEnd = 710.0, durationMs = 55, volume = 0.20f, decay = 9.5)
    }
    private val placePcm: ShortArray by lazy {
        val base = tone(freqStart = 215.0, freqEnd = 145.0, durationMs = 95, volume = 0.30f, decay = 10.0)
        val sparkle = tone(freqStart = 960.0, freqEnd = 680.0, durationMs = 68, volume = 0.11f, decay = 11.5)
        mix(base, sparkle)
    }
    private val invalidPcm: ShortArray by lazy {
        tone(freqStart = 175.0, freqEnd = 122.0, durationMs = 110, volume = 0.22f, decay = 7.5)
    }
    private val tickPcm: ShortArray by lazy {
        tone(freqStart = 980.0, freqEnd = 840.0, durationMs = 42, volume = 0.18f, decay = 14.0)
    }
    private val newBestPcm: ShortArray by lazy {
        arpeggio(listOf(523.25, 659.25, 783.99, 1046.50, 1318.51), stepMs = 55, noteMs = 340, volume = 0.24f)
    }
    private val gameOverPcm: ShortArray by lazy {
        arpeggio(listOf(523.25, 440.0, 392.0, 293.66), stepMs = 95, noteMs = 300, volume = 0.22f)
    }

    private val clearCache = HashMap<Int, ShortArray>()

    fun warmUp() {
        scope.launch {
            runCatching {
                buttonPcm; pickupPcm; placePcm; invalidPcm; tickPcm; newBestPcm; gameOverPcm
            }
        }
    }

    fun playButton() {
        if (!canTrigger("button", cooldownMs = 65L)) return
        playBuffer { buttonPcm }
    }

    fun playPickup() {
        if (!canTrigger("pickup", cooldownMs = 80L)) return
        playBuffer { pickupPcm }
    }

    fun playPlace() {
        if (!canTrigger("place", cooldownMs = 60L)) return
        playBuffer { placePcm }
    }

    fun playInvalid() {
        if (!canTrigger("invalid", cooldownMs = 140L)) return
        playBuffer { invalidPcm }
    }

    fun playClear(lines: Int, combo: Int) {
        if (!canTrigger("clear", cooldownMs = 80L)) return
        val tier = lines.coerceIn(1, 3)
        val semitoneBoost = (combo - 1).coerceIn(0, 8)
        val key = tier * 16 + semitoneBoost
        playBuffer {
            synchronized(clearCache) {
                clearCache.getOrPut(key) {
                    val root = 523.25 * 2.0.pow(semitoneBoost / 12.0)
                    val notes = when {
                        tier >= 3 -> listOf(root, root * 1.25, root * 1.5, root * 2.0, root * 2.5)
                        tier == 2 -> listOf(root, root * 1.25, root * 1.5, root * 2.0)
                        else -> listOf(root, root * 1.25, root * 1.5)
                    }
                    arpeggio(notes, stepMs = 45, noteMs = 280, volume = 0.25f)
                }
            }
        }
    }

    fun playNewBest() {
        if (!canTrigger("newbest", cooldownMs = 900L)) return
        playBuffer { newBestPcm }
    }

    fun playTick() {
        if (!canTrigger("tick", cooldownMs = 300L)) return
        playBuffer { tickPcm }
    }

    fun playGameOver() {
        if (!canTrigger("gameover", cooldownMs = 500L)) return
        playBuffer { gameOverPcm }
    }

    private fun canTrigger(key: String, cooldownMs: Long): Boolean {
        if (!enabled) return false
        val now = System.currentTimeMillis()
        synchronized(lastPlayedMs) {
            val prev = lastPlayedMs[key] ?: 0L
            if (now - prev < cooldownMs) return false
            lastPlayedMs[key] = now
            return true
        }
    }

    private fun playBuffer(generator: () -> ShortArray) {
        scope.launch {
            if (!trackSemaphore.tryAcquire()) return@launch
            var track: AudioTrack? = null
            try {
                if (!enabled) return@launch
                val samples = generator()
                val byteSize = (samples.size * 2).coerceAtLeast(1024)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@launch
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / sampleRate
                delay(durationMs + 48L)
            } catch (_: Throwable) {
                // Safely ignore audio unavailability on headless/restricted devices
            } finally {
                track?.let { active ->
                    runCatching {
                        if (active.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            active.stop()
                        }
                    }
                    runCatching { active.release() }
                }
                trackSemaphore.release()
            }
        }
    }

    private fun tone(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        volume: Float,
        decay: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += (2.0 * PI * freq) / sampleRate
            val env = exp(-decay * t) * (1.0 - exp(-90.0 * t))
            val harmonic = sin(phase) + 0.25 * sin(phase * 2.0)
            val v = (harmonic * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = v.toShort()
        }
        return out
    }

    private fun arpeggio(
        freqs: List<Double>,
        stepMs: Int,
        noteMs: Int,
        volume: Float,
    ): ShortArray {
        val stepSamples = (sampleRate * stepMs) / 1000
        val noteSamples = (sampleRate * noteMs) / 1000
        val total = stepSamples * (freqs.size - 1) + noteSamples
        val mixBuf = FloatArray(total)
        freqs.forEachIndexed { idx, freq ->
            val offset = idx * stepSamples
            var phase = 0.0
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / noteSamples
                phase += (2.0 * PI * freq) / sampleRate
                val env = exp(-4.8 * t) * (1.0 - exp(-120.0 * t))
                val sample = (sin(phase) + 0.22 * sin(phase * 2.0) + 0.08 * sin(phase * 3.0)) * env * volume
                mixBuf[offset + i] += sample.toFloat()
            }
        }
        return ShortArray(total) { i ->
            (mixBuf[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun mix(a: ShortArray, b: ShortArray): ShortArray {
        val len = maxOf(a.size, b.size)
        return ShortArray(len) { i ->
            val va = if (i < a.size) a[i].toInt() else 0
            val vb = if (i < b.size) b[i].toInt() else 0
            (va + vb).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun release() {
        scope.cancel()
        synchronized(clearCache) { clearCache.clear() }
        synchronized(lastPlayedMs) { lastPlayedMs.clear() }
    }
}
