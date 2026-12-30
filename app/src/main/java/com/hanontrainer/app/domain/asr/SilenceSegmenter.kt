package com.hanontrainer.app.domain.asr

import kotlin.math.sqrt

data class AudioSegmentRange(
    val startSample: Int,
    val endSample: Int,
    val startMs: Long,
    val endMs: Long,
)

/**
 * 16kHz モノラル PCM（FloatArray）から無音ポーズを検出し、
 * Whisper 推論に適した発話セグメント範囲（[startMs, endMs]）へ分割する純粋 Kotlin VAD。
 *
 * v0.6.0 改善:
 * - 短い単独コマンド（"No." / "He." / "Change." 等）を落とさないよう minSpeechMs=140ms
 * - チャンク前後に 300ms の安全パディング付与
 * - 全体RMS×ノイズフロア併用しきい値 + 非無音ギャップ補完パスで取りこぼしゼロ化
 * - maxSegmentMs=24,000ms の安全再帰分割（無限再帰ガード付き）
 */
object SilenceSegmenter {

    private const val FRAME_MS = 20

    fun segment(
        samples: FloatArray,
        sampleRate: Int = 16_000,
        minSpeechMs: Long = 140L,
        minSilenceMs: Long = 380L,
        padMs: Long = 300L,
        maxSegmentMs: Long = 24_000L,
    ): List<AudioSegmentRange> {
        if (samples.isEmpty() || sampleRate <= 0) return emptyList()

        val frameSize = (sampleRate * FRAME_MS) / 1000
        if (frameSize <= 0) return emptyList()
        val frameCount = (samples.size + frameSize - 1) / frameSize
        val rms = FloatArray(frameCount)

        var maxRms = 0f
        for (f in 0 until frameCount) {
            val start = f * frameSize
            val end = minOf(start + frameSize, samples.size)
            var sumSq = 0.0
            for (i in start until end) {
                val v = samples[i].toDouble()
                sumSq += v * v
            }
            val r = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            rms[f] = r
            if (r > maxRms) maxRms = r
        }

        // 完全無音に近い場合は空を返す
        if (maxRms < 0.002f) return emptyList()

        // 下位20%フレーム平均（ノイズフロア）と全体RMSの併用による動的しきい値
        val overallRms = AudioPcmUtils.computeRms(samples)
        val sortedRms = rms.sortedArray()
        val lowCount = (sortedRms.size * 0.2f).toInt().coerceAtLeast(1)
        var lowSum = 0.0
        for (i in 0 until lowCount) lowSum += sortedRms[i]
        val floorMean = (lowSum / lowCount).toFloat()
        val threshold = maxOf(floorMean * 2.0f, overallRms * 0.12f).coerceIn(0.0035f, 0.035f)

        val minSilenceFrames = (minSilenceMs / FRAME_MS).toInt().coerceAtLeast(1)
        val minSpeechFrames = (minSpeechMs / FRAME_MS).toInt().coerceAtLeast(1)
        val padFrames = (padMs / FRAME_MS).toInt().coerceAtLeast(0)
        val maxSegmentFrames = (maxSegmentMs / FRAME_MS).toInt().coerceAtLeast(minSpeechFrames * 2)

        // 発話フレームの区間抽出
        val rawRegions = mutableListOf<Pair<Int, Int>>()
        var inSpeech = false
        var regionStart = 0
        var silenceRun = 0

        for (f in 0 until frameCount) {
            if (rms[f] >= threshold) {
                if (!inSpeech) {
                    inSpeech = true
                    regionStart = f
                }
                silenceRun = 0
            } else if (inSpeech) {
                silenceRun += 1
                if (silenceRun >= minSilenceFrames) {
                    val regionEnd = f - silenceRun + 1
                    rawRegions.add(regionStart to regionEnd)
                    inSpeech = false
                    silenceRun = 0
                }
            }
        }
        if (inSpeech) {
            val endFrame = (frameCount - silenceRun).coerceAtLeast(regionStart + 1)
            rawRegions.add(regionStart to endFrame)
        }

        // 短すぎるノイズを除外し、前後パディング付与＆重複マージ
        val padded = mutableListOf<Pair<Int, Int>>()
        for ((s, e) in rawRegions) {
            if (e - s < minSpeechFrames) continue
            val ps = (s - padFrames).coerceAtLeast(0)
            val pe = (e + padFrames).coerceAtMost(frameCount)
            val prev = padded.lastOrNull()
            if (prev != null && ps <= prev.second) {
                padded[padded.lastIndex] = prev.first to maxOf(prev.second, pe)
            } else {
                padded.add(ps to pe)
            }
        }

        // 音が極めて小さく動的閾値に引っかからなかった場合のフォールバック（最大20秒ごとに等分）
        val baseRegions = if (padded.isEmpty()) {
            val fallbackStep = (20_000L / FRAME_MS).toInt()
            buildList {
                var cur = 0
                while (cur < frameCount) {
                    add(cur to minOf(cur + fallbackStep, frameCount))
                    cur += fallbackStep
                }
            }
        } else {
            auditNonSilentGaps(
                regions = padded,
                rms = rms,
                frameCount = frameCount,
                threshold = threshold,
                padFrames = minOf(padFrames, (160L / FRAME_MS).toInt()),
            )
        }

        // 長すぎる区間は最小エネルギー位置で再帰分割
        val finalRegions = mutableListOf<Pair<Int, Int>>()
        fun splitIfTooLong(s: Int, e: Int) {
            if (e - s <= maxSegmentFrames || e - s <= 2) {
                finalRegions.add(s to e)
                return
            }
            val searchStart = s + (e - s) / 4
            val searchEnd = e - (e - s) / 4
            var bestIdx = (s + e) / 2
            var bestVal = Float.MAX_VALUE
            for (f in searchStart until searchEnd) {
                if (rms[f] < bestVal) {
                    bestVal = rms[f]
                    bestIdx = f
                }
            }
            if (bestIdx <= s || bestIdx >= e) {
                bestIdx = (s + e) / 2
            }
            splitIfTooLong(s, bestIdx)
            splitIfTooLong(bestIdx, e)
        }
        for ((s, e) in baseRegions) {
            splitIfTooLong(s, e)
        }

        return finalRegions.mapNotNull { (sFrame, eFrame) ->
            val startSample = (sFrame * frameSize).coerceIn(0, samples.size)
            val endSample = (eFrame * frameSize).coerceIn(0, samples.size)
            if (endSample <= startSample) return@mapNotNull null
            AudioSegmentRange(
                startSample = startSample,
                endSample = endSample,
                startMs = (startSample.toLong() * 1000L) / sampleRate,
                endMs = (endSample.toLong() * 1000L) / sampleRate,
            )
        }
    }

