package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.audio.LoopWindowCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoopWindowCalculatorTest {

    @Test
    fun pinPositionSubtractedBy3SecondsWithZeroFloor() {
        assertEquals(0L, LoopWindowCalculator.createPinPositionMs(0L))
        assertEquals(0L, LoopWindowCalculator.createPinPositionMs(2_500L))
        assertEquals(7_000L, LoopWindowCalculator.createPinPositionMs(10_000L))
    }

    @Test
    fun pinLoopWindowBoundsMinus3ToPlus10Seconds() {
        assertEquals(7_000L to 20_000L, LoopWindowCalculator.pinLoopWindow(10_000L, 60_000L))
        assertEquals(0L to 11_000L, LoopWindowCalculator.pinLoopWindow(1_000L, 60_000L))
        assertEquals(15_000L to 22_000L, LoopWindowCalculator.pinLoopWindow(18_000L, 22_000L))
        // 終端位置のピンは −3秒〜終端（幅3秒）
        assertEquals(17_000L to 20_000L, LoopWindowCalculator.pinLoopWindow(20_000L, 20_000L))
    }

    @Test
    fun seekBackNeverGoesNegative() {
        assertEquals(0L, LoopWindowCalculator.seekBack(2_000L, 3_000L))
        assertEquals(7_000L, LoopWindowCalculator.seekBack(12_000L, 5_000L))
    }

    @Test
    fun normalizeAbRangeHandlesSwapAndRejectsTooShort() {
        assertEquals(5_000L to 12_000L, LoopWindowCalculator.normalizeAbRange(12_000L, 5_000L, 30_000L))
        assertNull(LoopWindowCalculator.normalizeAbRange(5_000L, 5_500L, 30_000L))
    }
}
