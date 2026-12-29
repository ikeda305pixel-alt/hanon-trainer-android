package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.audio.GrammarHighlighter
import org.junit.Assert.assertTrue
import org.junit.Test

class GrammarHighlighterTest {

    @Test
    fun highlightsKeyGrammarSlotsAcrossUnitsWithoutOverlap() {
        val samples = listOf(
            1 to "Does Ken run along the riverbank on Sundays?",
            6 to "What did they bring for the coast trip?",
            8 to "The wooden bridge was repaired by local carpenters.",
            10 to "She has been practicing the violin all afternoon.",
            12 to "The ferry doesn't run on time, does it?",
            14 to "They considered postponing the picnic.",
            19 to "Having packed his bag, Sam double-checked the stove.",
        )

        for ((unit, sentence) in samples) {
            val spans = GrammarHighlighter.highlight(sentence, unit)
            assertTrue("Expected highlights for Unit $unit: $sentence", spans.isNotEmpty())
            var prevEnd = 0
            for (span in spans) {
                assertTrue("Invalid range for Unit $unit: $span", span.start >= 0 && span.end <= sentence.length && span.start < span.end)
                assertTrue("Overlapping span for Unit $unit: $span prevEnd=$prevEnd", span.start >= prevEnd)
                prevEnd = span.end
            }
        }
    }

    @Test
    fun returnsEmptyForBlankSentence() {
        assertTrue(GrammarHighlighter.highlight("   ", 6).isEmpty())
    }
}
