package com.hanontrainer.app.domain.diagnostic

import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.asr.AudioPcmUtils
import com.hanontrainer.app.domain.asr.DrillCommandKind
import com.hanontrainer.app.domain.asr.DrillCommandParser
import com.hanontrainer.app.domain.asr.ParsedCommand
import com.hanontrainer.app.domain.model.MasteryStatus
import com.hanontrainer.app.domain.srs.SrsMasteryEngine
import kotlin.random.Random

enum class DiagnosticTaskType(
    val badgeLabel: String,
    val oneLineGoal: String,
) {
    TRANSFORM("変換ドリル", "元の文を命令どおりに変えて2秒以内に言ってください"),
    REPEAT_CHECK("リピート確認", "お手本の音声を真似して連結・弱形をそのまま発話してください"),
}

enum class DiagnosticMode(
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    QUICK("クイック診断（15問）", "クイック15問", "Tier 1〜4 から代表15問を抽出（約3分）"),
    FULL("フル診断（全Unit・約36問）", "フル約36問", "全Unit（Tier 1〜4）から代表1問ずつ網羅チェック（約7分）"),
}

data class DiagnosticPrompt(
    val id: String,
    val unitNumber: Int,
    val grammarTier: Int,
    val scriptId: String,
    val unitTitle: String,
    val grammarFocus: String,
    val cue: String,
    val cueJa: String,
    val expectedAnswer: String,
    val expectedAnswerJa: String,
    val modelSentence: String,
    val isSrsReview: Boolean = false,
    val modelSentenceJa: String = "",
    val taskType: DiagnosticTaskType = if (unitNumber == 0) {
        DiagnosticTaskType.REPEAT_CHECK
    } else {
        DiagnosticTaskType.TRANSFORM
    },
    val commandBadge: String = DiagnosticEngine.resolveCommand(cue, taskType).badgeText,
    val commandDetail: String = cue,
)

enum class WordDiffKind {
    MATCHED,
    MISSING,
    EXTRA,
    SUBSTITUTED,
}

data class WordDiffToken(
    val expectedWord: String? = null,
    val spokenWord: String? = null,
    val kind: WordDiffKind,
)

data class DiagnosticItemResult(
    val prompt: DiagnosticPrompt,
    val spokenTranscript: String,
    val latencyMs: Long,
    val matchRatio: Float,
    val status: MasteryStatus,
    val diffTokens: List<WordDiffToken>,
    val isManualOverride: Boolean = false,
)

/**
 * 初回診断テスト・SRS抜き打ちテスト用の純粋 Kotlin 判定＆Noticing差分エンジン。
 *
 * 判定基準:
 * - AUTOMATED: 反応潜時 <= 2000ms かつ トークン一致率 >= 0.90（スキップ対象）
 * - PROCEDURAL: トークン一致率 >= 0.80 だが 反応潜時 > 2000ms
 * - UNMASTERED: トークン一致率 < 0.80 または発話なし
 */
object DiagnosticEngine {

    private val CONTRACTIONS: Map<String, String> = mapOf(
        "don't" to "do not",
        "doesn't" to "does not",
        "didn't" to "did not",
        "won't" to "will not",
        "can't" to "cannot",
        "cannot" to "can not",
        "isn't" to "is not",
        "aren't" to "are not",
        "wasn't" to "was not",
        "weren't" to "were not",
        "haven't" to "have not",
        "hasn't" to "has not",
        "hadn't" to "had not",
        "wouldn't" to "would not",
        "couldn't" to "could not",
        "shouldn't" to "should not",
        "i'm" to "i am",
        "i've" to "i have",
        "i'll" to "i will",
        "i'd" to "i would",
        "we're" to "we are",
        "we've" to "we have",
        "we'll" to "we will",
        "they're" to "they are",
        "they've" to "they have",
        "they'll" to "they will",
        "you're" to "you are",
        "you've" to "you have",
        "you'll" to "you will",
        "he's" to "he is",
        "she's" to "she is",
        "it's" to "it is",
        "that's" to "that is",
        "there's" to "there is",
        "let's" to "let us",
    )

