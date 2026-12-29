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

data class AttentionFocus(
    val summary: WeaknessSummary,
    val priorityReason: String,
    val recommendedDrillId: String?,
    val recommendedAccentUnit: Int?,
)

/**
 * つまずき履歴（◎/△/×・詰まり回数・ピン数・直近度・Unit横断度）から
 * 「今もっとも注意を向けるべき根本弱点（Attention Focus）」と TOP N を算出する。
 */
object WeaknessAggregator {

    private const val WEIGHT_POOR = 3.0
    private const val WEIGHT_FAIR = 1.5
    private const val WEIGHT_STUMBLE = 0.8
    private const val WEIGHT_PIN = 1.4

    private const val MILLIS_24H = 24L * 60L * 60L * 1_000L
    private const val MILLIS_7D = 7L * MILLIS_24H

    fun rankWeakTags(
        drills: List<HanonDrill>,
        progressMap: Map<String, DrillProgressSnapshot>,
        pinCountByDrill: Map<String, Int>,
        topN: Int = 3,
        nowMs: Long = System.currentTimeMillis(),
        pinTimestampsByDrill: Map<String, List<Long>> = emptyMap(),
    ): List<WeaknessSummary> {
        data class Accumulator(
            var baseScore: Double = 0.0,
            val drillIds: LinkedHashSet<String> = linkedSetOf(),
            val units: LinkedHashSet<Int> = linkedSetOf(),
            var poorCount: Int = 0,
            var fairCount: Int = 0,
            var stumbleTotal: Int = 0,
            var pinTotal: Int = 0,
            var hasRecent24h: Boolean = false,
            var hasRecent7d: Boolean = false,
        )

        val buckets = mutableMapOf<LinguisticTag, Accumulator>()

        for (drill in drills) {
            val progress = progressMap[drill.id]
            val rating = progress?.rating ?: DrillRating.NONE
            val stumbles = progress?.stumbleCount ?: 0
            val pins = pinCountByDrill[drill.id] ?: 0

            val rawDrillScore = drillRawScore(rating, stumbles, pins)
            if (rawDrillScore <= 0.0) continue

            val latestPinTs = pinTimestampsByDrill[drill.id]?.maxOrNull() ?: 0L
            val latestTs = maxOf(progress?.lastPlayedAt ?: 0L, latestPinTs)
            val recencyMultiplier = when {
                latestTs > 0L && nowMs >= latestTs && (nowMs - latestTs) <= MILLIS_24H -> 1.35
                latestTs > 0L && nowMs >= latestTs && (nowMs - latestTs) <= MILLIS_7D -> 1.15
                else -> 1.0
            }

            val weightedScore = rawDrillScore * recencyMultiplier

            for (tag in drill.tags) {
                val acc = buckets.getOrPut(tag) { Accumulator() }
                acc.baseScore += weightedScore
                acc.drillIds.add(drill.id)
                acc.units.add(drill.unitNumber)
                if (rating == DrillRating.POOR) acc.poorCount += 1
                if (rating == DrillRating.FAIR) acc.fairCount += 1
                acc.stumbleTotal += stumbles
                acc.pinTotal += pins
                if (recencyMultiplier >= 1.35) acc.hasRecent24h = true
                else if (recencyMultiplier >= 1.15) acc.hasRecent7d = true
            }
        }

        return buckets.entries
            .map { (tag, acc) ->
                val crossUnitMultiplier = 1.0 + 0.15 * (acc.units.size - 1).coerceAtLeast(0)
                WeaknessSummary(
                    tag = tag,
                    score = acc.baseScore * crossUnitMultiplier,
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

    fun computeAttentionFocus(
        drills: List<HanonDrill>,
        progressMap: Map<String, DrillProgressSnapshot>,
        pinCountByDrill: Map<String, Int>,
        pinTimestampsByDrill: Map<String, List<Long>> = emptyMap(),
        nowMs: Long = System.currentTimeMillis(),
    ): AttentionFocus? {
        val top = rankWeakTags(
            drills = drills,
            progressMap = progressMap,
            pinCountByDrill = pinCountByDrill,
            topN = 1,
            nowMs = nowMs,
            pinTimestampsByDrill = pinTimestampsByDrill,
        ).firstOrNull() ?: return null

        val drillById = drills.associateBy { it.id }
        val scoredDrills = top.affectedDrillIds.mapNotNull { id ->
            val drill = drillById[id] ?: return@mapNotNull null
            val p = progressMap[id]
            val rating = p?.rating ?: DrillRating.NONE
            val stumbles = p?.stumbleCount ?: 0
            val pins = pinCountByDrill[id] ?: 0
            Triple(drill, drillRawScore(rating, stumbles, pins), p?.lastPlayedAt ?: 0L)
        }.sortedWith(
            compareByDescending<Triple<HanonDrill, Double, Long>> { it.second }
                .thenByDescending { it.third }
        )

        val recommendedDrill = scoredDrills.firstOrNull()?.first
        val recommendedAccentUnit = scoredDrills
            .firstOrNull { it.first.unitNumber in 1..19 }
            ?.first?.unitNumber
            ?: top.affectedUnits.firstOrNull { it in 1..19 }

        val reasonParts = mutableListOf<String>()
        if (top.affectedUnits.size >= 2) {
            reasonParts.add("${top.affectedUnits.size}ユニット横断で共通発生")
        }
        if (top.pinTotal > 0) {
            reasonParts.add("📍ピン ${top.pinTotal} 箇所")
        }
        if (top.poorCount > 0) {
            reasonParts.add("×評価 ${top.poorCount} 件")
        } else if (top.fairCount > 0) {
            reasonParts.add("△評価 ${top.fairCount} 件")
        }
        if (top.stumbleTotal > 0) {
            reasonParts.add("詰まり計 ${top.stumbleTotal} 回")
        }
        val priorityReason = if (reasonParts.isNotEmpty()) {
            reasonParts.joinToString("・")
        } else {
            "直近の学習履歴で優先度1位"
        }

        return AttentionFocus(
            summary = top,
            priorityReason = priorityReason,
            recommendedDrillId = recommendedDrill?.id,
            recommendedAccentUnit = recommendedAccentUnit,
        )
    }

    private fun drillRawScore(rating: DrillRating, stumbles: Int, pins: Int): Double =
        when (rating) {
            DrillRating.POOR -> WEIGHT_POOR
            DrillRating.FAIR -> WEIGHT_FAIR
            else -> 0.0
        } + stumbles * WEIGHT_STUMBLE + pins * WEIGHT_PIN
}
