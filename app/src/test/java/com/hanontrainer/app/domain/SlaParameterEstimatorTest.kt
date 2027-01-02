package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.diagnostic.DiagnosticItemResult
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrompt
import com.hanontrainer.app.domain.diagnostic.SlaAxisId
import com.hanontrainer.app.domain.diagnostic.SlaParameterEstimator
import com.hanontrainer.app.domain.diagnostic.SlaRank
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.MasteryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlaParameterEstimatorTest {

    @Test
    fun realWorld36QuestionDistributionScoresFoundationHighComplexityBottleneckAndToeic700To800() {
        val unmasteredUnits = setOf(17, 19, 23, 35)
        val proceduralUnits = setOf(29, 32)
        val results = (1..36).map { u ->
            val status = when (u) {
                in unmasteredUnits -> MasteryStatus.UNMASTERED
                in proceduralUnits -> MasteryStatus.PROCEDURAL
                else -> MasteryStatus.AUTOMATED
            }
            fakeResult(
                unitNumber = u,
                status = status,
                latencyMs = when (status) {
                    MasteryStatus.AUTOMATED -> 1_300L
                    MasteryStatus.PROCEDURAL -> 2_600L
                    MasteryStatus.UNMASTERED -> 3_800L
                },
                matchRatio = when (status) {
                    MasteryStatus.AUTOMATED -> 1.0f
                    MasteryStatus.PROCEDURAL -> 0.88f
                    MasteryStatus.UNMASTERED -> 0.45f
                },
            )
        }

        val estimate = SlaParameterEstimator.estimate(results)
        assertEquals(5, estimate.axes.size)
        assertTrue(estimate.axes.all { it.score in 0..100 && it.measured })

        val foundation = estimate.axis(SlaAxisId.FOUNDATION)
        val fluency = estimate.axis(SlaAxisId.FLUENCY)
        val complexity = estimate.axis(SlaAxisId.COMPLEXITY)

        assertTrue("Expected foundation >= 88 but got ${foundation.score}", foundation.score >= 88)
        assertTrue("Expected complexity in 50..70 but got ${complexity.score}", complexity.score in 50..70)
        assertTrue("Complexity (${complexity.score}) should be below foundation (${foundation.score})", complexity.score < foundation.score)
        assertTrue("Complexity (${complexity.score}) should be below fluency (${fluency.score})", complexity.score < fluency.score)

        assertTrue(
            "Expected TOEIC L&R min in 700..800 but got ${estimate.toeicLrMin}..${estimate.toeicLrMax}",
            estimate.toeicLrMin in 700..800 && estimate.toeicLrMax in 760..850,
        )
        assertTrue(
            "Expected B1/B2 CEFR range but got ${estimate.cefrRange}",
            estimate.cefrRange.contains("B1") || estimate.cefrRange.contains("B2"),
        )
        assertTrue(
            "Expected 分詞ゾーン in nextTargetText but got ${estimate.nextTargetText}",
            estimate.nextTargetText.contains("分詞ゾーン"),
        )
    }

    @Test
    fun allAutomated36QuestionsYieldHighScoresAndB2ToC1Range() {
        val results = (1..36).map { u ->
            fakeResult(unitNumber = u, status = MasteryStatus.AUTOMATED, latencyMs = 1_100L, matchRatio = 1.0f)
        }

        val estimate = SlaParameterEstimator.estimate(results)
        assertTrue(estimate.axes.all { it.score >= 90 && it.rank == SlaRank.S })
        assertTrue("Expected composite >= 90 but got ${estimate.compositeScore}", estimate.compositeScore >= 90)
        assertTrue(
            "Expected B2~C1 CEFR range but got ${estimate.cefrRange}",
            estimate.cefrRange.contains("B2") && estimate.cefrRange.contains("C1"),
        )
        assertTrue(estimate.toeicLrMin >= 850)
        assertTrue(estimate.toeicSpeakingMin >= 165)
    }

    @Test
    fun quick15QuestionsAndAllUnmasteredAndEmptyNeverProduceNaNOrOutOfBounds() {
        // Case A: Quick 15 questions with ZERO items in COMPLEXITY_UNITS (14..19, 25..27, 31..34)
        val quickUnits = listOf(1, 2, 3, 4, 6, 7, 8, 9, 10, 11, 20, 21, 22, 23, 24)
        val quickResults = quickUnits.mapIndexed { idx, u ->
            val status = if (idx % 5 == 0) MasteryStatus.PROCEDURAL else MasteryStatus.AUTOMATED
            fakeResult(unitNumber = u, status = status, latencyMs = if (status == MasteryStatus.AUTOMATED) 1_400L else 2_500L, matchRatio = 0.92f)
        }
        val quickEstimate = SlaParameterEstimator.estimate(quickResults)
        assertFalse(quickEstimate.axis(SlaAxisId.COMPLEXITY).measured)
        assertTrue("Fallback complexity must be > 0", quickEstimate.axis(SlaAxisId.COMPLEXITY).score > 0)
        assertTrue(quickEstimate.axes.all { it.score in 0..100 })
        assertTrue(quickEstimate.compositeScore in 0..100)
        assertTrue(quickEstimate.cefrRange.isNotBlank())

        // Case B: All 36 UNMASTERED with zero match and no latency
        val worstResults = (1..36).map { u ->
            fakeResult(unitNumber = u, status = MasteryStatus.UNMASTERED, latencyMs = -1L, matchRatio = 0f)
        }
        val worstEstimate = SlaParameterEstimator.estimate(worstResults)
        assertTrue(worstEstimate.axes.all { it.score in 0..100 })
        assertTrue(worstEstimate.compositeScore in 0..100)
        assertTrue(worstEstimate.toeicLrMin >= 200)

        // Case C: Empty input
        val emptyEstimate = SlaParameterEstimator.estimate(emptyList())
        assertEquals(5, emptyEstimate.axes.size)
        assertTrue(emptyEstimate.axes.all { it.score == 0 && !it.measured })
        assertEquals(0, emptyEstimate.compositeScore)
    }

    private fun fakeResult(
        unitNumber: Int,
        status: MasteryStatus,
        latencyMs: Long,
        matchRatio: Float,
    ): DiagnosticItemResult {
        val unit = HanonCatalog.getCurriculumUnit(unitNumber)
        val prompt = DiagnosticPrompt(
            id = "DIAG_U${unitNumber}_1",
            unitNumber = unitNumber,
            grammarTier = HanonCatalog.grammarTierForUnit(unitNumber),
            scriptId = "DIAG_U$unitNumber",
            unitTitle = unit?.title ?: "Unit $unitNumber",
            grammarFocus = "focus",
            cue = "Make it negative.",
            cueJa = "否定文にしてください。",
            expectedAnswer = "He doesn't run.",
            expectedAnswerJa = "彼は走りません。",
            modelSentence = "He runs.",
            modelSentenceJa = "彼は走ります。",
        )
        return DiagnosticItemResult(
            prompt = prompt,
            spokenTranscript = if (status == MasteryStatus.UNMASTERED) "" else "He doesn't run.",
            latencyMs = latencyMs,
            matchRatio = matchRatio,
            status = status,
            diffTokens = emptyList(),
        )
    }
}