    fun resolveCommand(cue: String, taskType: DiagnosticTaskType): ParsedCommand =
        if (taskType == DiagnosticTaskType.REPEAT_CHECK) {
            ParsedCommand(
                kind = DrillCommandKind.CUSTOM_CUE,
                rawToken = "repeat",
                badgeText = "🔊 REPEAT",
                detailText = cue,
            )
        } else {
            DrillCommandParser.parseOriginalCue(cue)
        }

    fun buildSpokenCueText(prompt: DiagnosticPrompt): String =
        if (prompt.taskType == DiagnosticTaskType.REPEAT_CHECK) {
            prompt.expectedAnswer
        } else {
            val base = prompt.modelSentence.trim().trimEnd('.')
            "$base. ${prompt.cue.trim()}"
        }

    private fun buildUnitPromptPool(
        unitNumber: Int,
        unitScripts: List<OriginalDrillScript>,
        srsReviewUnits: Set<Int>,
    ): List<DiagnosticPrompt> {
        val taskType = if (unitNumber == 0) {
            DiagnosticTaskType.REPEAT_CHECK
        } else {
            DiagnosticTaskType.TRANSFORM
        }
        return unitScripts.flatMap { script ->
            script.items.mapIndexed { idx, item ->
                val baseSentence = item.base.ifBlank { if (idx == 0) script.model else script.items[idx - 1].answer }
                val baseSentenceJa = item.baseJa.ifBlank { if (idx == 0) script.modelJa else script.items[idx - 1].answerJa }
                val cmd = resolveCommand(item.cue, taskType)
                DiagnosticPrompt(
                    id = "${script.id}_I${idx + 1}",
                    unitNumber = unitNumber,
                    grammarTier = script.grammarTier,
                    scriptId = script.id,
                    unitTitle = script.title,
                    grammarFocus = script.grammarFocus,
                    cue = item.cue,
                    cueJa = item.cueJa,
                    expectedAnswer = item.answer,
                    expectedAnswerJa = item.answerJa,
                    modelSentence = baseSentence,
                    isSrsReview = unitNumber in srsReviewUnits,
                    modelSentenceJa = baseSentenceJa,
                    taskType = taskType,
                    commandBadge = cmd.badgeText,
                    commandDetail = cmd.detailText.ifBlank { item.cue },
                )
            }
        }
    }

    fun samplePrompts(
        scripts: List<OriginalDrillScript>,
        promptsPerUnit: Int = 1,
        unitFilter: Set<Int>? = null,
        srsReviewUnits: Set<Int> = emptySet(),
        excludeUnit0: Boolean = false,
        seed: Long? = null,
    ): List<DiagnosticPrompt> {
        val targetCount = promptsPerUnit.coerceIn(1, 3)
        val rng = seed?.let { Random(it) } ?: Random.Default
        val filtered = scripts.filter {
            (unitFilter == null || it.unitNumber in unitFilter) &&
                (!excludeUnit0 || it.unitNumber != 0)
        }
        val byUnit = filtered.groupBy { it.unitNumber }
            .entries
            .sortedWith(
                compareBy(
                    { it.value.firstOrNull()?.grammarTier ?: 1 },
                    { it.key },
                )
            )

        return buildList {
            for ((unitNumber, unitScripts) in byUnit) {
                val pool = buildUnitPromptPool(unitNumber, unitScripts, srsReviewUnits).shuffled(rng)
                addAll(pool.take(targetCount))
            }
        }
    }

