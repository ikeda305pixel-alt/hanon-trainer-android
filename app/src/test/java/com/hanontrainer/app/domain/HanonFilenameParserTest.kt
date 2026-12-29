package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.audio.HanonFilenameParser
import com.hanontrainer.app.domain.model.SpeedMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HanonFilenameParserTest {

    @Test
    fun parsesUnit0Patterns() {
        val samples = listOf(
            "Unit0.1.mp3" to "U0_01",
            "Unit0.15.mp3" to "U0_15",
            "Unit00_01.mp3" to "U0_01",
            "u0-7.mp3" to "U0_07",
            "hanon/Unit 0/Unit0.03.mp3" to "U0_03",
            "Unit0/12.mp3" to "U0_12",
        )
        for ((path, expectedId) in samples) {
            val parsed = HanonFilenameParser.parse(path)
            assertNotNull("Failed to parse: $path", parsed)
            assertEquals(expectedId, parsed!!.drillId)
            assertEquals(SpeedMode.STANDARD, parsed.speedMode)
        }
    }

    @Test
    fun parsesSlowAndNaturalPatterns() {
        val cases = listOf(
            Triple("Unit1.01_slow.mp3", "U1_01", SpeedMode.SLOW),
            Triple("Unit1.01_natural.mp3", "U1_01", SpeedMode.NATURAL),
            Triple("Unit01_09_s.mp3", "U1_09", SpeedMode.SLOW),
            Triple("Unit01-09-n.mp3", "U1_09", SpeedMode.NATURAL),
            Triple("1.02_slow.mp3", "U1_02", SpeedMode.SLOW),
            Triple("01_02_natural.mp3", "U1_02", SpeedMode.NATURAL),
            Triple("Unit4/05_slow.mp3", "U4_05", SpeedMode.SLOW),
            Triple("Unit4/slow/Unit4.05.mp3", "U4_05", SpeedMode.SLOW),
            Triple("natural/Unit19.04.mp3", "U19_04", SpeedMode.NATURAL),
            Triple("Unit12.08(natural).mp3", "U12_08", SpeedMode.NATURAL),
            Triple("hanon_shokyu/Unit7/Unit7.11_slow.mp3", "U7_11", SpeedMode.SLOW),
        )
        for ((path, expectedId, expectedMode) in cases) {
            val parsed = HanonFilenameParser.parse(path)
            assertNotNull("Failed to parse: $path", parsed)
            assertEquals("drill mismatch for $path", expectedId, parsed!!.drillId)
            assertEquals("mode mismatch for $path", expectedMode, parsed.speedMode)
        }
    }

    @Test
    fun rejectsMacJunkNonAudioAndOutOfRange() {
        assertNull(HanonFilenameParser.parse("__MACOSX/Unit1.01_slow.mp3"))
        assertNull(HanonFilenameParser.parse("Unit1/._Unit1.01_slow.mp3"))
        assertNull(HanonFilenameParser.parse("README.txt"))
        assertNull(HanonFilenameParser.parse("Unit0.16.mp3"))
        assertNull(HanonFilenameParser.parse("Unit17.04_slow.mp3"))
        assertNull(HanonFilenameParser.parse("Unit20.01_slow.mp3"))
    }
}
