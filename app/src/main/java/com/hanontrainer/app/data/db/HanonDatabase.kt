package com.hanontrainer.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AudioMappingEntity::class,
        DrillProgressEntity::class,
        StumblePinEntity::class,
        TranscriptSegmentEntity::class,
        UnitMasteryEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class HanonDatabase : RoomDatabase() {

    abstract fun hanonDao(): HanonDao

    companion object {
        @Volatile
        private var INSTANCE: HanonDatabase? = null

        const val MIGRATION_3_4_SQL: String =
            "CREATE TABLE IF NOT EXISTS `unit_mastery` (`unitId` INTEGER NOT NULL, `grammarTier` INTEGER NOT NULL, `status` TEXT NOT NULL, `avgLatencyMs` INTEGER NOT NULL, `consecutivePassCount` INTEGER NOT NULL, `nextReviewAtEpochMs` INTEGER NOT NULL, `srsStage` INTEGER NOT NULL, PRIMARY KEY(`unitId`))"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE drill_progress ADD COLUMN stumbleMemo TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `transcript_segments` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `drillId` TEXT NOT NULL,
                      `speedMode` TEXT NOT NULL,
                      `segmentIndex` INTEGER NOT NULL,
                      `startMs` INTEGER NOT NULL,
                      `endMs` INTEGER NOT NULL,
                      `text` TEXT NOT NULL,
                      `isEdited` INTEGER NOT NULL,
                      `modelId` TEXT NOT NULL,
                      `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transcript_segments_drillId_speedMode` ON `transcript_segments` (`drillId`, `speedMode`)"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(MIGRATION_3_4_SQL)
            }
        }

        fun getInstance(context: Context): HanonDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HanonDatabase::class.java,
                    "hanon_trainer.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
