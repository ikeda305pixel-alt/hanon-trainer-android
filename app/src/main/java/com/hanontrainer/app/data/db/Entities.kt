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

@Entity(
    tableName = "transcript_segments",
    indices = [Index(value = ["drillId", "speedMode"])],
)
data class TranscriptSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val drillId: String,
    val speedMode: String,
    val segmentIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isEdited: Boolean = false,
    val modelId: String,
    val updatedAt: Long,
)

@Entity(tableName = "unit_mastery")
data class UnitMasteryEntity(
    @PrimaryKey val unitId: Int,
    val grammarTier: Int,
    val status: String,
    val avgLatencyMs: Long,
    val consecutivePassCount: Int,
    val nextReviewAtEpochMs: Long,
    val srsStage: Int,
)
