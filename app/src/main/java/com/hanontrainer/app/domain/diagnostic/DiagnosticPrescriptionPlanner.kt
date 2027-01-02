package com.hanontrainer.app.domain.diagnostic

import com.hanontrainer.app.domain.model.GrammarTier
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.MasteryStatus

/**
 * 診断結果のボトルネック特定に使用する文法ゾーン分類（Unit 0〜36）。
 */
enum class GrammarZone(
    val displayName: String,
    val unitRangeLabel: String,
) {
    FOUNDATION("英音法・基礎", "Unit 0"),
    BASIC_PATTERNS("基本5文型・基礎時制", "Unit 1〜5"),
    WH_QUESTIONS("疑問詞ゾーン", "Unit 6〜7"),
    PASSIVE("受動態ゾーン", "Unit 8〜9"),
    PRESENT_PERFECT("現在完了ゾーン", "Unit 10〜11"),
    IMPERATIVE_TAG("命令文・否定/付加疑問", "Unit 12"),
    INF_GERUND("不定詞・動名詞ゾーン", "Unit 13〜16"),
    PARTICIPLE("分詞ゾーン", "Unit 17〜19"),
    CONJUNCTIONS_THAT("接続詞・that節ゾーン", "Unit 20〜22"),
    INDIRECT_QUESTIONS("間接疑問ゾーン", "Unit 23〜24"),
    COMPARATIVES("比較ゾーン", "Unit 25〜26"),
    PAST_FUTURE_PERFECT("過去完了・未来完了ゾーン", "Unit 27〜28"),
    INDIRECT_SPEECH("間接話法・時制の一致ゾーン", "Unit 29〜30"),
    RELATIVES("関係詞ゾーン", "Unit 31〜34"),
    SUBJUNCTIVE("仮定法ゾーン", "Unit 35〜36");

    companion object {
        fun forUnit(unitNumber: Int): GrammarZone = when (unitNumber) {
            0 -> FOUNDATION
            in 1..5 -> BASIC_PATTERNS
            in 6..7 -> WH_QUESTIONS
            in 8..9 -> PASSIVE
            in 10..11 -> PRESENT_PERFECT
            12 -> IMPERATIVE_TAG
            in 13..16 -> INF_GERUND
            in 17..19 -> PARTICIPLE
            in 20..22 -> CONJUNCTIONS_THAT
            in 23..24 -> INDIRECT_QUESTIONS
            in 25..26 -> COMPARATIVES
            in 27..28 -> PAST_FUTURE_PERFECT
            in 29..30 -> INDIRECT_SPEECH
            in 31..34 -> RELATIVES
            else -> SUBJUNCTIVE
        }
    }
}

data class WeakUnitItem(
    val unitNumber: Int,
    val grammarTier: Int,
    val unitTitle: String,
    val status: MasteryStatus,
    val avgLatencyMs: Long,
    val avgMatchRatio: Float,
    val failedPromptCount: Int,
    val zoneName: String,
)

data class TierBreakdown(
    val tier: Int,
    val label: String,
    val totalCount: Int,
    val automatedCount: Int,
    val proceduralCount: Int,
    val unmasteredCount: Int,
) {
    val weakCount: Int
        get() = proceduralCount + unmasteredCount
}

data class PracticePrescription(
    val priorityUnits: List<WeakUnitItem>,
    val priorityMenuText: String,
    val dailyMixMenuText: String,
    val retestGuidanceText: String,
)

data class DiagnosticPrescriptionReport(
    val totalTested: Int,
    val automatedCount: Int,
    val proceduralCount: Int,
    val unmasteredCount: Int,
    val automationRatePercent: Int,
    val headline: String,
    val summaryLines: List<String>,
    val primaryBottleneckZone: String?,
    val tierBreakdowns: List<TierBreakdown>,
    val weakUnits: List<WeakUnitItem>,
    val prescription: PracticePrescription,
    val isAllAutomated: Boolean,
)

/**
 * 診断結果（全 Tier 1〜4）から到達レベル・最大ボトルネック・全要強化 Unit 一覧・
 * 具体的な練習ボリューム処方箋を完全オフライン（ルールベース）で自動生成するプランナー。
 */
object DiagnosticPrescriptionPlanner {

