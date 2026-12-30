package com.hanontrainer.app.domain.asr

import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.model.TranscriptSegment

enum class DrillCommandKind(val defaultBadge: String, val jaLabel: String) {
    CHANGE("⚡ CHANGE", "変換"),
    NEGATIVE("⚡ NEGATIVE", "否定文"),
    QUESTION("⚡ QUESTION", "疑問文"),
    PAST("⚡ PAST", "過去形"),
    FUTURE("⚡ FUTURE", "未来形"),
    PRESENT("⚡ PRESENT", "現在形"),
    PLURAL("⚡ PLURAL", "複数形"),
    SINGULAR("⚡ SINGULAR", "単数形"),
    PASSIVE("⚡ PASSIVE", "受動態"),
    ACTIVE("⚡ ACTIVE", "能動態"),
    YES("⚡ YES", "肯定応答"),
    NO("⚡ NO", "否定応答"),
    PROGRESSIVE("⚡ PROGRESSIVE", "進行形"),
    PERFECT("⚡ PERFECT", "完了形"),
    SUBJECT_SWAP("⚡ SUBJECT", "差し替え"),
    CUSTOM_CUE("⚡ CUE", "変換指示"),
}

data class ParsedCommand(
    val kind: DrillCommandKind,
    val rawToken: String,
    val badgeText: String,
    val detailText: String = "",
)

data class ParsedSegment(
    val leadingText: String,
    val command: ParsedCommand?,
    val isPureCommand: Boolean,
)

enum class StreamStepRole {
    BASE,
    COMMAND,
    PAUSE,
    ANSWER,
}

data class DrillStreamStep(
    val key: String,
    val role: StreamStepRole,
    val startMs: Long,
    val endMs: Long,
    val text: String = "",
    val jaText: String = "",
    val command: ParsedCommand? = null,
    val baseReferenceText: String? = null,
    val sourceSegment: TranscriptSegment? = null,
    val originalItemIndex: Int? = null,
)

/**
 * ハノン特有の変換命令キュー（change / negative / question / 代名詞差し替え等）を
 * Whisper ASR 文字起こしセグメントおよびオリジナル類題データから自動抽出し、
 * 「BASE → COMMAND → PAUSE → ANSWER」のストリームステップ列へ変換する純粋 Kotlin パーサー。
 */
object DrillCommandParser {

    private val STANDALONE_EXACT_COMMANDS: Map<String, DrillCommandKind> = mapOf(
        "change" to DrillCommandKind.CHANGE,
        "negative" to DrillCommandKind.NEGATIVE,
        "question" to DrillCommandKind.QUESTION,
        "past" to DrillCommandKind.PAST,
        "future" to DrillCommandKind.FUTURE,
        "present" to DrillCommandKind.PRESENT,
        "plural" to DrillCommandKind.PLURAL,
        "singular" to DrillCommandKind.SINGULAR,
        "passive" to DrillCommandKind.PASSIVE,
        "active" to DrillCommandKind.ACTIVE,
        "yes" to DrillCommandKind.YES,
        "no" to DrillCommandKind.NO,
        "progressive" to DrillCommandKind.PROGRESSIVE,
        "perfect" to DrillCommandKind.PERFECT,
        "past tense" to DrillCommandKind.PAST,
        "future tense" to DrillCommandKind.FUTURE,
        "present tense" to DrillCommandKind.PRESENT,
        "present perfect" to DrillCommandKind.PERFECT,
        "continuous" to DrillCommandKind.PROGRESSIVE,
        "interrogative" to DrillCommandKind.QUESTION,
        "make it negative" to DrillCommandKind.NEGATIVE,
        "make it a question" to DrillCommandKind.QUESTION,
    )

    /**
     * 文末区切り後（Rule C）にのみ許可する明示的変換キーワード。
     * `yes`, `no`, および代名詞（he/she/they/we/you/i）は通常文との誤爆防止のため除外。
     */
    private val TRAILING_DELIMITED_COMMANDS: Map<String, DrillCommandKind> = mapOf(
        "change" to DrillCommandKind.CHANGE,
        "negative" to DrillCommandKind.NEGATIVE,
        "question" to DrillCommandKind.QUESTION,
        "past" to DrillCommandKind.PAST,
        "future" to DrillCommandKind.FUTURE,
        "present" to DrillCommandKind.PRESENT,
        "plural" to DrillCommandKind.PLURAL,
        "singular" to DrillCommandKind.SINGULAR,
        "passive" to DrillCommandKind.PASSIVE,
        "active" to DrillCommandKind.ACTIVE,
        "progressive" to DrillCommandKind.PROGRESSIVE,
        "perfect" to DrillCommandKind.PERFECT,
        "past tense" to DrillCommandKind.PAST,
        "future tense" to DrillCommandKind.FUTURE,
        "present tense" to DrillCommandKind.PRESENT,
        "present perfect" to DrillCommandKind.PERFECT,
    )

