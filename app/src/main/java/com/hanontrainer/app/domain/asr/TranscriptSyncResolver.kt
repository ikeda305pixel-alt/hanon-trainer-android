package com.hanontrainer.app.domain.asr

import com.hanontrainer.app.domain.model.TranscriptSegment

/**
 * 再生位置（currentPositionMs）と文字起こしセグメントの同期ハイライトおよび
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
}
