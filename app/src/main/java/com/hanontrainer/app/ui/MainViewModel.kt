package com.hanontrainer.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hanontrainer.app.data.accent.AccentDownloadProgress
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.data.asr.AsrModelDownloadProgress
import com.hanontrainer.app.data.asr.AsrModelSpec
import com.hanontrainer.app.data.asr.BatchTranscriptionService
import com.hanontrainer.app.data.asr.BatchTranscriptionState
import com.hanontrainer.app.data.asr.TrackTranscriptionState
import com.hanontrainer.app.data.asr.TranscriptionCoordinator
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.importer.ImportProgress
import com.hanontrainer.app.data.importer.ImportReport
import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.diagnostics.AttentionFocus
import com.hanontrainer.app.domain.diagnostics.WeaknessAggregator
import com.hanontrainer.app.domain.diagnostics.WeaknessSummary
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.AudioSourceType
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import com.hanontrainer.app.playback.HanonPlayerController
import com.hanontrainer.app.playback.PlayerUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportUiState(
    val isImporting: Boolean = false,
    val progress: ImportProgress? = null,
    val lastReport: ImportReport? = null,
    val errorMessage: String? = null,
)

data class AccentPackUiState(
    val isDownloading: Boolean = false,
    val progress: AccentDownloadProgress? = null,
    val installedTracks: List<AccentTrack> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

data class AsrModelUiState(
    val selectedModelId: String = AsrModelSpec.WHISPER_TINY_EN.id,
    val installedModelIds: Set<String> = emptySet(),
    val isDownloading: Boolean = false,
    val progress: AsrModelDownloadProgress? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isSelectedInstalled: Boolean
        get() = selectedModelId in installedModelIds
}

data class HomeStats(
    val goodCount: Int = 0,
    val fairCount: Int = 0,
    val poorCount: Int = 0,
    val totalPlays: Int = 0,
    val totalPins: Int = 0,
    val mappedAudioCount: Int = 0,
    val accentTrackCount: Int = 0,
    val transcribedCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = HanonRepository(appContext)
    private val transcriptionCoordinator = TranscriptionCoordinator(repository)
    val playerController = HanonPlayerController(appContext, repository)

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _accentPackState = MutableStateFlow(AccentPackUiState())
    val accentPackState: StateFlow<AccentPackUiState> = _accentPackState.asStateFlow()

    private val _asrModelState = MutableStateFlow(
        AsrModelUiState(installedModelIds = repository.installedAsrModelIds())
    )
    val asrModelState: StateFlow<AsrModelUiState> = _asrModelState.asStateFlow()

    val playerState: StateFlow<PlayerUiState> = playerController.state

    val audioMappings: StateFlow<Map<Pair<String, SpeedMode>, AudioMappingEntity>> =
        repository.audioMappingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val progressMap: StateFlow<Map<String, DrillProgressSnapshot>> =
        repository.progressFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val allPins: StateFlow<List<StumblePinEntity>> =
        repository.allPinsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transcribedTrackKeys: StateFlow<Set<Pair<String, SpeedMode>>> =
        repository.transcribedTrackKeysFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val resumePoint: StateFlow<ResumePoint?> =
        repository.resumePointFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val textDisplayMode: StateFlow<TextDisplayMode> =
        repository.textDisplayModeFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TextDisplayMode.OPEN)

    val showOriginalJa: StateFlow<Boolean> =
        repository.showOriginalJaFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val trackTranscriptionState: StateFlow<TrackTranscriptionState> = transcriptionCoordinator.state

    val batchTranscriptionState: StateFlow<BatchTranscriptionState> = BatchTranscriptionService.state

    val currentTranscriptSegments: StateFlow<List<TranscriptSegment>> = playerState
        .map { Triple(it.currentDrillId, it.currentSpeedMode, it.activeSourceType) }
        .distinctUntilChanged()
        .flatMapLatest { (drillId, speedMode, sourceType) ->
            if (drillId != null && sourceType == AudioSourceType.US_OFFICIAL) {
                repository.observeTranscriptSegments(drillId, speedMode)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currentTrackCoverage: StateFlow<com.hanontrainer.app.data.prefs.TranscriptCoverageMeta?> = combine(
        playerState.map { Triple(it.currentDrillId, it.currentSpeedMode, it.activeSourceType) }
            .distinctUntilChanged(),
        repository.transcriptCoverageMapFlow,
    ) { (drillId, speedMode, sourceType), coverageMap ->
        if (drillId != null && sourceType == AudioSourceType.US_OFFICIAL) {
            coverageMap[com.hanontrainer.app.data.prefs.ResumePreferences.coverageKey(drillId, speedMode)]
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val homeStats: StateFlow<HomeStats> = combine(
        progressMap,
        allPins,
        audioMappings,
        _accentPackState,
        transcribedTrackKeys,
    ) { progress, pins, mappings, accent, transcribed ->
        HomeStats(
            goodCount = progress.values.count { it.rating == DrillRating.GOOD },
            fairCount = progress.values.count { it.rating == DrillRating.FAIR },
            poorCount = progress.values.count { it.rating == DrillRating.POOR },
            totalPlays = progress.values.sumOf { it.playCount },
            totalPins = pins.size,
            mappedAudioCount = mappings.size,
            accentTrackCount = accent.installedTracks.size,
            transcribedCount = transcribed.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeStats())

    val topWeaknesses: StateFlow<List<WeaknessSummary>> = combine(
        progressMap,
        allPins,
    ) { progress, pins ->
        val pinCounts = pins.groupingBy { it.drillId }.eachCount()
        val pinTimestamps = pins.groupBy({ it.drillId }, { it.createdAt })
        WeaknessAggregator.rankWeakTags(
            drills = HanonCatalog.drills,
            progressMap = progress,
            pinCountByDrill = pinCounts,
            topN = 3,
            pinTimestampsByDrill = pinTimestamps,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attentionFocus: StateFlow<AttentionFocus?> = combine(
        progressMap,
        allPins,
    ) { progress, pins ->
        val pinCounts = pins.groupingBy { it.drillId }.eachCount()
        val pinTimestamps = pins.groupBy({ it.drillId }, { it.createdAt })
        WeaknessAggregator.computeAttentionFocus(
            drills = HanonCatalog.drills,
            progressMap = progress,
            pinCountByDrill = pinCounts,
            pinTimestampsByDrill = pinTimestamps,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        playerController.connect()
        viewModelScope.launch {
            val tracks = runCatching { repository.loadAccentTracks() }.getOrDefault(emptyList())
            playerController.updateAccentTracks(tracks)
            _accentPackState.update { it.copy(installedTracks = tracks) }
        }
        viewModelScope.launch {
            repository.audioMappingsFlow.collect { mappings ->
                playerController.updateHasUsOfficialAudio(mappings.isNotEmpty())
            }
        }
        viewModelScope.launch {
            combine(
                repository.rotationEnabledFlow,
                repository.rotationPauseSecondsFlow,
            ) { enabled, pause -> enabled to pause }
                .collect { (enabled, pause) ->
                    playerController.updateRotationPrefs(enabled, pause)
                }
        }
        viewModelScope.launch {
            repository.selectedAsrModelFlow.collect { modelId ->
                _asrModelState.update {
                    it.copy(
                        selectedModelId = modelId,
                        installedModelIds = repository.installedAsrModelIds(),
                    )
                }
            }
        }
        // オンデマンド自動文字起こしトリガー（US公式MP3トラック切替時）
        viewModelScope.launch {
            combine(
                playerState.map { Triple(it.currentDrillId, it.currentSpeedMode, it.activeSourceType) }
                    .distinctUntilChanged(),
                _asrModelState.map { it.selectedModelId to it.isSelectedInstalled }
                    .distinctUntilChanged(),
            ) { trackTriple, modelPair -> trackTriple to modelPair }
                .collect { (trackTriple, modelPair) ->
                    val (drillId, speedMode, sourceType) = trackTriple
                    val (modelId, isInstalled) = modelPair
                    if (drillId != null && sourceType == AudioSourceType.US_OFFICIAL && isInstalled) {
                        transcriptionCoordinator.ensureTranscribed(
                            drillId = drillId,
                            speedMode = speedMode,
                            modelId = modelId,
                        )
                    }
                }
        }
    }

    // === ASR Model & Transcription ===

    fun selectAsrModel(spec: AsrModelSpec) {
        viewModelScope.launch {
            repository.saveSelectedAsrModel(spec.id)
            _asrModelState.update {
                it.copy(
                    selectedModelId = spec.id,
                    installedModelIds = repository.installedAsrModelIds(),
                    statusMessage = null,
                    errorMessage = null,
                )
            }
        }
    }

    fun downloadAsrModel(spec: AsrModelSpec = AsrModelSpec.fromId(_asrModelState.value.selectedModelId)) {
        if (_asrModelState.value.isDownloading) return
        viewModelScope.launch {
            _asrModelState.update {
                it.copy(
                    selectedModelId = spec.id,
                    isDownloading = true,
                    progress = null,
                    statusMessage = null,
                    errorMessage = null,
                )
            }
            runCatching {
                repository.saveSelectedAsrModel(spec.id)
                repository.downloadAsrModel(spec) { p ->
                    _asrModelState.update { it.copy(progress = p) }
                }
            }.onSuccess {
                val installed = repository.installedModelIdsSafe()
                _asrModelState.update {
                    it.copy(
                        isDownloading = false,
                        progress = null,
                        installedModelIds = installed,
                        statusMessage = "${spec.displayName} を導入しました（完全オフライン動作）",
                    )
                }
                // 今開いている公式MP3があれば即解析開始
                val ps = playerState.value
                if (ps.currentDrillId != null && ps.activeSourceType == AudioSourceType.US_OFFICIAL) {
                    transcriptionCoordinator.ensureTranscribed(
                        drillId = ps.currentDrillId,
                        speedMode = ps.currentSpeedMode,
                        modelId = spec.id,
                    )
                }
            }.onFailure { err ->
                _asrModelState.update {
                    it.copy(
                        isDownloading = false,
                        progress = null,
                        errorMessage = "モデル取得に失敗しました: ${err.message}",
                    )
                }
            }
        }
    }

    private fun HanonRepository.installedModelIdsSafe(): Set<String> = installedAsrModelIds()

    fun deleteAsrModel(spec: AsrModelSpec) {
        viewModelScope.launch {
            transcriptionCoordinator.cancelActive()
            repository.deleteAsrModel(spec)
            _asrModelState.update {
                it.copy(
                    installedModelIds = repository.installedAsrModelIds(),
                    statusMessage = "${spec.displayName} を削除しました",
                    errorMessage = null,
                )
            }
        }
    }

    fun retranscribeCurrentTrack() {
        val ps = playerState.value
        val drillId = ps.currentDrillId ?: return
        if (ps.activeSourceType != AudioSourceType.US_OFFICIAL) return
        transcriptionCoordinator.ensureTranscribed(
            drillId = drillId,
            speedMode = ps.currentSpeedMode,
            modelId = _asrModelState.value.selectedModelId,
            forceRetranscribe = true,
        )
    }

    fun updateTranscriptSegmentText(segmentId: Long, newText: String) {
        if (newText.isBlank()) return
        viewModelScope.launch {
            repository.updateTranscriptSegmentText(segmentId, newText)
        }
    }

    fun clearAllTranscripts() {
        viewModelScope.launch {
            transcriptionCoordinator.cancelActive()
            repository.clearAllTranscripts()
        }
    }

    fun startBatchTranscription(unitNumber: Int? = null) {
        val modelId = _asrModelState.value.selectedModelId
        if (!_asrModelState.value.isSelectedInstalled) {
            _asrModelState.update {
                it.copy(errorMessage = "先に音声認識モデル（Whisper tiny.en / base.en / small.en）をダウンロードしてください。")
            }
            return
        }
        BatchTranscriptionService.start(appContext, modelId = modelId, unitFilter = unitNumber, forceAll = false)
    }

    fun clearAndBatchRetranscribe() {
        val modelId = _asrModelState.value.selectedModelId
        if (!_asrModelState.value.isSelectedInstalled) {
            _asrModelState.update {
                it.copy(errorMessage = "先に音声認識モデル（Whisper tiny.en / base.en / small.en）をダウンロードしてください。")
            }
            return
        }
        transcriptionCoordinator.cancelActive()
        BatchTranscriptionService.start(appContext, modelId = modelId, unitFilter = null, forceAll = true)
    }

    fun cancelBatchTranscription() {
        BatchTranscriptionService.cancel(appContext)
    }

    // === Stumble Pin with Sentence Text ===

    fun pinStumbledSegment(
        drillId: String,
        speedMode: SpeedMode,
        positionMs: Long,
        sentenceText: String,
    ) {
        viewModelScope.launch {
            repository.addPin(
                drillId = drillId,
                speedMode = speedMode,
                positionMs = positionMs,
                note = sentenceText.trim(),
            )
            repository.incrementStumbleCount(drillId)
        }
    }

    // === Display Mode & Training ===

    fun setTextDisplayMode(mode: TextDisplayMode) {
        viewModelScope.launch {
            repository.saveTextDisplayMode(mode)
        }
    }

    fun setShowOriginalJa(show: Boolean) {
        viewModelScope.launch {
            repository.saveShowOriginalJa(show)
        }
    }

    fun startTagTrainingOpenBook(tag: LinguisticTag) {
        viewModelScope.launch {
            repository.saveTextDisplayMode(TextDisplayMode.OPEN)
        }
        startTagTraining(tag)
    }

    // === Official ZIP / Folder Import ===

    fun importZip(uri: Uri) {
        if (_importState.value.isImporting) return
        viewModelScope.launch {
            _importState.value = ImportUiState(isImporting = true)
            runCatching {
                repository.importFromZip(uri) { progress ->
                    _importState.update { it.copy(progress = progress) }
                }
            }.onSuccess { report ->
                _importState.value = ImportUiState(isImporting = false, lastReport = report)
            }.onFailure { err ->
                _importState.value = ImportUiState(
                    isImporting = false,
                    errorMessage = "ZIP取り込みに失敗しました: ${err.message}",
                )
            }
        }
    }

    fun importFolder(treeUri: Uri) {
        if (_importState.value.isImporting) return
        viewModelScope.launch {
            _importState.value = ImportUiState(isImporting = true)
            runCatching {
                repository.importFromFolder(treeUri) { progress ->
                    _importState.update { it.copy(progress = progress) }
                }
            }.onSuccess { report ->
                _importState.value = ImportUiState(isImporting = false, lastReport = report)
            }.onFailure { err ->
                _importState.value = ImportUiState(
                    isImporting = false,
                    errorMessage = "フォルダ取り込みに失敗しました: ${err.message}",
                )
            }
        }
    }

    // === UK/AU Accent Pack ===

    fun downloadAccentPack() {
        if (_accentPackState.value.isDownloading) return
        viewModelScope.launch {
            _accentPackState.update {
                it.copy(isDownloading = true, progress = null, statusMessage = null, errorMessage = null)
            }
            runCatching {
                repository.downloadAccentPack { progress ->
                    _accentPackState.update { it.copy(progress = progress) }
                }
            }.onSuccess { tracks ->
                playerController.updateAccentTracks(tracks)
                _accentPackState.value = AccentPackUiState(
                    isDownloading = false,
                    installedTracks = tracks,
                    statusMessage = "UK/AU 4話者パックを導入しました（${tracks.size} トラック）",
                )
            }.onFailure { err ->
                _accentPackState.update {
                    it.copy(
                        isDownloading = false,
                        progress = null,
                        errorMessage = "パック取得に失敗しました: ${err.message}",
                    )
                }
            }
        }
    }

    fun deleteAccentPack() {
        viewModelScope.launch {
            repository.deleteAccentPack()
            playerController.updateAccentTracks(emptyList())
            _accentPackState.value = AccentPackUiState(statusMessage = "UK/AU パックを削除しました")
        }
    }

    fun startMultiAccentLoop() {
        val tracks = _accentPackState.value.installedTracks
        playerController.startMultiAccentLoop(tracks)
    }

    fun startAccentForUnit(unitNumber: Int) {
        playerController.startAccentUnit(unitNumber)
    }

    fun jumpToUnit(unitNumber: Int, drillNumber: Int = 1, mode: SpeedMode? = null) {
        val unit = HanonCatalog.getUnit(unitNumber) ?: return
        val safeDrillNum = drillNumber.coerceIn(1, unit.drillCount)
        val drillId = HanonCatalog.buildDrillId(unitNumber, safeDrillNum)
        val resolvedMode = if (!unit.hasSlowNatural) {
            SpeedMode.STANDARD
        } else {
            mode?.takeIf { it != SpeedMode.STANDARD } ?: SpeedMode.NATURAL
        }
        playerController.playDrill(drillId, resolvedMode, 0L)
    }

    fun switchAudioSource(sourceType: AudioSourceType) {
        playerController.switchAudioSource(sourceType)
    }

    fun setRotationEnabled(enabled: Boolean) {
        playerController.setRotationEnabled(enabled)
    }

    fun setPauseSeconds(seconds: Float) {
        playerController.setPauseSeconds(seconds)
    }

    fun saveStumbleMemo(drillId: String, memo: String) {
        viewModelScope.launch {
            repository.saveStumbleMemo(drillId, memo)
        }
    }

    fun getOriginalDrillScript(trackId: String?): OriginalDrillScript? =
        repository.findOriginalScriptByTrackId(trackId)

    fun clearImportReport() {
        _importState.update { it.copy(lastReport = null, errorMessage = null) }
    }

    fun resumeLastSession(): Boolean {
        val point = resumePoint.value
        return if (point != null) {
            playerController.setPlaybackSpeed(point.playbackSpeed)
            playerController.playDrill(point.drillId, point.speedMode, point.positionMs)
            true
        } else {
            val firstMapped = audioMappings.value.keys.firstOrNull()
            if (firstMapped != null) {
                playerController.playDrill(firstMapped.first, firstMapped.second, 0L)
                true
            } else {
                val firstAccent = _accentPackState.value.installedTracks.firstOrNull()
                if (firstAccent != null) {
                    playerController.playAccentTrack(firstAccent)
                    true
                } else {
                    false
                }
            }
        }
    }

    fun playDrill(drillId: String, mode: SpeedMode) {
        playerController.playDrill(drillId, mode, 0L)
    }

    fun startWeakLoop() {
        val weakIds = HanonCatalog.drills
            .map { it.id }
            .filter { id ->
                val rating = progressMap.value[id]?.rating
                rating == DrillRating.FAIR || rating == DrillRating.POOR
            }
        playerController.startWeakDrillLoop(weakIds)
    }

    fun startPinFocusLoop(startPinId: Long? = null) {
        playerController.startPinFocusLoop(allPins.value, startPinId)
    }

    fun startTagTraining(tag: LinguisticTag) {
        val ids = HanonCatalog.drills.filter { tag in it.tags }.map { it.id }
        playerController.startTagTrainingLoop(tag, ids)
    }

    fun setRating(drillId: String, rating: DrillRating) {
        viewModelScope.launch {
            repository.setDrillRating(drillId, rating)
        }
    }

    fun incrementStumble(drillId: String) {
        viewModelScope.launch {
            repository.incrementStumbleCount(drillId)
        }
    }

    fun addPinNow() {
        playerController.addStumblePinAtMinus3s()
    }

    fun deletePin(pinId: Long) {
        viewModelScope.launch {
            repository.deletePin(pinId)
        }
    }

    fun clearAudioOnly() {
        viewModelScope.launch {
            repository.clearAudioOnly()
            _importState.value = ImportUiState()
        }
    }

    fun clearProgressAndPins() {
        viewModelScope.launch {
            repository.clearProgressAndPins()
        }
    }

    override fun onCleared() {
        transcriptionCoordinator.cancelActive()
        viewModelScope.launch { repository.releaseTranscriber() }
        playerController.release()
        super.onCleared()
    }
}
