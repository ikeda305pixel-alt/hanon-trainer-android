package com.hanontrainer.app.domain.asr

import com.hanontrainer.app.domain.model.TextDisplayMode
import com.hanontrainer.app.domain.model.TranscriptSegment

/**
 * 再生位置（currentPositionMs）と文字起こしセグメント／ストリームステップの同期ハイライトおよび
 * `PROMPT_ONLY`（問題文のみ）モードでの解答開示タイミング判定を行う純粋 Kotlin ロジック。
 */
object TranscriptSyncResolver {

    /**
     * 現在再生位置に対応するセグメントのインデックスを返す。
     * 無音ギャップ中は直前の発話セグメント（先頭前なら 0）を返し、空リストは -1。
     */
    fun findActiveSegmentIndex(
        segments: List<TranscriptSegment>,
        positionMs: Long,
    ): Int {
        if (segments.isEmpty()) return -1
        val pos = positionMs.coerceAtLeast(0L)

        // 発話区間内に完全一致
        val exact = segments.indexOfFirst { pos in it.startMs..it.endMs }
        if (exact >= 0) return exact

        // 先頭前なら 0
        if (pos < segments.first().startMs) return 0

        // 直前のセグメントを返す
        var lastPassed = 0
        for (i in segments.indices) {
            if (segments[i].startMs <= pos) {
                lastPassed = i
            } else {
                break
            }
        }
        return lastPassed
    }

    /**
     * 公式MP3 の `PROMPT_ONLY` モードで、該当セグメントを表示すべきか判定する。
     * 偶数インデックス（問題・指示キュー）は常時表示し、
     * 奇数インデックス（解答・モデル反復）は音声到達 or 手動タップめくりで開示。
     */
    fun shouldRevealAnswerInPromptOnly(
        segmentIndex: Int,
        activeIndex: Int,
        manuallyRevealed: Set<Int>,
    ): Boolean {
        if (segmentIndex % 2 == 0) return true
        return segmentIndex in manuallyRevealed || (activeIndex >= 0 && segmentIndex <= activeIndex)
    }

    /**
     * オリジナル類題トラック（Title + Model + Q1..Qn）再生時に、
     * `PROMPT_ONLY` モードで再生進捗から解答自動開示する最大アイテム番号を推定する（0-indexed、未到達は -1）。
     */
    fun estimateOriginalItemRevealIndex(
        positionMs: Long,
        durationMs: Long,
        itemCount: Int,
    ): Int {
        if (itemCount <= 0 || durationMs <= 0L) return -1
        val ratio = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        // 先頭25%は Title + Model、残り75%を各問の「Cue(前半) → Answer(後半)」として配分
        val introEnd = 0.25f
        if (ratio < introEnd) return -1
        val slotWidth = (1f - introEnd) / itemCount.toFloat()
        var maxRevealed = -1
        for (i in 0 until itemCount) {
            val answerStart = introEnd + slotWidth * (i + 0.5f)
            if (ratio >= answerStart) {
                maxRevealed = i
            }
        }
        return maxRevealed
    }

    /**
     * ストリームステップ（BASE / COMMAND / PAUSE / ANSWER）から
     * 現在再生位置に対応するインデックスを返す。空リストは -1。
     */
    fun findActiveStreamIndex(
        steps: List<DrillStreamStep>,
        positionMs: Long,
    ): Int {
        if (steps.isEmpty()) return -1
        val pos = positionMs.coerceAtLeast(0L)

        val exact = steps.indexOfFirst { step ->
            if (step.startMs == step.endMs) {
                pos == step.startMs
            } else {
                pos >= step.startMs && pos < step.endMs
            }
        }
        if (exact >= 0) return exact

        if (pos < steps.first().startMs) return 0
        if (pos >= steps.last().endMs) return steps.lastIndex

        var lastPassed = 0
        for (i in steps.indices) {
            if (steps[i].startMs <= pos) {
                lastPassed = i
            } else {
                break
            }
        }
        return lastPassed
    }

    /**
     * `PAUSE` ステップにおける「組み立て中…」の進行率（0f..1f）を返す。
     */
    fun computePauseProgress(
        step: DrillStreamStep,
        positionMs: Long,
    ): Float {
        if (step.role != StreamStepRole.PAUSE || step.endMs <= step.startMs) return 0f
        return ((positionMs - step.startMs).toFloat() / (step.endMs - step.startMs).toFloat())
            .coerceIn(0f, 1f)
    }

