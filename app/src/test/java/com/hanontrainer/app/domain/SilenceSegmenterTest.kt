package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.asr.SilenceSegmenter
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SilenceSegmenterTest {

    private val sampleRate = 16_000

    private fun tone(durationMs: Int, amplitude: Float = 0.25f, freqHz: Double = 220.0): FloatArray {
        val count = (sampleRate * durationMs) / 1000
        return FloatArray(count) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    private fun silence(durationMs: Int): FloatArray = FloatArray((sampleRate * durationMs) / 1000)

    private fun concat(vararg parts: FloatArray): FloatArray {
        val total = parts.sumOf { it.size }
        val out = FloatArray(total)
        var offset = 0
        for (part in parts) {
            part.copyInto(out, destinationOffset = offset)
            offset += part.size
        }
        return out
    }

    @Test
    fun emptyOrAllSilenceReturnsEmpty() {
        assertTrue(SilenceSegmenter.segment(FloatArray(0), sampleRate).isEmpty())
        assertTrue(SilenceSegmenter.segment(silence(2_000), sampleRate).isEmpty())
    }

    @Test
    fun splitsSpeechSeparatedByLongSilence() {
        val audio = concat(
            silence(600),
            tone(1_200),
            silence(900),
            tone(1_400),
            silence(600),
        )
        val segments = SilenceSegmenter.segment(audio, sampleRate)
        assertEquals(2, segments.size)
        assertTrue(segments[0].startMs in 400L..650L)
        assertTrue(segments[0].endMs in 1_750L..2_000L)
        assertTrue(segments[1].startMs in 2_500L..2_750L)
        assertTrue(segments[1].endMs in 4_050L..4_300L)
        assertTrue(segments[0].endMs <= segments[1].startMs)
    }

    @Test
    fun recursivelySplitsSegmentLongerThanMaxDuration() {
        val longSpeech = tone(50_000)
        val segments = SilenceSegmenter.segment(
            samples = longSpeech,
            sampleRate = sampleRate,
            maxSegmentMs = 22_000L,
        )
        assertTrue("Expected at least 3 chunks, got ${segments.size}", segments.size >= 3)
        for (seg in segments) {
            val durationMs = seg.endMs - seg.startMs
            assertTrue("Segment exceeded max: ${durationMs}ms", durationMs <= 22_000L)
            assertTrue(seg.endSample > seg.startSample)
        }
    }
}
