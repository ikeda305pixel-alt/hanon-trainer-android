package com.hanontrainer.app.domain.audio

enum class HighlightRole {
    PRIMARY_STRUCTURE,
    AUX_OR_MARKER,
    VERBAL_OR_ENDING,
}

data class HighlightSpan(
    val start: Int,
    val end: Int,
    val role: HighlightRole,
)

/**
 * UK/AU オリジナル類題の英文に対して、Unit ごとの文法ターゲットスロットを
 * 色分け表示するためのスパンを抽出する純粋 Kotlin ハイライター。
 */
object GrammarHighlighter {

    private val AUX_REGEX = Regex(
        """(?i)\b(do|does|doesn't|don't|did|didn't|am|is|are|was|were|isn't|aren't|wasn't|weren't|can|could|should|must|might|will|won't)\b"""
    )
    private val ING_REGEX = Regex("""(?i)\b[a-z]+ing\b""")
    private val WH_REGEX = Regex("""(?i)\b(who|what|which|whose|when|where|why|how\s+(?:often|long|far|many|much)?)\b""")
    private val PASSIVE_REGEX = Regex(
        """(?i)\b(am|is|are|was|were|isn't|aren't|wasn't|weren't|be)\s+[a-z]+(?:ed|en|built|written|drawn|seen|made|sent|left|found|rebuilt|closed|submitted|repaired|baked|delivered)\b"""
    )
    private val BY_REGEX = Regex("""(?i)\bby\b""")
    private val PERFECT_AUX_REGEX = Regex("""(?i)\b(have|has|haven't|hasn't)\b""")
    private val PERFECT_MARKER_REGEX = Regex("""(?i)\b(been|already|yet|ever|never|for|since)\b""")
    private val SVOO_SVOC_REGEX = Regex(
        """(?i)\b(sent|handed|lent|keep|keeps|makes|made|brief|clear|open|easy|safer)\b"""
    )
    private val IMPERATIVE_TAG_REGEX = Regex("""(?i)\b(don't|please|didn't|isn't|aren't|doesn't|weren't)\b""")
    private val TAG_TAIL_REGEX = Regex(""",[^,?!]+\?$""")
    private val TO_INF_REGEX = Regex("""(?i)\bto\s+[a-z]+\b""")
    private val IT_EXTRAPOSITION_REGEX = Regex("""(?i)\b(it\s+is|is\s+it)\b""")
    private val HAVING_PARTICIPLE_REGEX = Regex("""(?i)\bhaving\s+[a-z]+(?:ed|en)\b""")
    private val PAST_PARTICIPLE_MOD_REGEX = Regex(
        """(?i)\b(drawn|posted|written|surprised|built|located|seen)\b"""
    )

    fun highlight(sentence: String, unitNumber: Int): List<HighlightSpan> {
        if (sentence.isBlank()) return emptyList()
        val raw = mutableListOf<HighlightSpan>()

        fun addMatches(regex: Regex, role: HighlightRole) {
            regex.findAll(sentence).forEach { match ->
                if (match.range.first <= match.range.last) {
                    raw.add(HighlightSpan(match.range.first, match.range.last + 1, role))
                }
            }
        }

        when (unitNumber) {
            in 1..3 -> {
                addMatches(AUX_REGEX, HighlightRole.AUX_OR_MARKER)
                addMatches(ING_REGEX, HighlightRole.VERBAL_OR_ENDING)
            }
            in 4..5 -> {
                addMatches(SVOO_SVOC_REGEX, HighlightRole.PRIMARY_STRUCTURE)
            }
            in 6..7 -> {
                addMatches(WH_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(AUX_REGEX, HighlightRole.AUX_OR_MARKER)
            }
            in 8..9 -> {
                addMatches(PASSIVE_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(AUX_REGEX, HighlightRole.AUX_OR_MARKER)
                addMatches(BY_REGEX, HighlightRole.VERBAL_OR_ENDING)
            }
            in 10..11 -> {
                addMatches(PERFECT_AUX_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(PERFECT_MARKER_REGEX, HighlightRole.AUX_OR_MARKER)
                addMatches(ING_REGEX, HighlightRole.VERBAL_OR_ENDING)
            }
            12 -> {
                addMatches(TAG_TAIL_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(IMPERATIVE_TAG_REGEX, HighlightRole.AUX_OR_MARKER)
            }
            in 13..16 -> {
                addMatches(TO_INF_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(IT_EXTRAPOSITION_REGEX, HighlightRole.AUX_OR_MARKER)
                addMatches(ING_REGEX, HighlightRole.VERBAL_OR_ENDING)
            }
            in 17..19 -> {
                addMatches(HAVING_PARTICIPLE_REGEX, HighlightRole.PRIMARY_STRUCTURE)
                addMatches(ING_REGEX, HighlightRole.VERBAL_OR_ENDING)
                addMatches(PAST_PARTICIPLE_MOD_REGEX, HighlightRole.AUX_OR_MARKER)
            }
            else -> {
                addMatches(AUX_REGEX, HighlightRole.AUX_OR_MARKER)
            }
        }

        // 重複・交差を排除（先に登録された優先度の高いロール／長いスパンを優先）
        val sorted = raw.sortedWith(
            compareBy<HighlightSpan> { it.start }
                .thenBy { it.role.ordinal }
                .thenByDescending { it.end - it.start }
        )
        val merged = mutableListOf<HighlightSpan>()
        for (span in sorted) {
            val last = merged.lastOrNull()
            if (last == null || span.start >= last.end) {
                merged.add(span)
            }
        }
        return merged
    }
}
