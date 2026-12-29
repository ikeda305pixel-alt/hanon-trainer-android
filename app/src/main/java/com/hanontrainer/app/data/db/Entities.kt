package com.hanontrainer.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_mappings",
    primaryKeys = ["drillId", "speedMode"],
)
data class AudioMappingEntity(
    val drillId: String,
    val speedMode: String,
    val uriOrPath: String,
    val isLocalFile: Boolean,
    val originalName: String,
    val importedAt: Long,
)

@Entity(tableName = "drill_progress")
data class DrillProgressEntity(
    @PrimaryKey val drillId: String,
    val ratingName: String,
    val stumbleCount: Int,
    val playCount: Int,
    val lastPlayedAt: Long,
    val stumbleMemo: String = "",
)

@Entity(
    tableName = "stumble_pins",
    indices = [Index("drillId"), Index("createdAt")],
)
data class StumblePinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val drillId: String,
    val speedMode: String,
    val positionMs: Long,
    val note: String,
    val createdAt: Long,
)
