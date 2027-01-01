package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardDrillCatalogTest {

    private fun resolveAssetFile(): File {
        val candidates = listOf(
            File("src/main/assets/standard_drills_rich.json"),
            File("app/src/main/assets/standard_drills_rich.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("standard_drills_rich.json not found from ${File(".").absolutePath}")
    }

    @Test
    fun allCurriculumUnitsCoverUnits0To36WithTiers1To4() {
        val all = HanonCatalog.allCurriculumUnits
        assertEquals(37, all.size)
        assertEquals((0..36).toList(), all.map { it.unitNumber })
        assertTrue(all.filter { it.unitNumber in 0..5 }.all { it.grammarTier == 1 })
        assertTrue(all.filter { it.unitNumber in 6..19 }.all { it.grammarTier == 2 })
        assertTrue(all.filter { it.unitNumber in 20..30 }.all { it.grammarTier == 3 && it.isStandardExtension })
        assertTrue(all.filter { it.unitNumber in 31..36 }.all { it.grammarTier == 4 && it.isStandardExtension })
    }

    @Test
    fun standardDrillsJsonContains34ValidDrillsAcrossUnits20To36() {
        val text = resolveAssetFile().readText(Charsets.UTF_8)
        @Suppress("UNCHECKED_CAST")
        val idMatches = Regex(""""id"\s*:\s*"(U\d+_P\d+)"""").findAll(text).map { it.groupValues[1] }.toList()
        assertEquals("Expected 34 standard drills", 34, idMatches.size)
        assertEquals(34, idMatches.toSet().size)

        val validTags = LinguisticTag.entries.map { it.name }.toSet()
        for (u in 20..36) {
            assertTrue("Missing U${u}_P1", "U${u}_P1" in idMatches)
            assertTrue("Missing U${u}_P2", "U${u}_P2" in idMatches)
        }

        val tagBlocks = Regex(""""tags"\s*:\s*\[([^\]]+)]""").findAll(text).toList()
        assertEquals(34, tagBlocks.size)
        for (block in tagBlocks) {
            val tags = Regex(""""([A-Z_]+)"""").findAll(block.groupValues[1]).map { it.groupValues[1] }.toList()
            assertTrue("Drill tags must not be empty", tags.isNotEmpty())
            for (tag in tags) {
                assertTrue("Invalid tag $tag", tag in validTags)
            }
        }
    }
}
