package com.hanontrainer.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AudioMappingEntity::class,
        DrillProgressEntity::class,
        StumblePinEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HanonDatabase : RoomDatabase() {

    abstract fun hanonDao(): HanonDao

    companion object {
        @Volatile
        private var INSTANCE: HanonDatabase? = null

        fun getInstance(context: Context): HanonDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HanonDatabase::class.java,
                    "hanon_trainer.db",
                ).build().also { INSTANCE = it }
            }
    }
}
