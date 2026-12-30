package com.hanontrainer.app.data

import com.hanontrainer.app.data.asr.AsrModelSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrModelSpecTest {

    @Test
    fun includesTinyBaseAndSmallEnglishModelsWithValidUrls() {
        val ids = AsrModelSpec.entries.map { it.id }.toSet()
        assertTrue(ids.contains("whisper-tiny.en"))
        assertTrue(ids.contains("whisper-base.en"))
        assertTrue(ids.contains("whisper-small.en"))

        assertEquals(AsrModelSpec.WHISPER_SMALL_EN, AsrModelSpec.fromId("whisper-small.en"))
        assertEquals(AsrModelSpec.WHISPER_BASE_EN, AsrModelSpec.fromId("whisper-base.en"))
        assertEquals(AsrModelSpec.WHISPER_TINY_EN, AsrModelSpec.fromId("unknown-id"))

        for (spec in AsrModelSpec.entries) {
            assertEquals(3, spec.requiredFiles.size)
            assertTrue(spec.encoderFile.endsWith(".int8.onnx"))
            assertTrue(spec.decoderFile.endsWith(".int8.onnx"))
            assertTrue(spec.tokensFile.endsWith("-tokens.txt"))
            assertTrue(spec.baseUrl.startsWith("https://huggingface.co/csukuangfj/sherpa-onnx-whisper-"))
            assertTrue(spec.approxSizeMb > 0)
            assertTrue(spec.shortLabel.isNotBlank())
        }
    }
}
