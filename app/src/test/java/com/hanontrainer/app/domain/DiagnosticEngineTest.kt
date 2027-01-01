package com.hanontrainer.app.domain

import com.hanontrainer.app.data.accent.OriginalCueItem
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.diagnostic.DiagnosticEngine
import com.hanontrainer.app.domain.diagnostic.WordDiffKind
import com.hanontrainer.app.domain.model.MasteryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class DiagnosticEngineTest {

    @Test
    fun classifyRespectsLatencyAndMatchThresholds() {
        assertEquals(
            MasteryStatus.AUTOMATED,
            DiagnosticEngine.classify(latencyMs = 1_800L, matchRatio = 0.90f, hasSpeech = true),
        )
        assertEquals(
            MasteryStatus.AUTOMATED,
            DiagnosticEngine.classify(latencyMs = 2_000L, matchRatio = 1.0f, hasSpeech = true),
        )
        assertEquals(
            MasteryStatus.PROCEDURAL,
            DiagnosticEngine.classify(latencyMs = 2_001L, matchRatio = 0.95f, hasSpeech = true),
        )
        assertEquals(
            MasteryStatus.PROCEDURAL,
            DiagnosticEngine.classify(latencyMs = 1_200L, matchRatio = 0.80f, hasSpeech = true),
        )
        assertEquals(
            MasteryStatus.UNMASTERED,
            DiagnosticEngine.classify(latencyMs = 900L, matchRatio = 0.79f, hasSpeech = true),
        )
        assertEquals(
            MasteryStatus.UNMASTERED,
            DiagnosticEngine.classify(latencyMs = 0L, matchRatio = 1.0f, hasSpeech = false),
        )
    }

    @Test
    fun tokenizeNormalizesContractionsAndPunctuation() {
        val a = DiagnosticEngine.tokenize("He doesn't know what I'm doing!")
        val b = DiagnosticEngine.tokenize("he does not know what i am doing")
        assertEquals(b, a)
    }

    @Test
    fun wordDiffDetectsMatchedMissingExtraAndSubstitutedTokens() {
        val (perfectRatio, perfectDiff) = DiagnosticEngine.computeWordDiff(
            expected = "I don't think so.",
            spoken = "I do not think so",
        )
        assertEquals(1.0f, perfectRatio, 0.001f)
        assertTrue(perfectDiff.all { it.kind == WordDiffKind.MATCHED })

        val (subRatio, subDiff) = DiagnosticEngine.computeWordDiff(
            expected = "She asked where I lived",
            spoken = "She asked where I live",
        )
        assertEquals(4f / 5f, subRatio, 0.001f)
        assertTrue(subDiff.any { it.kind == WordDiffKind.SUBSTITUTED && it.spokenWord == "live" && it.expectedWord == "lived" })

        val (_, missExtraDiff) = DiagnosticEngine.computeWordDiff(
            expected = "The bus arrives early",
            spoken = "The very big bus early",
        )
        assertTrue(missExtraDiff.any { it.kind == WordDiffKind.EXTRA && it.spokenWord == "very" })
        assertTrue(missExtraDiff.any { it.kind == WordDiffKind.MISSING && it.expectedWord == "arrives" })
    }

    @Test
    fun samplePromptsReturns2To3PerUnitSortedByTierAndUnit() {
        val scripts = listOf(
            fakeScript("U31_P1", 31, tier = 4),
            fakeScript("U1_P1", 1, tier = 1),
            fakeScript("U20_P1", 20, tier = 3),
        )
        val sampled = DiagnosticEngine.samplePrompts(scripts, promptsPerUnit = 2, seed = 42L)
        assertEquals(6, sampled.size)
        assertEquals(listOf(1, 1, 20, 20, 31, 31), sampled.map { it.unitNumber })
        assertEquals(listOf(1, 1, 3, 3, 4, 4), sampled.map { it.grammarTier })

        val sampled3 = DiagnosticEngine.samplePrompts(scripts, promptsPerUnit = 3, seed = 7L)
        assertEquals(9, sampled3.size)
    }

    @Test
    fun detectSpeechOnsetMsFindsVoiceStartAndReturnsMinus1ForSilence() {
        val sr = 16_000
        val silenceOnly = FloatArray(sr * 2)
        assertEquals(-1L, DiagnosticEngine.detectSpeechOnsetMs(silenceOnly, sampleRate = sr))

        val pcm = FloatArray(sr * 2)
        val onsetSample = (sr * 0.6f).toInt() // 600ms
        for (i in onsetSample until (onsetSample + sr / 2)) {
            pcm[i] = (0.25 * sin(2.0 * PI * 440.0 * i / sr)).toFloat()
        }
        val detected = DiagnosticEngine.detectSpeechOnsetMs(pcm, sampleRate = sr)
        assertTrue("Expected onset near 600ms but got $detected", detected in 540L..660L)
    }

    private fun fakeScript(id: String, unit: Int, tier: Int): OriginalDrillScript =
        OriginalDrillScript(
            id = id,
            unitNumber = unit,
            patternIndex = 1,
            title = "Unit $unit title",
            grammarFocus = "focus",
            model = "Model sentence.",
            grammarTier = tier,
            items = listOf(
                OriginalCueItem(cue = "c1", answer = "a1"),
                OriginalCueItem(cue = "c2", answer = "a2"),
                OriginalCueItem(cue = "c3", answer = "a3"),
            ),
        )
}
