package com.hanontrainer.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TranscribedTrackKey(
    val drillId: String,
    val speedMode: String,
)

@Dao
interface HanonDao {

    // Audio mappings
    @Query("SELECT * FROM audio_mappings")
    fun observeAudioMappings(): Flow<List<AudioMappingEntity>>

    @Query("SELECT * FROM audio_mappings")
    suspend fun getAllAudioMappings(): List<AudioMappingEntity>

    @Query("SELECT * FROM audio_mappings WHERE drillId = :drillId AND speedMode = :speedMode LIMIT 1")
    suspend fun getAudioMapping(drillId: String, speedMode: String): AudioMappingEntity?

    @Query("SELECT * FROM audio_mappings WHERE drillId = :drillId")
    suspend fun getAudioMappingsForDrill(drillId: String): List<AudioMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioMappings(items: List<AudioMappingEntity>)

    @Query("DELETE FROM audio_mappings")
    suspend fun clearAudioMappings()

    // Drill progress
    @Query("SELECT * FROM drill_progress")
    fun observeAllProgress(): Flow<List<DrillProgressEntity>>

    @Query("SELECT * FROM drill_progress WHERE drillId = :drillId LIMIT 1")
    suspend fun getProgress(drillId: String): DrillProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(item: DrillProgressEntity)

    @Query("DELETE FROM drill_progress")
    suspend fun clearProgress()

    // Stumble pins
    @Query("SELECT * FROM stumble_pins ORDER BY createdAt DESC")
    fun observeAllPins(): Flow<List<StumblePinEntity>>

    @Query("SELECT * FROM stumble_pins WHERE drillId = :drillId ORDER BY positionMs ASC")
    fun observePinsForDrill(drillId: String): Flow<List<StumblePinEntity>>

    @Insert
    suspend fun insertPin(pin: StumblePinEntity): Long

    @Query("DELETE FROM stumble_pins WHERE id = :pinId")
    suspend fun deletePin(pinId: Long)

    @Query("DELETE FROM stumble_pins")
    suspend fun clearPins()

    // Transcript segments (on-device ASR cache)
    @Query("SELECT * FROM transcript_segments WHERE drillId = :drillId AND speedMode = :speedMode ORDER BY segmentIndex ASC, startMs ASC")
    fun observeTranscriptSegments(drillId: String, speedMode: String): Flow<List<TranscriptSegmentEntity>>

    @Query("SELECT * FROM transcript_segments WHERE drillId = :drillId AND speedMode = :speedMode ORDER BY segmentIndex ASC, startMs ASC")
    suspend fun getTranscriptSegments(drillId: String, speedMode: String): List<TranscriptSegmentEntity>

    @Query("SELECT DISTINCT drillId, speedMode FROM transcript_segments")
    fun observeTranscribedTrackKeys(): Flow<List<TranscribedTrackKey>>

    @Query("SELECT DISTINCT drillId, speedMode FROM transcript_segments")
    suspend fun getTranscribedTrackKeys(): List<TranscribedTrackKey>

    @Insert
    suspend fun insertTranscriptSegment(segment: TranscriptSegmentEntity): Long

    @Query("DELETE FROM transcript_segments WHERE drillId = :drillId AND speedMode = :speedMode")
    suspend fun deleteTranscriptForTrack(drillId: String, speedMode: String)

    @Query("UPDATE transcript_segments SET text = :newText, isEdited = 1, updatedAt = :updatedAt WHERE id = :segmentId")
    suspend fun updateTranscriptSegmentText(segmentId: Long, newText: String, updatedAt: Long)

    @Query("DELETE FROM transcript_segments")
    suspend fun clearAllTranscripts()

    // Unit mastery & SRS review schedule
    @Query("SELECT * FROM unit_mastery ORDER BY grammarTier ASC, unitId ASC")
    fun observeAllUnitMastery(): Flow<List<UnitMasteryEntity>>

    @Query("SELECT * FROM unit_mastery ORDER BY grammarTier ASC, unitId ASC")
    suspend fun getAllUnitMastery(): List<UnitMasteryEntity>

    @Query("SELECT * FROM unit_mastery WHERE unitId = :unitId LIMIT 1")
    suspend fun getUnitMastery(unitId: Int): UnitMasteryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnitMastery(item: UnitMasteryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnitMasteries(items: List<UnitMasteryEntity>)

    @Query("DELETE FROM unit_mastery")
    suspend fun clearUnitMastery()
}
