package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.BackgroundMusic
import com.example.game.GameMode
import com.example.game.SoundEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioSystemTest {

    private fun peak(samples: ShortArray): Float =
        samples.maxOfOrNull { abs(it.toInt()) }?.div(Short.MAX_VALUE.toFloat()) ?: 0f

    private fun rms(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f
        var sumSq = 0.0
        for (s in samples) {
            val v = s.toDouble() / Short.MAX_VALUE.toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / samples.size).toFloat()
    }

    @Test
    fun `all sound effect waveforms are non-empty audible and free of clipping`() {
        val engine = SoundEngine()
        val sfx = mapOf(
            "button" to engine.buildButtonPcm(),
            "pickup" to engine.buildPickupPcm(),
            "place" to engine.buildPlacePcm(),
            "invalid" to engine.buildInvalidPcm(),
            "tick" to engine.buildTickPcm(),
            "newbest" to engine.buildNewBestPcm(),
            "gameover" to engine.buildGameOverPcm(),
            "clear_1" to engine.buildClearPcm(1),
            "clear_2" to engine.buildClearPcm(2),
            "clear_3" to engine.buildClearPcm(3),
        )

        sfx.forEach { (name, samples) ->
            assertTrue("Expected non-empty waveform for $name", samples.isNotEmpty())
            val p = peak(samples)
            val r = rms(samples)
            assertTrue("Expected audible peak >= 0.70 for $name, got $p", p >= 0.70f)
            assertTrue("Expected no clipping (peak <= 0.96) for $name, got $p", p <= 0.96f)
            assertTrue("Expected audible RMS >= 0.08 for $name, got $r", r >= 0.08f)
        }
        engine.release()
    }

    @Test
    fun `wav writer produces valid 44_1kHz mono 16bit riff header and payload`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = SoundEngine(context)
        val samples = engine.buildButtonPcm()
        val tempFile = File(context.cacheDir, "test_button.wav")
        try {
            engine.writeWavFile(tempFile, samples, 44100)
            val bytes = tempFile.readBytes()
            assertEquals(44 + samples.size * 2, bytes.size)

            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
            assertEquals("fmt ", String(bytes, 12, 4, Charsets.US_ASCII))
            assertEquals(1.toShort(), buf.getShort(20)) // PCM
            assertEquals(1.toShort(), buf.getShort(22)) // Mono
            assertEquals(44100, buf.getInt(24)) // Sample rate
            assertEquals(16.toShort(), buf.getShort(34)) // Bit depth
            assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
            assertEquals(samples.size * 2, buf.getInt(40))
        } finally {
            tempFile.delete()
            engine.release()
        }
    }

    @Test
    fun `background music loop is 16 seconds at 44_1kHz audible normalized and fade-edged`() {
        val music = BackgroundMusic()
        val loop = music.synthesizeLoop()
        assertEquals(44100 * 16, loop.size)

        val p = peak(loop)
        val r = rms(loop)
        assertTrue("Expected audible music peak >= 0.72, got $p", p >= 0.72f)
        assertTrue("Expected no clipping (peak <= 0.96), got $p", p <= 0.96f)
        assertTrue("Expected warm audible music RMS >= 0.10, got $r", r >= 0.10f)
        assertEquals("Expected zero-click loop start", 0, loop.first().toInt())
        assertTrue("Expected smooth fade-out at loop end", abs(loop.last().toInt()) < 100)
        music.release()
    }

    @Test
    fun `sound and music toggles update engine flags across all game modes`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = com.example.game.PrismPopViewModel(app)

        assertTrue(vm.soundEngine.enabled)
        assertTrue(vm.backgroundMusic.enabled)

        vm.toggleSound()
        assertFalse(vm.soundEngine.enabled)
        vm.toggleSound()
        assertTrue(vm.soundEngine.enabled)

        vm.toggleMusic()
        assertFalse(vm.backgroundMusic.enabled)
        vm.toggleMusic()
        assertTrue(vm.backgroundMusic.enabled)

        // Confirm starting every mode keeps audio engines active and triggers without error
        GameMode.entries.forEach { mode ->
            vm.startGame(mode)
            vm.onPiecePickup()
            vm.onInvalidDrop()
            vm.returnToMenu()
        }
        vm.soundEngine.release()
        vm.backgroundMusic.release()
    }
}
