package com.hanontrainer.app.domain

import com.hanontrainer.app.domain.model.LinguisticTag
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalDrillRichCatalogTest {

    private fun resolveAssetFile(): File {
        val candidates = listOf(
            File("src/main/assets/original_drills_rich.json"),
            File("app/src/main/assets/original_drills_rich.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("original_drills_rich.json not found from ${File(".").absolutePath}")
    }

    @Test
    fun richCatalogCoversUnits0To19WithJapaneseTranslationsAndValidTags() {
        val text = resolveAssetFile().readText(Charsets.UTF_8)
        @Suppress("UNCHECKED_CAST")
        val root = MiniJsonParser(text).parse() as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val drills = root["drills"] as List<Map<String, Any?>>

        assertEquals("Expected 40 drills (Units 0-19 x 2)", 40, drills.size)

        val unitCounts = mutableMapOf<Int, Int>()
        val validTags = LinguisticTag.entries.map { it.name }.toSet()

        for (drill in drills) {
            val id = drill["id"] as String
            val unitNumber = (drill["unit_number"] as Number).toInt()
            unitCounts[unitNumber] = (unitCounts[unitNumber] ?: 0) + 1

            assertTrue("$id missing title", (drill["title"] as? String).orEmpty().isNotBlank())
            assertTrue("$id missing grammar_focus", (drill["grammar_focus"] as? String).orEmpty().isNotBlank())
            assertTrue("$id missing model", (drill["model"] as? String).orEmpty().isNotBlank())
            assertTrue("$id missing model_ja", (drill["model_ja"] as? String).orEmpty().isNotBlank())

            @Suppress("UNCHECKED_CAST")
            val tags = drill["tags"] as? List<String> ?: emptyList()
            assertTrue("$id must have at least 1 linguistic tag", tags.isNotEmpty())
            for (tag in tags) {
                assertTrue("$id has invalid LinguisticTag: $tag", tag in validTags)
            }

            @Suppress("UNCHECKED_CAST")
            val items = drill["items"] as? List<Map<String, Any?>> ?: emptyList()
            assertTrue("$id must have at least 1 cue item", items.isNotEmpty())
            for ((idx, item) in items.withIndex()) {
                assertTrue("$id[$idx] missing cue", (item["cue"] as? String).orEmpty().isNotBlank())
                assertTrue("$id[$idx] missing cue_ja", (item["cue_ja"] as? String).orEmpty().isNotBlank())
                assertTrue("$id[$idx] missing answer", (item["answer"] as? String).orEmpty().isNotBlank())
                assertTrue("$id[$idx] missing answer_ja", (item["answer_ja"] as? String).orEmpty().isNotBlank())
            }
        }

        for (u in 0..19) {
            assertEquals("Unit $u must have exactly 2 drills", 2, unitCounts[u])
        }
    }

    /** Dependency-free minimal JSON parser for JVM unit tests where Android org.json is stubbed. */
    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWs()
            return parseValue()
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun parseValue(): Any? {
            skipWs()
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { pos += 4; true }
                'f' -> { pos += 5; false }
                'n' -> { pos += 4; null }
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (src[pos] == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                require(src[pos] == ':')
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (src[pos] == '}') {
                    pos++
                    return map
                }
                require(src[pos] == ',')
                pos++
            }
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWs()
            if (src[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWs()
                if (src[pos] == ']') {
                    pos++
                    return list
                }
                require(src[pos] == ',')
                pos++
            }
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (src[pos] != '"') {
                val c = src[pos++]
                if (c == '\\') {
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(pos, pos + 4)
                            pos += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> error("Invalid escape: \\$esc")
                    }
                } else {
                    sb.append(c)
                }
            }
            pos++ // '"'
            return sb.toString()
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.' || src[pos] == 'e' || src[pos] == 'E' || src[pos] == '+' || src[pos] == '-')) {
                pos++
            }
            val token = src.substring(start, pos)
            return if ('.' in token || 'e' in token || 'E' in token) token.toDouble() else token.toLong()
        }
    }
}
