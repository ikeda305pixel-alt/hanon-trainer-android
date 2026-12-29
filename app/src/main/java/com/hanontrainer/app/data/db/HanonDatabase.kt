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
    ],
    version = 2,
    exportSchema = false,
)
abstract class HanonDatabase : RoomDatabase() {

    abstract fun hanonDao(): HanonDao

    companion object {
        @Volatile
        private var INSTANCE: HanonDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE drill_progress ADD COLUMN stumbleMemo TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): HanonDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HanonDatabase::class.java,
                    "hanon_trainer.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
