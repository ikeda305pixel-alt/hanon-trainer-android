package com.hanontrainer.app.data.asr

import com.hanontrainer.app.data.prefs.TranscriptCoverageMeta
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
    val decodedDurationMs: Long = 0L,
    val expectedDurationMs: Long = 0L,
    val coveredEndMs: Long = 0L,
    val errorMessage: String? = null,
)

/**
 * 公式MP3トラックのオンデマンド自動解析（多重起動防止＋1セグメントごとのリアルタイムRoom保存＋完走メタ記録）。
 * 途中キャンセルで欠損したキャッシュや旧パイプライン版(v1)キャッシュは自動的に再解析して修復する。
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

        val expectedSuffix = "@${SherpaOnnxTranscriber.PIPELINE_VERSION}"
        runningKey = key
        currentJob = scope.launch {
            try {
                if (!forceRetranscribe) {
                    val existing = repository.getTranscriptSegments(drillId, speedMode)
                    val meta = repository.getTranscriptCoverage(drillId, speedMode)
                    val isCompleteV2 = existing.isNotEmpty() &&
                        meta != null &&
                        meta.modelTag.endsWith(expectedSuffix)
                    if (isCompleteV2) {
                        _state.update {
                            TrackTranscriptionState(
                                activeDrillId = drillId,
                                activeSpeedMode = speedMode,
                                isRunning = false,
                                processedSegments = existing.size,
                                totalSegments = existing.size,
                                decodedDurationMs = meta!!.decodedDurationMs,
                                expectedDurationMs = meta.expectedDurationMs,
                                coveredEndMs = existing.maxOfOrNull { seg -> seg.endMs } ?: 0L,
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

                // 古いキャッシュ・途中キャンセル欠損データをクリアしてから新規解析
                repository.deleteTranscriptForTrack(drillId, speedMode)

                val summary = repository.transcribeAndCacheTrack(mapping, spec) { idx, startMs, endMs, text, total ->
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
                            coveredEndMs = maxOf(it.coveredEndMs, endMs),
                        )
                    }
                }

                // キャンセルされず最後まで完走した場合のみ完了メタを保存
                repository.saveTranscriptCoverage(
                    drillId = drillId,
                    speedMode = speedMode,
                    meta = TranscriptCoverageMeta(
                        modelTag = "${spec.id}$expectedSuffix",
                        decodedDurationMs = summary.decodedDurationMs,
                        expectedDurationMs = summary.expectedDurationMs,
                        savedSegments = summary.savedSegments,
                    ),
                )

                _state.update {
                    it.copy(
                        isRunning = false,
                        processedSegments = summary.savedSegments,
                        totalSegments = summary.totalChunks,
                        decodedDurationMs = summary.decodedDurationMs,
                        expectedDurationMs = summary.expectedDurationMs,
                        coveredEndMs = summary.coveredEndMs,
                        errorMessage = null,
                    )
                }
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
