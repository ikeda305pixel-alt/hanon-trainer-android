package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.asr.AudioPcmUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPcmUtilsTest {

    @Test
    fun pcm16StereoDownmixesAccuratelyToMono() {
        // Frame 0: L=+16384 (+0.5), R=-16384 (-0.5) => mono 0.0
        // Frame 1: L=+16384 (+0.5), R=+16384 (+0.5) => mono +0.5
        val bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(16_384)
        bb.putShort(-16_384)
        bb.putShort(16_384)
        bb.putShort(16_384)

        val mono = AudioPcmUtils.pcm16ToMonoFloat(bb.array(), channels = 2)
        assertEquals(2, mono.size)
        assertEquals(0.0f, mono[0], 0.001f)
        assertEquals(0.5f, mono[1], 0.001f)
    }

    @Test
    fun resampleLinearPreservesFullDuration() {
        val srcRate = 44_100
        val dstRate = 16_000
        val durationSec = 3.0
        val input = FloatArray((srcRate * durationSec).toInt()) { i ->
            (0.4 * sin(2.0 * PI * 440.0 * i / srcRate)).toFloat()
        }
        val out = AudioPcmUtils.resampleLinear(input, srcRate, dstRate)
        val expectedSamples = (durationSec * dstRate).toLong()
        val ratio = out.size.toDouble() / expectedSamples.toDouble()
        assertTrue("Resampled duration ratio out of range: $ratio", ratio in 0.995..1.005)
    }

    @Test
    fun peakNormalizeBoostsQuietSpeechAndLeavesPureSilenceAlone() {
        val quiet = FloatArray(1_600) { i -> (0.05 * sin(2.0 * PI * 220.0 * i / 16_000)).toFloat() }
        val normalized = AudioPcmUtils.peakNormalize(quiet)
        val peak = normalized.maxOf { abs(it) }
        assertEquals(AudioPcmUtils.PEAK_NORMALIZE_TARGET_MINUS_1DB, peak, 0.01f)

        val silence = FloatArray(1_600) { 0.0002f }
        val untouched = AudioPcmUtils.peakNormalize(silence)
        assertEquals(0.0002f, untouched[0], 0.00001f)
    }

    @Test
    fun computeCoverageRatioHandlesBoundsAndZero() {
        assertEquals(0f, AudioPcmUtils.computeCoverageRatio(5_000L, 0L), 0.001f)
        assertEquals(0.5f, AudioPcmUtils.computeCoverageRatio(5_000L, 10_000L), 0.001f)
        assertEquals(1f, AudioPcmUtils.computeCoverageRatio(12_000L, 10_000L), 0.001f)
    }
}
