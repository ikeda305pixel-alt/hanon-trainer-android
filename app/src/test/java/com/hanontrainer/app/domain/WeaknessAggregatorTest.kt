package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.diagnostics.WeaknessAggregator
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaknessAggregatorTest {

    @Test
    fun ranksCrossUnitWeakTagsTop3Correctly() {
        val progress = mapOf(
            // Unit 6 & 7: WH_MOVEMENT + AUX_INVERSION に × と詰まりが集中
            "U6_05" to DrillProgressSnapshot("U6_05", DrillRating.POOR, stumbleCount = 3, playCount = 4, lastPlayedAt = 1L),
            "U7_02" to DrillProgressSnapshot("U7_02", DrillRating.FAIR, stumbleCount = 2, playCount = 2, lastPlayedAt = 2L),
            // Unit 14: INF_VS_GERUND
            "U14_03" to DrillProgressSnapshot("U14_03", DrillRating.POOR, stumbleCount = 1, playCount = 2, lastPlayedAt = 3L),
            // Unit 8: PASSIVE_VOICE
            "U8_01" to DrillProgressSnapshot("U8_01", DrillRating.GOOD, stumbleCount = 0, playCount = 5, lastPlayedAt = 4L),
        )
        val pins = mapOf(
            "U6_05" to 2,
            "U7_02" to 1,
        )

        val top3 = WeaknessAggregator.rankWeakTags(
            drills = HanonCatalog.drills,
            progressMap = progress,
            pinCountByDrill = pins,
            topN = 3,
        )

        assertEquals(3, top3.size)
        val topTagSet = top3.map { it.tag }.toSet()
        assertTrue(LinguisticTag.WH_MOVEMENT in topTagSet)
        assertTrue(LinguisticTag.AUX_INVERSION in topTagSet)
        assertEquals(listOf(6, 7), top3.first { it.tag == LinguisticTag.WH_MOVEMENT }.affectedUnits)
    }

    @Test
    fun appliesRecencyBoostAndComputesAttentionFocus() {
        val now = 10_000_000_000L
        val thirtyDaysAgo = now - 30L * 24L * 60L * 60L * 1_000L
        val oneHourAgo = now - 60L * 60L * 1_000L

        val progress = mapOf(
            // 古い Unit 14 の ×
            "U14_02" to DrillProgressSnapshot("U14_02", DrillRating.POOR, stumbleCount = 0, playCount = 2, lastPlayedAt = thirtyDaysAgo),
            // 直近の Unit 8 & 9 の受動態に ×/△ + ピンが集中
            "U8_03" to DrillProgressSnapshot("U8_03", DrillRating.POOR, stumbleCount = 1, playCount = 3, lastPlayedAt = oneHourAgo),
            "U9_01" to DrillProgressSnapshot("U9_01", DrillRating.FAIR, stumbleCount = 0, playCount = 1, lastPlayedAt = thirtyDaysAgo),
        )
        val pins = mapOf("U8_03" to 2)
        val pinTs = mapOf("U8_03" to listOf(oneHourAgo))

        val focus = WeaknessAggregator.computeAttentionFocus(
            drills = HanonCatalog.drills,
            progressMap = progress,
            pinCountByDrill = pins,
            pinTimestampsByDrill = pinTs,
            nowMs = now,
        )
        assertNotNull(focus)
        assertEquals(LinguisticTag.PASSIVE_VOICE, focus!!.summary.tag)
        assertEquals("U8_03", focus.recommendedDrillId)
        assertEquals(8, focus.recommendedAccentUnit)
        assertTrue(focus.priorityReason.contains("ピン"))
        assertTrue(focus.priorityReason.contains("2ユニット横断"))
    }

    @Test
    fun returnsEmptyWhenNoStrugglesRecorded() {
        val top3 = WeaknessAggregator.rankWeakTags(
            drills = HanonCatalog.drills,
            progressMap = emptyMap(),
            pinCountByDrill = emptyMap(),
            topN = 3,
        )
        assertTrue(top3.isEmpty())
        assertNull(
            WeaknessAggregator.computeAttentionFocus(
                drills = HanonCatalog.drills,
                progressMap = emptyMap(),
                pinCountByDrill = emptyMap(),
            )
        )
    }
}
