package com.hanontrainer.app.domain.diagnostic

import com.hanontrainer.app.domain.model.MasteryStatus
import kotlin.math.roundToInt

enum class SlaRank(val label: String) {
    S("S"),
    A("A"),
    B("B"),
    C("C"),
    D("D");

    companion object {
        fun fromScore(score: Int): SlaRank = when {
            score >= 90 -> S
            score >= 80 -> A
            score >= 70 -> B
            score >= 55 -> C
            else -> D
        }
    }
}

enum class SlaAxisId(
    val jaLabel: String,
    val enSubtitle: String,
    val shortRadarLabel: String,
) {
    FOUNDATION("基礎安定度", "Tier 1", "基礎安定"),
    FLUENCY("処理スピード", "Fluency", "処理速度"),
    SYNTAX("例外語順制御", "Syntax", "語順制御"),
    COMPLEXITY("複文・情報圧縮", "Complexity", "複文圧縮"),
    PRAGMATICS("実戦バランス", "Pragmatics", "実戦力"),
}

data class SlaAxisScore(
    val id: SlaAxisId,
    val score: Int,
    val rank: SlaRank,
    val measured: Boolean,
    val sampleCount: Int,
)

data class SlaEstimateReport(
    val axes: List<SlaAxisScore>,
    val compositeScore: Int,
    val overallRank: SlaRank,
    val cefrRange: String,
    val toeicLrMin: Int,
    val toeicLrMax: Int,
    val toeicLrRangeLabel: String,
    val toeicSpeakingMin: Int,
    val toeicSpeakingMax: Int,
    val toeicSpeakingRangeLabel: String,
    val nextTargetText: String,
    val disclaimerText: String = DEFAULT_DISCLAIMER,
) {
    fun axis(id: SlaAxisId): SlaAxisScore =
        axes.first { it.id == id }

    companion object {
        const val DEFAULT_DISCLAIMER =
            "※口頭での文法処理速度・自動化率からのSLA理論ベース推定値であり、公式スコアを保証するものではありません"
    }
}

/**
 * 第二言語習得論（CAF モデル・Pienemann 処理可能性理論・DeKeyser スキル習得理論）に基づく
 * 英語 OS 5大パラメーター＆仮想 CEFR / TOEIC スコアレンジ算出エンジン（完全オフライン・決定論的）。
 */
object SlaParameterEstimator {

    private val FOUNDATION_UNITS: Set<Int> = setOf(1, 2, 3, 4, 5)
    private val SYNTAX_UNITS: Set<Int> = setOf(3, 6, 7, 12, 22, 23, 24, 28, 29, 30, 35, 36)
    private val COMPLEXITY_UNITS: Set<Int> = setOf(14, 15, 16, 17, 18, 19, 25, 26, 27, 31, 32, 33, 34)

