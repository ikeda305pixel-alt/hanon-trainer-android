package com.hanontrainer.app.data.asr

import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.model.SpeedMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TrackTranscriptionState(
    val activeDrillId: String? = null,
    val activeSpeedMode: SpeedMode? = null,
    val isRunning: Boolean = false,
    val processedSegments: Int = 0,
    val totalSegments: Int = 0,
    val errorMessage: String? = null,
)

/**
 * 公式MP3トラックのオンデマンド自動解析（多重起動防止＋1セグメントごとのリアルタイムRoom保存）。
 */
class TranscriptionCoordinator(
    private val repository: HanonRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentJob: Job? = null
    private var runningKey: Pair<String, SpeedMode>? = null

    private val _state = MutableStateFlow(TrackTranscriptionState())
    val state: StateFlow<TrackTranscriptionState> = _state.asStateFlow()

    fun ensureTranscribed(
        drillId: String,
        speedMode: SpeedMode,
        modelId: String,
        forceRetranscribe: Boolean = false,
    ) {
        val key = drillId to speedMode
        if (!forceRetranscribe && runningKey == key && currentJob?.isActive == true) {
            return
        }

        val spec = AsrModelSpec.fromId(modelId)
        if (!repository.isAsrModelInstalled(spec)) {
            return
        }

        if (runningKey != key) {
            currentJob?.cancel()
        }

        runningKey = key
        currentJob = scope.launch {
            try {
                if (!forceRetranscribe) {
                    val existing = repository.getTranscriptSegments(drillId, speedMode)
                    if (existing.isNotEmpty()) {
                        _state.update {
                            TrackTranscriptionState(
                                activeDrillId = drillId,
                                activeSpeedMode = speedMode,
                                isRunning = false,
                                processedSegments = existing.size,
                                totalSegments = existing.size,
                            )
                        }
                        return@launch
                    }
                }

                val mapping = repository.resolveAudioMapping(drillId, speedMode)
                    ?: return@launch

                _state.value = TrackTranscriptionState(
                    activeDrillId = drillId,
                    activeSpeedMode = speedMode,
                    isRunning = true,
                    processedSegments = 0,
                    totalSegments = 0,
                )

                if (forceRetranscribe) {
                    repository.deleteTranscriptForTrack(drillId, speedMode)
                }

                repository.transcribeAndCacheTrack(mapping, spec) { idx, startMs, endMs, text, total ->
                    repository.insertTranscriptSegment(
                        drillId = drillId,
                        speedMode = speedMode,
                        segmentIndex = idx,
                        startMs = startMs,
                        endMs = endMs,
                        text = text,
                        modelId = spec.id,
                    )
                    _state.update {
                        it.copy(
                            processedSegments = idx + 1,
                            totalSegments = total,
                        )
                    }
                }

                _state.update { it.copy(isRunning = false, errorMessage = null) }
            } catch (_: CancellationException) {
                _state.update { it.copy(isRunning = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "文字起こしに失敗しました: ${e.message}",
                    )
                }
            } finally {
                if (runningKey == key) {
                    runningKey = null
                }
            }
        }
    }

    fun cancelActive() {
        currentJob?.cancel()
        runningKey = null
        _state.update { it.copy(isRunning = false) }
    }
}
