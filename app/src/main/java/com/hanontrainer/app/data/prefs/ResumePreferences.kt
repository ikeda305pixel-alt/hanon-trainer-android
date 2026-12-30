package com.hanontrainer.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hanontrainer.app.domain.model.ResumePoint
import com.hanontrainer.app.domain.model.SpeedMode
import com.hanontrainer.app.domain.model.TextDisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.resumeDataStore by preferencesDataStore(name = "hanon_resume_prefs")

data class TranscriptCoverageMeta(
    val modelTag: String,
    val decodedDurationMs: Long,
    val expectedDurationMs: Long,
    val savedSegments: Int,
) {
    val modelId: String
        get() = modelTag.substringBefore('@')

    val pipelineVersion: String
        get() = modelTag.substringAfter('@', missingDelimiterValue = "")
}

class ResumePreferences(private val context: Context) {

    private object Keys {
        val LAST_DRILL_ID = stringPreferencesKey("last_drill_id")
        val LAST_SPEED_MODE = stringPreferencesKey("last_speed_mode")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val UPDATED_AT = longPreferencesKey("updated_at")
        val ROTATION_ENABLED = booleanPreferencesKey("rotation_enabled")
        val ROTATION_PAUSE_SECONDS = floatPreferencesKey("rotation_pause_seconds")
        val OPEN_BOOK_MODE = booleanPreferencesKey("open_book_mode")
        val TEXT_DISPLAY_MODE = stringPreferencesKey("text_display_mode")
        val SELECTED_ASR_MODEL = stringPreferencesKey("selected_asr_model")
        val SHOW_ORIGINAL_JA = booleanPreferencesKey("show_original_ja")
        val TRANSCRIPT_COVERAGE_META_V2 = stringPreferencesKey("transcript_coverage_meta_v2")
    }

