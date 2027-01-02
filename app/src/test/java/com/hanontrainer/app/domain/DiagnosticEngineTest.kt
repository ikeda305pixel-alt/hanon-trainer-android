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

    @Test
    fun sampleQuickPromptsBalancesTiersAndRespectsExcludeUnit0() {
        val scripts = buildList {
            add(fakeScript("U0_P1", 0, tier = 1))
            for (u in 1..5) add(fakeScript("U${u}_P1", u, tier = 1))
            for (u in 6..11) add(fakeScript("U${u}_P1", u, tier = 2))
            for (u in 20..25) add(fakeScript("U${u}_P1", u, tier = 3))
            for (u in 31..35) add(fakeScript("U${u}_P1", u, tier = 4))
        }

        val quickExcl = DiagnosticEngine.sampleQuickPrompts(
            scripts = scripts,
            targetCount = 15,
            excludeUnit0 = true,
            seed = 42L,
        )
        assertEquals(15, quickExcl.size)
        assertTrue(quickExcl.none { it.unitNumber == 0 })
        val countsByTier = quickExcl.groupingBy { it.grammarTier }.eachCount()
        assertEquals(4, countsByTier[1])
        assertEquals(4, countsByTier[2])
        assertEquals(4, countsByTier[3])
        assertEquals(3, countsByTier[4])

        val fullIncl = DiagnosticEngine.samplePrompts(scripts, promptsPerUnit = 2, excludeUnit0 = false, seed = 1L)
        assertTrue(fullIncl.any { it.unitNumber == 0 })
        val fullExcl = DiagnosticEngine.samplePrompts(scripts, promptsPerUnit = 2, excludeUnit0 = true, seed = 1L)
        assertTrue(fullExcl.none { it.unitNumber == 0 })
    }

    @Test
    fun unit0UsesRepeatCheckAndTransformChainsPreviousAnswer() {
        val u0 = fakeScript("U0_P1", 0, tier = 1)
        val u0Prompts = DiagnosticEngine.samplePrompts(listOf(u0), promptsPerUnit = 2, seed = 1L)
        assertTrue(u0Prompts.all { it.taskType == com.hanontrainer.app.domain.diagnostic.DiagnosticTaskType.REPEAT_CHECK })
        assertTrue(u0Prompts.all { it.commandBadge == "🔊 REPEAT" })
        assertTrue(u0Prompts.all { DiagnosticEngine.buildSpokenCueText(it) == it.expectedAnswer })

        val u1 = OriginalDrillScript(
            id = "U1_P2",
            unitNumber = 1,
            patternIndex = 2,
            title = "SV Negative & Question",
            grammarFocus = "Aux + S + V?",
            model = "Maya runs every day.",
            modelJa = "マヤは毎日走ります。",
            grammarTier = 1,
            items = listOf(
                OriginalCueItem("Say it with Ken.", "Ken で言ってください。", "Ken runs every day.", "ケンは毎日走ります。"),
                OriginalCueItem("Make it negative.", "否定文にしてください。", "Ken doesn't run every day.", "ケンは毎日走りません。"),
                OriginalCueItem("Make it a question.", "疑問文にしてください。", "Does Ken run every day?", "ケンは毎日走りますか？"),
            ),
        )
        val u1Prompts = DiagnosticEngine.samplePrompts(listOf(u1), promptsPerUnit = 3, seed = 5L)
        val i1 = u1Prompts.first { it.id == "U1_P2_I1" }
        val i2 = u1Prompts.first { it.id == "U1_P2_I2" }
        val i3 = u1Prompts.first { it.id == "U1_P2_I3" }
        assertEquals("Maya runs every day.", i1.modelSentence)
        assertEquals("Ken runs every day.", i2.modelSentence)
        assertEquals("Ken doesn't run every day.", i3.modelSentence)
        assertEquals("⚡ NEGATIVE", i2.commandBadge)
        assertEquals("⚡ QUESTION", i3.commandBadge)
        assertEquals("Ken runs every day. Make it negative.", DiagnosticEngine.buildSpokenCueText(i2))
    }

    @Test
    fun samplePromptsSupportsOnePerUnitAndExplicitBaseOverride() {
        val script = OriginalDrillScript(
            id = "DIAG_U14",
            unitNumber = 14,
            patternIndex = 1,
            title = "Infinitive vs Gerund",
            grammarFocus = "decide to V vs consider V-ing",
            model = "Hannah enjoys sketching coastal cliffs.",
            modelJa = "ハンナは海岸の崖をスケッチするのを楽しんでいます。",
            grammarTier = 2,
            items = listOf(
                OriginalCueItem(
                    cue = "Change enjoys to avoids.",
                    cueJa = "enjoys を avoids に変えてください。",
                    answer = "Hannah avoids sketching coastal cliffs.",
                    answerJa = "ハンナは海岸の崖をスケッチするのを避けています。",
                    base = "Hannah enjoys sketching coastal cliffs.",
                    baseJa = "ハンナは海岸の崖をスケッチするのを楽しんでいます。",
                ),
                OriginalCueItem(
                    cue = "Change considered to decided (adjust the verb form).",
                    cueJa = "considered を decided に変えてください。",
                    answer = "He decided to postpone the trip.",
                    answerJa = "彼は旅行を延期することに決めました。",
                    base = "He considered postponing the trip.",
                    baseJa = "彼は旅行を延期することを検討しました。",
                ),
            ),
        )
        val onePerUnit = DiagnosticEngine.samplePrompts(listOf(script), promptsPerUnit = 1, seed = 42L)
        assertEquals(1, onePerUnit.size)

        val both = DiagnosticEngine.samplePrompts(listOf(script), promptsPerUnit = 2, seed = 42L)
        val item2 = both.first { it.id == "DIAG_U14_I2" }
        assertEquals("He considered postponing the trip.", item2.modelSentence)
        assertEquals("彼は旅行を延期することを検討しました。", item2.modelSentenceJa)
        assertEquals(
            "He considered postponing the trip. Change considered to decided (adjust the verb form).",
            DiagnosticEngine.buildSpokenCueText(item2),
        )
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
