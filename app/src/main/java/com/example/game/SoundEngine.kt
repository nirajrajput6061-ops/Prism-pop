package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Low-latency procedural crystal synthesizer powered by Android SoundPool at 44.1 kHz.
 * Generates tiny WAV files once into app cache storage during startup (zero bundled audio
 * assets, zero copyright risk, zero early AudioTrack cutoff on Android emulators).
 * Includes per-sound cooldown debouncing and a 4-stream cap to avoid excessive overlap.
 */
class SoundEngine(private val context: Context? = null) {
    private val sampleRate = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastPlayedMs = HashMap<String, Long>()
    private val soundIds = HashMap<String, Int>()
    private val loadedSoundIds = HashSet<Int>()

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var released: Boolean = false

    @Volatile
    var enabled: Boolean = true

    internal fun buildButtonPcm(): ShortArray = normalize(
        mix(
            tone(freqStart = 590.0, freqEnd = 820.0, durationMs = 64, volume = 0.72f, decay = 8.0),
            tone(freqStart = 1180.0, freqEnd = 1080.0, durationMs = 52, volume = 0.30f, decay = 12.0),
        ),
        targetPeak = 0.85f,
    )

    internal fun buildPickupPcm(): ShortArray = normalize(
        tone(freqStart = 460.0, freqEnd = 740.0, durationMs = 70, volume = 0.80f, decay = 8.5),
        targetPeak = 0.80f,
    )

    internal fun buildPlacePcm(): ShortArray = normalize(
        mix(
            tone(freqStart = 225.0, freqEnd = 148.0, durationMs = 110, volume = 0.82f, decay = 9.0),
            tone(freqStart = 980.0, freqEnd = 690.0, durationMs = 82, volume = 0.38f, decay = 11.0),
        ),
        targetPeak = 0.88f,
    )

    internal fun buildInvalidPcm(): ShortArray = normalize(
        tone(freqStart = 180.0, freqEnd = 120.0, durationMs = 135, volume = 0.80f, decay = 6.5),
        targetPeak = 0.80f,
    )

    internal fun buildTickPcm(): ShortArray = normalize(
        tone(freqStart = 980.0, freqEnd = 840.0, durationMs = 56, volume = 0.78f, decay = 12.0),
        targetPeak = 0.76f,
    )

    internal fun buildNewBestPcm(): ShortArray = normalize(
        arpeggio(
            listOf(523.25, 659.25, 783.99, 1046.50, 1318.51),
            stepMs = 60,
            noteMs = 360,
            volume = 0.75f,
        ),
        targetPeak = 0.90f,
    )

    internal fun buildGameOverPcm(): ShortArray = normalize(
        arpeggio(
            listOf(523.25, 440.0, 392.0, 293.66),
            stepMs = 105,
            noteMs = 340,
            volume = 0.75f,
        ),
        targetPeak = 0.86f,
    )

    internal fun buildClearPcm(tier: Int): ShortArray {
        val clampedTier = tier.coerceIn(1, 3)
        val root = 523.25
        val notes = when {
            clampedTier >= 3 -> listOf(root, root * 1.25, root * 1.5, root * 2.0, root * 2.5)
            clampedTier == 2 -> listOf(root, root * 1.25, root * 1.5, root * 2.0)
            else -> listOf(root, root * 1.25, root * 1.5)
        }
        return normalize(
            arpeggio(notes, stepMs = 48, noteMs = 300, volume = 0.75f),
            targetPeak = 0.90f,
        )
    }

    fun warmUp() {
        val appContext = context?.applicationContext ?: return
        scope.launch {
            runCatching {
                initSoundPoolIfNeeded(appContext)
            }.onFailure { error ->
                Log.e(TAG, "SoundEngine warmUp failed", error)
            }
        }
    }

