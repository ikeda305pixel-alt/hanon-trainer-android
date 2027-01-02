package com.hanontrainer.app.domain.diagnostics

import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.model.HanonUnit
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import kotlin.random.Random

data class UnitMasteryOverview(
    val unit: HanonUnit,
    val mastery: UnitMastery?,
    val isDueForSrsReview: Boolean,
) {
    val effectiveStatus: MasteryStatus?
        get() = mastery?.status

    val isGraduatedAndFresh: Boolean
        get() = mastery != null && SrsMasteryEngine.isGraduated(mastery) && !isDueForSrsReview
}

data class InterleavedPracticeItem(
    val id: String,
    val unitNumber: Int,
    val grammarTier: Int,
    val scriptId: String,
    val title: String,
    val grammarFocus: String,
    val cue: String,
    val cueJa: String,
    val answer: String,
    val answerJa: String,
    val modelSentence: String,
    val isSrsReview: Boolean,
    val modelSentenceJa: String = "",
)

/**
 * Processability Theory 準拠の「下位階層優先ロックオン＆交互練習（Interleaving）」プランナー。
 *
 * - 未定着Unitを grammarTier 昇順（Tier 1 → 2 → 3 → 4）に並べる
 * - 最下位階層の弱点 3〜4 Unit を集中ターゲットとして自動ロックオン
 * - 集中ターゲット＋SRS復習期限到来Unitのドリルを、同一Unitが連続しないようランダム交互出題する
 */
object TierWeaknessPlanner {

    fun buildOverview(
        units: List<HanonUnit>,
        masteries: Map<Int, UnitMastery>,
        nowEpochMs: Long,
    ): List<UnitMasteryOverview> =
        units
            .map { unit ->
                val m = masteries[unit.unitNumber]
                UnitMasteryOverview(
                    unit = unit,
                    mastery = m,
                    isDueForSrsReview = m != null && SrsMasteryEngine.isDueForReview(m, nowEpochMs),
                )
            }
            .sortedWith(compareBy<UnitMasteryOverview>({ it.unit.grammarTier }, { it.unit.unitNumber }))

    fun sortUnmasteredByTier(
        units: List<HanonUnit>,
        masteries: Map<Int, UnitMastery>,
        nowEpochMs: Long,
    ): List<UnitMasteryOverview> {
        val overview = buildOverview(units, masteries, nowEpochMs)
        return overview
            .filter { !it.isGraduatedAndFresh }
            .sortedWith(
                compareBy<UnitMasteryOverview>(
                    { it.unit.grammarTier },
                    { priorityRank(it) },
                    { -(it.mastery?.avgLatencyMs ?: 0L) },
                    { it.unit.unitNumber },
                )
            )
    }

    private fun priorityRank(item: UnitMasteryOverview): Int {
        val m = item.mastery
        return when {
            m?.status == MasteryStatus.UNMASTERED -> 0
            m?.status == MasteryStatus.PROCEDURAL -> 1
            item.isDueForSrsReview -> 2
            m == null -> 3
            else -> 4 // AUTOMATED だが連続2回未達（卒業前）
        }
    }

    fun selectFocusTargets(
        units: List<HanonUnit>,
        masteries: Map<Int, UnitMastery>,
        nowEpochMs: Long,
        maxTargets: Int = 4,
    ): List<UnitMasteryOverview> {
        val limit = maxTargets.coerceIn(1, 6)
        return sortUnmasteredByTier(units, masteries, nowEpochMs).take(limit)
    }

    fun buildInterleavedQueue(
        focusUnitIds: List<Int>,
        scripts: List<OriginalDrillScript>,
        dueSrsUnitIds: List<Int> = emptyList(),
        itemsPerUnit: Int = 3,
        seed: Long? = null,
    ): List<InterleavedPracticeItem> {
        val rng = seed?.let { Random(it) } ?: Random.Default
        val targetUnits = (focusUnitIds + dueSrsUnitIds).distinct()
        if (targetUnits.isEmpty()) return emptyList()

        val srsSet = dueSrsUnitIds.toSet()
        val pools = mutableMapOf<Int, MutableList<InterleavedPracticeItem>>()

        for (unitId in targetUnits) {
            val unitScripts = scripts.filter { it.unitNumber == unitId }
            val unitItems = unitScripts.flatMap { script ->
                script.items.mapIndexed { idx, item ->
                    val baseSentence = item.base.ifBlank { if (idx == 0) script.model else script.items[idx - 1].answer }
                    val baseSentenceJa = item.baseJa.ifBlank { if (idx == 0) script.modelJa else script.items[idx - 1].answerJa }
                    InterleavedPracticeItem(
                        id = "${script.id}_I${idx + 1}",
                        unitNumber = unitId,
                        grammarTier = script.grammarTier,
                        scriptId = script.id,
                        title = script.title,
                        grammarFocus = script.grammarFocus,
                        cue = item.cue,
                        cueJa = item.cueJa,
                        answer = item.answer,
                        answerJa = item.answerJa,
                        modelSentence = baseSentence,
                        isSrsReview = unitId in srsSet,
                        modelSentenceJa = baseSentenceJa,
                    )
                }
            }.shuffled(rng).take(itemsPerUnit.coerceAtLeast(1)).toMutableList()
            if (unitItems.isNotEmpty()) {
                pools[unitId] = unitItems
            }
        }

        val result = mutableListOf<InterleavedPracticeItem>()
        var lastUnitId: Int? = null
        while (pools.isNotEmpty()) {
            val nonRepeating = pools.keys.filter { it != lastUnitId }
            val candidateUnits = nonRepeating.ifEmpty { pools.keys.toList() }
            // 残弾数が多いUnitをやや優先しつつランダムに選択して連続を防止
            val maxRemaining = candidateUnits.maxOf { pools[it]!!.size }
            val heaviest = candidateUnits.filter { pools[it]!!.size == maxRemaining }
            val chosenUnit = heaviest[rng.nextInt(heaviest.size)]
            val bucket = pools[chosenUnit]!!
            result.add(bucket.removeAt(0))
            if (bucket.isEmpty()) {
                pools.remove(chosenUnit)
            }
            lastUnitId = chosenUnit
        }
        return result
    }
}