    fun sampleQuickPrompts(
        scripts: List<OriginalDrillScript>,
        targetCount: Int = 15,
        excludeUnit0: Boolean = true,
        srsReviewUnits: Set<Int> = emptySet(),
        seed: Long? = null,
    ): List<DiagnosticPrompt> {
        val safeTarget = targetCount.coerceAtLeast(1)
        val rng = seed?.let { Random(it) } ?: Random.Default
        val filtered = scripts.filter { !excludeUnit0 || it.unitNumber != 0 }
        if (filtered.isEmpty()) return emptyList()

        val byTier = filtered.groupBy { it.grammarTier }
        val quotas = if (safeTarget == 15) {
            mapOf(1 to 4, 2 to 4, 3 to 4, 4 to 3)
        } else {
            val base = safeTarget / 4
            var rem = safeTarget % 4
            (1..4).associateWith { tier ->
                val extra = if (rem > 0) {
                    rem--
                    1
                } else {
                    0
                }
                base + extra
            }
        }

        val selected = mutableListOf<DiagnosticPrompt>()
        val leftoverPool = mutableListOf<DiagnosticPrompt>()

        for (tier in 1..4) {
            val tierScripts = byTier[tier].orEmpty()
            val byUnit = tierScripts.groupBy { it.unitNumber }.entries.shuffled(rng)
            val quota = quotas[tier] ?: 0
            var pickedForTier = 0

            val perUnitPools = byUnit.map { (u, uScripts) ->
                buildUnitPromptPool(u, uScripts, srsReviewUnits).shuffled(rng).toMutableList()
            }

            // First pick 1 prompt per distinct unit within the tier
            for (pool in perUnitPools) {
                if (pool.isNotEmpty() && pickedForTier < quota) {
                    selected.add(pool.removeAt(0))
                    pickedForTier++
                }
                leftoverPool.addAll(pool)
            }
        }

        // Top up from remaining pool if any tier had fewer distinct units than its quota
        if (selected.size < safeTarget && leftoverPool.isNotEmpty()) {
            val remaining = leftoverPool.shuffled(rng)
            val needed = safeTarget - selected.size
            selected.addAll(remaining.take(needed))
        }

        return selected.sortedWith(compareBy({ it.grammarTier }, { it.unitNumber }))
    }

    fun tokenize(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val normalized = text
            .lowercase()
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace(Regex("""[^\p{L}\p{N}'\s]"""), " ")
            .trim()
        if (normalized.isEmpty()) return emptyList()
        val rawTokens = normalized.split(Regex("""\s+""")).filter { it.isNotBlank() }
        return buildList {
            for (token in rawTokens) {
                val cleanToken = token.trim('\'')
                if (cleanToken.isEmpty()) continue
                val expanded = CONTRACTIONS[cleanToken]
                if (expanded != null) {
                    addAll(expanded.split(' '))
                } else {
                    add(cleanToken)
                }
            }
        }
    }

