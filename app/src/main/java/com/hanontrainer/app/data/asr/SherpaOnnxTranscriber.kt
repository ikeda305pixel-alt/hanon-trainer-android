package com.hanontrainer.app.data.asr

import android.content.Context
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.domain.asr.AudioPcmUtils
import com.hanontrainer.app.domain.asr.SilenceSegmenter
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class TranscriptionSummary(
    val savedSegments: Int,
    val totalChunks: Int,
    val decodedDurationMs: Long,
    val expectedDurationMs: Long,
    val coveredEndMs: Long,
    val retriedChunks: Int,
)

/**
 * sherpa-onnx (v2.0.4) の OfflineRecognizer + Whisper int8モデルで
 * 完全オンデバイス（オフライン）文字起こし＆タイムスタンプセグメント化を実行するクラス。
 *
 * v0.6.0 改善:
 * - tailPaddings = 1000（末尾欠け防止）
 * - チャンク単位の -1dB ピーク正規化
 * - 非無音チャンクが空文字を返した場合の前後 +450ms 拡張リトライ
 * - デコード尺・カバー率サマリーの返却
 */
class SherpaOnnxTranscriber(
    private val context: Context,
    private val modelManager: AsrModelManager,
) {
    companion object {
        const val PIPELINE_VERSION = "v2"
        private const val RETRY_EXPAND_MS = 450L
        private const val NON_SILENT_RMS_MIN = 0.003f
    }

    private val mutex = Mutex()
    private var recognizer: OfflineRecognizer? = null
    private var loadedModelId: String? = null

    private fun ensureRecognizerLocked(spec: AsrModelSpec): OfflineRecognizer {
        if (recognizer != null && loadedModelId == spec.id) {
            return recognizer!!
        }
        recognizer?.release()
        recognizer = null
        loadedModelId = null

        val dir = modelManager.modelDir(spec)
        require(modelManager.isInstalled(spec)) {
            "音声認識モデル (${spec.displayName}) が未導入です。"
        }

        val whisperConfig = OfflineWhisperModelConfig().apply {
            encoder = File(dir, spec.encoderFile).absolutePath
            decoder = File(dir, spec.decoderFile).absolutePath
            language = "en"
            task = "transcribe"
            tailPaddings = 1000
        }
        val modelConfig = OfflineModelConfig().apply {
            whisper = whisperConfig
            tokens = File(dir, spec.tokensFile).absolutePath
            numThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            provider = "cpu"
        }
        val recognizerConfig = OfflineRecognizerConfig().apply {
            featConfig = FeatureConfig(sampleRate = Mp3PcmDecoder.TARGET_SAMPLE_RATE, featureDim = 80)
            this.modelConfig = modelConfig
            decodingMethod = "greedy_search"
        }

        val created = OfflineRecognizer(assetManager = null, config = recognizerConfig)
        recognizer = created
        loadedModelId = spec.id
        return created
    }

    private fun decodeChunk(engine: OfflineRecognizer, samples: FloatArray): String {
        val stream = engine.createStream()
        return try {
            stream.acceptWaveform(samples, Mp3PcmDecoder.TARGET_SAMPLE_RATE)
            engine.decode(stream)
            cleanRecognizedText(engine.getResult(stream).text)
        } finally {
            stream.release()
        }
    }

    suspend fun transcribeTrack(
        mapping: AudioMappingEntity,
        spec: AsrModelSpec,
        onSegmentReady: suspend (
            index: Int,
            startMs: Long,
            endMs: Long,
            text: String,
            totalSegments: Int,
        ) -> Unit,
    ): TranscriptionSummary = withContext(Dispatchers.Default) {
        val decoded = Mp3PcmDecoder.decodeWithMetadata(
            context = context,
            uriOrPath = mapping.uriOrPath,
            isLocalFile = mapping.isLocalFile,
        )
        val pcm = decoded.samples
        val ranges = SilenceSegmenter.segment(pcm, sampleRate = Mp3PcmDecoder.TARGET_SAMPLE_RATE)
        if (ranges.isEmpty()) {
            return@withContext TranscriptionSummary(
                savedSegments = 0,
                totalChunks = 0,
                decodedDurationMs = decoded.decodedDurationMs,
                expectedDurationMs = decoded.expectedDurationMs,
                coveredEndMs = 0L,
                retriedChunks = 0,
            )
        }

        val expandSamples = ((Mp3PcmDecoder.TARGET_SAMPLE_RATE * RETRY_EXPAND_MS) / 1000L).toInt()
        var savedIndex = 0
        var maxCoveredEndMs = 0L
        var retriedChunks = 0

        mutex.withLock {
            val engine = ensureRecognizerLocked(spec)
            for (range in ranges) {
                currentCoroutineContext().ensureActive()
                val rawChunk = pcm.copyOfRange(range.startSample, range.endSample)
                val normalized = AudioPcmUtils.peakNormalize(rawChunk)
                var text = decodeChunk(engine, normalized)

                if (text.isEmpty() && AudioPcmUtils.computeRms(rawChunk) >= NON_SILENT_RMS_MIN) {
                    val retryStart = (range.startSample - expandSamples).coerceAtLeast(0)
                    val retryEnd = (range.endSample + expandSamples).coerceAtMost(pcm.size)
                    if (retryEnd > retryStart) {
                        val expandedRaw = pcm.copyOfRange(retryStart, retryEnd)
                        val expandedNorm = AudioPcmUtils.peakNormalize(expandedRaw)
                        text = decodeChunk(engine, expandedNorm)
                        retriedChunks += 1
                    }
                }

                if (text.isNotEmpty()) {
                    maxCoveredEndMs = maxOf(maxCoveredEndMs, range.endMs)
                    onSegmentReady(savedIndex, range.startMs, range.endMs, text, ranges.size)
                    savedIndex += 1
                }
            }
        }

        TranscriptionSummary(
            savedSegments = savedIndex,
            totalChunks = ranges.size,
            decodedDurationMs = decoded.decodedDurationMs,
            expectedDurationMs = decoded.expectedDurationMs,
            coveredEndMs = maxCoveredEndMs,
            retriedChunks = retriedChunks,
        )
    }

    private fun cleanRecognizedText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val lower = trimmed.lowercase()
        if (lower == "[blank_audio]" || lower == "(silence)" || lower == "[silence]" ||
            lower == "(music)" || lower == "[music]" || lower == "..." || lower == "."
        ) {
            return ""
        }
        return trimmed
    }

    suspend fun transcribePcm(samples: FloatArray, spec: AsrModelSpec): String =
        withContext(Dispatchers.Default) {
            if (samples.isEmpty()) return@withContext ""
            val normalized = AudioPcmUtils.peakNormalize(samples)
            mutex.withLock {
                val engine = ensureRecognizerLocked(spec)
                decodeChunk(engine, normalized)
            }
        }

    suspend fun release() = mutex.withLock {
        recognizer?.release()
        recognizer = null
        loadedModelId = null
    }
}
