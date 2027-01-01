package com.hanontrainer.app.data

import com.hanontrainer.app.data.db.HanonDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomMigrationSqlTest {

    @Test
    fun migrationChainVersionsAreContiguous() {
        assertEquals(1, HanonDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, HanonDatabase.MIGRATION_1_2.endVersion)
        assertEquals(2, HanonDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, HanonDatabase.MIGRATION_2_3.endVersion)
        assertEquals(3, HanonDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, HanonDatabase.MIGRATION_3_4.endVersion)
    }

    @Test
    fun migration3To4CreatesUnitMasteryTableWithRequiredColumns() {
        val sql = HanonDatabase.MIGRATION_3_4_SQL
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `unit_mastery`"))
        val requiredColumns = listOf(
            "`unitId`",
            "`grammarTier`",
            "`status`",
            "`avgLatencyMs`",
            "`consecutivePassCount`",
            "`nextReviewAtEpochMs`",
            "`srsStage`",
            "PRIMARY KEY(`unitId`)",
        )
        for (col in requiredColumns) {
            assertTrue("MIGRATION_3_4_SQL missing $col", sql.contains(col))
        }
    }
}
