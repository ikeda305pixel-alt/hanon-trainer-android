package com.hanontrainer.app.data.importer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.hanontrainer.app.data.db.AudioMappingEntity
import com.hanontrainer.app.domain.audio.HanonFilenameParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class ImportProgress(
    val phase: String,
    val processedFiles: Int,
    val mappedCount: Int,
    val currentFileName: String = "",
)

data class ImportReport(
    val totalAudioFilesFound: Int,
    val mappedCount: Int,
    val unmatchedNames: List<String>,
    val sourceLabel: String,
)

class OfficialAudioImporter(private val context: Context) {

    private val audioRootDir: File
        get() = File(context.filesDir, "official_audio")

    suspend fun importFromZipUri(
        zipUri: Uri,
        onProgress: (ImportProgress) -> Unit,
    ): Pair<List<AudioMappingEntity>, ImportReport> = withContext(Dispatchers.IO) {
        val targetRoot = audioRootDir
        if (targetRoot.exists()) {
            targetRoot.deleteRecursively()
        }
        targetRoot.mkdirs()

        val result = try {
            extractZipWithCharset(zipUri, targetRoot, StandardCharsets.UTF_8, onProgress)
        } catch (e: IllegalArgumentException) {
            // 日本語ファイル名を含む旧式ZIP（MS932/Shift-JIS）向けフォールバック
            targetRoot.deleteRecursively()
            targetRoot.mkdirs()
            extractZipWithCharset(zipUri, targetRoot, Charset.forName("MS932"), onProgress)
        }
        result
    }

    private fun extractZipWithCharset(
        zipUri: Uri,
        targetRoot: File,
        charset: Charset,
        onProgress: (ImportProgress) -> Unit,
    ): Pair<List<AudioMappingEntity>, ImportReport> {
        val canonicalRootPath = targetRoot.canonicalPath + File.separator
        val mappingsByKey = LinkedHashMap<Pair<String, String>, AudioMappingEntity>()
        val unmatched = mutableListOf<String>()
        var audioFound = 0
        var processed = 0
        val now = System.currentTimeMillis()
        val buffer = ByteArray(64 * 1024)

        val rawStream = context.contentResolver.openInputStream(zipUri)
            ?: throw IllegalStateException("ZIPファイルを開けませんでした。")

        rawStream.use { stream ->
            ZipInputStream(BufferedInputStream(stream, 64 * 1024), charset).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val entryName = entry.name
                        processed += 1
                        if (HanonFilenameParser.isSupportedAudioFile(entryName)) {
                            audioFound += 1
                            val safeOutFile = File(targetRoot, entryName)
                            val canonicalOutPath = safeOutFile.canonicalPath
                            if (!canonicalOutPath.startsWith(canonicalRootPath)) {
                                // Zip Slip 防止
                                throw SecurityException("不正なパスが含まれるZIPエントリを検出しました: $entryName")
                            }
                            safeOutFile.parentFile?.mkdirs()
                            FileOutputStream(safeOutFile).use { fos ->
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    fos.write(buffer, 0, read)
                                }
                            }

                            val parsed = HanonFilenameParser.parse(entryName)
                            if (parsed != null) {
                                val entity = AudioMappingEntity(
                                    drillId = parsed.drillId,
                                    speedMode = parsed.speedMode.name,
                                    uriOrPath = safeOutFile.absolutePath,
                                    isLocalFile = true,
                                    originalName = entryName,
                                    importedAt = now,
                                )
                                mappingsByKey[parsed.drillId to parsed.speedMode.name] = entity
                            } else {
                                unmatched.add(entryName.substringAfterLast('/'))
                            }

                            onProgress(
                                ImportProgress(
                                    phase = "ZIPを展開・自動紐づけ中…",
                                    processedFiles = processed,
                                    mappedCount = mappingsByKey.size,
                                    currentFileName = entryName.substringAfterLast('/'),
                                )
                            )
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val report = ImportReport(
            totalAudioFilesFound = audioFound,
            mappedCount = mappingsByKey.size,
            unmatchedNames = unmatched,
            sourceLabel = "ZIPファイル展開",
        )
        return mappingsByKey.values.toList() to report
    }

    suspend fun importFromFolderUri(
        treeUri: Uri,
        onProgress: (ImportProgress) -> Unit,
    ): Pair<List<AudioMappingEntity>, ImportReport> = withContext(Dispatchers.IO) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }

        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("フォルダを開けませんでした。")

        val mappingsByKey = LinkedHashMap<Pair<String, String>, AudioMappingEntity>()
        val unmatched = mutableListOf<String>()
        var audioFound = 0
        var processed = 0
        val now = System.currentTimeMillis()

        fun scan(dir: DocumentFile, prefix: String) {
            for (child in dir.listFiles()) {
                val name = child.name ?: continue
                val relativePath = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    if (!name.equals("__MACOSX", ignoreCase = true)) {
                        scan(child, relativePath)
                    }
                } else {
                    processed += 1
                    if (HanonFilenameParser.isSupportedAudioFile(relativePath)) {
                        audioFound += 1
                        val parsed = HanonFilenameParser.parse(relativePath)
                        if (parsed != null) {
                            mappingsByKey[parsed.drillId to parsed.speedMode.name] = AudioMappingEntity(
                                drillId = parsed.drillId,
                                speedMode = parsed.speedMode.name,
                                uriOrPath = child.uri.toString(),
                                isLocalFile = false,
                                originalName = relativePath,
                                importedAt = now,
                            )
                        } else {
                            unmatched.add(relativePath)
                        }
                        onProgress(
                            ImportProgress(
                                phase = "フォルダをスキャン中…",
                                processedFiles = processed,
                                mappedCount = mappingsByKey.size,
                                currentFileName = name,
                            )
                        )
                    }
                }
            }
        }

        scan(rootDoc, "")

        val report = ImportReport(
            totalAudioFilesFound = audioFound,
            mappedCount = mappingsByKey.size,
            unmatchedNames = unmatched,
            sourceLabel = "SAFフォルダ参照",
        )
        mappingsByKey.values.toList() to report
    }

    fun clearLocalExtractedFiles() {
        val dir = audioRootDir
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }
}
