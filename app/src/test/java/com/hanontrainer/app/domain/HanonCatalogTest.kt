package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.SpeedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HanonCatalogTest {

    @Test
    fun catalogHasExactOfficialCounts() {
        assertEquals(20, HanonCatalog.units.size)
        assertEquals(134, HanonCatalog.TOTAL_DRILLS)
        assertEquals(134, HanonCatalog.drills.size)
        assertEquals(253, HanonCatalog.EXPECTED_OFFICIAL_AUDIO_COUNT)

        val computedAudioCount = HanonCatalog.drills.sumOf {
            HanonCatalog.availableSpeedModes(it).size
        }
        assertEquals(253, computedAudioCount)
    }

    @Test
    fun unit0Has15StandardDrillsAndUnit1To19HaveSlowNatural() {
        val u0 = HanonCatalog.drillsInUnit(0)
        assertEquals(15, u0.size)
        assertTrue(u0.all { !it.hasSlowNatural })
        assertTrue(u0.all { HanonCatalog.availableSpeedModes(it) == listOf(SpeedMode.STANDARD) })

        val rest = HanonCatalog.drills.filter { it.unitNumber >= 1 }
        assertEquals(119, rest.size)
        assertTrue(rest.all { it.hasSlowNatural })
        assertFalse(rest.any { it.tags.isEmpty() })
    }

    @Test
    fun everyDrillIdIsUniqueAndTagged() {
        val ids = HanonCatalog.drills.map { it.id }.toSet()
        assertEquals(HanonCatalog.TOTAL_DRILLS, ids.size)
        assertTrue(
            HanonCatalog.drills.all {
                it.tags.isNotEmpty() && it.slotPattern.isNotBlank() && it.transformSchema.isNotBlank()
            }
        )
    }
}
