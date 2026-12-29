package com.hanontrainer.app.domain.diagnostics

import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonDrill
import com.hanontrainer.app.domain.model.LinguisticTag

data class WeaknessSummary(
    val tag: LinguisticTag,
    val score: Double,
    val affectedDrillIds: List<String>,
    val affectedUnits: List<Int>,
    val poorCount: Int,
    val fairCount: Int,
    val stumbleTotal: Int,
    val pinTotal: Int,
)

/**
 * つまずき履歴（◎/△/×・詰まり回数・ピン数）から Unit 横断で根本弱点 TOP N を算出する。
 */
object WeaknessAggregator {

    private const val WEIGHT_POOR = 3.0
    private const val WEIGHT_FAIR = 1.5
    private const val WEIGHT_STUMBLE = 0.7
    private const val WEIGHT_PIN = 1.0

    fun rankWeakTags(
        drills: List<HanonDrill>,
        progressMap: Map<String, DrillProgressSnapshot>,
        pinCountByDrill: Map<String, Int>,
        topN: Int = 3,
    ): List<WeaknessSummary> {
        data class Accumulator(
            var score: Double = 0.0,
            val drillIds: LinkedHashSet<String> = linkedSetOf(),
            val units: LinkedHashSet<Int> = linkedSetOf(),
            var poorCount: Int = 0,
            var fairCount: Int = 0,
            var stumbleTotal: Int = 0,
            var pinTotal: Int = 0,
        )

        val buckets = mutableMapOf<LinguisticTag, Accumulator>()

        for (drill in drills) {
            val progress = progressMap[drill.id]
            val rating = progress?.rating ?: DrillRating.NONE
            val stumbles = progress?.stumbleCount ?: 0
            val pins = pinCountByDrill[drill.id] ?: 0

            val drillScore = when (rating) {
                DrillRating.POOR -> WEIGHT_POOR
                DrillRating.FAIR -> WEIGHT_FAIR
                else -> 0.0
            } + stumbles * WEIGHT_STUMBLE + pins * WEIGHT_PIN

            if (drillScore <= 0.0) continue

            for (tag in drill.tags) {
                val acc = buckets.getOrPut(tag) { Accumulator() }
                acc.score += drillScore
                acc.drillIds.add(drill.id)
                acc.units.add(drill.unitNumber)
                if (rating == DrillRating.POOR) acc.poorCount += 1
                if (rating == DrillRating.FAIR) acc.fairCount += 1
                acc.stumbleTotal += stumbles
                acc.pinTotal += pins
            }
        }

        return buckets.entries
            .map { (tag, acc) ->
                WeaknessSummary(
                    tag = tag,
                    score = acc.score,
                    affectedDrillIds = acc.drillIds.toList(),
                    affectedUnits = acc.units.sorted(),
                    poorCount = acc.poorCount,
                    fairCount = acc.fairCount,
                    stumbleTotal = acc.stumbleTotal,
                    pinTotal = acc.pinTotal,
                )
            }
            .sortedWith(
                compareByDescending<WeaknessSummary> { it.score }
                    .thenByDescending { it.affectedUnits.size }
                    .thenBy { it.tag.ordinal }
            )
            .take(topN)
    }
}
