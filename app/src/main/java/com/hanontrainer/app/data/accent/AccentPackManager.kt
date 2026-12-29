package com.hanontrainer.app.data.accent

import android.content.Context
import com.hanontrainer.app.domain.model.AccentTrack
import com.hanontrainer.app.domain.model.AudioSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class AccentDownloadProgress(
    val phase: String,
    val bytesRead: Long = 0L,
    val totalBytes: Long = -1L,
    val extractedCount: Int = 0,
) {
    val fraction: Float?
        get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

/**
 * GitHub Releases (`accent-pack-v1`) から完全オリジナル UK/AU 4話者類題パックを
 * 1タップでダウンロード・安全展開・manifest読み込みするマネージャー。
 */
class AccentPackManager(private val context: Context) {

    companion object {
        const val PACK_DOWNLOAD_URL =
            "https://github.com/ikeda305pixel-alt/hanon-trainer-android/releases/download/accent-pack-v1/hanon-uk-au-pack-v1.zip"
        private const val MAX_REDIRECTS = 5
    }

    val packDir: File
        get() = File(context.filesDir, "accent_pack")

    private val manifestFile: File
        get() = File(packDir, "manifest.json")

    fun isInstalled(): Boolean = manifestFile.exists()

    fun resolveAudioFile(track: AccentTrack): File =
        File(packDir, track.relativeFilePath)

    suspend fun downloadAndInstall(
        url: String = PACK_DOWNLOAD_URL,
        onProgress: (AccentDownloadProgress) -> Unit,
    ): List<AccentTrack> = withContext(Dispatchers.IO) {
        val tempZip = File(context.cacheDir, "accent_pack_download.zip")
        try {
            onProgress(AccentDownloadProgress(phase = "UK/AU パックに接続中…"))
            downloadWithRedirects(url, tempZip, onProgress)

            val targetRoot = packDir
            if (targetRoot.exists()) targetRoot.deleteRecursively()
            targetRoot.mkdirs()

            onProgress(AccentDownloadProgress(phase = "音声パックを展開中…"))
            extractZipSafely(tempZip, targetRoot, onProgress)

            loadInstalledTracks()
        } finally {
            if (tempZip.exists()) tempZip.delete()
        }
    }

    private fun downloadWithRedirects(
        startUrl: String,
        outFile: File,
        onProgress: (AccentDownloadProgress) -> Unit,
    ) {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "HanonTrainerAndroid/0.3")
            }
            try {
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("リダイレクト先URLが取得できませんでした ($code)")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects += 1
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("ダウンロードに失敗しました (HTTP $code)")
                }
                val total = conn.contentLengthLong
                var readTotal = 0L
                val buf = ByteArray(32 * 1024)
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            readTotal += n
                            onProgress(
                                AccentDownloadProgress(
                                    phase = "UK/AU パックを取得中…",
                                    bytesRead = readTotal,
                                    totalBytes = total,
                                )
                            )
                        }
                    }
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("リダイレクト回数が上限を超えました")
    }

    private fun extractZipSafely(
        zipFile: File,
        targetRoot: File,
        onProgress: (AccentDownloadProgress) -> Unit,
    ) {
        val canonicalRoot = targetRoot.canonicalPath + File.separator
        val buffer = ByteArray(32 * 1024)
        var count = 0

        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val outFile = File(targetRoot, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("不正なZIPパスを検出しました: ${entry.name}")
                    }
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val n = zis.read(buffer)
                            if (n <= 0) break
                            fos.write(buffer, 0, n)
                        }
                    }
                    count += 1
                    if (count % 5 == 0) {
                        onProgress(
                            AccentDownloadProgress(
                                phase = "音声パックを展開中… ($count ファイル)",
                                extractedCount = count,
                            )
                        )
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    suspend fun loadInstalledTracks(): List<AccentTrack> = withContext(Dispatchers.IO) {
        val mf = manifestFile
        if (!mf.exists()) return@withContext emptyList()
        val json = JSONObject(mf.readText())
        val arr = json.optJSONArray("tracks") ?: return@withContext emptyList()
        val result = mutableListOf<AccentTrack>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val speakerId = obj.getString("speakerId")
            val sourceType = AudioSourceType.fromSpeakerId(speakerId) ?: continue
            val relPath = obj.getString("fileName")
            if (!File(packDir, relPath).exists()) continue
            result.add(
                AccentTrack(
                    id = obj.getString("id"),
                    unitNumber = obj.getInt("unitNumber"),
                    patternIndex = obj.optInt("patternIndex", 1),
                    sourceType = sourceType,
                    title = obj.getString("title"),
                    grammarFocus = obj.optString("grammarFocus", ""),
                    relativeFilePath = relPath,
                    modelSentence = obj.optString("modelSentence", ""),
                )
            )
        }
        result
    }

    suspend fun deletePack() = withContext(Dispatchers.IO) {
        if (packDir.exists()) {
            packDir.deleteRecursively()
        }
    }
}
