package com.hanontrainer.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.data.db.StumblePinEntity
import com.hanontrainer.app.data.importer.ImportProgress
import com.hanontrainer.app.data.importer.ImportReport
import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.diagnostics.WeaknessAggregator
import com.hanontrainer.app.domain.diagnostics.WeaknessSummary
import com.hanontrainer.app.domain.model.DrillProgressSnapshot
import com.hanontrainer.app.domain.model.DrillRating
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.playback.HanonPlayerController
import com.hanontrainer.app.playback.PlayerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportUiState(
    val isImporting: Boolean = false,
    val progress: ImportProgress? = null,
    val lastReport: ImportReport? = null,
    val errorMessage: String? = null,
)

data class HomeStats(
    val goodCount: Int = 0,
    val fairCount: Int = 0,
    val poorCount: Int = 0,
    val totalPlays: Int = 0,
    val totalPins: Int = 0,
    val mappedAudioCount: Int = 0,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HanonRepository(application.applicationContext)
    val playerController = HanonPlayerController(application.applicationContext, repository)

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    val playerState: StateFlow<PlayerUiState> = playerController.state

    val audioMappings: StateFlow<Map<Pair<String, SpeedMode>, AudioMappingEntity>> =
        repository.audioMappingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val progressMap: StateFlow<Map<String, DrillProgressSnapshot>> =
        repository.progressFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val allPins: StateFlow<List<StumblePinEntity>> =
        repository.allPinsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val resumePoint: StateFlow<ResumePoint?> =
        repository.resumePointFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val homeStats: StateFlow<HomeStats> = combine(
        progressMap,
        allPins,
        audioMappings,
    ) { progress, pins, mappings ->
        HomeStats(
            goodCount = progress.values.count { it.rating == DrillRating.GOOD },
            fairCount = progress.values.count { it.rating == DrillRating.FAIR },
            poorCount = progress.values.count { it.rating == DrillRating.POOR },
            totalPlays = progress.values.sumOf { it.playCount },
            totalPins = pins.size,
            mappedAudioCount = mappings.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeStats())

    val topWeaknesses: StateFlow<List<WeaknessSummary>> = combine(
        progressMap,
        allPins,
    ) { progress, pins ->
        val pinCounts = pins.groupingBy { it.drillId }.eachCount()
        WeaknessAggregator.rankWeakTags(
            drills = HanonCatalog.drills,
            progressMap = progress,
            pinCountByDrill = pinCounts,
            topN = 3,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        playerController.connect()
    }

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
                false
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
        playerController.release()
        super.onCleared()
    }
}
