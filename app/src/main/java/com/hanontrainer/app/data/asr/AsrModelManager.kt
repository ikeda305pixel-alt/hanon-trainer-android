package com.hanontrainer.app.data.asr

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class AsrModelSpec(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val approxSizeMb: Int,
    val encoderFile: String,
    val decoderFile: String,
    val tokensFile: String,
    val baseUrl: String,
) {
    WHISPER_TINY_EN(
        id = "whisper-tiny.en",
        displayName = "Whisper tiny.en (int8・高速)",
        shortLabel = "tiny.en (104MB)",
        description = "超高速：軽量チェック向け・約104MB・英語特化",
        approxSizeMb = 104,
        encoderFile = "tiny.en-encoder.int8.onnx",
        decoderFile = "tiny.en-decoder.int8.onnx",
        tokensFile = "tiny.en-tokens.txt",
        baseUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny.en/resolve/main/",
    ),
    WHISPER_BASE_EN(
        id = "whisper-base.en",
        displayName = "Whisper base.en (int8・バランス)",
        shortLabel = "base.en (161MB)",
        description = "バランス：速度と精度の両立・約161MB",
        approxSizeMb = 161,
        encoderFile = "base.en-encoder.int8.onnx",
        decoderFile = "base.en-decoder.int8.onnx",
        tokensFile = "base.en-tokens.txt",
        baseUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base.en/resolve/main/",
    ),
    WHISPER_SMALL_EN(
        id = "whisper-small.en",
        displayName = "Whisper small.en (int8・高精度)",
        shortLabel = "small.en (358MB)",
        description = "Pixel 7a推奨・最高精度：連結・弱形・短コマンドに強い・約358MB",
        approxSizeMb = 358,
        encoderFile = "small.en-encoder.int8.onnx",
        decoderFile = "small.en-decoder.int8.onnx",
        tokensFile = "small.en-tokens.txt",
        baseUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small.en/resolve/main/",
    ),
    ;

    val requiredFiles: List<String>
        get() = listOf(tokensFile, encoderFile, decoderFile)

    companion object {
        fun fromId(id: String): AsrModelSpec =
            entries.firstOrNull { it.id == id } ?: WHISPER_TINY_EN
    }
}

data class AsrModelDownloadProgress(
    val modelId: String,
    val phase: String,
    val currentFileIndex: Int,
    val totalFiles: Int,
    val bytesRead: Long,
    val totalBytes: Long,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

/**
 * オンデバイス Whisper int8量子化モデル（sherpa-onnx形式）を
 * HuggingFace から直接3ファイルダウンロード・管理するマネージャー。
 * APK本体にモデルは同梱しない。
 */
class AsrModelManager(private val context: Context) {

    companion object {
        private const val MAX_REDIRECTS = 5
    }

    private val modelsRoot: File
        get() = File(context.filesDir, "asr_models")

    fun modelDir(spec: AsrModelSpec): File = File(modelsRoot, spec.id)

    fun isInstalled(spec: AsrModelSpec): Boolean {
        val dir = modelDir(spec)
        return spec.requiredFiles.all { name ->
            val f = File(dir, name)
            f.exists() && f.length() > 1_000L
        }
    }

    fun installedModelIds(): Set<String> =
        AsrModelSpec.entries.filter { isInstalled(it) }.map { it.id }.toSet()

    suspend fun downloadModel(
        spec: AsrModelSpec,
        onProgress: (AsrModelDownloadProgress) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val dir = modelDir(spec)
        dir.mkdirs()

        val files = spec.requiredFiles
        files.forEachIndexed { idx, fileName ->
            val target = File(dir, fileName)
            if (target.exists() && target.length() > 1_000L) {
                onProgress(
                    AsrModelDownloadProgress(
                        modelId = spec.id,
                        phase = "確認済み: $fileName",
                        currentFileIndex = idx + 1,
                        totalFiles = files.size,
                        bytesRead = target.length(),
                        totalBytes = target.length(),
                    )
                )
                return@forEachIndexed
            }

            val tmpFile = File(dir, "$fileName.tmp")
            if (tmpFile.exists()) tmpFile.delete()
            val url = "${spec.baseUrl}$fileName"
            try {
                downloadFileWithRedirects(
                    startUrl = url,
                    outFile = tmpFile,
                    modelId = spec.id,
                    fileIndex = idx + 1,
                    totalFiles = files.size,
                    fileName = fileName,
                    onProgress = onProgress,
                )
                if (tmpFile.length() < 1_000L) {
                    throw IllegalStateException("ダウンロードしたファイルサイズが小さすぎます: $fileName")
                }
                if (target.exists()) target.delete()
                if (!tmpFile.renameTo(target)) {
                    tmpFile.copyTo(target, overwrite = true)
                    tmpFile.delete()
                }
            } catch (e: Exception) {
                if (tmpFile.exists()) tmpFile.delete()
                throw e
            }
        }
    }

    private fun downloadFileWithRedirects(
        startUrl: String,
        outFile: File,
        modelId: String,
        fileIndex: Int,
        totalFiles: Int,
        fileName: String,
        onProgress: (AsrModelDownloadProgress) -> Unit,
    ) {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 25_000
                readTimeout = 120_000
                setRequestProperty("User-Agent", "HanonTrainerAndroid/0.6")
            }
            try {
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("リダイレクト先が取得できませんでした ($code)")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects += 1
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("ダウンロードに失敗しました (HTTP $code): $fileName")
                }

                val totalBytes = conn.contentLengthLong
                var bytesRead = 0L
                var lastReportMs = 0L
                val buf = ByteArray(64 * 1024)
                BufferedInputStream(conn.inputStream, 64 * 1024).use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            bytesRead += n
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 150L || (totalBytes > 0L && bytesRead == totalBytes)) {
                                lastReportMs = now
                                onProgress(
                                    AsrModelDownloadProgress(
                                        modelId = modelId,
                                        phase = "取得中 ($fileIndex/$totalFiles): $fileName",
                                        currentFileIndex = fileIndex,
                                        totalFiles = totalFiles,
                                        bytesRead = bytesRead,
                                        totalBytes = totalBytes,
                                    )
                                )
                            }
                        }
                    }
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("リダイレクト回数が上限を超えました: $fileName")
    }

    suspend fun deleteModel(spec: AsrModelSpec) = withContext(Dispatchers.IO) {
        val dir = modelDir(spec)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }
}
