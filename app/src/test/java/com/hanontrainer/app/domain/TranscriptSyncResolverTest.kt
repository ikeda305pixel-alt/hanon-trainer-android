package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.asr.CommandBarPhase
import com.hanontrainer.app.domain.asr.DrillCommandKind
import com.hanontrainer.app.domain.asr.DrillStreamStep
import com.hanontrainer.app.domain.asr.ParsedCommand
import com.hanontrainer.app.domain.asr.StreamStepRole
import com.hanontrainer.app.domain.asr.TranscriptSyncResolver
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun findActiveStreamIndexHandlesExactPauseBeforeAndAfter() {
        val stream = listOf(
            DrillStreamStep("b0", StreamStepRole.BASE, 1_000L, 3_000L, text = "I play tennis."),
            DrillStreamStep("c0", StreamStepRole.COMMAND, 3_000L, 4_000L),
            DrillStreamStep("p0", StreamStepRole.PAUSE, 4_000L, 6_000L),
            DrillStreamStep("a0", StreamStepRole.ANSWER, 6_000L, 9_000L, text = "I don't play tennis."),
        )
        assertEquals(-1, TranscriptSyncResolver.findActiveStreamIndex(emptyList(), 2_000L))
        assertEquals(0, TranscriptSyncResolver.findActiveStreamIndex(stream, 0L))
        assertEquals(0, TranscriptSyncResolver.findActiveStreamIndex(stream, 1_500L))
        assertEquals(1, TranscriptSyncResolver.findActiveStreamIndex(stream, 3_000L))
        assertEquals(2, TranscriptSyncResolver.findActiveStreamIndex(stream, 5_000L))
        assertEquals(3, TranscriptSyncResolver.findActiveStreamIndex(stream, 6_000L))
        assertEquals(3, TranscriptSyncResolver.findActiveStreamIndex(stream, 15_000L))
    }

    @Test
    fun computePauseProgressClampsBetweenZeroAndOne() {
        val pause = DrillStreamStep("p0", StreamStepRole.PAUSE, 4_000L, 6_000L)
        val nonPause = DrillStreamStep("a0", StreamStepRole.ANSWER, 4_000L, 6_000L)
        assertEquals(0f, TranscriptSyncResolver.computePauseProgress(pause, 3_000L), 0.001f)
        assertEquals(0f, TranscriptSyncResolver.computePauseProgress(pause, 4_000L), 0.001f)
        assertEquals(0.5f, TranscriptSyncResolver.computePauseProgress(pause, 5_000L), 0.001f)
        assertEquals(1f, TranscriptSyncResolver.computePauseProgress(pause, 6_000L), 0.001f)
        assertEquals(1f, TranscriptSyncResolver.computePauseProgress(pause, 8_000L), 0.001f)
        assertEquals(0f, TranscriptSyncResolver.computePauseProgress(nonPause, 5_000L), 0.001f)
    }

    @Test
    fun shouldRevealStreamAnswerRespectsModesAndManualReveal() {
        val cmd = DrillStreamStep("c0", StreamStepRole.COMMAND, 3_000L, 4_000L)
        val ans = DrillStreamStep("a0", StreamStepRole.ANSWER, 6_000L, 9_000L, text = "Answer")

        assertTrue(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 0, TextDisplayMode.OPEN, false, emptySet()))
        assertFalse(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 3, TextDisplayMode.CLOSED, false, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 0, TextDisplayMode.CLOSED, true, emptySet()))

        assertTrue(TranscriptSyncResolver.shouldRevealStreamAnswer(cmd, 1, 0, TextDisplayMode.PROMPT_ONLY, false, emptySet()))
        assertFalse(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 2, TextDisplayMode.PROMPT_ONLY, false, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 3, TextDisplayMode.PROMPT_ONLY, false, emptySet()))
        assertTrue(TranscriptSyncResolver.shouldRevealStreamAnswer(ans, 3, 1, TextDisplayMode.PROMPT_ONLY, false, setOf("a0")))
    }

    @Test
    fun resolveCommandBarStateRetainsCommandThroughAnswerAndResetsOnNextBase() {
        val negCmd = ParsedCommand(DrillCommandKind.NEGATIVE, "negative", "⚡ NEGATIVE")
        val stream = listOf(
            DrillStreamStep("b0", StreamStepRole.BASE, 0L, 2_000L, text = "She plays tennis."),
            DrillStreamStep("c0", StreamStepRole.COMMAND, 2_000L, 3_000L, command = negCmd),
            DrillStreamStep("p0", StreamStepRole.PAUSE, 3_000L, 5_000L, command = negCmd),
            DrillStreamStep("a0", StreamStepRole.ANSWER, 5_000L, 8_000L, text = "She doesn't play tennis."),
            DrillStreamStep("b1", StreamStepRole.BASE, 8_000L, 10_000L, text = "He walks home."),
        )

        val idleEmpty = TranscriptSyncResolver.resolveCommandBarState(emptyList(), 0L)
        assertEquals(CommandBarPhase.IDLE, idleEmpty.phase)
        assertNull(idleEmpty.command)

        val atBase = TranscriptSyncResolver.resolveCommandBarState(stream, 1_000L)
        assertEquals(CommandBarPhase.IDLE, atBase.phase)

        val atCmd = TranscriptSyncResolver.resolveCommandBarState(stream, 2_500L)
        assertEquals(CommandBarPhase.COMMAND, atCmd.phase)
        assertEquals("⚡ NEGATIVE", atCmd.command?.badgeText)

        val atPause = TranscriptSyncResolver.resolveCommandBarState(stream, 4_000L)
        assertEquals(CommandBarPhase.PAUSE, atPause.phase)
        assertEquals(0.5f, atPause.pauseProgress, 0.001f)
        assertEquals("⚡ NEGATIVE", atPause.command?.badgeText)

        val atAnswer = TranscriptSyncResolver.resolveCommandBarState(stream, 6_500L)
        assertEquals(CommandBarPhase.ANSWER, atAnswer.phase)
        assertEquals("⚡ NEGATIVE", atAnswer.command?.badgeText)

        val atNextBase = TranscriptSyncResolver.resolveCommandBarState(stream, 9_000L)
        assertEquals(CommandBarPhase.IDLE, atNextBase.phase)
        assertNull(atNextBase.command)
    }
}
