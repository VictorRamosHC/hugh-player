package com.hughdevelopment.player.stress

import com.hughdevelopment.player.audio.AudioEffectManager
import com.hughdevelopment.player.audio.WaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random
import kotlin.system.measureTimeMillis

/**
 * Stress tests for AudioEffectManager FFT DSP computation and WaveformExtractor synthesis.
 */
class DspAndWaveformStressTest {

    @Test
    fun fuzzComputeFftBands_extremeAndMalformedByteArrays() {
        // Null & empty
        assertTrue(AudioEffectManager.computeFftBands(null).isEmpty())
        assertTrue(AudioEffectManager.computeFftBands(ByteArray(0)).isEmpty())
        assertTrue(AudioEffectManager.computeFftBands(ByteArray(1)).isEmpty())

        // Various sizes including odd sizes, tiny sizes, huge sizes
        val sizes = listOf(2, 3, 4, 7, 16, 128, 256, 512, 1024, 4096, 65536)
        for (size in sizes) {
            val zeros = ByteArray(size) { 0 }
            val minBytes = ByteArray(size) { Byte.MIN_VALUE }
            val maxBytes = ByteArray(size) { Byte.MAX_VALUE }
            val alternating = ByteArray(size) { i -> if (i % 2 == 0) Byte.MAX_VALUE else Byte.MIN_VALUE }

            for (arr in listOf(zeros, minBytes, maxBytes, alternating)) {
                val bands = AudioEffectManager.computeFftBands(arr)
                assertEquals("Size mismatch for fft.size=$size", AudioEffectManager.NUM_FFT_BANDS, bands.size)
                for ((idx, v) in bands.withIndex()) {
                    assertFalse("NaN at band $idx for size=$size", v.isNaN())
                    assertFalse("Infinite at band $idx for size=$size", v.isInfinite())
                    assertTrue("Out of bounds [0,1] at band $idx: $v", v in 0f..1f)
                }
            }
        }
    }

    @Test
    fun stressComputeFftBands_10000Frames60FpsSimulation() {
        val rng = Random(777)
        val smoothed = FloatArray(AudioEffectManager.NUM_FFT_BANDS) { 0f }
        val fftFrame = ByteArray(256)

        val elapsed = measureTimeMillis {
            for (frame in 0 until 10_000) {
                rng.nextBytes(fftFrame)
                val bands = AudioEffectManager.computeFftBands(fftFrame, smoothed)
                assertEquals(AudioEffectManager.NUM_FFT_BANDS, bands.size)
                for (v in bands) {
                    assertTrue(!v.isNaN() && v in 0f..1f)
                }
            }
        }
        println("[STRESS] computeFftBands 10,000 frames (256-byte FFT): ${elapsed}ms (${elapsed / 10.0}us/frame)")
        assertTrue("10,000 FFT frames took too long: ${elapsed}ms", elapsed < 3000)
    }

    @Test
    fun stressWaveformSynthesizeSignature_10000SongsDeterminismAndBounds() {
        val elapsed = measureTimeMillis {
            for (i in 0L until 10_000L) {
                val title = if (i % 500 == 0L) "" else "Track #$i - ${"A".repeat((i % 50).toInt())}"
                val points = WaveformExtractor.synthesizeSignature(i, title)
                assertEquals(WaveformExtractor.BAR_COUNT, points.size)
                for (p in points) {
                    assertFalse("NaN in waveform for id=$i", p.isNaN())
                    assertTrue("Out of [0.15, 1.0] for id=$i: $p", p in 0.15f..1.0f)
                }
            }
        }
        // Determinism check
        val a = WaveformExtractor.synthesizeSignature(42L, "Sovereign Anthem")
        val b = WaveformExtractor.synthesizeSignature(42L, "Sovereign Anthem")
        assertEquals(a, b)

        println("[STRESS] WaveformExtractor.synthesizeSignature 10,000 songs: ${elapsed}ms")
        assertTrue("10,000 waveform syntheses took too long: ${elapsed}ms", elapsed < 3000)
    }

    @Test
    fun stressComputeFftBands_concurrent16Coroutines() = runBlocking {
        val elapsed = measureTimeMillis {
            val jobs = (0 until 16).map { workerId ->
                async(Dispatchers.Default) {
                    val rng = Random(workerId)
                    val smoothed = FloatArray(AudioEffectManager.NUM_FFT_BANDS)
                    val fft = ByteArray(256)
                    for (f in 0 until 1000) {
                        rng.nextBytes(fft)
                        val res = AudioEffectManager.computeFftBands(fft, smoothed)
                        assertEquals(AudioEffectManager.NUM_FFT_BANDS, res.size)
                    }
                }
            }
            jobs.awaitAll()
        }
        println("[STRESS] computeFftBands 16 coroutines x 1,000 frames: ${elapsed}ms")
    }
}
