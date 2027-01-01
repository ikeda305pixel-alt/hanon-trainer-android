package com.hanontrainer.app.domain.srs

import com.hanontrainer.app.domain.diagnostic.DiagnosticEngine
import com.hanontrainer.app.domain.model.MasteryStatus

data class UnitMastery(
    val unitId: Int,
    val grammarTier: Int,
    val status: MasteryStatus,
    val avgLatencyMs: Long,
    val consecutivePassCount: Int,
    val nextReviewAtEpochMs: Long,
    val srsStage: Int,
)

/**
 * 忘却曲線ベースの SRS（間隔反復）習熟管理エンジン。
 *
 * - 自動化判定（Pass）: 反応潜時 <= 2000ms かつ トークン一致率 >= 0.90
 * - 卒業条件: 連続 2 回 Pass で srsStage = 1（1日後）へ昇格
 * - 復習間隔: 1日 → 3日 → 7日 → 14日（最大14日）
 * - 失速/誤答（PROCEDURAL / UNMASTERED）: consecutivePassCount = 0, srsStage = 0 へリセット
 */
object SrsMasteryEngine {

    const val AUTOMATED_LATENCY_MAX_MS: Long = 2_000L
    const val AUTOMATED_MATCH_MIN: Float = 0.90f
    const val PROCEDURAL_MATCH_MIN: Float = 0.80f
    const val GRADUATION_CONSECUTIVE_PASSES: Int = 2
    const val MILLIS_PER_DAY: Long = 86_400_000L

    val SRS_INTERVAL_DAYS: List<Int> = listOf(1, 3, 7, 14)

    fun intervalDaysForStage(stage: Int): Int = when {
        stage <= 0 -> 0
        stage >= SRS_INTERVAL_DAYS.size -> SRS_INTERVAL_DAYS.last()
        else -> SRS_INTERVAL_DAYS[stage - 1]
    }

    fun recordAttempt(
        current: UnitMastery?,
        unitId: Int,
        grammarTier: Int,
        latencyMs: Long,
        matchRatio: Float,
        nowEpochMs: Long,
        statusOverride: MasteryStatus? = null,
    ): UnitMastery {
        val effectiveStatus = statusOverride ?: DiagnosticEngine.classify(
            latencyMs = latencyMs,
            matchRatio = matchRatio,
            hasSpeech = matchRatio > 0f || latencyMs >= 0L,
        )
        val isPass = if (statusOverride != null) {
            statusOverride == MasteryStatus.AUTOMATED
        } else {
            latencyMs in 0L..AUTOMATED_LATENCY_MAX_MS && matchRatio >= AUTOMATED_MATCH_MIN
        }

        val updatedAvgLatency = when {
            latencyMs < 0L -> current?.avgLatencyMs ?: 0L
            current == null || current.avgLatencyMs <= 0L -> latencyMs
            else -> (current.avgLatencyMs + latencyMs) / 2L
        }

        return if (isPass) {
            val prevConsecutive = current?.consecutivePassCount ?: 0
            val newConsecutive = prevConsecutive + 1
            val prevStage = current?.srsStage ?: 0

            val (newStage, nextReview) = when {
                prevStage >= 1 -> {
                    val advanced = (prevStage + 1).coerceAtMost(SRS_INTERVAL_DAYS.size)
                    advanced to (nowEpochMs + intervalDaysForStage(advanced) * MILLIS_PER_DAY)
                }
                newConsecutive >= GRADUATION_CONSECUTIVE_PASSES -> {
                    1 to (nowEpochMs + intervalDaysForStage(1) * MILLIS_PER_DAY)
                }
                else -> 0 to 0L
            }

            UnitMastery(
                unitId = unitId,
                grammarTier = grammarTier,
                status = MasteryStatus.AUTOMATED,
                avgLatencyMs = updatedAvgLatency,
                consecutivePassCount = newConsecutive,
                nextReviewAtEpochMs = nextReview,
                srsStage = newStage,
            )
        } else {
            UnitMastery(
                unitId = unitId,
                grammarTier = grammarTier,
                status = effectiveStatus,
                avgLatencyMs = updatedAvgLatency,
                consecutivePassCount = 0,
                nextReviewAtEpochMs = 0L,
                srsStage = 0,
            )
        }
    }

    fun isGraduated(mastery: UnitMastery): Boolean =
        mastery.srsStage >= 1 && mastery.status == MasteryStatus.AUTOMATED

    fun isDueForReview(mastery: UnitMastery, nowEpochMs: Long): Boolean =
        mastery.srsStage >= 1 && mastery.nextReviewAtEpochMs in 1L..nowEpochMs

    fun dueReviews(masteries: List<UnitMastery>, nowEpochMs: Long): List<UnitMastery> =
        masteries
            .filter { isDueForReview(it, nowEpochMs) }
            .sortedWith(
                compareBy<UnitMastery>(
                    { it.nextReviewAtEpochMs },
                    { it.grammarTier },
                    { it.unitId },
                )
            )
}
