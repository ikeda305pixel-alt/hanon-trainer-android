package com.hanontrainer.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HanonDao {

    // Audio mappings
    @Query("SELECT * FROM audio_mappings")
    fun observeAudioMappings(): Flow<List<AudioMappingEntity>>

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
}
