package com.hanontrainer.app.domain.audio

import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.SpeedMode
import java.util.Locale

data class ParsedTrack(
    val drillId: String,
    val unitNumber: Int,
    val drillNumber: Int,
    val speedMode: SpeedMode,
)

/**
 * 筑摩書房公式ZIP / 解凍済みフォルダ内の音声ファイルパスを
 * Unit 0〜19 / Drill番号 / SpeedMode(STANDARD/SLOW/NATURAL) へ自動マッピングするパーサー。
 */
object HanonFilenameParser {

    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg")

    // Unit1.01, Unit01_01, u4-5, unit 12.08 など
    private val UNIT_DRILL_REGEX = Regex(
        pattern = """(?i)(?:^|[^a-z0-9])u(?:nit)?[\s._-]*(\d{1,2})[\s._-]+(\d{1,2})(?:$|[^0-9])"""
    )

    // ディレクトリ名から Unit 番号を抽出 (例: Unit4/05_slow.mp3)
    private val UNIT_DIR_REGEX = Regex(
        pattern = """(?i)^u(?:nit)?[\s._-]*(\d{1,2})$"""
    )

    // 数値のみのファイル名 (例: 1.01_slow.mp3, 01_01_natural.mp3, 19-04.mp3)
    private val NUMERIC_PAIR_REGEX = Regex(
        pattern = """^(\d{1,2})[\s._-]+(\d{1,2})(?:$|[^0-9])"""
    )

    // Unitフォルダ配下の単一ドリル番号 (例: Unit4/05_slow.mp3)
    private val SINGLE_NUMBER_PREFIX_REGEX = Regex(
        pattern = """^(\d{1,2})(?:$|[^0-9])"""
    )

    private val SLOW_TOKEN_REGEX = Regex("""(?i)(?:^|[^a-z])(slow|slw|s)(?:$|[^a-z])""")
    private val NATURAL_TOKEN_REGEX = Regex("""(?i)(?:^|[^a-z])(natural|nat|normal|fast|n)(?:$|[^a-z])""")

    fun isSupportedAudioFile(path: String): Boolean {
        val normalized = normalizePath(path)
        if (normalized.isEmpty()) return false
        val segments = normalized.split('/')
        if (segments.any { it.equals("__MACOSX", ignoreCase = true) || it.startsWith("._") }) {
            return false
        }
        val fileName = segments.last()
        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex == fileName.lastIndex) return false
        val ext = fileName.substring(dotIndex + 1).lowercase(Locale.ROOT)
        return ext in AUDIO_EXTENSIONS
    }

    fun parse(relativePath: String): ParsedTrack? {
        if (!isSupportedAudioFile(relativePath)) return null

        val normalized = normalizePath(relativePath)
        val segments = normalized.split('/')
        val fileName = segments.last()
        val baseName = fileName.substringBeforeLast('.')
        val parentDirs = segments.dropLast(1)

        val (unitNumber, drillNumber) = extractUnitAndDrill(baseName, parentDirs) ?: return null
        val drill = HanonCatalog.getDrill(unitNumber, drillNumber) ?: return null

        val speedMode = if (!drill.hasSlowNatural) {
            SpeedMode.STANDARD
        } else {
            detectSpeedMode(baseName, parentDirs)
        }

        return ParsedTrack(
            drillId = drill.id,
            unitNumber = unitNumber,
            drillNumber = drillNumber,
            speedMode = speedMode,
        )
    }

    private fun extractUnitAndDrill(baseName: String, parentDirs: List<String>): Pair<Int, Int>? {
        // 1. ファイル名に "UnitX.YY" / "uX_YY" が含まれるケース
        UNIT_DRILL_REGEX.find(baseName)?.let { match ->
            val u = match.groupValues[1].toIntOrNull()
            val d = match.groupValues[2].toIntOrNull()
            if (u != null && d != null) return u to d
        }

        // 2. ファイル名が "1.01_slow" / "01_01_natural" のように数字ペアで始まるケース
        NUMERIC_PAIR_REGEX.find(baseName)?.let { match ->
            val u = match.groupValues[1].toIntOrNull()
            val d = match.groupValues[2].toIntOrNull()
            if (u != null && d != null) return u to d
        }

        // 3. 親ディレクトリに "UnitX" があり、ファイル名が "01_slow" 等で始まるケース
        val unitFromDir = parentDirs.asReversed().firstNotNullOfOrNull { dir ->
            UNIT_DIR_REGEX.find(dir)?.groupValues?.get(1)?.toIntOrNull()
        }
        if (unitFromDir != null) {
            SINGLE_NUMBER_PREFIX_REGEX.find(baseName)?.let { match ->
                val d = match.groupValues[1].toIntOrNull()
                if (d != null) return unitFromDir to d
            }
        }

        return null
    }

    private fun detectSpeedMode(baseName: String, parentDirs: List<String>): SpeedMode {
        // Unit番号・ドリル番号を除いたサフィックス側で slow / natural を優先判定する
        val suffixAfterNumber = baseName
            .replaceFirst(UNIT_DRILL_REGEX, " ")
            .replaceFirst(NUMERIC_PAIR_REGEX, " ")

        if (SLOW_TOKEN_REGEX.containsMatchIn(suffixAfterNumber)) return SpeedMode.SLOW
        if (NATURAL_TOKEN_REGEX.containsMatchIn(suffixAfterNumber)) return SpeedMode.NATURAL

        // 親フォルダ名での指定 (例: slow/Unit1.01.mp3, Unit4/natural/05.mp3)
        for (dir in parentDirs.asReversed()) {
            if (dir.equals("slow", ignoreCase = true) || dir.equals("slw", ignoreCase = true)) {
                return SpeedMode.SLOW
            }
            if (dir.equals("natural", ignoreCase = true) || dir.equals("nat", ignoreCase = true)) {
                return SpeedMode.NATURAL
            }
        }

        // フル名へのフォールバック
        if (baseName.contains("slow", ignoreCase = true)) return SpeedMode.SLOW
        if (baseName.contains("natural", ignoreCase = true)) return SpeedMode.NATURAL

        return SpeedMode.NATURAL
    }

    private fun normalizePath(path: String): String =
        path.replace('\\', '/')
            .trim()
            .trimStart('/')
}
