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
import com.hanontrainer.app.data.asr.MicAudioRecorder
import com.hanontrainer.app.data.asr.TrackTranscriptionState
import com.hanontrainer.app.data.asr.TranscriptionCoordinator
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.importer.ImportProgress
import com.hanontrainer.app.data.importer.ImportReport
import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.diagnostic.DiagnosticEngine
import com.hanontrainer.app.domain.diagnostic.DiagnosticItemResult
import com.hanontrainer.app.domain.diagnostic.DiagnosticMode
import com.hanontrainer.app.domain.diagnostic.DiagnosticPrompt
import com.hanontrainer.app.domain.diagnostics.AttentionFocus
import com.hanontrainer.app.domain.diagnostics.TierWeaknessPlanner
import com.hanontrainer.app.domain.diagnostics.UnitMasteryOverview
import com.hanontrainer.app.domain.diagnostics.WeaknessAggregator
import com.hanontrainer.app.domain.diagnostics.WeaknessSummary
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.AudioSourceType
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import com.hanontrainer.app.domain.srs.UnitMastery
import com.hanontrainer.app.playback.HanonPlayerController
import com.hanontrainer.app.playback.OnDeviceTtsFallback
import com.hanontrainer.app.playback.PlayerUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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

enum class DiagnosticPhase {
    SETUP,
    READY,
    PLAYING_CUE,
    RECORDING,
    EVALUATING,
    RESULT,
    SUMMARY,
}