    @Synchronized
    private fun initSoundPoolIfNeeded(appContext: Context) {
        if (released || soundPool != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedSoundIds) { loadedSoundIds.add(sampleId) }
            } else {
                Log.w(TAG, "SoundPool failed to load sampleId=$sampleId (status=$status)")
            }
        }
        soundPool = pool

        val sfxDir = File(appContext.cacheDir, "prismpop_sfx").apply { mkdirs() }
        val entries = listOf(
            "button" to buildButtonPcm(),
            "pickup" to buildPickupPcm(),
            "place" to buildPlacePcm(),
            "invalid" to buildInvalidPcm(),
            "tick" to buildTickPcm(),
            "newbest" to buildNewBestPcm(),
            "gameover" to buildGameOverPcm(),
            "clear_1" to buildClearPcm(1),
            "clear_2" to buildClearPcm(2),
            "clear_3" to buildClearPcm(3),
        )
        var loadedCount = 0
        for ((name, samples) in entries) {
            val wavFile = File(sfxDir, "$name.wav")
            writeWavFile(wavFile, samples, sampleRate)
            val id = pool.load(wavFile.absolutePath, 1)
            if (id > 0) {
                synchronized(soundIds) { soundIds[name] = id }
                loadedCount++
            }
        }
        Log.d(TAG, "SoundEngine initialized $loadedCount/${entries.size} SFX at ${sampleRate}Hz")
    }

    fun playButton() {
        if (!canTrigger("button", cooldownMs = 65L)) return
        playKey("button", volume = 0.85f)
    }

    fun playPickup() {
        if (!canTrigger("pickup", cooldownMs = 80L)) return
        playKey("pickup", volume = 0.78f)
    }

    fun playPlace() {
        if (!canTrigger("place", cooldownMs = 60L)) return
        playKey("place", volume = 0.90f)
    }

    fun playInvalid() {
        if (!canTrigger("invalid", cooldownMs = 140L)) return
        playKey("invalid", volume = 0.82f)
    }

    fun playClear(lines: Int, combo: Int) {
        if (!canTrigger("clear", cooldownMs = 80L)) return
        val tier = lines.coerceIn(1, 3)
        val semitoneBoost = (combo - 1).coerceIn(0, 8)
        val pitchRate = 2.0.pow(semitoneBoost / 12.0).toFloat().coerceIn(0.5f, 2.0f)
        playKey("clear_$tier", volume = 0.92f, rate = pitchRate)
    }

    fun playNewBest() {
        if (!canTrigger("newbest", cooldownMs = 900L)) return
        scope.launch {
            delay(110L)
            if (enabled && !released) playKey("newbest", volume = 0.92f)
        }
    }

    fun playTick() {
        if (!canTrigger("tick", cooldownMs = 300L)) return
        playKey("tick", volume = 0.78f)
    }

    fun playGameOver() {
        if (!canTrigger("gameover", cooldownMs = 500L)) return
        scope.launch {
            delay(140L)
            if (enabled && !released) playKey("gameover", volume = 0.88f)
        }
    }

    fun onAppBackground() {
        runCatching { soundPool?.autoPause() }
    }

    fun onAppForeground() {
        if (enabled && !released) {
            runCatching { soundPool?.autoResume() }
        }
    }

    private fun canTrigger(key: String, cooldownMs: Long): Boolean {
        if (!enabled || released) return false
        val now = System.currentTimeMillis()
        synchronized(lastPlayedMs) {
            val prev = lastPlayedMs[key] ?: 0L
            if (now - prev < cooldownMs) return false
            lastPlayedMs[key] = now
            return true
        }
    }

    private fun playKey(key: String, volume: Float, rate: Float = 1.0f) {
        if (!enabled || released) return
        val pool = soundPool
        val sampleId = synchronized(soundIds) { soundIds[key] }
        val isReady = sampleId != null && synchronized(loadedSoundIds) { sampleId in loadedSoundIds }

        if (pool != null && sampleId != null && isReady) {
            val streamId = pool.play(sampleId, volume, volume, 1, 0, rate)
            if (streamId == 0) {
                Log.w(TAG, "SoundPool.play returned 0 for key=$key")
            }
            return
        }

        // If SoundPool hasn't finished initial warmUp yet, trigger fallback playback safely
        if (context == null) return
        scope.launch {
            runCatching {
                initSoundPoolIfNeeded(context.applicationContext)
                val fallbackSamples = when (key) {
                    "button" -> buildButtonPcm()
                    "pickup" -> buildPickupPcm()
                    "place" -> buildPlacePcm()
                    "invalid" -> buildInvalidPcm()
                    "tick" -> buildTickPcm()
                    "newbest" -> buildNewBestPcm()
                    "gameover" -> buildGameOverPcm()
                    "clear_1" -> buildClearPcm(1)
                    "clear_2" -> buildClearPcm(2)
                    "clear_3" -> buildClearPcm(3)
                    else -> null
                } ?: return@launch
                playFallbackTrack(fallbackSamples, volume)
            }.onFailure { error ->
                Log.w(TAG, "Fallback SFX playback failed for key=$key", error)
            }
        }
    }

    private suspend fun playFallbackTrack(samples: ShortArray, volume: Float) {
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)
        val byteSize = maxOf(samples.size * 2, minBytes)
        val track = AudioTrack.Builder()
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
        try {
            if (track.state == AudioTrack.STATE_UNINITIALIZED) return
            val paddedSamples = if (samples.size * 2 < byteSize) {
                samples.copyOf(byteSize / 2)
            } else {
                samples
            }
            val written = track.write(paddedSamples, 0, paddedSamples.size)
            if (written < paddedSamples.size || track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "Fallback AudioTrack failed to load data (written=$written/${paddedSamples.size}, state=${track.state})")
                return
            }
            track.setVolume(volume)
            track.play()
            val durationMs = (samples.size * 1000L) / sampleRate
            delay(durationMs + 220L)
        } finally {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            }
            runCatching { track.release() }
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
            val env = exp(-decay * t) * (1.0 - exp(-110.0 * t))
            val harmonic = sin(phase) + 0.28 * sin(phase * 2.0)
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
                val env = exp(-4.8 * t) * (1.0 - exp(-140.0 * t))
                val sample = (sin(phase) + 0.25 * sin(phase * 2.0) + 0.09 * sin(phase * 3.0)) * env * volume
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

    internal fun normalize(samples: ShortArray, targetPeak: Float): ShortArray {
        var maxAbs = 0
        for (s in samples) {
            val a = abs(s.toInt())
            if (a > maxAbs) maxAbs = a
        }
        if (maxAbs == 0) return samples
        val gain = (targetPeak * Short.MAX_VALUE) / maxAbs.toFloat()
        return ShortArray(samples.size) { i ->
            (samples[i] * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    internal fun writeWavFile(file: File, pcm: ShortArray, rate: Int) {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(1) // Channels = Mono
            putInt(rate)
            putInt(rate * 2) // ByteRate
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }
        val payload = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            payload.putShort(sample)
        }
        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(payload.array())
        }
    }

    fun release() {
        released = true
        scope.cancel()
        runCatching { soundPool?.release() }
        soundPool = null
        synchronized(soundIds) { soundIds.clear() }
        synchronized(loadedSoundIds) { loadedSoundIds.clear() }
        synchronized(lastPlayedMs) { lastPlayedMs.clear() }
    }

    private companion object {
        const val TAG = "PrismPopAudio"
    }
}
