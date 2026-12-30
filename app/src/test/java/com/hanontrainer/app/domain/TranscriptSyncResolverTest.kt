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

    @Test
    fun filterVisibleStepsUpToPositionHidesFutureStepsCompletely() {
        val steps = listOf(
            DrillStreamStep("s0", StreamStepRole.BASE, 2_000L, 4_000L, text = "First."),
            DrillStreamStep("s1", StreamStepRole.ANSWER, 6_000L, 8_000L, text = "Second."),
            DrillStreamStep("s2", StreamStepRole.BASE, 10_000L, 12_000L, text = "Third."),
        )

        assertTrue(TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 0L).isEmpty())
        assertTrue(TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 1_999L).isEmpty())
        assertEquals(listOf("s0"), TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 2_000L).map { it.key })
        assertEquals(listOf("s0"), TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 5_999L).map { it.key })
        assertEquals(listOf("s0", "s1"), TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 6_000L).map { it.key })
        assertEquals(listOf("s0", "s1", "s2"), TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 15_000L).map { it.key })
        // Seeking back hides future steps again
        assertEquals(listOf("s0"), TranscriptSyncResolver.filterVisibleStepsUpToPosition(steps, 3_000L).map { it.key })
    }

    @Test
    fun resolveOccurrenceIndexTracksFirstAndSecondRepeats() {
        val whCmd = ParsedCommand(DrillCommandKind.WH_CUE, "with whom", "⚡ WITH WHOM?")
        val mergedAnswer = DrillStreamStep(
            key = "a0",
            role = StreamStepRole.ANSWER,
            startMs = 35_000L,
            endMs = 42_500L,
            text = "With whom did you visit Finland?",
            occurrences = listOf(
                com.hanontrainer.app.domain.asr.TimeRange(35_000L, 38_500L),
                com.hanontrainer.app.domain.asr.TimeRange(39_000L, 42_500L),
            ),
        )
        assertEquals(0, TranscriptSyncResolver.resolveOccurrenceIndex(mergedAnswer, 35_000L))
        assertEquals(0, TranscriptSyncResolver.resolveOccurrenceIndex(mergedAnswer, 38_800L))
        assertEquals(1, TranscriptSyncResolver.resolveOccurrenceIndex(mergedAnswer, 39_000L))
        assertEquals(1, TranscriptSyncResolver.resolveOccurrenceIndex(mergedAnswer, 41_000L))

        val stream = listOf(
            DrillStreamStep("b0", StreamStepRole.BASE, 30_000L, 32_500L, text = "I visited Finland with Ken."),
            DrillStreamStep("c0", StreamStepRole.COMMAND, 32_800L, 33_600L, command = whCmd),
            DrillStreamStep("p0", StreamStepRole.PAUSE, 33_600L, 35_000L, command = whCmd),
            mergedAnswer,
        )
        // Command bar keeps ⚡ WITH WHOM? across BOTH occurrences of the merged answer
        val occ1State = TranscriptSyncResolver.resolveCommandBarState(stream, 36_000L)
        assertEquals(CommandBarPhase.ANSWER, occ1State.phase)
        assertEquals("⚡ WITH WHOM?", occ1State.command?.badgeText)
        val occ2State = TranscriptSyncResolver.resolveCommandBarState(stream, 40_000L)
        assertEquals(CommandBarPhase.ANSWER, occ2State.phase)
        assertEquals("⚡ WITH WHOM?", occ2State.command?.badgeText)
    }
}
