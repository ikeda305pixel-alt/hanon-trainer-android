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
        assertTrue("start0=${segments[0].startMs}", segments[0].startMs in 250L..600L)
        assertTrue("end0=${segments[0].endMs}", segments[0].endMs in 1_800L..2_150L)
        assertTrue("start1=${segments[1].startMs}", segments[1].startMs in 2_350L..2_700L)
        assertTrue("end1=${segments[1].endMs}", segments[1].endMs in 4_100L..4_450L)
        assertTrue(segments[0].endMs <= segments[1].startMs)
    }

    @Test
    fun recursivelySplitsSegmentLongerThanMaxDuration() {
        val longSpeech = tone(50_000)
        val segments = SilenceSegmenter.segment(
            samples = longSpeech,
            sampleRate = sampleRate,
            maxSegmentMs = 24_000L,
        )
        assertTrue("Expected at least 3 chunks, got ${segments.size}", segments.size >= 3)
        for (seg in segments) {
            val durationMs = seg.endMs - seg.startMs
            assertTrue("Segment exceeded max: ${durationMs}ms", durationMs <= 24_000L)
            assertTrue(seg.endSample > seg.startSample)
        }
    }

    @Test
    fun preservesShortCommandCueWithSafetyPadding() {
        val audio = concat(
            silence(1_000),
            tone(180, amplitude = 0.2f), // e.g., short "No." / "He." / "Change."
            silence(1_000),
        )
        val segments = SilenceSegmenter.segment(audio, sampleRate)
        assertEquals(1, segments.size)
        val seg = segments[0]
        assertTrue("Start padding should be >= 250ms (startMs=${seg.startMs})", seg.startMs <= 750L)
        assertTrue("End padding should be >= 250ms (endMs=${seg.endMs})", seg.endMs >= 1_430L)
    }

    @Test
    fun coversFullLengthAudioIncludingQuietUtterance() {
        val audio = concat(
            silence(500),
            tone(3_000, amplitude = 0.30f),   // 0.5s .. 3.5s
            silence(2_000),
            tone(2_000, amplitude = 0.025f),  // quiet passage 5.5s .. 7.5s
            silence(2_500),
            tone(28_000, amplitude = 0.28f),  // long block 10.0s .. 38.0s (must split <= 24s)
            silence(2_000),
            tone(1_500, amplitude = 0.22f),   // final utterance 40.0s .. 41.5s
            silence(500),
        )
        val segments = SilenceSegmenter.segment(audio, sampleRate)
        assertTrue("Expected >= 4 segments, got ${segments.size}", segments.size >= 4)
        assertTrue("First speech missing", segments.any { it.startMs <= 600L && it.endMs >= 3_400L })
        assertTrue("Quiet utterance dropped", segments.any { it.startMs <= 5_600L && it.endMs >= 7_400L })
        assertTrue("Final utterance dropped", segments.any { it.startMs <= 40_100L && it.endMs >= 41_400L })
        for (seg in segments) {
            assertTrue("Segment exceeded 24s: ${seg.endMs - seg.startMs}ms", seg.endMs - seg.startMs <= 24_000L)
        }
    }
}
