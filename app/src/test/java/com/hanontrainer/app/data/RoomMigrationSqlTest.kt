package com.hanontrainer.app.data

import com.hanontrainer.app.data.db.HanonDatabase
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomMigrationSqlTest {

    @Test
    fun migrationChainVersionsAreContiguous() {
        assertEquals(1, HanonDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, HanonDatabase.MIGRATION_1_2.endVersion)
        assertEquals(2, HanonDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, HanonDatabase.MIGRATION_2_3.endVersion)
    }
}
