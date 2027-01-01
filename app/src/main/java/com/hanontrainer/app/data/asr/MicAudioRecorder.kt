package com.hanontrainer.app.data.asr

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.hanontrainer.app.domain.asr.AudioPcmUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

data class MicCaptureResult(
    val samples: FloatArray,
    val durationMs: Long,
    val hasSpeech: Boolean,
)

/**
 * 診断テスト用の 16kHz モノラル PCM マイク録音＆簡易VAD自動停止レコーダー。
 *
 * - 発話開始後に [trailingSilenceStopMs]（既定 1400ms）無音が続くか、[maxRecordMs]（既定 8000ms）で自動停止
 * - 呼び出し側の [requestStop] でも即時停止可能
 * - AudioRecord は finally で必ず release() してリークを防止
 */
class MicAudioRecorder(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val CHUNK_SAMPLES = 320 // 20ms @ 16kHz
        private const val SPEECH_RMS_THRESHOLD = 0.018f
        private const val DEFAULT_MAX_RECORD_MS = 8_000L
        private const val DEFAULT_TRAILING_SILENCE_MS = 1_400L
    }

    private val stopFlag = AtomicBoolean(false)
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    fun requestStop() {
        stopFlag.set(true)
    }

    @SuppressLint("MissingPermission")
    suspend fun recordUtterance(
        maxRecordMs: Long = DEFAULT_MAX_RECORD_MS,
        trailingSilenceStopMs: Long = DEFAULT_TRAILING_SILENCE_MS,
    ): MicCaptureResult = withContext(Dispatchers.IO) {
        if (!hasPermission()) {
            throw SecurityException("マイク権限（RECORD_AUDIO）が許可されていません。")
        }
        stopFlag.set(false)
        _amplitude.value = 0f

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = maxOf(minBuf, CHUNK_SAMPLES * 2 * 4)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("マイクの初期化に失敗しました。")
        }

        val collected = mutableListOf<FloatArray>()
        val shortBuf = ShortArray(CHUNK_SAMPLES)
        var totalSamples = 0L
        var speechDetected = false
        var trailingSilenceSamples = 0L
        val maxSamples = (SAMPLE_RATE * maxRecordMs) / 1000L
        val trailingStopSamples = (SAMPLE_RATE * trailingSilenceStopMs) / 1000L

        try {
            recorder.startRecording()
            while (!stopFlag.get() && totalSamples < maxSamples) {
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read <= 0) continue

                val floats = FloatArray(read) { i -> shortBuf[i] / 32768f }
                collected.add(floats)
                totalSamples += read

                val rms = AudioPcmUtils.computeRms(floats)
                _amplitude.value = (rms * 5f).coerceIn(0f, 1f)

                if (rms >= SPEECH_RMS_THRESHOLD) {
                    speechDetected = true
                    trailingSilenceSamples = 0L
                } else if (speechDetected) {
                    trailingSilenceSamples += read
                    if (trailingSilenceSamples >= trailingStopSamples) {
                        break
                    }
                }
            }
        } finally {
            _amplitude.value = 0f
            runCatching { recorder.stop() }
            recorder.release()
        }

        val pcm = AudioPcmUtils.concatFloatArrays(collected)
        val durationMs = if (pcm.isEmpty()) 0L else (pcm.size.toLong() * 1000L) / SAMPLE_RATE.toLong()
        MicCaptureResult(
            samples = pcm,
            durationMs = durationMs,
            hasSpeech = speechDetected,
        )
    }
}