    fun analyze(results: List<DiagnosticItemResult>): DiagnosticPrescriptionReport {
        if (results.isEmpty()) {
            return DiagnosticPrescriptionReport(
                totalTested = 0,
                automatedCount = 0,
                proceduralCount = 0,
                unmasteredCount = 0,
                automationRatePercent = 0,
                headline = "診断結果がありません",
                summaryLines = listOf("診断テストを実行すると、弱点ゾーンと練習プランを自動生成します。"),
                primaryBottleneckZone = null,
                tierBreakdowns = emptyList(),
                weakUnits = emptyList(),
                prescription = PracticePrescription(
                    priorityUnits = emptyList(),
                    priorityMenuText = "クイック診断（15問）またはフル診断（36問）から開始してください。",
                    dailyMixMenuText = "診断完了後に、弱点に合わせたミックス練習が自動提案されます。",
                    retestGuidanceText = "初回診断の結果を基準に、5〜7日後の再テスト目安をご案内します。",
                ),
                isAllAutomated = false,
            )
        }

        val totalTested = results.size
        val automatedCount = results.count { it.status == MasteryStatus.AUTOMATED }
        val proceduralCount = results.count { it.status == MasteryStatus.PROCEDURAL }
        val unmasteredCount = results.count { it.status == MasteryStatus.UNMASTERED }
        val rate = ((automatedCount * 100f) / totalTested.toFloat()).toInt().coerceIn(0, 100)

        val tierBreakdowns = (1..4).mapNotNull { tier ->
            val inTier = results.filter { it.prompt.grammarTier == tier }
            if (inTier.isEmpty()) return@mapNotNull null
            TierBreakdown(
                tier = tier,
                label = GrammarTier.fromLevel(tier).shortLabel,
                totalCount = inTier.size,
                automatedCount = inTier.count { it.status == MasteryStatus.AUTOMATED },
                proceduralCount = inTier.count { it.status == MasteryStatus.PROCEDURAL },
                unmasteredCount = inTier.count { it.status == MasteryStatus.UNMASTERED },
            )
        }

        val weakUnits = results
            .groupBy { it.prompt.unitNumber }
            .mapNotNull { (unitNumber, items) ->
                val worstStatus = items.minBy { statusRank(it.status) }.status
                if (worstStatus == MasteryStatus.AUTOMATED) return@mapNotNull null
                val grammarTier = items.first().prompt.grammarTier
                val unitTitle = HanonCatalog.getCurriculumUnit(unitNumber)?.title
                    ?: items.first().prompt.unitTitle
                val validLatencies = items.map { it.latencyMs }.filter { it >= 0L }
                val avgLatencyMs = if (validLatencies.isNotEmpty()) {
                    validLatencies.average().toLong()
                } else {
                    -1L
                }
                val avgMatchRatio = items.map { it.matchRatio }.average().toFloat()
                val failedCount = items.count { it.status != MasteryStatus.AUTOMATED }
                val zone = GrammarZone.forUnit(unitNumber)
                WeakUnitItem(
                    unitNumber = unitNumber,
                    grammarTier = grammarTier,
                    unitTitle = unitTitle,
                    status = worstStatus,
                    avgLatencyMs = avgLatencyMs,
                    avgMatchRatio = avgMatchRatio,
                    failedPromptCount = failedCount,
                    zoneName = zone.displayName,
                )
            }
            .sortedWith(
                compareBy<WeakUnitItem>(
                    { it.grammarTier },
                    { statusRank(it.status) },
                    { it.unitNumber },
                )
            )

        if (weakUnits.isEmpty()) {
            return DiagnosticPrescriptionReport(
                totalTested = totalTested,
                automatedCount = automatedCount,
                proceduralCount = proceduralCount,
                unmasteredCount = unmasteredCount,
                automationRatePercent = 100,
                headline = "全Tier自動化達成！",
                summaryLines = listOf(
                    "全${totalTested}問すべて自動化済み（自動化率 100%）です。全Tier自動化達成！",
                    "現時点で弱点ボトルネックはありません。",
                    "SRS復習とUK/AU多アクセント練習で反射速度を維持しましょう。",
                ),
                primaryBottleneckZone = null,
                tierBreakdowns = tierBreakdowns,
                weakUnits = emptyList(),
                prescription = PracticePrescription(
                    priorityUnits = emptyList(),
                    priorityMenuText = "維持メニュー：UK/AU 4話者パックを1日5〜10分（シャドーイング・多アクセント適応）",
                    dailyMixMenuText = "SRS復習：期限が来たUnitのみ抜き打ちチェックして定着をキープ",
                    retestGuidanceText = "再テスト目安：14日後にフル診断（36問）で反射速度と自動化率100%を確認",
                ),
                isAllAutomated = true,
            )
        }

        val lowestWeakTier = weakUnits.first().grammarTier
        val lowestTierWeakUnits = weakUnits.filter { it.grammarTier == lowestWeakTier }
        val zoneGroups = lowestTierWeakUnits.groupBy { GrammarZone.forUnit(it.unitNumber) }
        val topZoneEntry = zoneGroups.entries.sortedWith(
            compareByDescending<Map.Entry<GrammarZone, List<WeakUnitItem>>> { entry ->
                entry.value.fold(0) { acc, item ->
                    acc + if (item.status == MasteryStatus.UNMASTERED) 3 else 1
                }
            }
                .thenByDescending { it.value.size }
                .thenBy { it.value.minOf { item -> item.unitNumber } }
        ).first()

        val bottleneckZone = topZoneEntry.key
        val bottleneckUnits = topZoneEntry.value.sortedBy { it.unitNumber }
        val bottleneckUnitListStr = bottleneckUnits.joinToString("・") { "Unit ${it.unitNumber}" }
        val primaryBottleneckZone = "${bottleneckZone.displayName}（${bottleneckUnitListStr}）"

        val tier1 = tierBreakdowns.firstOrNull { it.tier == 1 }
        val tier2 = tierBreakdowns.firstOrNull { it.tier == 2 }
        val tier1Mastered = tier1 != null && tier1.weakCount == 0
        val tier2Mastered = tier2 != null && tier2.weakCount == 0

        val line1 = when {
            tier1Mastered && tier2Mastered ->
                "基礎〜初級コア（Tier 1〜2）は自動化済み（全体自動化率 ${rate}%）です。"
            tier1Mastered ->
                "基礎の土台（Tier 1）は自動化済み（全体自動化率 ${rate}%）です。"
            tier1 != null ->
                "最下位の土台（Tier 1）に要強化が残っています（全体自動化率 ${rate}%）。"
            else ->
                "今回の診断での自動化率は ${rate}%（${automatedCount}/${totalTested}問）です。"
        }
        val line2 = "現在の最大ボトルネックは「${bottleneckZone.displayName}」（${bottleneckUnitListStr}）です。"

        val upperWeakUnits = weakUnits.filter { it.grammarTier > lowestWeakTier }
        val line3 = if (upperWeakUnits.isNotEmpty()) {
            val upperLabels = upperWeakUnits.map { "Tier ${it.grammarTier}" }.distinct().joinToString("・")
            val upperRed = upperWeakUnits.count { it.status == MasteryStatus.UNMASTERED }
            val upperOrange = upperWeakUnits.count { it.status == MasteryStatus.PROCEDURAL }
            "上位階層（${upperLabels}）にも要強化 ${upperWeakUnits.size} Unit（未定着 ${upperRed}・遅延 ${upperOrange}）があるため、下位階層から順に潰しましょう。"
        } else {
            val remainingRed = weakUnits.count { it.status == MasteryStatus.UNMASTERED }
            val remainingOrange = weakUnits.count { it.status == MasteryStatus.PROCEDURAL }
            "要強化は全 ${weakUnits.size} Unit（未定着 ${remainingRed}・遅延 ${remainingOrange}）に絞られています。"
        }

        val priorityUnits = if (lowestTierWeakUnits.size == 2) {
            lowestTierWeakUnits
        } else {
            weakUnits.take(3)
        }
        val priorityNames = priorityUnits.joinToString("・") { "Unit ${it.unitNumber}" }
        val failedPromptTotal = results.count { it.status != MasteryStatus.AUTOMATED }

        val prescription = when {
            weakUnits.size <= 3 -> PracticePrescription(
                priorityUnits = priorityUnits,
                priorityMenuText = "最優先（${priorityNames}）：1日8〜10分（各 Unit 2〜3周）× 3〜4日",
                dailyMixMenuText = "並行メニュー：毎日1回『弱点ミックス練習（今回引っかかった ${failedPromptTotal} 問）』を 3分",
                retestGuidanceText = "再テスト目安：4〜5日後にフル診断（36問）を再実行して自動化率 90%超を目指す",
            )
            weakUnits.size <= 8 -> PracticePrescription(
                priorityUnits = priorityUnits,
                priorityMenuText = "最優先（${priorityNames}）：1日10分（各 Unit 2〜3周）× 4〜5日",
                dailyMixMenuText = "並行メニュー：毎日1回『弱点ミックス練習（今回引っかかった ${failedPromptTotal} 問）』を 3〜5分",
                retestGuidanceText = "再テスト目安：5〜7日後にフル診断（36問）を再実行して自動化率 90%超を目指す",
            )
            else -> PracticePrescription(
                priorityUnits = priorityUnits,
                priorityMenuText = "最優先（${priorityNames}）：1日12〜15分（各 Unit 3周）× 5〜7日（まずこの${priorityUnits.size} Unitに集中）",
                dailyMixMenuText = "並行メニュー：毎日1回『弱点ミックス練習（今回引っかかった ${failedPromptTotal} 問）』を 5分",
                retestGuidanceText = "再テスト目安：7日後にフル診断（36問）を再実行して最下位Tierの自動化率 85%超を目指す",
            )
        }

        val headline = "ボトルネック特定：${bottleneckZone.displayName}"

        return DiagnosticPrescriptionReport(
            totalTested = totalTested,
            automatedCount = automatedCount,
            proceduralCount = proceduralCount,
            unmasteredCount = unmasteredCount,
            automationRatePercent = rate,
            headline = headline,
            summaryLines = listOf(line1, line2, line3),
            primaryBottleneckZone = primaryBottleneckZone,
            tierBreakdowns = tierBreakdowns,
            weakUnits = weakUnits,
            prescription = prescription,
            isAllAutomated = false,
        )
    }

    private fun statusRank(status: MasteryStatus): Int = when (status) {
        MasteryStatus.UNMASTERED -> 0
        MasteryStatus.PROCEDURAL -> 1
        MasteryStatus.AUTOMATED -> 2
    }
}
