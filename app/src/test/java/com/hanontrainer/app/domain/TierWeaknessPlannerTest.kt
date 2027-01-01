package com.hanontrainer.app.domain

import com.hanontrainer.app.data.accent.OriginalCueItem
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.diagnostics.TierWeaknessPlanner
import com.hanontrainer.app.domain.model.HanonPart
import com.hanontrainer.app.domain.model.HanonUnit
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TierWeaknessPlannerTest {

    private val now = 1_700_000_000_000L

    private val sampleUnits = listOf(
        HanonUnit(31, HanonPart.STANDARD_TIER4, "関係詞", 2, false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(20, HanonPart.STANDARD_TIER3, "接続詞", 2, false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(1, HanonPart.PART1, "SV", 9, true, grammarTier = 1),
        HanonUnit(2, HanonPart.PART1, "SVC", 6, true, grammarTier = 1),
        HanonUnit(6, HanonPart.PART2, "疑問詞", 9, true, grammarTier = 2),
        HanonUnit(8, HanonPart.PART2, "受動態", 4, true, grammarTier = 2),
    )

    @Test
    fun sortsUnmasteredByAscendingGrammarTierAndSkipsFreshGraduated() {
        val masteries = mapOf(
            // Unit 1 graduated and NOT due -> should be excluded
            1 to UnitMastery(1, 1, MasteryStatus.AUTOMATED, 1_100L, 2, now + SrsMasteryEngine.MILLIS_PER_DAY, 1),
            2 to UnitMastery(2, 1, MasteryStatus.PROCEDURAL, 2_500L, 0, 0L, 0),
            6 to UnitMastery(6, 2, MasteryStatus.UNMASTERED, 3_000L, 0, 0L, 0),
            8 to UnitMastery(8, 2, MasteryStatus.PROCEDURAL, 2_200L, 0, 0L, 0),
            20 to UnitMastery(20, 3, MasteryStatus.UNMASTERED, 3_500L, 0, 0L, 0),
            31 to UnitMastery(31, 4, MasteryStatus.UNMASTERED, 4_000L, 0, 0L, 0),
        )

        val sorted = TierWeaknessPlanner.sortUnmasteredByTier(sampleUnits, masteries, now)
        assertEquals(listOf(2, 6, 8, 20, 31), sorted.map { it.unit.unitNumber })

        val focus = TierWeaknessPlanner.selectFocusTargets(sampleUnits, masteries, now, maxTargets = 4)
        assertEquals(listOf(2, 6, 8, 20), focus.map { it.unit.unitNumber })
    }

    @Test
    fun interleavedQueueAvoidsConsecutiveSameUnitAndMarksSrsItems() {
        val scripts = listOf(1, 2, 6, 20).map { u ->
            OriginalDrillScript(
                id = "U${u}_P1",
                unitNumber = u,
                patternIndex = 1,
                title = "Unit $u",
                grammarFocus = "focus",
                model = "Model $u.",
                grammarTier = if (u <= 2) 1 else if (u <= 19) 2 else 3,
                items = listOf(
                    OriginalCueItem(cue = "c1", answer = "a1"),
                    OriginalCueItem(cue = "c2", answer = "a2"),
                    OriginalCueItem(cue = "c3", answer = "a3"),
                ),
            )
        }

        val queue = TierWeaknessPlanner.buildInterleavedQueue(
            focusUnitIds = listOf(1, 2, 6),
            scripts = scripts,
            dueSrsUnitIds = listOf(20),
            itemsPerUnit = 3,
            seed = 123L,
        )
        assertEquals(12, queue.size)
        assertTrue(queue.filter { it.unitNumber == 20 }.all { it.isSrsReview })
        assertTrue(queue.filter { it.unitNumber != 20 }.none { it.isSrsReview })

        for (i in 1 until queue.size) {
            assertTrue(
                "Consecutive duplicate unit at index $i: ${queue[i].unitNumber}",
                queue[i].unitNumber != queue[i - 1].unitNumber,
            )
        }
    }
}
