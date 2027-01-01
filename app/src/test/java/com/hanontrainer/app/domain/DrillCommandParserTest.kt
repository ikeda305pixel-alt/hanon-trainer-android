package com.hanontrainer.app.domain

import com.hanontrainer.app.data.accent.OriginalCueItem
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.asr.DrillCommandKind
import com.hanontrainer.app.domain.asr.DrillCommandParser
import com.hanontrainer.app.domain.asr.StreamStepRole
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrillCommandParserTest {

    @Test
    fun parsesStandaloneTransformationCommands() {
        val cases = listOf(
            "Change." to DrillCommandKind.CHANGE,
            "negative" to DrillCommandKind.NEGATIVE,
            "QUESTION!" to DrillCommandKind.QUESTION,
            "past" to DrillCommandKind.PAST,
            "future" to DrillCommandKind.FUTURE,
            "present" to DrillCommandKind.PRESENT,
            "plural" to DrillCommandKind.PLURAL,
            "singular" to DrillCommandKind.SINGULAR,
            "passive" to DrillCommandKind.PASSIVE,
            "active" to DrillCommandKind.ACTIVE,
            "yes" to DrillCommandKind.YES,
            "no" to DrillCommandKind.NO,
            "progressive" to DrillCommandKind.PROGRESSIVE,
            "perfect" to DrillCommandKind.PERFECT,
        )
        for ((input, expected) in cases) {
            val parsed = DrillCommandParser.parseSegment(input)
            assertTrue("Expected pure command for '$input'", parsed.isPureCommand)
            assertNotNull("Expected command for '$input'", parsed.command)
            assertEquals(expected, parsed.command?.kind)
            assertEquals("", parsed.leadingText)
        }
    }

    @Test
    fun parsesStandalonePronounSwapCues() {
        val he = DrillCommandParser.parseSegment("He.")
        assertTrue(he.isPureCommand)
        assertEquals(DrillCommandKind.SUBJECT_SWAP, he.command?.kind)
        assertEquals("⚡ HE", he.command?.badgeText)

        val she = DrillCommandParser.parseSegment("she")
        assertTrue(she.isPureCommand)
        assertEquals("⚡ SHE", she.command?.badgeText)

        val they = DrillCommandParser.parseSegment("They")
        assertTrue(they.isPureCommand)
        assertEquals("⚡ THEY", they.command?.badgeText)

        val i = DrillCommandParser.parseSegment("I")
        assertTrue(i.isPureCommand)
        assertEquals("⚡ I", i.command?.badgeText)
    }

    @Test
    fun parsesTrailingBracketedAndDelimitedCommands() {
        val p1 = DrillCommandParser.parseSegment("I play tennis. (negative)")
        assertFalse(p1.isPureCommand)
        assertEquals("I play tennis.", p1.leadingText)
        assertEquals(DrillCommandKind.NEGATIVE, p1.command?.kind)

        val p2 = DrillCommandParser.parseSegment("She runs fast [question]")
        assertFalse(p2.isPureCommand)
        assertEquals("She runs fast", p2.leadingText)
        assertEquals(DrillCommandKind.QUESTION, p2.command?.kind)

        val p3 = DrillCommandParser.parseSegment("We walk home (he).")
        assertFalse(p3.isPureCommand)
        assertEquals("We walk home", p3.leadingText)
        assertEquals(DrillCommandKind.SUBJECT_SWAP, p3.command?.kind)
        assertEquals("⚡ HE", p3.command?.badgeText)

        val d1 = DrillCommandParser.parseSegment("I have a pen. Change.")
        assertFalse(d1.isPureCommand)
        assertEquals("I have a pen.", d1.leadingText)
        assertEquals(DrillCommandKind.CHANGE, d1.command?.kind)

        val d2 = DrillCommandParser.parseSegment("She lives in Tokyo, negative.")
        assertFalse(d2.isPureCommand)
        assertEquals("She lives in Tokyo,", d2.leadingText)
        assertEquals(DrillCommandKind.NEGATIVE, d2.command?.kind)

        val d3 = DrillCommandParser.parseSegment("They are ready — question")
        assertFalse(d3.isPureCommand)
        assertEquals("They are ready —", d3.leadingText)
        assertEquals(DrillCommandKind.QUESTION, d3.command?.kind)
    }

    @Test
    fun preventsFalsePositivesOnNormalSentences() {
        val normalSentences = listOf(
            "I need some change.",
            "I have a question.",
            "In the past I lived here.",
            "This is my present.",
            "She is very active.",
            "My score is perfect.",
            "He likes coffee.",
            "Yes, I do.",
            "No, thank you.",
            "He said, yes.",
        )
        for (sentence in normalSentences) {
            val parsed = DrillCommandParser.parseSegment(sentence)
            assertFalse("Unexpected pure command for '$sentence'", parsed.isPureCommand)
            assertNull("Unexpected command extracted from '$sentence'", parsed.command)
        }
    }

    @Test
    fun buildAsrStreamProducesBaseCommandPauseAnswerAndFallback() {
        val withCommands = listOf(
            TranscriptSegment(1L, "U1_01", SpeedMode.SLOW, 0, 1_000L, 3_000L, "She likes music.", false, "tiny.en"),
            TranscriptSegment(2L, "U1_01", SpeedMode.SLOW, 1, 3_500L, 4_200L, "Negative.", false, "tiny.en"),
            TranscriptSegment(3L, "U1_01", SpeedMode.SLOW, 2, 6_000L, 8_200L, "She doesn't like music.", false, "tiny.en"),
        )
        val steps = DrillCommandParser.buildAsrStream(withCommands)
        assertEquals(
            listOf(StreamStepRole.BASE, StreamStepRole.COMMAND, StreamStepRole.PAUSE, StreamStepRole.ANSWER),
            steps.map { it.role },
        )
        assertEquals(4_200L, steps[2].startMs)
        assertEquals(6_000L, steps[2].endMs)
        assertEquals("She likes music.", steps[3].baseReferenceText)

        val noCommands = listOf(
            TranscriptSegment(10L, "U1_02", SpeedMode.SLOW, 0, 0L, 2_000L, "I walk to school.", false, "tiny.en"),
            TranscriptSegment(11L, "U1_02", SpeedMode.SLOW, 1, 3_000L, 5_000L, "He walks to school.", false, "tiny.en"),
        )
        val fallbackSteps = DrillCommandParser.buildAsrStream(noCommands)
        assertEquals(
            listOf(StreamStepRole.BASE, StreamStepRole.ANSWER),
            fallbackSteps.map { it.role },
        )
    }

    @Test
    fun buildOriginalStreamProducesModelFollowedByCommandPauseAnswer() {
        val script = OriginalDrillScript(
            id = "U1_P2",
            unitNumber = 1,
            patternIndex = 2,
            title = "Test Drill",
            grammarFocus = "do/does inversion",
            model = "She works here.",
            modelJa = "彼女はここで働いています。",
            tags = listOf(LinguisticTag.AUX_INVERSION),
            items = listOf(
                OriginalCueItem("Make it negative.", "否定文にしてください。", "She doesn't work here.", "彼女はここで働いていません。"),
                OriginalCueItem("Make it a question.", "疑問文にしてください。", "Does she work here?", "彼女はここで働いていますか？"),
            ),
        )
        val steps = DrillCommandParser.buildOriginalStream(script, durationMs = 20_000L)
        assertEquals(
            listOf(
                StreamStepRole.BASE,
                StreamStepRole.COMMAND,
                StreamStepRole.PAUSE,
                StreamStepRole.ANSWER,
                StreamStepRole.COMMAND,
                StreamStepRole.PAUSE,
                StreamStepRole.ANSWER,
            ),
            steps.map { it.role },
        )
        assertEquals(DrillCommandKind.NEGATIVE, steps[1].command?.kind)
        assertEquals(DrillCommandKind.QUESTION, steps[4].command?.kind)
        assertEquals("She works here.", steps[3].baseReferenceText)
        assertEquals(20_000L, steps.last().endMs)
    }

    @Test
    fun findChangedWordRangesHighlightsAddedOrChangedWords() {
        val answer = "She doesn't work here."
        val ranges = DrillCommandParser.findChangedWordRanges("She works here.", answer)
        val highlightedWords = ranges.map { answer.substring(it) }
        assertEquals(listOf("doesn't", "work"), highlightedWords)

        assertTrue(DrillCommandParser.findChangedWordRanges(null, answer).isEmpty())
        assertTrue(
            DrillCommandParser.findChangedWordRanges(
                "Alpha beta gamma delta",
                "Completely unrelated sentence words here now",
            ).isEmpty(),
        )
    }

    @Test
    fun parsesShortWhQuestionCuesWithoutTriggeringOnFullQuestions() {
        val positiveCases = listOf(
            "With whom?" to "⚡ WITH WHOM?",
            "Who?" to "⚡ WHO?",
            "Whom?" to "⚡ WHOM?",
            "What?" to "⚡ WHAT?",
            "Where?" to "⚡ WHERE?",
            "When?" to "⚡ WHEN?",
            "Why?" to "⚡ WHY?",
            "How?" to "⚡ HOW?",
            "Whose?" to "⚡ WHOSE?",
            "Which?" to "⚡ WHICH?",
            "How often?" to "⚡ HOW OFTEN?",
            "At what time?" to "⚡ AT WHAT TIME?",
        )
        for ((input, expectedBadge) in positiveCases) {
            val parsed = DrillCommandParser.parseSegment(input)
            assertTrue("Expected pure command for '$input'", parsed.isPureCommand)
            assertEquals("Wrong kind for '$input'", DrillCommandKind.WH_CUE, parsed.command?.kind)
            assertEquals("Wrong badge for '$input'", expectedBadge, parsed.command?.badgeText)
        }

        val trailingCue = DrillCommandParser.parseSegment("I visited Finland with Ken. With whom?")
        assertFalse(trailingCue.isPureCommand)
        assertEquals("I visited Finland with Ken.", trailingCue.leadingText)
        assertEquals(DrillCommandKind.WH_CUE, trailingCue.command?.kind)
        assertEquals("⚡ WITH WHOM?", trailingCue.command?.badgeText)

        val fullQuestions = listOf(
            "With whom did you visit Finland?",
            "Who are you?",
            "What is this?",
            "Where do you live?",
            "How are you?",
            "What's your name?",
        )
        for (q in fullQuestions) {
            val parsed = DrillCommandParser.parseSegment(q)
            assertFalse("Unexpected pure command for full question '$q'", parsed.isPureCommand)
            assertNull("Unexpected command extracted from full question '$q'", parsed.command)
        }
    }

    @Test
    fun mergesConsecutiveRepeatSentencesIntoSingleCardWithOccurrences() {
        val segments = listOf(
            TranscriptSegment(1L, "U6_04", SpeedMode.NATURAL, 0, 30_000L, 32_500L, "I visited Finland with Ken.", false, "small.en"),
            TranscriptSegment(2L, "U6_04", SpeedMode.NATURAL, 1, 32_800L, 33_600L, "With whom?", false, "small.en"),
            TranscriptSegment(3L, "U6_04", SpeedMode.NATURAL, 2, 35_000L, 38_500L, "With whom did you visit Finland?", false, "small.en"),
            TranscriptSegment(4L, "U6_04", SpeedMode.NATURAL, 3, 39_000L, 42_500L, "With whom did you visit Finland?", false, "small.en"),
        )
        val steps = DrillCommandParser.buildAsrStream(segments)
        assertEquals(
            listOf(StreamStepRole.BASE, StreamStepRole.COMMAND, StreamStepRole.PAUSE, StreamStepRole.ANSWER),
            steps.map { it.role },
        )
        val mergedAnswer = steps.last()
        assertEquals(35_000L, mergedAnswer.startMs)
        assertEquals(42_500L, mergedAnswer.endMs)
        assertEquals(2, mergedAnswer.occurrences.size)
        assertEquals(35_000L, mergedAnswer.occurrences[0].startMs)
        assertEquals(38_500L, mergedAnswer.occurrences[0].endMs)
        assertEquals(39_000L, mergedAnswer.occurrences[1].startMs)
        assertEquals(42_500L, mergedAnswer.occurrences[1].endMs)

        // Near-duplicate (>= 90% similarity) merges; distinct sentence stays separate
        val nearDup = listOf(
            TranscriptSegment(10L, "U6_04", SpeedMode.NATURAL, 0, 1_000L, 3_000L, "With whom did you visit Finland?", false, "small.en"),
            TranscriptSegment(11L, "U6_04", SpeedMode.NATURAL, 1, 3_500L, 5_500L, "With whom did you visit Finlands?", false, "small.en"),
            TranscriptSegment(12L, "U6_04", SpeedMode.NATURAL, 2, 6_000L, 8_000L, "She likes music.", false, "small.en"),
            TranscriptSegment(13L, "U6_04", SpeedMode.NATURAL, 3, 8_500L, 10_500L, "She doesn't like music.", false, "small.en"),
        )
        val nearMerged = DrillCommandParser.buildAsrStream(nearDup)
        assertEquals(3, nearMerged.size)
        assertEquals(2, nearMerged[0].occurrences.size)
        assertEquals(1, nearMerged[1].occurrences.size)
        assertEquals(1, nearMerged[2].occurrences.size)
    }

    @Test
    fun parsesOriginalCueWhAndAskWithCommands() {
        val whDirect = DrillCommandParser.parseOriginalCue("With whom?")
        assertEquals(DrillCommandKind.WH_CUE, whDirect.kind)
        assertEquals("⚡ WITH WHOM?", whDirect.badgeText)

        val changeWhen = DrillCommandParser.parseOriginalCue("Change to when.")
        assertEquals(DrillCommandKind.WH_CUE, changeWhen.kind)
        assertEquals("⚡ WHEN?", changeWhen.badgeText)

        val changeWhyPast = DrillCommandParser.parseOriginalCue("Change to why in the past.")
        assertEquals(DrillCommandKind.WH_CUE, changeWhyPast.kind)
        assertEquals("⚡ WHY?", changeWhyPast.badgeText)

        val askHe = DrillCommandParser.parseOriginalCue("Ask with he.")
        assertEquals(DrillCommandKind.SUBJECT_SWAP, askHe.kind)
        assertEquals("⚡ HE", askHe.badgeText)

        val past = DrillCommandParser.parseOriginalCue("Put it in the past tense.")
        assertEquals(DrillCommandKind.PAST, past.kind)
        assertEquals("⚡ PAST", past.badgeText)
    }
}
