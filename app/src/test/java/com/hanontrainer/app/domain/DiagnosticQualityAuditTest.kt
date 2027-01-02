package com.hanontrainer.app.domain

import com.hanontrainer.app.data.accent.OriginalCueItem
import com.hanontrainer.app.data.accent.OriginalDrillScript
import com.hanontrainer.app.domain.diagnostic.DiagnosticEngine
import com.hanontrainer.app.domain.diagnostic.DiagnosticTaskType
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 診断ドリルデータ（assets/diagnostic_drills.json）の再発防止品質監査テスト。
 *
 * 1. フル診断の問題数が 30〜40 問（Unit 0 除外で 36 問）かつ全 Tier/Unit を網羅すること
 * 2. 命令文に正解英文の丸コピー・大半一致（ネタバレ）が含まれていないこと
 * 3. BASE 文と正解文が別文にすり替わっていないこと（十分な語彙共有＋変化あり）
 * 4. 音声TTSキュー文字列が明示BASE＋命令文と完全一致すること
 */
class DiagnosticQualityAuditTest {

    private fun resolveDiagnosticAssetFile(): File {
        val candidates = listOf(
            File("src/main/assets/diagnostic_drills.json"),
            File("app/src/main/assets/diagnostic_drills.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("diagnostic_drills.json not found from ${File(".").absolutePath}")
    }

    private fun loadDiagnosticScripts(): List<OriginalDrillScript> {
        val raw = resolveDiagnosticAssetFile().readText(Charsets.UTF_8)
        @Suppress("UNCHECKED_CAST")
        val root = MiniJsonParser(raw).parse() as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val drills = root["drills"] as List<Map<String, Any?>>
        return drills.map { obj ->
            val unitNumber = (obj["unit_number"] as Number).toInt()
            @Suppress("UNCHECKED_CAST")
            val tagsRaw = obj["tags"] as? List<String> ?: emptyList()
            val tags = tagsRaw.map { LinguisticTag.valueOf(it) }
            @Suppress("UNCHECKED_CAST")
            val itemsRaw = obj["items"] as List<Map<String, Any?>>
            val items = itemsRaw.map { item ->
                OriginalCueItem(
                    cue = item["cue"] as String,
                    cueJa = item["cue_ja"] as String,
                    answer = item["answer"] as String,
                    answerJa = item["answer_ja"] as String,
                    base = item["base"] as String,
                    baseJa = item["base_ja"] as String,
                )
            }
            OriginalDrillScript(
                id = obj["id"] as String,
                unitNumber = unitNumber,
                patternIndex = (obj["pattern_index"] as Number).toInt(),
                title = obj["title"] as String,
                grammarFocus = obj["grammar_focus"] as String,
                model = obj["model"] as String,
                modelJa = obj["model_ja"] as String,
                tags = tags,
                items = items,
                grammarTier = (obj["grammar_tier"] as Number).toInt(),
            )
        }
    }

    @Test
    fun fullDiagnosticPromptCountIsIn30To40RangeAndCoversAllUnits() {
        val scripts = loadDiagnosticScripts()
        assertEquals(37, scripts.size)
        assertEquals((0..36).toList(), scripts.map { it.unitNumber })
        scripts.forEach { script ->
            assertEquals(
                "Tier mismatch for Unit ${script.unitNumber}",
                HanonCatalog.grammarTierForUnit(script.unitNumber),
                script.grammarTier,
            )
        }

        val fullExcl = DiagnosticEngine.samplePrompts(
            scripts = scripts,
            promptsPerUnit = 1,
            excludeUnit0 = true,
            seed = 42L,
        )
        assertTrue(
            "Expected full diagnostic count in 30..40 but got ${fullExcl.size}",
            fullExcl.size in 30..40,
        )
        assertEquals(36, fullExcl.size)
        assertEquals((1..36).toList(), fullExcl.map { it.unitNumber })
        assertEquals(setOf(1, 2, 3, 4), fullExcl.map { it.grammarTier }.toSet())

        val fullIncl = DiagnosticEngine.samplePrompts(
            scripts = scripts,
            promptsPerUnit = 1,
            excludeUnit0 = false,
            seed = 42L,
        )
        assertTrue(
            "Expected full diagnostic (with U0) count in 30..40 but got ${fullIncl.size}",
            fullIncl.size in 30..40,
        )
        assertEquals(37, fullIncl.size)

        val quick = DiagnosticEngine.sampleQuickPrompts(
            scripts = scripts,
            targetCount = 15,
            excludeUnit0 = true,
            seed = 42L,
        )
        assertEquals(15, quick.size)
        assertTrue(quick.none { it.unitNumber == 0 })
    }

    @Test
    fun noCueLeaksExpectedAnswerVerbatimOrMajority() {
        val scripts = loadDiagnosticScripts()
        for (script in scripts) {
            if (script.unitNumber == 0) continue
            script.items.forEachIndexed { idx, item ->
                val id = "${script.id}_I${idx + 1}"
                val cueTokens = DiagnosticEngine.tokenize(item.cue)
                val ansTokens = DiagnosticEngine.tokenize(item.answer)
                val normCue = cueTokens.joinToString(" ")
                val normAns = ansTokens.joinToString(" ")

                assertTrue("$id answer must not be empty", ansTokens.isNotEmpty())
                assertFalse("$id cue must not equal answer: ${item.cue}", normCue == normAns)
                assertFalse(
                    "$id cue must not contain full answer verbatim: cue='${item.cue}', ans='${item.answer}'",
                    normCue.contains(normAns),
                )
                assertFalse(
                    "$id cue must not start with 'Say ' answer leak: '${item.cue}'",
                    item.cue.trim().lowercase().startsWith("say "),
                )

                val overlapRatio = cueTokens.toSet().intersect(ansTokens.toSet()).size.toFloat() /
                    ansTokens.toSet().size.toFloat()
                assertTrue(
                    "$id cue leaks too many answer tokens (${"%.2f".format(overlapRatio)}): cue='${item.cue}', ans='${item.answer}'",
                    overlapRatio < 0.50f,
                )
            }
        }
    }

    @Test
    fun baseAndExpectedAnswerShareSameSentenceWithoutUnrelatedSwap() {
        val scripts = loadDiagnosticScripts()
        for (script in scripts) {
            script.items.forEachIndexed { idx, item ->
                val id = "${script.id}_I${idx + 1}"
                assertTrue("$id must have explicit base", item.base.isNotBlank())
                assertTrue("$id must have explicit baseJa", item.baseJa.isNotBlank())
                assertTrue("$id must have explicit cue", item.cue.isNotBlank())
                assertTrue("$id must have explicit cueJa", item.cueJa.isNotBlank())
                assertTrue("$id must have explicit answer", item.answer.isNotBlank())
                assertTrue("$id must have explicit answerJa", item.answerJa.isNotBlank())

                val baseTokens = DiagnosticEngine.tokenize(item.base)
                val ansTokens = DiagnosticEngine.tokenize(item.answer)
                if (script.unitNumber == 0) {
                    assertEquals("$id Unit 0 repeat should keep base == answer", baseTokens, ansTokens)
                    return@forEachIndexed
                }

                assertFalse(
                    "$id transform item must change the base sentence: '${item.base}'",
                    baseTokens == ansTokens,
                )
                val baseSet = baseTokens.toSet()
                val ansSet = ansTokens.toSet()
                val sharedRatio = baseSet.intersect(ansSet).size.toFloat() / ansSet.size.toFloat()
                assertTrue(
                    "$id base and answer appear swapped (${"%.2f".format(sharedRatio)}): base='${item.base}', ans='${item.answer}'",
                    sharedRatio >= 0.50f,
                )
            }
        }
    }

    @Test
    fun audioTtsCueMatchesExplicitBaseAndCue() {
        val scripts = loadDiagnosticScripts()
        val full = DiagnosticEngine.samplePrompts(
            scripts = scripts,
            promptsPerUnit = 1,
            excludeUnit0 = false,
            seed = 99L,
        )
        for (prompt in full) {
            val spoken = DiagnosticEngine.buildSpokenCueText(prompt)
            if (prompt.taskType == DiagnosticTaskType.REPEAT_CHECK) {
                assertEquals(prompt.expectedAnswer, spoken)
            } else {
                val expected = "${prompt.modelSentence.trim().trimEnd('.')}. ${prompt.cue.trim()}"
                assertEquals("TTS mismatch for ${prompt.id}", expected, spoken)
                assertFalse("Double period in TTS for ${prompt.id}", spoken.contains(".."))
            }
        }
    }

    /**
     * JVM単体テスト環境では Android SDK の org.json がスタブ化されるため、
     * 最小構成の純粋 Kotlin JSON パーサーで資産 JSON を直接読み込む。
     */
    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWhitespace()
            val result = parseValue()
            skipWhitespace()
            return result
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            require(pos < src.length) { "Unexpected end of JSON at $pos" }
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                require(src[pos] == ':') { "Expected ':' at $pos" }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            require(src[pos] == '"') { "Expected '\"' at $pos" }
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val esc = src[pos++]
                        when (esc) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> error("Invalid escape \\$esc at $pos")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated string")
        }

        private fun parseLiteral(literal: String, value: Any?): Any? {
            require(src.startsWith(literal, pos)) { "Expected $literal at $pos" }
            pos += literal.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            val isFloat = pos < src.length && (src[pos] == '.' || src[pos] == 'e' || src[pos] == 'E')
            if (isFloat) {
                while (pos < src.length && (src[pos].isDigit() || src[pos] in ".eE+-")) pos++
                return src.substring(start, pos).toDouble()
            }
            return src.substring(start, pos).toInt()
        }
    }
}
