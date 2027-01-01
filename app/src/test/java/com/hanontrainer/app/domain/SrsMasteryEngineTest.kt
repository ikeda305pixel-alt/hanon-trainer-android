package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsMasteryEngineTest {

    private val day = SrsMasteryEngine.MILLIS_PER_DAY

    @Test
    fun graduatesAfterTwoConsecutivePassesAndFollows1_3_7_14Schedule() {
        val t0 = 1_700_000_000_000L

        // 1st pass: AUTOMATED, not yet graduated (srsStage = 0)
        val after1 = SrsMasteryEngine.recordAttempt(
            current = null,
            unitId = 1,
            grammarTier = 1,
            latencyMs = 1_400L,
            matchRatio = 0.95f,
            nowEpochMs = t0,
        )
        assertEquals(MasteryStatus.AUTOMATED, after1.status)
        assertEquals(1, after1.consecutivePassCount)
        assertEquals(0, after1.srsStage)
        assertEquals(0L, after1.nextReviewAtEpochMs)
        assertFalse(SrsMasteryEngine.isGraduated(after1))

        // 2nd consecutive pass: graduates to stage 1 (1 day)
        val after2 = SrsMasteryEngine.recordAttempt(
            current = after1,
            unitId = 1,
            grammarTier = 1,
            latencyMs = 1_200L,
            matchRatio = 1.0f,
            nowEpochMs = t0 + 1_000L,
        )
        assertEquals(2, after2.consecutivePassCount)
        assertEquals(1, after2.srsStage)
        assertEquals(t0 + 1_000L + 1 * day, after2.nextReviewAtEpochMs)
        assertTrue(SrsMasteryEngine.isGraduated(after2))

        // 3rd pass -> stage 2 (3 days)
        val t2 = after2.nextReviewAtEpochMs
        val after3 = SrsMasteryEngine.recordAttempt(after2, 1, 1, 1_100L, 0.95f, t2)
        assertEquals(2, after3.srsStage)
        assertEquals(t2 + 3 * day, after3.nextReviewAtEpochMs)

        // 4th pass -> stage 3 (7 days)
        val t3 = after3.nextReviewAtEpochMs
        val after4 = SrsMasteryEngine.recordAttempt(after3, 1, 1, 1_000L, 1.0f, t3)
        assertEquals(3, after4.srsStage)
        assertEquals(t3 + 7 * day, after4.nextReviewAtEpochMs)

        // 5th pass -> stage 4 (14 days)
        val t4 = after4.nextReviewAtEpochMs
        val after5 = SrsMasteryEngine.recordAttempt(after4, 1, 1, 900L, 1.0f, t4)
        assertEquals(4, after5.srsStage)
        assertEquals(t4 + 14 * day, after5.nextReviewAtEpochMs)

        // 6th pass -> capped at stage 4 (14 days)
        val t5 = after5.nextReviewAtEpochMs
        val after6 = SrsMasteryEngine.recordAttempt(after5, 1, 1, 900L, 1.0f, t5)
        assertEquals(4, after6.srsStage)
        assertEquals(t5 + 14 * day, after6.nextReviewAtEpochMs)
    }

    @Test
    fun failOrDelayResetsConsecutiveCountAndSrsStage() {
        val t0 = 1_700_000_000_000L
        val graduated = UnitMastery(
            unitId = 6,
            grammarTier = 2,
            status = MasteryStatus.AUTOMATED,
            avgLatencyMs = 1_100L,
            consecutivePassCount = 3,
            nextReviewAtEpochMs = t0 + 3 * day,
            srsStage = 2,
        )

        val relapsed = SrsMasteryEngine.recordAttempt(
            current = graduated,
            unitId = 6,
            grammarTier = 2,
            latencyMs = 2_400L,
            matchRatio = 0.90f,
            nowEpochMs = t0 + 3 * day,
        )
        assertEquals(MasteryStatus.PROCEDURAL, relapsed.status)
        assertEquals(0, relapsed.consecutivePassCount)
        assertEquals(0, relapsed.srsStage)
        assertEquals(0L, relapsed.nextReviewAtEpochMs)
        assertFalse(SrsMasteryEngine.isGraduated(relapsed))
    }

    @Test
    fun dueReviewsFiltersAndSortsExpiredItemsOnly() {
        val now = 1_700_000_000_000L
        val dueLate = UnitMastery(20, 3, MasteryStatus.AUTOMATED, 1_200L, 2, now - 10_000L, 1)
        val dueEarly = UnitMastery(2, 1, MasteryStatus.AUTOMATED, 1_100L, 2, now - 50_000L, 1)
        val notDue = UnitMastery(5, 1, MasteryStatus.AUTOMATED, 1_000L, 2, now + 86_400_000L, 1)
        val ungraduated = UnitMastery(3, 1, MasteryStatus.UNMASTERED, 3_000L, 0, 0L, 0)

        val due = SrsMasteryEngine.dueReviews(listOf(dueLate, notDue, ungraduated, dueEarly), now)
        assertEquals(listOf(2, 20), due.map { it.unitId })
    }
}