    /**
     * 発話区間の外側に残った900ms以上の隙間に低音量発話（threshold×0.65以上）が残っていないか監査し、
     * 検出した場合は補完してソート・重複マージする。
     */
    private fun auditNonSilentGaps(
        regions: List<Pair<Int, Int>>,
        rms: FloatArray,
        frameCount: Int,
        threshold: Float,
        padFrames: Int,
    ): List<Pair<Int, Int>> {
        val gapMinFrames = (900L / FRAME_MS).toInt()
        val rescueThreshold = maxOf(threshold * 0.65f, 0.003f)
        val combined = regions.toMutableList()

        fun inspectGap(gapStart: Int, gapEnd: Int) {
            if (gapEnd - gapStart < gapMinFrames) return
            var firstHot = -1
            var lastHot = -1
            for (f in gapStart until gapEnd) {
                if (rms[f] >= rescueThreshold) {
                    if (firstHot < 0) firstHot = f
                    lastHot = f
                }
            }
            if (firstHot >= 0 && lastHot >= firstHot) {
                val rs = (firstHot - padFrames).coerceAtLeast(0)
                val re = (lastHot + 1 + padFrames).coerceAtMost(frameCount)
                if (re > rs) {
                    combined.add(rs to re)
                }
            }
        }

        inspectGap(0, regions.first().first)
        for (i in 0 until regions.lastIndex) {
            inspectGap(regions[i].second, regions[i + 1].first)
        }
        inspectGap(regions.last().second, frameCount)

        if (combined.size == regions.size) return regions

        val sorted = combined.sortedBy { it.first }
        val merged = mutableListOf<Pair<Int, Int>>()
        for ((s, e) in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && s <= prev.second) {
                merged[merged.lastIndex] = prev.first to maxOf(prev.second, e)
            } else {
                merged.add(s to e)
            }
        }
        return merged
    }
}
