package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.diagnostic.DiagnosticItemResult
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrescriptionPlanner
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrompt
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.MasteryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticPrescriptionPlannerTest {

    @Test
    fun realWorld36QuestionDistributionDiagnosesParticipleBottleneckAndListsAll6WeakUnits() {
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
                latencyMs = if (status == MasteryStatus.PROCEDURAL) 2_600L else 1_200L,
                matchRatio = if (status == MasteryStatus.UNMASTERED) 0.55f else 0.95f,
            )
        }

        val report = DiagnosticPrescriptionPlanner.analyze(results)
        assertEquals(36, report.totalTested)
        assertEquals(30, report.automatedCount)
        assertEquals(4, report.unmasteredCount)
        assertEquals(2, report.proceduralCount)
        assertFalse(report.isAllAutomated)

        // All 6 weak units across Tier 2, Tier 3, and Tier 4 are shown without truncation
        assertEquals(6, report.weakUnits.size)
        assertEquals(
            listOf(17, 19, 23, 29, 35, 32),
            report.weakUnits.map { it.unitNumber },
        )

        // Bottleneck accurately identifies Participle zone (Unit 17 & Unit 19)
        val bottleneck = report.primaryBottleneckZone.orEmpty()
        assertTrue("Expected 分詞ゾーン in $bottleneck", bottleneck.contains("分詞ゾーン"))
        assertTrue("Expected Unit 17 in $bottleneck", bottleneck.contains("Unit 17"))
        assertTrue("Expected Unit 19 in $bottleneck", bottleneck.contains("Unit 19"))
        assertTrue(report.summaryLines.any { it.contains("Tier 1") && it.contains("自動化済み") })
        assertTrue(report.summaryLines.any { it.contains("分詞ゾーン") })

        // Concrete prescription calculated for 6 weak units
        assertEquals(listOf(17, 19), report.prescription.priorityUnits.map { it.unitNumber })
        assertTrue(report.prescription.priorityMenuText.contains("1日10分"))
        assertTrue(report.prescription.dailyMixMenuText.contains("6 問"))
        assertTrue(report.prescription.retestGuidanceText.contains("5〜7日後"))
    }

    @Test
    fun allAutomatedResultsReportFullTierMastery() {
        val results = (1..36).map { u ->
            fakeResult(unitNumber = u, status = MasteryStatus.AUTOMATED, latencyMs = 1_100L, matchRatio = 1.0f)
        }

        val report = DiagnosticPrescriptionPlanner.analyze(results)
        assertTrue(report.isAllAutomated)
        assertEquals(100, report.automationRatePercent)
        assertTrue(report.weakUnits.isEmpty())
        assertNull(report.primaryBottleneckZone)
        assertTrue(report.headline.contains("全Tier自動化達成"))
        assertTrue(report.summaryLines.any { it.contains("全Tier自動化達成") })
        assertTrue(report.prescription.priorityMenuText.isNotBlank())
        assertTrue(report.prescription.dailyMixMenuText.isNotBlank())
        assertTrue(report.prescription.retestGuidanceText.isNotBlank())
    }

    @Test
    fun tier1WeaknessPrioritizedAndWorstStatusAggregatedPerUnit() {
        val results = listOf(
            fakeResult(unitNumber = 2, status = MasteryStatus.AUTOMATED, latencyMs = 900L, matchRatio = 1.0f, suffix = "a"),
            fakeResult(unitNumber = 2, status = MasteryStatus.UNMASTERED, latencyMs = 3_200L, matchRatio = 0.4f, suffix = "b"),
            fakeResult(unitNumber = 4, status = MasteryStatus.PROCEDURAL, latencyMs = 2_400L, matchRatio = 0.9f),
            fakeResult(unitNumber = 23, status = MasteryStatus.UNMASTERED, latencyMs = 3_500L, matchRatio = 0.5f),
        )

        val report = DiagnosticPrescriptionPlanner.analyze(results)
        assertEquals(listOf(2, 4, 23), report.weakUnits.map { it.unitNumber })
        assertEquals(MasteryStatus.UNMASTERED, report.weakUnits.first { it.unitNumber == 2 }.status)
        assertEquals(MasteryStatus.PROCEDURAL, report.weakUnits.first { it.unitNumber == 4 }.status)
        assertEquals(MasteryStatus.UNMASTERED, report.weakUnits.first { it.unitNumber == 23 }.status)
        assertEquals(1, report.weakUnits.first { it.unitNumber == 2 }.failedPromptCount)
    }

    private fun fakeResult(
        unitNumber: Int,
        status: MasteryStatus,
        latencyMs: Long,
        matchRatio: Float,
        suffix: String = "1",
    ): DiagnosticItemResult {
        val unit = HanonCatalog.getCurriculumUnit(unitNumber)
        val prompt = DiagnosticPrompt(
            id = "DIAG_U${unitNumber}_$suffix",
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
