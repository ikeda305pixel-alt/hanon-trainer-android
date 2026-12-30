package com.hanontrainer.app.data.asr

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.hanontrainer.app.MainActivity
import com.hanontrainer.app.data.prefs.ResumePreferences
import com.hanontrainer.app.data.prefs.TranscriptCoverageMeta
import com.hanontrainer.app.data.repository.HanonRepository
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.SpeedMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BatchTranscriptionState(
    val isRunning: Boolean = false,
    val completedTracks: Int = 0,
    val totalTracks: Int = 0,
    val currentDrillCode: String = "",
    val unitFilter: Int? = null,
    val errorMessage: String? = null,
    val finishedMessage: String? = null,
)

/**
 * 未解析（または v2 完了メタ欠落）の公式MP3トラックをまとめてバックグラウンド文字起こしする ForegroundService。
 * forceAll=true の場合は全トラックを選択モデルで再解析する。
 */
class BatchTranscriptionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            batchJob?.cancel()
            _state.update { it.copy(isRunning = false, finishedMessage = "一括解析をキャンセルしました") }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val unitFilter = intent?.getIntExtra(EXTRA_UNIT_FILTER, -1)?.takeIf { it >= 0 }
        val modelId = intent?.getStringExtra(EXTRA_MODEL_ID) ?: AsrModelSpec.WHISPER_TINY_EN.id
        val forceAll = intent?.getBooleanExtra(EXTRA_FORCE_ALL, false) ?: false
        val spec = AsrModelSpec.fromId(modelId)
        val expectedSuffix = "@${SherpaOnnxTranscriber.PIPELINE_VERSION}"

        createNotificationChannel()
        val initialNotif = buildNotification("公式MP3の事前解析を準備中…", 0, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, initialNotif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, initialNotif)
        }

        batchJob?.cancel()
        batchJob = scope.launch {
            val repository = HanonRepository(applicationContext)
            try {
                if (!repository.isAsrModelInstalled(spec)) {
                    _state.value = BatchTranscriptionState(
                        isRunning = false,
                        errorMessage = "音声認識モデル (${spec.displayName}) を先にダウンロードしてください。",
                    )
                    return@launch
                }

                if (forceAll && unitFilter == null) {
                    repository.clearAllTranscripts()
                }

                val allMappings = repository.getAllAudioMappings()
                val coverageMap = repository.getAllTranscriptCoverage()
                val alreadyDoneV2 = repository.getTranscribedTrackKeys()
                    .map { it.drillId to it.speedMode }
                    .filter { (dId, sModeStr) ->
                        val sMode = runCatching { SpeedMode.valueOf(sModeStr) }.getOrNull() ?: return@filter false
                        val meta = coverageMap[ResumePreferences.coverageKey(dId, sMode)]
                        meta != null && meta.modelTag.endsWith(expectedSuffix)
                    }
                    .toSet()

                val targets = allMappings.filter { mapping ->
                    val drill = HanonCatalog.getDrill(mapping.drillId) ?: return@filter false
                    val unitMatch = unitFilter == null || drill.unitNumber == unitFilter
                    unitMatch && (forceAll || (mapping.drillId to mapping.speedMode) !in alreadyDoneV2)
                }.sortedBy { it.drillId }

                if (targets.isEmpty()) {
                    _state.value = BatchTranscriptionState(
                        isRunning = false,
                        finishedMessage = if (unitFilter != null) {
                            "Unit $unitFilter はすべて最新解析済みです"
                        } else {
                            "取り込み済みトラックはすべて最新解析済みです"
                        },
                    )
                    return@launch
                }

                _state.value = BatchTranscriptionState(
                    isRunning = true,
                    completedTracks = 0,
                    totalTracks = targets.size,
                    unitFilter = unitFilter,
                )

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                targets.forEachIndexed { idx, mapping ->
                    val drill = HanonCatalog.getDrill(mapping.drillId)
                    val speedMode = runCatching { SpeedMode.valueOf(mapping.speedMode) }
                        .getOrDefault(SpeedMode.NATURAL)
                    val label = "${drill?.displayCode ?: mapping.drillId} (${speedMode.label})"

                    _state.update {
                        it.copy(
                            completedTracks = idx,
                            currentDrillCode = label,
                        )
                    }
                    nm.notify(
                        NOTIF_ID,
                        buildNotification("解析中: $label (${idx + 1}/${targets.size})", idx, targets.size),
                    )

                    repository.deleteTranscriptForTrack(mapping.drillId, speedMode)
                    val summary = repository.transcribeAndCacheTrack(mapping, spec) { segIdx, startMs, endMs, text, _ ->
                        repository.insertTranscriptSegment(
                            drillId = mapping.drillId,
                            speedMode = speedMode,
                            segmentIndex = segIdx,
                            startMs = startMs,
                            endMs = endMs,
                            text = text,
                            modelId = spec.id,
                        )
                    }
                    repository.saveTranscriptCoverage(
                        drillId = mapping.drillId,
                        speedMode = speedMode,
                        meta = TranscriptCoverageMeta(
                            modelTag = "${spec.id}$expectedSuffix",
                            decodedDurationMs = summary.decodedDurationMs,
                            expectedDurationMs = summary.expectedDurationMs,
                            savedSegments = summary.savedSegments,
                        ),
                    )

                    _state.update { it.copy(completedTracks = idx + 1) }
                }

                _state.value = BatchTranscriptionState(
                    isRunning = false,
                    completedTracks = targets.size,
                    totalTracks = targets.size,
                    unitFilter = unitFilter,
                    finishedMessage = "解析が完了しました（${targets.size} トラック・${spec.shortLabel}）",
                )
            } catch (_: CancellationException) {
                _state.update { it.copy(isRunning = false, finishedMessage = "一括解析をキャンセルしました") }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        errorMessage = "一括解析中にエラーが発生しました: ${e.message}",
                    )
                }
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "公式MP3 オンデバイス文字起こし",
            NotificationManager.IMPORTANCE_LOW,
        )
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String, progress: Int, max: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, BatchTranscriptionService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("英語のハノン 初級｜音声解析")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setProgress(max, progress, max <= 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "キャンセル", cancelIntent)
            .build()
    }

    override fun onDestroy() {
        batchJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "hanon_asr_batch"
        private const val NOTIF_ID = 4001
        const val ACTION_START = "com.hanontrainer.app.action.BATCH_ASR_START"
        const val ACTION_CANCEL = "com.hanontrainer.app.action.BATCH_ASR_CANCEL"
        const val EXTRA_UNIT_FILTER = "unit_filter"
        const val EXTRA_MODEL_ID = "model_id"
        const val EXTRA_FORCE_ALL = "force_all"

        private val _state = MutableStateFlow(BatchTranscriptionState())
        val state: StateFlow<BatchTranscriptionState> = _state.asStateFlow()

        fun start(context: Context, modelId: String, unitFilter: Int? = null, forceAll: Boolean = false) {
            val intent = Intent(context, BatchTranscriptionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODEL_ID, modelId)
                putExtra(EXTRA_FORCE_ALL, forceAll)
                if (unitFilter != null) putExtra(EXTRA_UNIT_FILTER, unitFilter)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun cancel(context: Context) {
            val intent = Intent(context, BatchTranscriptionService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