    private val PRONOUN_SWAPS: Set<String> = setOf("he", "she", "they", "we", "you", "i")

    private val TRAILING_BRACKET_REGEX = Regex("""^(.*?)[\s]*[\(\[]([^\)\]]+)[\)\]][\.!\?\s]*$""")
    private val TRAILING_DELIMITED_REGEX = Regex("""^(.+?[\.\!\?;:—–]+|.+?,)\s+([A-Za-z]+(?:\s+[A-Za-z]+)?)[\.\!\?]*$""")
    private val WORD_REGEX = Regex("""[A-Za-z0-9']+""")
    private val YES_WORD_REGEX = Regex("""(?i)\byes\b""")
    private val NO_WORD_REGEX = Regex("""(?i)\bno\b""")
    private val REPLACE_CUE_REGEX = Regex("""(?i)^(?:say\s+it\s+with|start\s+with|replace\s+(?:it\s+)?with)\s+(.+?)[\.\!\?]?$""")

    private fun normalizeToken(raw: String): String {
        val trimmed = raw.trim().trim { it in ".,!?;:()[]\"'—–" }
        return trimmed.replace(Regex("""\s+"""), " ").lowercase()
    }

    private fun matchStandaloneOrPronoun(token: String): ParsedCommand? {
        val normalized = normalizeToken(token)
        if (normalized.isEmpty()) return null

        STANDALONE_EXACT_COMMANDS[normalized]?.let { kind ->
            return ParsedCommand(
                kind = kind,
                rawToken = normalized,
                badgeText = kind.defaultBadge,
            )
        }
        if (normalized in PRONOUN_SWAPS) {
            return ParsedCommand(
                kind = DrillCommandKind.SUBJECT_SWAP,
                rawToken = normalized,
                badgeText = "⚡ ${normalized.uppercase()}",
            )
        }
        return null
    }

    fun parseSegment(rawText: String): ParsedSegment {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ParsedSegment("", null, false)

        // Rule A: Pure standalone command or pronoun cue
        matchStandaloneOrPronoun(trimmed)?.let { cmd ->
            return ParsedSegment(leadingText = "", command = cmd, isPureCommand = true)
        }

        // Rule B: Trailing parenthetical / bracketed command
        TRAILING_BRACKET_REGEX.find(trimmed)?.let { match ->
            val before = match.groupValues[1].trim()
            val inner = match.groupValues[2]
            val cmd = matchStandaloneOrPronoun(inner)
            if (cmd != null) {
                return ParsedSegment(
                    leadingText = before,
                    command = cmd,
                    isPureCommand = before.isBlank(),
                )
            }
        }

        // Rule C: Trailing delimited command after sentence boundary (min 2 words in leading)
        TRAILING_DELIMITED_REGEX.find(trimmed)?.let { match ->
            val leading = match.groupValues[1].trim()
            val trailingRaw = match.groupValues[2].trim()
            val trailingNorm = normalizeToken(trailingRaw)
            val leadingWordCount = WORD_REGEX.findAll(leading).count()
            val kind = TRAILING_DELIMITED_COMMANDS[trailingNorm]
            if (leadingWordCount >= 2 && kind != null) {
                return ParsedSegment(
                    leadingText = leading,
                    command = ParsedCommand(
                        kind = kind,
                        rawToken = trailingNorm,
                        badgeText = kind.defaultBadge,
                    ),
                    isPureCommand = false,
                )
            }
        }

        return ParsedSegment(leadingText = trimmed, command = null, isPureCommand = false)
    }

