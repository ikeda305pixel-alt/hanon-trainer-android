package com.hanontrainer.app.data.repository

import android.content.Context
import android.net.Uri
import com.hanontrainer.app.data.accent.AccentDownloadProgress
import com.hanontrainer.app.data.accent.AccentPackManager
import com.hanontrainer.app.data.accent.OriginalDrillCatalog
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.data.asr.AsrModelDownloadProgress
import com.hanontrainer.app.data.asr.AsrModelManager
import com.hanontrainer.app.data.asr.AsrModelSpec
import com.hanontrainer.app.data.asr.SherpaOnnxTranscriber
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.DrillProgressEntity
import com.hanontrainer.app.data.db.HanonDatabase
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.db.TranscribedTrackKey
import com.hanontrainer.app.data.db.TranscriptSegmentEntity
import com.hanontrainer.app.data.db.UnitMasteryEntity
import com.hanontrainer.app.data.importer.ImportProgress
import com.hanontrainer.app.data.importer.ImportReport
import com.hanontrainer.app.data.importer.OfficialAudioImporter
import com.hanontrainer.app.data.prefs.ResumePreferences
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File

class HanonRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = HanonDatabase.getInstance(appContext).hanonDao()
    private val prefs = ResumePreferences(appContext)
    private val importer = OfficialAudioImporter(appContext)
    private val accentPackManager = AccentPackManager(appContext)
    private val originalDrillCatalog = OriginalDrillCatalog(appContext)
    private val asrModelManager = AsrModelManager(appContext)
    private val transcriber = SherpaOnnxTranscriber(appContext, asrModelManager)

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

    val transcribedTrackKeysFlow: Flow<Set<Pair<String, SpeedMode>>> =
        dao.observeTranscribedTrackKeys().map { list ->
            list.mapNotNull { key ->
                val mode = runCatching { SpeedMode.valueOf(key.speedMode) }.getOrNull() ?: return@mapNotNull null
                key.drillId to mode
            }.toSet()
        }

    val resumePointFlow: Flow<ResumePoint?> = prefs.resumePointFlow

    val rotationEnabledFlow: Flow<Boolean> = prefs.rotationEnabledFlow

    val rotationPauseSecondsFlow: Flow<Float> = prefs.rotationPauseSecondsFlow

    val textDisplayModeFlow: Flow<TextDisplayMode> = prefs.textDisplayModeFlow

    val selectedAsrModelFlow: Flow<String> = prefs.selectedAsrModelFlow

    val showOriginalJaFlow: Flow<Boolean> = prefs.showOriginalJaFlow

    val transcriptCoverageMapFlow: Flow<Map<String, com.hanontrainer.app.data.prefs.TranscriptCoverageMeta>> =
        prefs.transcriptCoverageMapFlow

    val unitMasteryFlow: Flow<Map<Int, UnitMastery>> =
        dao.observeAllUnitMastery().map { list ->
            list.associate { it.unitId to it.toDomain() }
        }

    // === Transcript & On-device ASR ===

    fun observeTranscriptSegments(drillId: String, speedMode: SpeedMode): Flow<List<TranscriptSegment>> =
        dao.observeTranscriptSegments(drillId, speedMode.name).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getTranscriptSegments(drillId: String, speedMode: SpeedMode): List<TranscriptSegment> =
        dao.getTranscriptSegments(drillId, speedMode.name).map { it.toDomain() }

    suspend fun getTranscribedTrackKeys(): List<TranscribedTrackKey> =
        dao.getTranscribedTrackKeys()

    suspend fun getAllAudioMappings(): List<AudioMappingEntity> =
        dao.getAllAudioMappings()

    suspend fun insertTranscriptSegment(
        drillId: String,
        speedMode: SpeedMode,
        segmentIndex: Int,
        startMs: Long,
        endMs: Long,
        text: String,
        modelId: String,
    ): Long = dao.insertTranscriptSegment(
        TranscriptSegmentEntity(
            drillId = drillId,
            speedMode = speedMode.name,
            segmentIndex = segmentIndex,
            startMs = startMs,
            endMs = endMs,
            text = text,
            isEdited = false,
            modelId = modelId,
            updatedAt = System.currentTimeMillis(),
        )
    )

    suspend fun deleteTranscriptForTrack(drillId: String, speedMode: SpeedMode) {
        dao.deleteTranscriptForTrack(drillId, speedMode.name)
        prefs.removeTranscriptCoverage(drillId, speedMode)
    }

    suspend fun updateTranscriptSegmentText(segmentId: Long, newText: String) {
        dao.updateTranscriptSegmentText(segmentId, newText.trim(), System.currentTimeMillis())
    }

    suspend fun clearAllTranscripts() {
        dao.clearAllTranscripts()
        prefs.clearAllTranscriptCoverage()
    }

    suspend fun saveShowOriginalJa(show: Boolean) {
        prefs.saveShowOriginalJa(show)
    }

    suspend fun saveTranscriptCoverage(
        drillId: String,
        speedMode: SpeedMode,
        meta: com.hanontrainer.app.data.prefs.TranscriptCoverageMeta,
    ) {
        prefs.saveTranscriptCoverage(drillId, speedMode, meta)
    }

    suspend fun getTranscriptCoverage(
        drillId: String,
        speedMode: SpeedMode,
    ): com.hanontrainer.app.data.prefs.TranscriptCoverageMeta? {
        val key = com.hanontrainer.app.data.prefs.ResumePreferences.coverageKey(drillId, speedMode)
        return prefs.transcriptCoverageMapFlow.first()[key]
    }

    suspend fun getAllTranscriptCoverage(): Map<String, com.hanontrainer.app.data.prefs.TranscriptCoverageMeta> =
        prefs.transcriptCoverageMapFlow.first()

    fun isAsrModelInstalled(spec: AsrModelSpec): Boolean = asrModelManager.isInstalled(spec)

    fun installedAsrModelIds(): Set<String> = asrModelManager.installedModelIds()

    suspend fun downloadAsrModel(
        spec: AsrModelSpec,
        onProgress: (AsrModelDownloadProgress) -> Unit,
    ) {
        asrModelManager.downloadModel(spec, onProgress)
    }

    suspend fun deleteAsrModel(spec: AsrModelSpec) {
        transcriber.release()
        asrModelManager.deleteModel(spec)
    }

    suspend fun transcribeAndCacheTrack(
        mapping: AudioMappingEntity,
        spec: AsrModelSpec,
        onSegmentReady: suspend (
            index: Int,
            startMs: Long,
            endMs: Long,
            text: String,
            totalSegments: Int,
        ) -> Unit,
    ): com.hanontrainer.app.data.asr.TranscriptionSummary =
        transcriber.transcribeTrack(mapping, spec, onSegmentReady)

    suspend fun transcribePcm(samples: FloatArray, spec: AsrModelSpec): String =
        transcriber.transcribePcm(samples, spec)

    suspend fun releaseTranscriber() {
        transcriber.release()
    }

    // === Accent Pack & Standard Core Pack & Original Scripts ===

    suspend fun downloadAccentPack(onProgress: (AccentDownloadProgress) -> Unit): List<AccentTrack> =
        accentPackManager.downloadAndInstall(onProgress = onProgress)

    suspend fun loadAccentTracks(): List<AccentTrack> = accentPackManager.loadInstalledTracks()

    suspend fun downloadStandardPack(onProgress: (AccentDownloadProgress) -> Unit): List<AccentTrack> =
        accentPackManager.downloadAndInstallStandardPack(onProgress = onProgress)

    suspend fun loadStandardTracks(): List<AccentTrack> = accentPackManager.loadInstalledStandardTracks()

    suspend fun loadAllAccentTracks(): List<AccentTrack> = accentPackManager.loadAllInstalledTracks()

    fun resolveAccentAudioFile(track: AccentTrack): File = accentPackManager.resolveAudioFile(track)

    suspend fun deleteAccentPack() = accentPackManager.deletePack()

    suspend fun deleteStandardPack() = accentPackManager.deleteStandardPack()

    fun findOriginalScriptByTrackId(trackId: String?): OriginalDrillScript? =
        originalDrillCatalog.findByTrackId(trackId)

    fun findOriginalScriptsForUnit(unitNumber: Int): List<OriginalDrillScript> =
        originalDrillCatalog.findForUnit(unitNumber)

    fun getAllOriginalScripts(): List<OriginalDrillScript> =
        originalDrillCatalog.allScripts()

    fun getStandardOriginalScripts(): List<OriginalDrillScript> =
        originalDrillCatalog.standardScripts()

    fun getDiagnosticScripts(): List<OriginalDrillScript> =
        originalDrillCatalog.diagnosticScripts()

    // === Prefs ===

    suspend fun saveRotationSettings(enabled: Boolean, pauseSeconds: Float) {
        prefs.saveRotationSettings(enabled, pauseSeconds)
    }

    suspend fun saveTextDisplayMode(mode: TextDisplayMode) {
        prefs.saveTextDisplayMode(mode)
    }

    suspend fun saveSelectedAsrModel(modelId: String) {
        prefs.saveSelectedAsrModel(modelId)
    }

    // === Official Audio Import ===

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

    // === Progress & Pins ===

    suspend fun setDrillRating(drillId: String, rating: DrillRating) {
        val current = dao.getProgress(drillId)
        dao.upsertProgress(
            DrillProgressEntity(
                drillId = drillId,
                ratingName = rating.name,
                stumbleCount = current?.stumbleCount ?: 0,
                playCount = current?.playCount ?: 0,
                lastPlayedAt = System.currentTimeMillis(),
                stumbleMemo = current?.stumbleMemo ?: "",
            )
        )
    }

    suspend fun incrementStumbleCount(drillId: String) {
        val current = dao.getProgress(drillId)
        dao.upsertProgress(
            DrillProgressEntity(
                drillId = drillId,
                ratingName = current?.ratingName ?: DrillRating.NONE.name,
                stumbleCount = (current?.stumbleCount ?: 0) + 1,
                playCount = current?.playCount ?: 0,
                lastPlayedAt = System.currentTimeMillis(),
                stumbleMemo = current?.stumbleMemo ?: "",
            )
        )
    }

    suspend fun incrementPlayCount(drillId: String) {
        val current = dao.getProgress(drillId)
        dao.upsertProgress(
            DrillProgressEntity(
                drillId = drillId,
                ratingName = current?.ratingName ?: DrillRating.NONE.name,
                stumbleCount = current?.stumbleCount ?: 0,
                playCount = (current?.playCount ?: 0) + 1,
                lastPlayedAt = System.currentTimeMillis(),
                stumbleMemo = current?.stumbleMemo ?: "",
            )
        )
    }

    suspend fun saveStumbleMemo(drillId: String, memo: String) {
        val current = dao.getProgress(drillId)
        dao.upsertProgress(
            DrillProgressEntity(
                drillId = drillId,
                ratingName = current?.ratingName ?: DrillRating.NONE.name,
                stumbleCount = current?.stumbleCount ?: 0,
                playCount = current?.playCount ?: 0,
                lastPlayedAt = current?.lastPlayedAt ?: System.currentTimeMillis(),
                stumbleMemo = memo,
            )
        )
    }

    suspend fun addPin(drillId: String, speedMode: SpeedMode, positionMs: Long, note: String = ""): Long {
        return dao.insertPin(
            StumblePinEntity(
                drillId = drillId,
                speedMode = speedMode.name,
                positionMs = positionMs.coerceAtLeast(0L),
                note = note,
                createdAt = System.currentTimeMillis(),
            )
        )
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

    suspend fun recordUnitMasteryAttempt(
        unitId: Int,
        grammarTier: Int,
        latencyMs: Long,
        matchRatio: Float,
        nowEpochMs: Long = System.currentTimeMillis(),
        statusOverride: MasteryStatus? = null,
    ): UnitMastery {
        val current = dao.getUnitMastery(unitId)?.toDomain()
        val updated = SrsMasteryEngine.recordAttempt(
            current = current,
            unitId = unitId,
            grammarTier = grammarTier,
            latencyMs = latencyMs,
            matchRatio = matchRatio,
            nowEpochMs = nowEpochMs,
            statusOverride = statusOverride,
        )
        dao.upsertUnitMastery(updated.toEntity())
        return updated
    }

    suspend fun clearProgressAndPins() {
        dao.clearProgress()
        dao.clearPins()
        dao.clearUnitMastery()
        prefs.clear()
    }

    private fun UnitMasteryEntity.toDomain(): UnitMastery =
        UnitMastery(
            unitId = unitId,
            grammarTier = grammarTier,
            status = runCatching { MasteryStatus.valueOf(status) }.getOrDefault(MasteryStatus.UNMASTERED),
            avgLatencyMs = avgLatencyMs,
            consecutivePassCount = consecutivePassCount,
            nextReviewAtEpochMs = nextReviewAtEpochMs,
            srsStage = srsStage,
        )

    private fun UnitMastery.toEntity(): UnitMasteryEntity =
        UnitMasteryEntity(
            unitId = unitId,
            grammarTier = grammarTier,
            status = status.name,
            avgLatencyMs = avgLatencyMs,
            consecutivePassCount = consecutivePassCount,
            nextReviewAtEpochMs = nextReviewAtEpochMs,
            srsStage = srsStage,
        )

    private fun TranscriptSegmentEntity.toDomain(): TranscriptSegment =
        TranscriptSegment(
            id = id,
            drillId = drillId,
            speedMode = runCatching { SpeedMode.valueOf(speedMode) }.getOrDefault(SpeedMode.NATURAL),
            segmentIndex = segmentIndex,
            startMs = startMs,
            endMs = endMs,
            text = text,
            isEdited = isEdited,
            modelId = modelId,
        )
}