    fun computeWordDiff(expected: String, spoken: String): Pair<Float, List<WordDiffToken>> {
        val expTokens = tokenize(expected)
        val spkTokens = tokenize(spoken)

        if (expTokens.isEmpty() && spkTokens.isEmpty()) return 1f to emptyList()
        if (spkTokens.isEmpty()) {
            return 0f to expTokens.map { WordDiffToken(expectedWord = it, kind = WordDiffKind.MISSING) }
        }
        if (expTokens.isEmpty()) {
            return 0f to spkTokens.map { WordDiffToken(spokenWord = it, kind = WordDiffKind.EXTRA) }
        }

        val m = expTokens.size
        val n = spkTokens.size
        val indelCost = 2
        val subCost = 3
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i * indelCost
        for (j in 0..n) dp[0][j] = j * indelCost

        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (expTokens[i - 1] == spkTokens[j - 1]) 0 else subCost
                dp[i][j] = minOf(
                    dp[i - 1][j - 1] + cost,
                    dp[i - 1][j] + indelCost,
                    dp[i][j - 1] + indelCost,
                )
            }
        }

        val reversed = mutableListOf<WordDiffToken>()
        var i = m
        var j = n
        var matched = 0
        while (i > 0 || j > 0) {
            when {
                i > 0 && j > 0 && expTokens[i - 1] == spkTokens[j - 1] &&
                    dp[i][j] == dp[i - 1][j - 1] -> {
                    reversed.add(
                        WordDiffToken(
                            expectedWord = expTokens[i - 1],
                            spokenWord = spkTokens[j - 1],
                            kind = WordDiffKind.MATCHED,
                        )
                    )
                    matched++
                    i--
                    j--
                }
                i > 0 && j > 0 && dp[i][j] == dp[i - 1][j - 1] + subCost -> {
                    reversed.add(
                        WordDiffToken(
                            expectedWord = expTokens[i - 1],
                            spokenWord = spkTokens[j - 1],
                            kind = WordDiffKind.SUBSTITUTED,
                        )
                    )
                    i--
                    j--
                }
                i > 0 && dp[i][j] == dp[i - 1][j] + indelCost -> {
                    reversed.add(
                        WordDiffToken(
                            expectedWord = expTokens[i - 1],
                            kind = WordDiffKind.MISSING,
                        )
                    )
                    i--
                }
                else -> {
                    reversed.add(
                        WordDiffToken(
                            spokenWord = spkTokens[j - 1],
                            kind = WordDiffKind.EXTRA,
                        )
                    )
                    j--
                }
            }
        }

        val diff = reversed.reversed()
        val matchRatio = matched.toFloat() / maxOf(m, n).toFloat()
        return matchRatio.coerceIn(0f, 1f) to diff
    }

    fun classify(latencyMs: Long, matchRatio: Float, hasSpeech: Boolean): MasteryStatus {
        if (!hasSpeech) return MasteryStatus.UNMASTERED
        return when {
            latencyMs in 0L..SrsMasteryEngine.AUTOMATED_LATENCY_MAX_MS &&
                matchRatio >= SrsMasteryEngine.AUTOMATED_MATCH_MIN -> MasteryStatus.AUTOMATED
            matchRatio >= SrsMasteryEngine.PROCEDURAL_MATCH_MIN -> MasteryStatus.PROCEDURAL
            else -> MasteryStatus.UNMASTERED
        }
    }

    fun evaluateResponse(
        prompt: DiagnosticPrompt,
        spokenTranscript: String,
        latencyMs: Long,
        hasSpeech: Boolean,
    ): DiagnosticItemResult {
        val (ratio, diff) = computeWordDiff(prompt.expectedAnswer, if (hasSpeech) spokenTranscript else "")
        val status = classify(latencyMs = latencyMs, matchRatio = ratio, hasSpeech = hasSpeech && spokenTranscript.isNotBlank())
        return DiagnosticItemResult(
            prompt = prompt,
            spokenTranscript = if (hasSpeech) spokenTranscript.trim() else "",
            latencyMs = latencyMs,
            matchRatio = ratio,
            status = status,
            diffTokens = diff,
        )
    }

    /**
     * 録音PCM配列から最初の有声開始時刻（ms）を VAD（RMSエネルギー＋連続フレーム判定）で検出する。
     * 発話なしの場合は -1L を返す。
     */
    fun detectSpeechOnsetMs(
        pcm: FloatArray,
        sampleRate: Int = 16_000,
        frameMs: Int = 20,
        minConsecutiveFrames: Int = 3,
    ): Long {
        if (pcm.isEmpty() || sampleRate <= 0 || frameMs <= 0) return -1L
        val frameSamples = (sampleRate * frameMs) / 1000
        if (frameSamples <= 0 || pcm.size < frameSamples) return -1L

        val frameCount = pcm.size / frameSamples
        val rmsValues = FloatArray(frameCount) { idx ->
            val start = idx * frameSamples
            val end = (start + frameSamples).coerceAtMost(pcm.size)
            AudioPcmUtils.computeRms(pcm, start, end)
        }

        // 下位20%フレームの平均を環境ノイズ床としてしきい値を動的設定
        val sortedRms = rmsValues.sortedArray()
        val noiseSampleCount = (frameCount / 5).coerceAtLeast(1)
        var noiseSum = 0f
        for (i in 0 until noiseSampleCount) noiseSum += sortedRms[i]
        val noiseFloor = noiseSum / noiseSampleCount
        val threshold = maxOf(0.015f, noiseFloor * 2.5f)

        var consecutive = 0
        for (idx in 0 until frameCount) {
            if (rmsValues[idx] >= threshold) {
                consecutive++
                if (consecutive >= minConsecutiveFrames) {
                    val onsetFrame = idx - minConsecutiveFrames + 1
                    return onsetFrame.toLong() * frameMs.toLong()
                }
            } else {
                consecutive = 0
            }
        }
        return -1L
    }
}
