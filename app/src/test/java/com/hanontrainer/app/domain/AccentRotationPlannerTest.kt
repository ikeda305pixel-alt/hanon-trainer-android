package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.audio.AccentRotationPlanner
import com.hanontrainer.app.domain.model.AccentRotationConfig
import com.hanontrainer.app.domain.model.AudioSourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccentRotationPlannerTest {

    @Test
    fun rotatesAcrossAvailableSourcesByLap() {
        val config = AccentRotationConfig(
            enabled = true,
            order = listOf(
                AudioSourceType.US_OFFICIAL,
                AudioSourceType.UK_FEMALE,
                AudioSourceType.AU_MALE,
                AudioSourceType.UK_MALE,
                AudioSourceType.AU_FEMALE,
            ),
            pauseSeconds = 1.5f,
        )
        val available = setOf(
            AudioSourceType.US_OFFICIAL,
            AudioSourceType.UK_FEMALE,
            AudioSourceType.AU_MALE,
        )

        assertEquals(AudioSourceType.US_OFFICIAL, AccentRotationPlanner.sourceForLap(0, config, available))
        assertEquals(AudioSourceType.UK_FEMALE, AccentRotationPlanner.sourceForLap(1, config, available))
        assertEquals(AudioSourceType.AU_MALE, AccentRotationPlanner.sourceForLap(2, config, available))
        assertEquals(AudioSourceType.US_OFFICIAL, AccentRotationPlanner.sourceForLap(3, config, available))
    }

    @Test
    fun staysOnFirstAvailableWhenRotationDisabled() {
        val config = AccentRotationConfig(enabled = false)
        val available = setOf(AudioSourceType.UK_MALE, AudioSourceType.AU_FEMALE)
        assertEquals(AudioSourceType.UK_MALE, AccentRotationPlanner.sourceForLap(0, config, available))
        assertEquals(AudioSourceType.UK_MALE, AccentRotationPlanner.sourceForLap(4, config, available))
    }

    @Test
    fun clampsPauseMilliseconds() {
        assertEquals(1_500L, AccentRotationPlanner.pauseMs(AccentRotationConfig(pauseSeconds = 1.5f)))
        assertEquals(0L, AccentRotationPlanner.pauseMs(AccentRotationConfig(pauseSeconds = -2f)))
        assertEquals(10_000L, AccentRotationPlanner.pauseMs(AccentRotationConfig(pauseSeconds = 20f)))
    }
}
