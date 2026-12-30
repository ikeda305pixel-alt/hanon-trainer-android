package com.hanontrainer.app.data.asr

import android.content.Context
import com.hanontrainer.app.data.db.AudioMappingEntity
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

/**
 * sherpa-onnx (v2.0.4) の OfflineRecognizer + Whisper int8モデルで
 * 完全オンデバイス（オフライン）文字起こし＆タイムスタンプセグメント化を実行するクラス。
 */
class SherpaOnnxTranscriber(
    private val context: Context,
    private val modelManager: AsrModelManager,
) {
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
            tailPaddings = -1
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
    ): Int = withContext(Dispatchers.Default) {
        val pcm = Mp3PcmDecoder.decodeTo16kMonoFloat(
            context = context,
            uriOrPath = mapping.uriOrPath,
            isLocalFile = mapping.isLocalFile,
        )
        val ranges = SilenceSegmenter.segment(pcm, sampleRate = Mp3PcmDecoder.TARGET_SAMPLE_RATE)
        if (ranges.isEmpty()) return@withContext 0

        var savedIndex = 0
        mutex.withLock {
            val engine = ensureRecognizerLocked(spec)
            for (range in ranges) {
                currentCoroutineContext().ensureActive()
                val chunk = pcm.copyOfRange(range.startSample, range.endSample)
                val stream = engine.createStream()
                val text = try {
                    stream.acceptWaveform(chunk, Mp3PcmDecoder.TARGET_SAMPLE_RATE)
                    engine.decode(stream)
                    cleanRecognizedText(engine.getResult(stream).text)
                } finally {
                    stream.release()
                }
                if (text.isNotEmpty()) {
                    onSegmentReady(savedIndex, range.startMs, range.endMs, text, ranges.size)
                    savedIndex += 1
                }
            }
        }
        savedIndex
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

    suspend fun release() = mutex.withLock {
        recognizer?.release()
        recognizer = null
        loadedModelId = null
    }
}