    val resumePointFlow: Flow<ResumePoint?> = context.resumeDataStore.data.map { prefs ->
        val drillId = prefs[Keys.LAST_DRILL_ID] ?: return@map null
        val modeName = prefs[Keys.LAST_SPEED_MODE] ?: SpeedMode.NATURAL.name
        val mode = runCatching { SpeedMode.valueOf(modeName) }.getOrDefault(SpeedMode.NATURAL)
        ResumePoint(
            drillId = drillId,
            speedMode = mode,
            positionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.9f, 1.2f),
            updatedAt = prefs[Keys.UPDATED_AT] ?: 0L,
        )
    }

    val rotationEnabledFlow: Flow<Boolean> = context.resumeDataStore.data.map { prefs ->
        prefs[Keys.ROTATION_ENABLED] ?: false
    }

    val rotationPauseSecondsFlow: Flow<Float> = context.resumeDataStore.data.map { prefs ->
        (prefs[Keys.ROTATION_PAUSE_SECONDS] ?: 1.5f).coerceIn(0f, 10f)
    }

    // デフォルト＝文章ON（OPEN）
    val textDisplayModeFlow: Flow<TextDisplayMode> = context.resumeDataStore.data.map { prefs ->
        val raw = prefs[Keys.TEXT_DISPLAY_MODE]
        if (raw != null) {
            runCatching { TextDisplayMode.valueOf(raw) }.getOrDefault(TextDisplayMode.OPEN)
        } else {
            TextDisplayMode.OPEN
        }
    }

    val selectedAsrModelFlow: Flow<String> = context.resumeDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_ASR_MODEL] ?: "whisper-tiny.en"
    }

    val showOriginalJaFlow: Flow<Boolean> = context.resumeDataStore.data.map { prefs ->
        prefs[Keys.SHOW_ORIGINAL_JA] ?: true
    }

    val transcriptCoverageMapFlow: Flow<Map<String, TranscriptCoverageMeta>> =
        context.resumeDataStore.data.map { prefs ->
            decodeCoverageMap(prefs[Keys.TRANSCRIPT_COVERAGE_META_V2].orEmpty())
        }

    suspend fun saveResumePoint(
        drillId: String,
        speedMode: SpeedMode,
        positionMs: Long,
        playbackSpeed: Float,
    ) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.LAST_DRILL_ID] = drillId
            prefs[Keys.LAST_SPEED_MODE] = speedMode.name
            prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
            prefs[Keys.PLAYBACK_SPEED] = playbackSpeed.coerceIn(0.9f, 1.2f)
            prefs[Keys.UPDATED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun savePlaybackSpeed(speed: Float) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.9f, 1.2f)
        }
    }

    suspend fun saveRotationSettings(enabled: Boolean, pauseSeconds: Float) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.ROTATION_ENABLED] = enabled
            prefs[Keys.ROTATION_PAUSE_SECONDS] = pauseSeconds.coerceIn(0f, 10f)
        }
    }

    suspend fun saveTextDisplayMode(mode: TextDisplayMode) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.TEXT_DISPLAY_MODE] = mode.name
            prefs[Keys.OPEN_BOOK_MODE] = (mode == TextDisplayMode.OPEN)
        }
    }

    suspend fun saveSelectedAsrModel(modelId: String) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_ASR_MODEL] = modelId
        }
    }

    suspend fun saveShowOriginalJa(show: Boolean) {
        context.resumeDataStore.edit { prefs ->
            prefs[Keys.SHOW_ORIGINAL_JA] = show
        }
    }

    suspend fun saveTranscriptCoverage(drillId: String, speedMode: SpeedMode, meta: TranscriptCoverageMeta) {
        val key = coverageKey(drillId, speedMode)
        context.resumeDataStore.edit { prefs ->
            val map = decodeCoverageMap(prefs[Keys.TRANSCRIPT_COVERAGE_META_V2].orEmpty()).toMutableMap()
            map[key] = meta
            prefs[Keys.TRANSCRIPT_COVERAGE_META_V2] = encodeCoverageMap(map)
        }
    }

    suspend fun removeTranscriptCoverage(drillId: String, speedMode: SpeedMode) {
        val key = coverageKey(drillId, speedMode)
        context.resumeDataStore.edit { prefs ->
            val map = decodeCoverageMap(prefs[Keys.TRANSCRIPT_COVERAGE_META_V2].orEmpty()).toMutableMap()
            if (map.remove(key) != null) {
                prefs[Keys.TRANSCRIPT_COVERAGE_META_V2] = encodeCoverageMap(map)
            }
        }
    }

    suspend fun clearAllTranscriptCoverage() {
        context.resumeDataStore.edit { prefs ->
            prefs.remove(Keys.TRANSCRIPT_COVERAGE_META_V2)
        }
    }

    suspend fun clear() {
        context.resumeDataStore.edit { it.clear() }
    }

    companion object {
        fun coverageKey(drillId: String, speedMode: SpeedMode): String = "$drillId|${speedMode.name}"

        private fun encodeCoverageMap(map: Map<String, TranscriptCoverageMeta>): String =
            map.entries.joinToString("\n") { (key, meta) ->
                "$key=${meta.modelTag}|${meta.decodedDurationMs}|${meta.expectedDurationMs}|${meta.savedSegments}"
            }

        private fun decodeCoverageMap(raw: String): Map<String, TranscriptCoverageMeta> {
            if (raw.isBlank()) return emptyMap()
            val out = mutableMapOf<String, TranscriptCoverageMeta>()
            raw.lineSequence().forEach { line ->
                val eqIdx = line.indexOf('=')
                if (eqIdx <= 0) return@forEach
                val key = line.substring(0, eqIdx).trim()
                val parts = line.substring(eqIdx + 1).split('|')
                if (parts.size < 4) return@forEach
                val modelTag = parts[0]
                val decodedMs = parts[1].toLongOrNull() ?: return@forEach
                val expectedMs = parts[2].toLongOrNull() ?: return@forEach
                val saved = parts[3].toIntOrNull() ?: return@forEach
                out[key] = TranscriptCoverageMeta(
                    modelTag = modelTag,
                    decodedDurationMs = decodedMs,
                    expectedDurationMs = expectedMs,
                    savedSegments = saved,
                )
            }
            return out
        }
    }
}