    fun parseOriginalCue(cue: String): ParsedCommand {
        val trimmed = cue.trim()
        val lower = trimmed.lowercase()

        val matchedKind = when {
            "negative" in lower -> DrillCommandKind.NEGATIVE
            "question" in lower -> DrillCommandKind.QUESTION
            "passive" in lower -> DrillCommandKind.PASSIVE
            "active" in lower -> DrillCommandKind.ACTIVE
            "past" in lower -> DrillCommandKind.PAST
            "future" in lower -> DrillCommandKind.FUTURE
            "perfect" in lower -> DrillCommandKind.PERFECT
            "progressive" in lower || "continuous" in lower -> DrillCommandKind.PROGRESSIVE
            "plural" in lower -> DrillCommandKind.PLURAL
            "singular" in lower -> DrillCommandKind.SINGULAR
            "change" in lower -> DrillCommandKind.CHANGE
            YES_WORD_REGEX.containsMatchIn(lower) -> DrillCommandKind.YES
            NO_WORD_REGEX.containsMatchIn(lower) -> DrillCommandKind.NO
            else -> null
        }

        if (matchedKind != null) {
            return ParsedCommand(
                kind = matchedKind,
                rawToken = matchedKind.name.lowercase(),
                badgeText = matchedKind.defaultBadge,
                detailText = trimmed,
            )
        }

        REPLACE_CUE_REGEX.find(trimmed)?.let { match ->
            val target = match.groupValues[1].trim().trimEnd('.', '!', '?')
            val words = target.split(Regex("""\s+""")).filter { it.isNotBlank() }
            val badge = if (words.size in 1..2 && target.length <= 14) {
                "⚡ ${target.uppercase()}"
            } else {
                "⚡ REPLACE"
            }
            return ParsedCommand(
                kind = DrillCommandKind.SUBJECT_SWAP,
                rawToken = target.lowercase(),
                badgeText = badge,
                detailText = trimmed,
            )
        }

        if ("replace" in lower) {
            return ParsedCommand(
                kind = DrillCommandKind.SUBJECT_SWAP,
                rawToken = "replace",
                badgeText = "⚡ REPLACE",
                detailText = trimmed,
            )
        }

        return ParsedCommand(
            kind = DrillCommandKind.CUSTOM_CUE,
            rawToken = lower,
            badgeText = DrillCommandKind.CUSTOM_CUE.defaultBadge,
            detailText = trimmed,
        )
    }

    fun buildAsrStream(segments: List<TranscriptSegment>): List<DrillStreamStep> {
        if (segments.isEmpty()) return emptyList()

        val parsedList = segments.map { parseSegment(it.text) }
        val hasAnyCommand = parsedList.any { it.command != null }

        val steps = mutableListOf<DrillStreamStep>()
        var expectingAnswer = false
        var lastBaseText: String? = null

        for (idx in segments.indices) {
            val seg = segments[idx]
            val parsed = parsedList[idx]
            val next = segments.getOrNull(idx + 1)

            when {
                parsed.isPureCommand && parsed.command != null -> {
                    steps.add(
                        DrillStreamStep(
                            key = "asr_${seg.id}_cmd",
                            role = StreamStepRole.COMMAND,
                            startMs = seg.startMs,
                            endMs = seg.endMs,
                            command = parsed.command,
                            sourceSegment = seg,
                        )
                    )
                    if (next != null && next.startMs > seg.endMs) {
                        steps.add(
                            DrillStreamStep(
                                key = "asr_${seg.id}_pause",
                                role = StreamStepRole.PAUSE,
                                startMs = seg.endMs,
                                endMs = next.startMs,
                                command = parsed.command,
                            )
                        )
                    }
                    expectingAnswer = true
                }

                parsed.command != null && parsed.leadingText.isNotBlank() -> {
                    val dur = (seg.endMs - seg.startMs).coerceAtLeast(200L)
                    val splitMs = seg.startMs + (dur * 4L) / 5L
                    val role = if (expectingAnswer) StreamStepRole.ANSWER else StreamStepRole.BASE
                    steps.add(
                        DrillStreamStep(
                            key = "asr_${seg.id}_txt",
                            role = role,
                            startMs = seg.startMs,
                            endMs = splitMs,
                            text = parsed.leadingText,
                            baseReferenceText = if (role == StreamStepRole.ANSWER) lastBaseText else null,
                            sourceSegment = seg,
                        )
                    )
                    if (role == StreamStepRole.BASE) {
                        lastBaseText = parsed.leadingText
                    }
                    steps.add(
                        DrillStreamStep(
                            key = "asr_${seg.id}_cmd",
                            role = StreamStepRole.COMMAND,
                            startMs = splitMs,
                            endMs = seg.endMs,
                            command = parsed.command,
                            sourceSegment = seg,
                        )
                    )
                    if (next != null && next.startMs > seg.endMs) {
                        steps.add(
                            DrillStreamStep(
                                key = "asr_${seg.id}_pause",
                                role = StreamStepRole.PAUSE,
                                startMs = seg.endMs,
                                endMs = next.startMs,
                                command = parsed.command,
                            )
                        )
                    }
                    expectingAnswer = true
                }

                else -> {
                    val role = if (hasAnyCommand) {
                        if (expectingAnswer) StreamStepRole.ANSWER else StreamStepRole.BASE
                    } else {
                        if (idx % 2 == 1) StreamStepRole.ANSWER else StreamStepRole.BASE
                    }
                    steps.add(
                        DrillStreamStep(
                            key = "asr_${seg.id}_main",
                            role = role,
                            startMs = seg.startMs,
                            endMs = seg.endMs,
                            text = parsed.leadingText,
                            baseReferenceText = if (role == StreamStepRole.ANSWER) lastBaseText else null,
                            sourceSegment = seg,
                        )
                    )
                    if (role == StreamStepRole.BASE) {
                        lastBaseText = parsed.leadingText
                    }
                    expectingAnswer = false
                }
            }
        }
        return steps
    }

