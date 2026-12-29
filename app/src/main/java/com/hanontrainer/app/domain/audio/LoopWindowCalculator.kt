package com.hanontrainer.app.domain.audio

/**
 * 巻き戻し・ピン刺し（−3秒）・ピン集中ループ（−3秒〜＋10秒）・A-Bリピート境界の純粋計算。
 */
object LoopWindowCalculator {

    const val PIN_OFFSET_BACK_MS: Long = 3_000L
    const val PIN_LOOP_BEFORE_MS: Long = 3_000L
    const val PIN_LOOP_AFTER_MS: Long = 10_000L
    const val MIN_LOOP_WIDTH_MS: Long = 1_000L

    /**
     * 再生中に1タップされたとき、現在位置の3秒前にピンを刺す。
     */
    fun createPinPositionMs(currentPositionMs: Long): Long =
        (currentPositionMs - PIN_OFFSET_BACK_MS).coerceAtLeast(0L)

    /**
     * ピン位置の前後（−3秒〜＋10秒）のループ区間を返す。
     */
    fun pinLoopWindow(pinPositionMs: Long, durationMs: Long): Pair<Long, Long> {
        val safePin = if (durationMs > 0L) pinPositionMs.coerceIn(0L, durationMs) else pinPositionMs.coerceAtLeast(0L)
        var start = (safePin - PIN_LOOP_BEFORE_MS).coerceAtLeast(0L)
        var end = safePin + PIN_LOOP_AFTER_MS

        if (durationMs > 0L) {
            end = end.coerceAtMost(durationMs)
            if (end - start < MIN_LOOP_WIDTH_MS) {
                if (durationMs <= MIN_LOOP_WIDTH_MS) {
                    start = 0L
                    end = durationMs
                } else if (end == durationMs) {
                    start = (end - MIN_LOOP_WIDTH_MS).coerceAtLeast(0L)
                } else {
                    end = (start + MIN_LOOP_WIDTH_MS).coerceAtMost(durationMs)
                }
            }
        }
        return start to end
    }

    fun seekBack(currentPositionMs: Long, deltaMs: Long): Long =
        (currentPositionMs - deltaMs.coerceAtLeast(0L)).coerceAtLeast(0L)

    /**
     * A-Bリピート区間を正規化する。無効な区間（1秒未満など）の場合は null を返す。
     */
    fun normalizeAbRange(aMs: Long, bMs: Long, durationMs: Long): Pair<Long, Long>? {
        val safeA = aMs.coerceAtLeast(0L)
        val safeB = bMs.coerceAtLeast(0L)
        val rawStart = minOf(safeA, safeB)
        val rawEnd = maxOf(safeA, safeB)

        val boundedStart = if (durationMs > 0L) rawStart.coerceIn(0L, durationMs) else rawStart
        val boundedEnd = if (durationMs > 0L) rawEnd.coerceIn(0L, durationMs) else rawEnd

        if (boundedEnd - boundedStart < MIN_LOOP_WIDTH_MS) return null
        return boundedStart to boundedEnd
    }
}