data class DiagnosticSessionUiState(
    val sessionTitle: String = "診断テスト",
    val selectedMode: DiagnosticMode = DiagnosticMode.QUICK,
    val excludeUnit0: Boolean = true,
    val prompts: List<DiagnosticPrompt> = emptyList(),
    val currentIndex: Int = 0,
    val phase: DiagnosticPhase = DiagnosticPhase.SETUP,
    val currentResult: DiagnosticItemResult? = null,
    val results: List<DiagnosticItemResult> = emptyList(),
    val errorMessage: String? = null,
) {
    val currentPrompt: DiagnosticPrompt?
        get() = prompts.getOrNull(currentIndex)
}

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
    val standardTrackCount: Int = 0,
    val transcribedCount: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = HanonRepository(appContext)
    private val transcriptionCoordinator = TranscriptionCoordinator(repository)
    private val micAudioRecorder = MicAudioRecorder(appContext)
    private val diagnosticTts = OnDeviceTtsFallback(appContext)
    private var recordingJob: Job? = null
    val playerController = HanonPlayerController(appContext, repository)

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _accentPackState = MutableStateFlow(AccentPackUiState())
    val accentPackState: StateFlow<AccentPackUiState> = _accentPackState.asStateFlow()

    private val _standardPackState = MutableStateFlow(AccentPackUiState())
    val standardPackState: StateFlow<AccentPackUiState> = _standardPackState.asStateFlow()

    private val _diagnosticState = MutableStateFlow(DiagnosticSessionUiState())
    val diagnosticState: StateFlow<DiagnosticSessionUiState> = _diagnosticState.asStateFlow()

    val micAmplitude: StateFlow<Float> = micAudioRecorder.amplitude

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

    val unitMasteryMap: StateFlow<Map<Int, UnitMastery>> =
        repository.unitMasteryFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val dueSrsReviews: StateFlow<List<UnitMastery>> = unitMasteryMap
        .map { map -> SrsMasteryEngine.dueReviews(map.values.toList(), System.currentTimeMillis()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tierOverviewList: StateFlow<List<UnitMasteryOverview>> = unitMasteryMap
        .map { map ->
            TierWeaknessPlanner.buildOverview(
                units = HanonCatalog.allCurriculumUnits,
                masteries = map,
                nowEpochMs = System.currentTimeMillis(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val focusTargets: StateFlow<List<UnitMasteryOverview>> = unitMasteryMap
        .map { map ->
            TierWeaknessPlanner.selectFocusTargets(
                units = HanonCatalog.allCurriculumUnits,
                masteries = map,
                nowEpochMs = System.currentTimeMillis(),
                maxTargets = 4,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val homeStats: StateFlow<HomeStats> = combine(
        progressMap,
        allPins,
        audioMappings,
        combine(_accentPackState, _standardPackState) { a, s -> a to s },
        transcribedTrackKeys,
    ) { progress, pins, mappings, packs, transcribed ->
        HomeStats(
            goodCount = progress.values.count { it.rating == DrillRating.GOOD },
            fairCount = progress.values.count { it.rating == DrillRating.FAIR },
            poorCount = progress.values.count { it.rating == DrillRating.POOR },
            totalPlays = progress.values.sumOf { it.playCount },
            totalPins = pins.size,
            mappedAudioCount = mappings.size,
            accentTrackCount = packs.first.installedTracks.size,
            standardTrackCount = packs.second.installedTracks.size,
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
            val accentTracks = runCatching { repository.loadAccentTracks() }.getOrDefault(emptyList())
            val standardTracks = runCatching { repository.loadStandardTracks() }.getOrDefault(emptyList())
            playerController.updateAccentTracks(accentTracks + standardTracks)
            _accentPackState.update { it.copy(installedTracks = accentTracks) }
            _standardPackState.update { it.copy(installedTracks = standardTracks) }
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

    // === UK/AU Accent Pack & Standard Core Pack ===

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
                playerController.updateAccentTracks(tracks + _standardPackState.value.installedTracks)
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
            playerController.updateAccentTracks(_standardPackState.value.installedTracks)
            _accentPackState.value = AccentPackUiState(statusMessage = "UK/AU パックを削除しました")
        }
    }

    fun downloadStandardPack() {
        if (_standardPackState.value.isDownloading) return
        viewModelScope.launch {
            _standardPackState.update {
                it.copy(isDownloading = true, progress = null, statusMessage = null, errorMessage = null)
            }
            runCatching {
                repository.downloadStandardPack { progress ->
                    _standardPackState.update { it.copy(progress = progress) }
                }
            }.onSuccess { tracks ->
                playerController.updateAccentTracks(_accentPackState.value.installedTracks + tracks)
                _standardPackState.value = AccentPackUiState(
                    isDownloading = false,
                    installedTracks = tracks,
                    statusMessage = "標準コアパックを導入しました（${tracks.size} トラック）",
                )
            }.onFailure { err ->
                _standardPackState.update {
                    it.copy(
                        isDownloading = false,
                        progress = null,
                        errorMessage = "標準コアパック取得に失敗しました: ${err.message}",
                    )
                }
            }
        }
    }

    fun deleteStandardPack() {
        viewModelScope.launch {
            repository.deleteStandardPack()
            playerController.updateAccentTracks(_accentPackState.value.installedTracks)
            _standardPackState.value = AccentPackUiState(statusMessage = "標準コアパックを削除しました")
        }
    }

    fun startMultiAccentLoop() {
        val tracks = _accentPackState.value.installedTracks + _standardPackState.value.installedTracks
        playerController.startMultiAccentLoop(tracks)
    }

    fun startAccentForUnit(unitNumber: Int) {
        playerController.startAccentUnit(unitNumber)
    }

    fun startWeaknessMixAudioLoop() {
        val targetIds = focusTargets.value.map { it.unit.unitNumber }
        val dueIds = dueSrsReviews.value.map { it.unitId }
        val allTracks = _accentPackState.value.installedTracks + _standardPackState.value.installedTracks
        playerController.startWeaknessMixAudioLoop(
            unitIds = (targetIds + dueIds).distinct(),
            tracks = allTracks,
        )
    }

    // === Diagnostic Test & Interleaved Weakness Mix & SRS Review ===

    fun previewDiagnosticPromptCount(mode: DiagnosticMode, excludeUnit0: Boolean): Int {
        val units = HanonCatalog.allCurriculumUnits.filter { !excludeUnit0 || it.unitNumber != 0 }
        return when (mode) {
            DiagnosticMode.QUICK -> 15.coerceAtMost(units.size)
            DiagnosticMode.FULL -> units.size
        }
    }

    fun openDiagnosticSetup() {
        diagnosticTts.stop()
        recordingJob?.cancel()
        _diagnosticState.update { prev ->
            DiagnosticSessionUiState(
                sessionTitle = "診断テストの準備",
                selectedMode = prev.selectedMode,
                excludeUnit0 = prev.excludeUnit0,
                phase = DiagnosticPhase.SETUP,
            )
        }
    }

    fun updateDiagnosticSetup(mode: DiagnosticMode, excludeUnit0: Boolean) {
        _diagnosticState.update {
            it.copy(
                selectedMode = mode,
                excludeUnit0 = excludeUnit0,
            )
        }
    }

    fun confirmStartDiagnostic() {
        val cur = _diagnosticState.value
        val mode = cur.selectedMode
        val excludeU0 = cur.excludeUnit0
        diagnosticTts.stop()
        recordingJob?.cancel()
        val scripts = repository.getDiagnosticScripts()
        val dueIds = dueSrsReviews.value.map { it.unitId }.toSet()
        val prompts = when (mode) {
            DiagnosticMode.QUICK -> DiagnosticEngine.sampleQuickPrompts(
                scripts = scripts,
                targetCount = 15,
                excludeUnit0 = excludeU0,
                srsReviewUnits = dueIds,
            )
            DiagnosticMode.FULL -> DiagnosticEngine.samplePrompts(
                scripts = scripts,
                promptsPerUnit = 1,
                srsReviewUnits = dueIds,
                excludeUnit0 = excludeU0,
            )
        }
        val title = when (mode) {
            DiagnosticMode.QUICK -> "クイック診断（${prompts.size}問）"
            DiagnosticMode.FULL -> "フル診断（${prompts.size}問）"
        }
        _diagnosticState.value = DiagnosticSessionUiState(
            sessionTitle = title,
            selectedMode = mode,
            excludeUnit0 = excludeU0,
            prompts = prompts,
            currentIndex = 0,
            phase = DiagnosticPhase.READY,
        )
    }

    fun skipCurrentDiagnosticUnit() {
        diagnosticTts.stop()
        micAudioRecorder.requestStop()
        recordingJob?.cancel()
        _diagnosticState.update { state ->
            val currentUnit = state.currentPrompt?.unitNumber ?: return@update state
            var nextIdx = state.currentIndex + 1
            while (nextIdx < state.prompts.size && state.prompts[nextIdx].unitNumber == currentUnit) {
                nextIdx++
            }
            if (nextIdx >= state.prompts.size) {
                state.copy(phase = DiagnosticPhase.SUMMARY, currentResult = null, errorMessage = null)
            } else {
                state.copy(
                    currentIndex = nextIdx,
                    phase = DiagnosticPhase.READY,
                    currentResult = null,
                    errorMessage = null,
                )
            }
        }
    }

    fun startInitialDiagnostic(promptsPerUnit: Int = 1) {
        diagnosticTts.stop()
        recordingJob?.cancel()
        val scripts = repository.getDiagnosticScripts()
        val dueIds = dueSrsReviews.value.map { it.unitId }.toSet()
        val excludeU0 = _diagnosticState.value.excludeUnit0
        val prompts = DiagnosticEngine.samplePrompts(
            scripts = scripts,
            promptsPerUnit = promptsPerUnit,
            srsReviewUnits = dueIds,
            excludeUnit0 = excludeU0,
        )
        _diagnosticState.value = _diagnosticState.value.copy(
            sessionTitle = "フル診断（${prompts.size}問）",
            prompts = prompts,
            currentIndex = 0,
            phase = DiagnosticPhase.READY,
            currentResult = null,
            results = emptyList(),
            errorMessage = null,
        )
    }

    fun startSrsSurpriseReview() {
        diagnosticTts.stop()
        recordingJob?.cancel()
        val dueIds = dueSrsReviews.value.map { it.unitId }.toSet()
        if (dueIds.isEmpty()) return
        val scripts = repository.getDiagnosticScripts()
        val prompts = DiagnosticEngine.samplePrompts(
            scripts = scripts,
            promptsPerUnit = 2,
            unitFilter = dueIds,
            srsReviewUnits = dueIds,
        )
        _diagnosticState.value = _diagnosticState.value.copy(
            sessionTitle = "SRS 抜き打ち復習テスト（${dueIds.size} Unit）",
            prompts = prompts,
            currentIndex = 0,
            phase = DiagnosticPhase.READY,
            currentResult = null,
            results = emptyList(),
            errorMessage = null,
        )
    }

    fun startWeaknessMixPractice(overrideUnitIds: List<Int>? = null) {
        diagnosticTts.stop()
        recordingJob?.cancel()
        val focusIds = overrideUnitIds?.takeIf { it.isNotEmpty() }
            ?: focusTargets.value.map { it.unit.unitNumber }
        val dueIds = dueSrsReviews.value.map { it.unitId }
        val scripts = repository.getDiagnosticScripts()
        val interleaved = TierWeaknessPlanner.buildInterleavedQueue(
            focusUnitIds = focusIds,
            scripts = scripts,
            dueSrsUnitIds = dueIds,
            itemsPerUnit = 3,
        )
        val prompts = interleaved.map { item ->
            DiagnosticPrompt(
                id = item.id,
                unitNumber = item.unitNumber,
                grammarTier = item.grammarTier,
                scriptId = item.scriptId,
                unitTitle = item.title,
                grammarFocus = item.grammarFocus,
                cue = item.cue,
                cueJa = item.cueJa,
                expectedAnswer = item.answer,
                expectedAnswerJa = item.answerJa,
                modelSentence = item.modelSentence,
                isSrsReview = item.isSrsReview,
                modelSentenceJa = item.modelSentenceJa,
            )
        }
        _diagnosticState.value = _diagnosticState.value.copy(
            sessionTitle = "弱点ミックス交互練習（${(focusIds + dueIds).distinct().size} Unit）",
            prompts = prompts,
            currentIndex = 0,
            phase = DiagnosticPhase.READY,
            currentResult = null,
            results = emptyList(),
            errorMessage = null,
        )
    }

    fun playCurrentDiagnosticCue(autoStartMic: Boolean) {
        val prompt = _diagnosticState.value.currentPrompt ?: return
        _diagnosticState.update { it.copy(phase = DiagnosticPhase.PLAYING_CUE, errorMessage = null) }
        val spokenText = DiagnosticEngine.buildSpokenCueText(prompt)
        val started = diagnosticTts.speakWithCompletion(spokenText, AudioSourceType.UK_FEMALE) {
            if (autoStartMic) {
                startDiagnosticRecording()
            } else {
                _diagnosticState.update { it.copy(phase = DiagnosticPhase.READY) }
            }
        }
        if (!started) {
            _diagnosticState.update {
                it.copy(
                    phase = DiagnosticPhase.READY,
                    errorMessage = "端末TTSが準備中です。もう一度タップするか、下の手動判定で進めてください。",
                )
            }
        }
    }

    fun startDiagnosticRecording() {
        val prompt = _diagnosticState.value.currentPrompt ?: return
        val spec = AsrModelSpec.fromId(_asrModelState.value.selectedModelId)
        if (!repository.isAsrModelInstalled(spec)) {
            _diagnosticState.update {
                it.copy(
                    phase = DiagnosticPhase.READY,
                    errorMessage = "音声認識モデル (${spec.shortLabel}) が未導入です。",
                )
            }
            return
        }
        if (!micAudioRecorder.hasPermission()) {
            _diagnosticState.update {
                it.copy(
                    phase = DiagnosticPhase.READY,
                    errorMessage = "マイク権限が未許可です。",
                )
            }
            return
        }

        recordingJob?.cancel()
        recordingJob = viewModelScope.launch {
            _diagnosticState.update { it.copy(phase = DiagnosticPhase.RECORDING, errorMessage = null) }
            runCatching {
                micAudioRecorder.recordUtterance()
            }.onSuccess { capture ->
                _diagnosticState.update { it.copy(phase = DiagnosticPhase.EVALUATING) }
                val onsetMs = DiagnosticEngine.detectSpeechOnsetMs(
                    pcm = capture.samples,
                    sampleRate = MicAudioRecorder.SAMPLE_RATE,
                )
                val transcript = if (capture.hasSpeech && onsetMs >= 0L) {
                    runCatching { repository.transcribePcm(capture.samples, spec) }
                        .getOrDefault("")
                } else {
                    ""
                }
                val result = DiagnosticEngine.evaluateResponse(
                    prompt = prompt,
                    spokenTranscript = transcript,
                    latencyMs = onsetMs,
                    hasSpeech = capture.hasSpeech && onsetMs >= 0L,
                )
                repository.recordUnitMasteryAttempt(
                    unitId = prompt.unitNumber,
                    grammarTier = prompt.grammarTier,
                    latencyMs = result.latencyMs,
                    matchRatio = result.matchRatio,
                )
                _diagnosticState.update { state ->
                    state.copy(
                        phase = DiagnosticPhase.RESULT,
                        currentResult = result,
                        results = state.results + result,
                    )
                }
            }.onFailure { err ->
                _diagnosticState.update {
                    it.copy(
                        phase = DiagnosticPhase.READY,
                        errorMessage = "録音・解析に失敗しました: ${err.message}",
                    )
                }
            }
        }
    }

    fun stopDiagnosticRecording() {
        micAudioRecorder.requestStop()
    }

    fun overrideDiagnosticResult(status: MasteryStatus) {
        val current = _diagnosticState.value.currentResult ?: return
        viewModelScope.launch {
            repository.recordUnitMasteryAttempt(
                unitId = current.prompt.unitNumber,
                grammarTier = current.prompt.grammarTier,
                latencyMs = current.latencyMs,
                matchRatio = current.matchRatio,
                statusOverride = status,
            )
            val updated = current.copy(status = status, isManualOverride = true)
            _diagnosticState.update { state ->
                val list = state.results.toMutableList()
                if (list.isNotEmpty()) {
                    list[list.lastIndex] = updated
                }
                state.copy(currentResult = updated, results = list)
            }
        }
    }

    fun submitManualDiagnosticResult(status: MasteryStatus) {
        val prompt = _diagnosticState.value.currentPrompt ?: return
        viewModelScope.launch {
            val latency = when (status) {
                MasteryStatus.AUTOMATED -> 1_200L
                MasteryStatus.PROCEDURAL -> 3_000L
                MasteryStatus.UNMASTERED -> -1L
            }
            val ratio = when (status) {
                MasteryStatus.AUTOMATED -> 1.0f
                MasteryStatus.PROCEDURAL -> 0.85f
                MasteryStatus.UNMASTERED -> 0.0f
            }
            repository.recordUnitMasteryAttempt(
                unitId = prompt.unitNumber,
                grammarTier = prompt.grammarTier,
                latencyMs = latency,
                matchRatio = ratio,
                statusOverride = status,
            )
            val result = DiagnosticItemResult(
                prompt = prompt,
                spokenTranscript = "",
                latencyMs = latency,
                matchRatio = ratio,
                status = status,
                diffTokens = emptyList(),
                isManualOverride = true,
            )
            _diagnosticState.update { state ->
                state.copy(
                    phase = DiagnosticPhase.RESULT,
                    currentResult = result,
                    results = state.results + result,
                )
            }
        }
    }

    fun nextDiagnosticPrompt() {
        diagnosticTts.stop()
        _diagnosticState.update { state ->
            val nextIdx = state.currentIndex + 1
            if (nextIdx >= state.prompts.size) {
                state.copy(phase = DiagnosticPhase.SUMMARY, currentResult = null)
            } else {
                state.copy(
                    currentIndex = nextIdx,
                    phase = DiagnosticPhase.READY,
                    currentResult = null,
                    errorMessage = null,
                )
            }
        }
    }

    fun stopDiagnosticSession() {
        diagnosticTts.stop()
        micAudioRecorder.requestStop()
        recordingJob?.cancel()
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

    fun openUnitPractice(unitNumber: Int) {
        if (unitNumber in 0..19) {
            val hasOfficialAudio = audioMappings.value.keys.any { (drillId, _) ->
                HanonCatalog.getDrill(drillId)?.unitNumber == unitNumber
            }
            if (hasOfficialAudio || unitNumber == 0) {
                jumpToUnit(unitNumber)
            } else {
                startAccentForUnit(unitNumber)
            }
        } else {
            startAccentForUnit(unitNumber)
        }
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
        stopDiagnosticSession()
        diagnosticTts.shutdown()
        transcriptionCoordinator.cancelActive()
        viewModelScope.launch { repository.releaseTranscriber() }
        playerController.release()
        super.onCleared()
    }
}
