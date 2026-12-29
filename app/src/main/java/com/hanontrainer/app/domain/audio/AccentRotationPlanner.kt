package com.hanontrainer.app.domain.audio

import com.hanontrainer.app.domain.model.AccentRotationConfig
import com.hanontrainer.app.domain.model.AudioSourceType

/**
 * 周回数に応じて使用するアクセント／話者とポーズ秒数を決定する純粋ロジック。
 */
object AccentRotationPlanner {

    fun sourceForLap(
        lapIndex: Int,
        config: AccentRotationConfig,
        availableSources: Set<AudioSourceType>,
    ): AudioSourceType {
        if (availableSources.isEmpty()) return AudioSourceType.US_OFFICIAL
        val candidates = config.order.filter { it in availableSources }
        if (candidates.isEmpty()) return availableSources.first()
        if (!config.enabled) return candidates.first()
        val safeLap = lapIndex.coerceAtLeast(0)
        return candidates[safeLap % candidates.size]
    }

    fun pauseMs(config: AccentRotationConfig): Long =
        (config.pauseSeconds.coerceIn(0f, 10f) * 1_000f).toLong()
}