    fun estimate(
        results: List<DiagnosticItemResult>,
        prescriptionReport: DiagnosticPrescriptionReport? = null,
    ): SlaEstimateReport {
        if (results.isEmpty()) {
            val emptyAxes = SlaAxisId.entries.map { id ->
                SlaAxisScore(id = id, score = 0, rank = SlaRank.D, measured = false, sampleCount = 0)
            }
            return SlaEstimateReport(
                axes = emptyAxes,
                compositeScore = 0,
                overallRank = SlaRank.D,
                cefrRange = "A1 〜 A2入口",
                toeicLrMin = 250,
                toeicLrMax = 380,
                toeicLrRangeLabel = "250 〜 380点",
                toeicSpeakingMin = 40,
                toeicSpeakingMax = 70,
                toeicSpeakingRangeLabel = "40 〜 70 / 200",
                nextTargetText = "診断テストを実行すると、5大パラメーターと次レンジ到達目標を算出します。",
            )
        }

        val overallFallback = results.map { itemMasteryScore(it) }.average().toFloat().safeUnitScore()

        val foundationItems = results.filter { it.prompt.unitNumber in FOUNDATION_UNITS }
        val foundationAxis = if (foundationItems.isNotEmpty()) {
            val raw = foundationItems.map { itemMasteryScore(it) }.average().toFloat()
            val score = (raw - computeZoneBottleneckPenalty(foundationItems)).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.FOUNDATION,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = true,
                sampleCount = foundationItems.size,
            )
        } else {
            val score = (overallFallback * 0.94f).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.FOUNDATION,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = false,
                sampleCount = 0,
            )
        }

        val fluencyScore = results.map { itemFluencyScore(it) }.average().toFloat()
            .safeUnitScore()
            .roundToInt()
            .coerceIn(0, 100)
        val fluencyAxis = SlaAxisScore(
            id = SlaAxisId.FLUENCY,
            score = fluencyScore,
            rank = SlaRank.fromScore(fluencyScore),
            measured = true,
            sampleCount = results.size,
        )

        val syntaxItems = results.filter { it.prompt.unitNumber in SYNTAX_UNITS }
        val syntaxAxis = if (syntaxItems.isNotEmpty()) {
            val raw = syntaxItems.map { itemMasteryScore(it) }.average().toFloat()
            val score = (raw - computeZoneBottleneckPenalty(syntaxItems)).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.SYNTAX,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = true,
                sampleCount = syntaxItems.size,
            )
        } else {
            val score = (overallFallback * 0.90f).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.SYNTAX,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = false,
                sampleCount = 0,
            )
        }

        val complexityItems = results.filter { it.prompt.unitNumber in COMPLEXITY_UNITS }
        val complexityAxis = if (complexityItems.isNotEmpty()) {
            val raw = complexityItems.map { itemMasteryScore(it) }.average().toFloat()
            val score = (raw - computeZoneBottleneckPenalty(complexityItems)).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.COMPLEXITY,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = true,
                sampleCount = complexityItems.size,
            )
        } else {
            val score = (overallFallback * 0.88f).roundToInt().coerceIn(0, 100)
            SlaAxisScore(
                id = SlaAxisId.COMPLEXITY,
                score = score,
                rank = SlaRank.fromScore(score),
                measured = false,
                sampleCount = 0,
            )
        }

        val tierMeans = (1..4).mapNotNull { tier ->
            val inTier = results.filter { it.prompt.grammarTier == tier }
            if (inTier.isEmpty()) null
            else inTier.map { itemMasteryScore(it) }.average().toFloat().safeUnitScore()
        }
        val spread = if (tierMeans.size >= 2) {
            (tierMeans.maxOrNull() ?: 0f) - (tierMeans.minOrNull() ?: 0f)
        } else {
            0f
        }
        val balancePenalty = (spread * 0.25f).coerceAtMost(15f)
        val pragmaticsScore = (overallFallback - balancePenalty).roundToInt().coerceIn(0, 100)
        val pragmaticsAxis = SlaAxisScore(
            id = SlaAxisId.PRAGMATICS,
            score = pragmaticsScore,
            rank = SlaRank.fromScore(pragmaticsScore),
            measured = true,
            sampleCount = results.size,
        )

        val axes = listOf(foundationAxis, fluencyAxis, syntaxAxis, complexityAxis, pragmaticsAxis)
        val compositeScore = (
            foundationAxis.score * 0.20f +
                fluencyAxis.score * 0.25f +
                syntaxAxis.score * 0.20f +
                complexityAxis.score * 0.20f +
                pragmaticsAxis.score * 0.15f
            ).roundToInt().coerceIn(0, 100)

        val band = resolveScoreBand(compositeScore)
        val report = prescriptionReport ?: DiagnosticPrescriptionPlanner.analyze(results)
        val nextTargetText = if (report.isAllAutomated || band.nextRangeLabel == null) {
            "全軸が高水準に自動化済み！UK/AU多アクセント演習とSRS復習で C1 実用域を維持しましょう"
        } else {
            val bottleneck = report.primaryBottleneckZone
                ?: axes.minBy { it.score }.id.jaLabel
            "「$bottleneck」を自動化すると、次のレンジ（${band.nextRangeLabel}）へ到達見込み"
        }

        return SlaEstimateReport(
            axes = axes,
            compositeScore = compositeScore,
            overallRank = SlaRank.fromScore(compositeScore),
            cefrRange = band.cefrRange,
            toeicLrMin = band.lrMin,
            toeicLrMax = band.lrMax,
            toeicLrRangeLabel = "${band.lrMin} 〜 ${band.lrMax}点",
            toeicSpeakingMin = band.speakingMin,
            toeicSpeakingMax = band.speakingMax,
            toeicSpeakingRangeLabel = "${band.speakingMin} 〜 ${band.speakingMax} / 200",
            nextTargetText = nextTargetText,
        )
    }

    private fun itemMasteryScore(item: DiagnosticItemResult): Float {
        val ratio = item.matchRatio.coerceIn(0f, 1f)
        return when (item.status) {
            MasteryStatus.AUTOMATED -> {
                if (item.latencyMs >= 0L) {
                    90f + ((2_000L - item.latencyMs.coerceIn(0L, 2_000L)) / 2_000f) * 10f
                } else {
                    94f
                }
            }
            MasteryStatus.PROCEDURAL -> {
                if (item.latencyMs >= 0L) {
                    val over = (item.latencyMs.coerceAtLeast(2_000L) - 2_000L).coerceAtMost(3_000L)
                    60f + (ratio * 10f) - (over / 3_000f) * 8f
                } else {
                    66f
                }
            }
            MasteryStatus.UNMASTERED -> ratio * 30f
        }.safeUnitScore()
    }

    private fun itemFluencyScore(item: DiagnosticItemResult): Float {
        val ratio = item.matchRatio.coerceIn(0f, 1f)
        return when (item.status) {
            MasteryStatus.AUTOMATED -> {
                if (item.latencyMs >= 0L) {
                    88f + ((2_000L - item.latencyMs.coerceIn(0L, 2_000L)) / 2_000f) * 12f
                } else {
                    92f
                }
            }
            MasteryStatus.PROCEDURAL -> {
                if (item.latencyMs >= 0L) {
                    val over = (item.latencyMs.coerceAtLeast(2_000L) - 2_000L).coerceAtMost(3_000L)
                    62f - (over / 3_000f) * 18f
                } else {
                    58f
                }
            }
            MasteryStatus.UNMASTERED -> ratio * 25f
        }.safeUnitScore()
    }

    private fun computeZoneBottleneckPenalty(items: List<DiagnosticItemResult>): Float {
        val byZone = items.groupBy { GrammarZone.forUnit(it.prompt.unitNumber) }
        var penalty = 0f
        for (zoneItems in byZone.values) {
            val unmasteredCount = zoneItems.count { it.status == MasteryStatus.UNMASTERED }
            penalty += when {
                unmasteredCount >= 2 -> 18f
                unmasteredCount == 1 && zoneItems.size >= 2 -> 5f
                else -> 0f
            }
        }
        return penalty.coerceAtMost(28f)
    }

    private fun Float.safeUnitScore(): Float =
        if (this.isNaN() || this.isInfinite()) 0f else this.coerceIn(0f, 100f)

    private data class ScoreBand(
        val cefrRange: String,
        val lrMin: Int,
        val lrMax: Int,
        val speakingMin: Int,
        val speakingMax: Int,
        val nextRangeLabel: String?,
    )

    private fun resolveScoreBand(compositeScore: Int): ScoreBand = when {
        compositeScore >= 90 -> ScoreBand(
            cefrRange = "B2上位 〜 C1入口",
            lrMin = 860,
            lrMax = 940,
            speakingMin = 170,
            speakingMax = 190,
            nextRangeLabel = null,
        )
        compositeScore >= 80 -> ScoreBand(
            cefrRange = "B2中位 〜 B2上位",
            lrMin = 800,
            lrMax = 870,
            speakingMin = 155,
            speakingMax = 175,
            nextRangeLabel = "860 〜 940点（B2上位〜C1入口）",
        )
        compositeScore >= 70 -> ScoreBand(
            cefrRange = "B1上位 〜 B2入口",
            lrMin = 730,
            lrMax = 810,
            speakingMin = 140,
            speakingMax = 160,
            nextRangeLabel = "810 〜 870点（B2安定域）",
        )
        compositeScore >= 58 -> ScoreBand(
            cefrRange = "B1中位 〜 B1上位",
            lrMin = 620,
            lrMax = 720,
            speakingMin = 120,
            speakingMax = 140,
            nextRangeLabel = "730 〜 810点（B1上位〜B2入口）",
        )
        compositeScore >= 42 -> ScoreBand(
            cefrRange = "A2上位 〜 B1入口",
            lrMin = 500,
            lrMax = 610,
            speakingMin = 95,
            speakingMax = 120,
            nextRangeLabel = "620 〜 720点（B1中位〜上位）",
        )
        compositeScore >= 25 -> ScoreBand(
            cefrRange = "A2基礎 〜 A2中位",
            lrMin = 380,
            lrMax = 490,
            speakingMin = 70,
            speakingMax = 95,
            nextRangeLabel = "500 〜 610点（A2上位〜B1入口）",
        )
        else -> ScoreBand(
            cefrRange = "A1 〜 A2入口",
            lrMin = 250,
            lrMax = 380,
            speakingMin = 40,
            speakingMax = 70,
            nextRangeLabel = "380 〜 490点（A2基礎）",
        )
    }
}
