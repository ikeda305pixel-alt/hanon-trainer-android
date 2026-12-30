package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.asr.TranscriptSyncResolver
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptSyncResolverTest {

    private val sampleSegments = listOf(
        TranscriptSegment(1L, "U1_01", SpeedMode.SLOW, 0, 1_000L, 3_000L, "Prompt 1", false, "tiny.en"),
        TranscriptSegment(2L, "U1_01", SpeedMode.SLOW, 1, 4_000L, 6_500L, "Answer 1", false, "tiny.en"),
        TranscriptSegment(3L, "U1_01", SpeedMode.SLOW, 2, 8_000L, 10_000L, "Prompt 2", false, "tiny.en"),
        TranscriptSegment(4L, "U1_01", SpeedMode.SLOW, 3, 11_000L, 14_000L, "Answer 2", false, "tiny.en"),
    )

    @Test
    fun findActiveSegmentHandlesEmptyBeforeExactAndGap() {
        assertEquals(-1, TranscriptSyncResolver.findActiveSegmentIndex(emptyList(), 2_000L))
        assertEquals(0, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 0L))
        assertEquals(0, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 500L))
        assertEquals(0, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 2_000L))
        assertEquals(0, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 3_500L))
        assertEquals(1, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 4_000L))
        assertEquals(1, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 7_500L))
        assertEquals(2, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 9_000L))
        assertEquals(3, TranscriptSyncResolver.findActiveSegmentIndex(sampleSegments, 20_000L))
    }

    @Test
    fun shouldRevealAnswerInPromptOnlyRules() {
        assertTrue(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(0, activeIndex = -1, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(2, activeIndex = 0, emptySet()))
        assertFalse(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(1, activeIndex = 0, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(1, activeIndex = 1, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(1, activeIndex = 2, emptySet()))
        assertFalse(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(3, activeIndex = 2, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealAnswerInPromptOnly(3, activeIndex = 0, setOf(3)))
    }

    @Test
    fun estimateOriginalItemRevealIndexFollowsIntroAndItemSlots() {
        assertEquals(-1, TranscriptSyncResolver.estimateOriginalItemRevealIndex(5_000L, 0L, 4))
        assertEquals(-1, TranscriptSyncResolver.estimateOriginalItemRevealIndex(5_000L, 10_000L, 0))
        // Intro is 0..25%
        assertEquals(-1, TranscriptSyncResolver.estimateOriginalItemRevealIndex(2_000L, 10_000L, 4))
        // Slot width = 0.75 / 4 = 0.1875; item 0 answer starts at 0.25 + 0.09375 = 0.34375
        assertEquals(-1, TranscriptSyncResolver.estimateOriginalItemRevealIndex(3_000L, 10_000L, 4))
        assertEquals(0, TranscriptSyncResolver.estimateOriginalItemRevealIndex(3_500L, 10_000L, 4))
        // Item 3 answer starts at 0.25 + 0.1875 * 3.5 = 0.90625
        assertEquals(2, TranscriptSyncResolver.estimateOriginalItemRevealIndex(8_800L, 10_000L, 4))
        assertEquals(3, TranscriptSyncResolver.estimateOriginalItemRevealIndex(9_500L, 10_000L, 4))
    }
}
