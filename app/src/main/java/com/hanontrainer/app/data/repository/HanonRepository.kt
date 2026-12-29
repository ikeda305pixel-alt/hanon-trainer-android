package com.hanontrainer.app.data.repository

import android.content.Context
import android.net.Uri
import com.hanontrainer.app.data.accent.AccentDownloadProgress
import com.hanontrainer.app.data.accent.AccentPackManager
import com.hanontrainer.app.data.accent.OriginalDrillCatalog
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.DrillProgressEntity
import com.hanontrainer.app.data.db.HanonDatabase
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.importer.ImportProgress
import com.hanontrainer.app.data.importer.ImportReport
import com.hanontrainer.app.data.importer.OfficialAudioImporter
import com.hanontrainer.app.data.prefs.ResumePreferences
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class HanonRepository(context: Context) {

    private val dao = HanonDatabase.getInstance(context).hanonDao()
    private val prefs = ResumePreferences(context)
    private val importer = OfficialAudioImporter(context)
    private val accentPackManager = AccentPackManager(context)
    private val originalDrillCatalog = OriginalDrillCatalog(context)

    val audioMappingsFlow: Flow<Map<Pair<String, SpeedMode>, AudioMappingEntity>> =
        dao.observeAudioMappings().map { list ->
            list.associate { entity ->
                val mode = runCatching { SpeedMode.valueOf(entity.speedMode) }
                    .getOrDefault(SpeedMode.NATURAL)
                (entity.drillId to mode) to entity
            }
        }

    val progressFlow: Flow<Map<String, DrillProgressSnapshot>> =
        dao.observeAllProgress().map { list ->
            list.associate { entity ->
                val rating = runCatching { DrillRating.valueOf(entity.ratingName) }
                    .getOrDefault(DrillRating.NONE)
                entity.drillId to DrillProgressSnapshot(
                    drillId = entity.drillId,
                    rating = rating,
                    stumbleCount = entity.stumbleCount,
                    playCount = entity.playCount,
                    lastPlayedAt = entity.lastPlayedAt,
                    stumbleMemo = entity.stumbleMemo,
                )
            }
        }

    val allPinsFlow: Flow<List<StumblePinEntity>> = dao.observeAllPins()

    val resumePointFlow: Flow<ResumePoint?> = prefs.resumePointFlow

    val rotationEnabledFlow: Flow<Boolean> = prefs.rotationEnabledFlow

    val rotationPauseSecondsFlow: Flow<Float> = prefs.rotationPauseSecondsFlow

    val openBookModeFlow: Flow<Boolean> = prefs.openBookModeFlow

    suspend fun downloadAccentPack(onProgress: (AccentDownloadProgress) -> Unit): List<AccentTrack> =
        accentPackManager.downloadAndInstall(onProgress = onProgress)

    suspend fun loadAccentTracks(): List<AccentTrack> = accentPackManager.loadInstalledTracks()

    fun resolveAccentAudioFile(track: AccentTrack): File = accentPackManager.resolveAudioFile(track)

    suspend fun deleteAccentPack() = accentPackManager.deletePack()

    fun findOriginalScriptByTrackId(trackId: String?): OriginalDrillScript? =
        originalDrillCatalog.findByTrackId(trackId)

    fun findOriginalScriptsForUnit(unitNumber: Int): List<OriginalDrillScript> =
        originalDrillCatalog.findForUnit(unitNumber)

    suspend fun saveRotationSettings(enabled: Boolean, pauseSeconds: Float) {
        prefs.saveRotationSettings(enabled, pauseSeconds)
    }

    suspend fun saveOpenBookMode(enabled: Boolean) {
        prefs.saveOpenBookMode(enabled)
    }

    suspend fun importFromZip(
        uri: Uri,
        onProgress: (ImportProgress) -> Unit,
    ): ImportReport {
        val (entities, report) = importer.importFromZipUri(uri, onProgress)
        if (entities.isNotEmpty()) {
            dao.clearAudioMappings()
            dao.upsertAudioMappings(entities)
        }
        return report
    }

    suspend fun importFromFolder(
        treeUri: Uri,
        onProgress: (ImportProgress) -> Unit,
    ): ImportReport {
        val (entities, report) = importer.importFromFolderUri(treeUri, onProgress)
        if (entities.isNotEmpty()) {
            importer.clearLocalExtractedFiles()
            dao.clearAudioMappings()
            dao.upsertAudioMappings(entities)
        }
        return report
    }

    suspend fun resolveAudioMapping(drillId: String, preferredMode: SpeedMode): AudioMappingEntity? {
        dao.getAudioMapping(drillId, preferredMode.name)?.let { return it }
        val drill = HanonCatalog.getDrill(drillId) ?: return null
        val fallbacks = HanonCatalog.availableSpeedModes(drill)
        for (mode in fallbacks) {
            dao.getAudioMapping(drillId, mode.name)?.let { return it }
        }
        return dao.getAudioMappingsForDrill(drillId).firstOrNull()
    }

    suspend fun setDrillRating(drillId: String, rating: DrillRating) {
        val current = dao.getProgress(drillId)
        val updated = DrillProgressEntity(
            drillId = drillId,
            ratingName = rating.name,
            stumbleCount = current?.stumbleCount ?: 0,
            playCount = current?.playCount ?: 0,
            lastPlayedAt = System.currentTimeMillis(),
            stumbleMemo = current?.stumbleMemo ?: "",
        )
        dao.upsertProgress(updated)
    }

    suspend fun incrementStumbleCount(drillId: String) {
        val current = dao.getProgress(drillId)
        val updated = DrillProgressEntity(
            drillId = drillId,
            ratingName = current?.ratingName ?: DrillRating.NONE.name,
            stumbleCount = (current?.stumbleCount ?: 0) + 1,
            playCount = current?.playCount ?: 0,
            lastPlayedAt = System.currentTimeMillis(),
            stumbleMemo = current?.stumbleMemo ?: "",
        )
        dao.upsertProgress(updated)
    }

    suspend fun incrementPlayCount(drillId: String) {
        val current = dao.getProgress(drillId)
        val updated = DrillProgressEntity(
            drillId = drillId,
            ratingName = current?.ratingName ?: DrillRating.NONE.name,
            stumbleCount = current?.stumbleCount ?: 0,
            playCount = (current?.playCount ?: 0) + 1,
            lastPlayedAt = System.currentTimeMillis(),
            stumbleMemo = current?.stumbleMemo ?: "",
        )
        dao.upsertProgress(updated)
    }

    suspend fun saveStumbleMemo(drillId: String, memo: String) {
        val current = dao.getProgress(drillId)
        val updated = DrillProgressEntity(
            drillId = drillId,
            ratingName = current?.ratingName ?: DrillRating.NONE.name,
            stumbleCount = current?.stumbleCount ?: 0,
            playCount = current?.playCount ?: 0,
            lastPlayedAt = current?.lastPlayedAt ?: System.currentTimeMillis(),
            stumbleMemo = memo,
        )
        dao.upsertProgress(updated)
    }

    suspend fun addPin(drillId: String, speedMode: SpeedMode, positionMs: Long, note: String = ""): Long {
        val entity = StumblePinEntity(
            drillId = drillId,
            speedMode = speedMode.name,
            positionMs = positionMs.coerceAtLeast(0L),
            note = note,
            createdAt = System.currentTimeMillis(),
        )
        return dao.insertPin(entity)
    }

    suspend fun deletePin(pinId: Long) {
        dao.deletePin(pinId)
    }

    suspend fun saveResumePoint(
        drillId: String,
        speedMode: SpeedMode,
        positionMs: Long,
        playbackSpeed: Float,
    ) {
        prefs.saveResumePoint(drillId, speedMode, positionMs, playbackSpeed)
    }

    suspend fun savePlaybackSpeed(speed: Float) {
        prefs.savePlaybackSpeed(speed)
    }

    suspend fun clearAudioOnly() {
        importer.clearLocalExtractedFiles()
        dao.clearAudioMappings()
    }

    suspend fun clearProgressAndPins() {
        dao.clearProgress()
        dao.clearPins()
        prefs.clear()
    }
}