    fun buildOriginalStream(script: OriginalDrillScript, durationMs: Long): List<DrillStreamStep> {
        val safeDur = if (durationMs > 0L) durationMs else 24_000L
        val introEndMs = (safeDur * 0.25).toLong().coerceIn(0L, safeDur)

        val steps = mutableListOf<DrillStreamStep>()
        steps.add(
            DrillStreamStep(
                key = "orig_${script.id}_model",
                role = StreamStepRole.BASE,
                startMs = 0L,
                endMs = introEndMs,
                text = script.model,
                jaText = script.modelJa,
            )
        )

        val items = script.items
        if (items.isEmpty()) return steps

        val remaining = (safeDur - introEndMs).coerceAtLeast(items.size * 3L)
        val slotWidth = remaining.toDouble() / items.size.toDouble()

        items.forEachIndexed { idx, item ->
            val slotStart = introEndMs + (slotWidth * idx).toLong()
            val slotEnd = if (idx == items.lastIndex) {
                safeDur.coerceAtLeast(slotStart + 3L)
            } else {
                introEndMs + (slotWidth * (idx + 1)).toLong()
            }
            val slotLen = (slotEnd - slotStart).coerceAtLeast(3L)
            val cmdEnd = slotStart + (slotLen * 28L) / 100L
            val pauseEnd = slotStart + (slotLen * 52L) / 100L
            val parsedCue = parseOriginalCue(item.cue)

            steps.add(
                DrillStreamStep(
                    key = "orig_${script.id}_q${idx}_cmd",
                    role = StreamStepRole.COMMAND,
                    startMs = slotStart,
                    endMs = cmdEnd,
                    text = item.cue,
                    jaText = item.cueJa,
                    command = parsedCue,
                    originalItemIndex = idx,
                )
            )
            steps.add(
                DrillStreamStep(
                    key = "orig_${script.id}_q${idx}_pause",
                    role = StreamStepRole.PAUSE,
                    startMs = cmdEnd,
                    endMs = pauseEnd,
                    command = parsedCue,
                    originalItemIndex = idx,
                )
            )
            steps.add(
                DrillStreamStep(
                    key = "orig_${script.id}_q${idx}_ans",
                    role = StreamStepRole.ANSWER,
                    startMs = pauseEnd,
                    endMs = slotEnd,
                    text = item.answer,
                    jaText = item.answerJa,
                    baseReferenceText = script.model,
                    originalItemIndex = idx,
                )
            )
        }

        return steps
    }

    /**
     * `baseSentence` と `answerSentence` の単語差分を取り、
     * 解答文の中で新規追加・変化した語句のインデックス範囲を返す。
     * 差が大きすぎる場合（>75%）は全文ハイライトを避けるため空リストを返す。
     */
    fun findChangedWordRanges(baseSentence: String?, answerSentence: String): List<IntRange> {
        if (baseSentence.isNullOrBlank() || answerSentence.isBlank()) return emptyList()

        val baseCounts = mutableMapOf<String, Int>()
        WORD_REGEX.findAll(baseSentence).forEach { m ->
            val w = m.value.lowercase()
            baseCounts[w] = (baseCounts[w] ?: 0) + 1
        }
        if (baseCounts.isEmpty()) return emptyList()

        val matches = WORD_REGEX.findAll(answerSentence).toList()
        if (matches.isEmpty()) return emptyList()

        val remainingCounts = baseCounts.toMutableMap()
        val changed = mutableListOf<IntRange>()
        for (m in matches) {
            val w = m.value.lowercase()
            val count = remainingCounts[w] ?: 0
            if (count > 0) {
                remainingCounts[w] = count - 1
            } else {
                changed.add(m.range)
            }
        }

        if (changed.size.toFloat() / matches.size.toFloat() > 0.75f) {
            return emptyList()
        }
        return changed
    }
}