    /**
     * 表示モード（OPEN / PROMPT_ONLY / CLOSED）と再生位置に基づき、
     * 該当ストリームステップのテキストを表示すべきか判定する。
     */
    fun shouldRevealStreamAnswer(
        step: DrillStreamStep,
        stepIndex: Int,
        activeIndex: Int,
        textDisplayMode: TextDisplayMode,
        tempRevealClosed: Boolean,
        manuallyRevealedKeys: Set<String>,
    ): Boolean {
        if (textDisplayMode == TextDisplayMode.OPEN || tempRevealClosed) return true
        if (textDisplayMode == TextDisplayMode.CLOSED) return false
        if (step.role != StreamStepRole.ANSWER) return true
        return step.key in manuallyRevealedKeys || (activeIndex >= 0 && activeIndex >= stepIndex)
    }

    /**
     * 独立固定の「現在の命令・組み立てステータス専用バー」向け状態。
     * 命令発話（COMMAND）→ 組み立てポーズ（PAUSE）→ 解答発話終了（ANSWER）まで保持し、
     * 次の元文（BASE）または命令無し区間で IDLE に戻る。
     */
    fun resolveCommandBarState(
        steps: List<DrillStreamStep>,
        positionMs: Long,
    ): CommandBarState {
        val activeIdx = findActiveStreamIndex(steps, positionMs)
        if (activeIdx < 0) return CommandBarState(CommandBarPhase.IDLE)

        val active = steps[activeIdx]
        return when (active.role) {
            StreamStepRole.COMMAND -> CommandBarState(
                phase = CommandBarPhase.COMMAND,
                command = active.command,
                cueText = active.text,
                cueJaText = active.jaText,
                pauseProgress = 0f,
            )

            StreamStepRole.PAUSE -> CommandBarState(
                phase = CommandBarPhase.PAUSE,
                command = active.command,
                cueText = active.text,
                cueJaText = active.jaText,
                pauseProgress = computePauseProgress(active, positionMs),
            )

            StreamStepRole.ANSWER -> {
                var matchedCmd: DrillStreamStep? = null
                for (i in activeIdx - 1 downTo 0) {
                    val prev = steps[i]
                    when (prev.role) {
                        StreamStepRole.COMMAND -> {
                            matchedCmd = prev
                            break
                        }
                        StreamStepRole.BASE, StreamStepRole.ANSWER -> break
                        StreamStepRole.PAUSE -> continue
                    }
                }
                if (matchedCmd != null) {
                    CommandBarState(
                        phase = CommandBarPhase.ANSWER,
                        command = matchedCmd.command,
                        cueText = matchedCmd.text,
                        cueJaText = matchedCmd.jaText,
                        pauseProgress = 1f,
                    )
                } else {
                    CommandBarState(CommandBarPhase.IDLE)
                }
            }

            StreamStepRole.BASE -> CommandBarState(CommandBarPhase.IDLE)
        }
    }

    /**
     * ネタバレ完全防止フィルタ：現在再生位置までに開始しているステップ（過去＋現在）のみ返す。
     * 未来のステップ（startMs > positionMs）は一切含めない。
     */
    fun filterVisibleStepsUpToPosition(
        steps: List<DrillStreamStep>,
        positionMs: Long,
    ): List<DrillStreamStep> {
        if (steps.isEmpty()) return emptyList()
        val pos = positionMs.coerceAtLeast(0L)
        return steps.filter { it.startMs <= pos }
    }

    /**
     * 連続リピート統合されたカード内で、現在再生位置が何回目の発話中か（0-indexed）を返す。
     */
    fun resolveOccurrenceIndex(
        step: DrillStreamStep,
        positionMs: Long,
    ): Int {
        val occs = step.occurrences
        if (occs.size <= 1) return 0
        val pos = positionMs.coerceAtLeast(0L)

        val exact = occs.indexOfFirst { pos >= it.startMs && pos < it.endMs }
        if (exact >= 0) return exact

        if (pos < occs.first().startMs) return 0

        var lastPassed = 0
        for (i in occs.indices) {
            if (occs[i].startMs <= pos) {
                lastPassed = i
            } else {
                break
            }
        }
        return lastPassed
    }
}

enum class CommandBarPhase {
    IDLE,
    COMMAND,
    PAUSE,
    ANSWER,
}

data class CommandBarState(
    val phase: CommandBarPhase,
    val command: ParsedCommand? = null,
    val cueText: String = "",
    val cueJaText: String = "",
    val pauseProgress: Float = 0f,
)
