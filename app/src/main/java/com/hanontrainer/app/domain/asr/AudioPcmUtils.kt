package com.hanontrainer.app.domain.asr

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 16kHz モノラル Float PCM 変換・リサンプリング・ピーク正規化・尺カバー率計算を行う純粋 Kotlin ユーティリティ。
 */
object AudioPcmUtils {

    /** -1dBFS 相当のピーク振幅（10^(-1/20)） */
    const val PEAK_NORMALIZE_TARGET_MINUS_1DB: Float = 0.89125f

    fun pcm16ToMonoFloat(bytes: ByteArray, channels: Int): FloatArray {
        val safeChannels = channels.coerceAtLeast(1)
        val totalShorts = bytes.size / 2
        if (totalShorts == 0) return FloatArray(0)
        val frames = totalShorts / safeChannels
        if (frames == 0) return FloatArray(0)
        val out = FloatArray(frames)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            var sum = 0f
            for (c in 0 until safeChannels) {
                sum += bb.short / 32768f
            }
            out[i] = (sum / safeChannels).coerceIn(-1f, 1f)
        }
        return out
    }

    fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate <= 0 || dstRate <= 0 || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size.toDouble() * dstRate.toDouble() / srcRate.toDouble())
            .roundToInt()
            .coerceAtLeast(1)
        val out = FloatArray(outLen)
        val lastIdx = input.size - 1
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx0 = pos.toInt().coerceIn(0, lastIdx)
            val idx1 = (idx0 + 1).coerceAtMost(lastIdx)
            val frac = (pos - idx0).toFloat()
            out[i] = input[idx0] + (input[idx1] - input[idx0]) * frac
        }
        return out
    }

    fun computeRms(samples: FloatArray, start: Int = 0, end: Int = samples.size): Float {
        val s = start.coerceIn(0, samples.size)
        val e = end.coerceIn(s, samples.size)
        val count = e - s
        if (count <= 0) return 0f
        var sumSq = 0.0
        for (i in s until e) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count).toFloat()
    }

    /**
     * チャンク内のピーク振幅が [targetPeak]（既定 -1dB）になるよう正規化する。
     * 純無音ノイズの過大増幅を防ぐため、ピークが [minPeakThreshold] 未満の場合はそのまま返す。
     */
    fun peakNormalize(
        samples: FloatArray,
        targetPeak: Float = PEAK_NORMALIZE_TARGET_MINUS_1DB,
        minPeakThreshold: Float = 0.001f,
    ): FloatArray {
        if (samples.isEmpty()) return samples
        var peak = 0f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        if (peak < minPeakThreshold) return samples
        val gain = targetPeak / peak
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            out[i] = (samples[i] * gain).coerceIn(-1f, 1f)
        }
        return out
    }

    fun concatFloatArrays(chunks: List<FloatArray>): FloatArray {
        if (chunks.isEmpty()) return FloatArray(0)
        val total = chunks.sumOf { it.size }
        if (total == 0) return FloatArray(0)
        val out = FloatArray(total)
        var offset = 0
        for (chunk in chunks) {
            chunk.copyInto(out, destinationOffset = offset)
            offset += chunk.size
        }
        return out
    }

    fun computeCoverageRatio(coveredMs: Long, totalMs: Long): Float {
        if (totalMs <= 0L) return 0f
        return (coveredMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    }
}
