package com.hanontrainer.app.domain.model

/**
 * 筑摩書房『英語のハノン 初級』公式音声構成メタデータ。
 * 著作権保護のため、公式音声・書籍例文・訳文は一切含めない。
 * 保持するのはユニット/ドリル番号、見出し、抽象スロット記号、言語学的タグのみ。
 */
object HanonCatalog {

    val units: List<HanonUnit> = listOf(
        HanonUnit(0, HanonPart.FOUNDATION, "基礎の確認（品詞／英音法）", 15, hasSlowNatural = false),
        HanonUnit(1, HanonPart.PART1, "第1文型（SV）・現在形", 9, hasSlowNatural = true),
        HanonUnit(2, HanonPart.PART1, "第2文型（SVC）・過去形", 6, hasSlowNatural = true),
        HanonUnit(3, HanonPart.PART1, "第3文型（SVO）・現在進行形／助動詞", 8, hasSlowNatural = true),
        HanonUnit(4, HanonPart.PART1, "第4文型（SVOO）", 5, hasSlowNatural = true),
        HanonUnit(5, HanonPart.PART1, "第5文型（SVOC）", 6, hasSlowNatural = true),
        HanonUnit(6, HanonPart.PART2, "疑問詞（1）疑問代名詞", 9, hasSlowNatural = true),
        HanonUnit(7, HanonPart.PART2, "疑問詞（2）疑問形容詞・疑問副詞", 11, hasSlowNatural = true),
        HanonUnit(8, HanonPart.PART2, "受動態（1）", 4, hasSlowNatural = true),
        HanonUnit(9, HanonPart.PART2, "受動態（2）", 6, hasSlowNatural = true),
        HanonUnit(10, HanonPart.PART2, "現在完了形（1）〈継続〉／現在完了進行形", 7, hasSlowNatural = true),
        HanonUnit(11, HanonPart.PART2, "現在完了形（2）〈完了（結果）・経験〉", 6, hasSlowNatural = true),
        HanonUnit(12, HanonPart.PART2, "命令文・否定疑問文・付加疑問文", 8, hasSlowNatural = true),
        HanonUnit(13, HanonPart.PART3, "不定詞（1）名詞的用法", 7, hasSlowNatural = true),
        HanonUnit(14, HanonPart.PART3, "不定詞（2）不定詞と動名詞", 6, hasSlowNatural = true),
        HanonUnit(15, HanonPart.PART3, "不定詞（3）形容詞的用法", 5, hasSlowNatural = true),
        HanonUnit(16, HanonPart.PART3, "不定詞（4）副詞的用法", 6, hasSlowNatural = true),
        HanonUnit(17, HanonPart.PART3, "分詞（1）形容詞的用法", 3, hasSlowNatural = true),
        HanonUnit(18, HanonPart.PART3, "分詞（2）副詞的用法（分詞構文）①", 3, hasSlowNatural = true),
        HanonUnit(19, HanonPart.PART3, "分詞（2）副詞的用法（分詞構文）②", 4, hasSlowNatural = true),
    )

    val drills: List<HanonDrill> = units.flatMap { unit ->
        (1..unit.drillCount).map { drillNumber ->
            val id = buildDrillId(unit.unitNumber, drillNumber)
            val displayCode = if (unit.unitNumber == 0) {
                "Unit0.$drillNumber"
            } else {
                "Unit${unit.unitNumber}.${drillNumber.toString().padStart(2, '0')}"
            }
            HanonDrill(
                id = id,
                unitNumber = unit.unitNumber,
                drillNumber = drillNumber,
                displayCode = displayCode,
                part = unit.part,
                unitTitle = unit.title,
                hasSlowNatural = unit.hasSlowNatural,
                slotPattern = slotPatternFor(unit.unitNumber, drillNumber),
                tags = tagsFor(unit.unitNumber, drillNumber),
            )
        }
    }

    private val unitMap: Map<Int, HanonUnit> = units.associateBy { it.unitNumber }
    private val drillMap: Map<String, HanonDrill> = drills.associateBy { it.id }

    const val TOTAL_DRILLS: Int = 134
    // Unit 0: 15 (standard) + Unit 1-19: 119 * 2 (slow + natural) = 253
    const val EXPECTED_OFFICIAL_AUDIO_COUNT: Int = 253

    fun buildDrillId(unitNumber: Int, drillNumber: Int): String =
        "U${unitNumber}_${drillNumber.toString().padStart(2, '0')}"

    fun getUnit(unitNumber: Int): HanonUnit? = unitMap[unitNumber]

    fun getDrill(drillId: String): HanonDrill? = drillMap[drillId]

    fun getDrill(unitNumber: Int, drillNumber: Int): HanonDrill? =
        drillMap[buildDrillId(unitNumber, drillNumber)]

    fun drillsInUnit(unitNumber: Int): List<HanonDrill> =
        drills.filter { it.unitNumber == unitNumber }

    fun availableSpeedModes(drill: HanonDrill): List<SpeedMode> =
        if (drill.hasSlowNatural) listOf(SpeedMode.SLOW, SpeedMode.NATURAL)
        else listOf(SpeedMode.STANDARD)

    private fun slotPatternFor(unitNumber: Int, drillNumber: Int): String = when (unitNumber) {
        0 -> if (drillNumber <= 5) "[品詞・文の要素の基礎]" else "[英音法: 連結 / 弱形 / 脱落 / 同化]"
        1 -> if (drillNumber <= 6) "S + V (+ M)" else "Aux + S + V (+ M)?"
        2 -> if (drillNumber <= 4) "S + V(be/連結動詞) + C" else "Aux/Be + S + C?"
        3 -> when {
            drillNumber <= 3 -> "S + V + O"
            drillNumber <= 6 -> "S + be + V-ing + O"
            else -> "S + Aux + V + O"
        }
        4 -> "S + V + IO + DO"
        5 -> "S + V + O + C"
        6 -> if (drillNumber <= 4) "Wh(S) + V ..." else "Wh(O) + Aux + S + V ...?"
        7 -> if (drillNumber <= 5) "Wh + N + Aux + S + V ...?" else "Wh(Adv) + Aux + S + V ...?"
        8 -> "S(旧O) + be + V-en (+ by A)"
        9 -> "Aux + S + be + V-en / Wh + be + S + V-en?"
        10 -> if (drillNumber <= 4) "S + have/has + V-en + for/since" else "S + have/has + been + V-ing"
        11 -> "S + have/has (+ already/yet/ever) + V-en"
        12 -> when {
            drillNumber <= 3 -> "V ... / Don't V ..."
            drillNumber <= 5 -> "Aux + n't + S + V ...?"
            else -> "S + V ..., Aux(±) + S?"
        }
        13 -> "S + V + [to V ...]"
        14 -> "S + V + [to V] vs [V-ing]"
        15 -> "N + [to V ...]"
        16 -> "S + V ... + [to V (目的/原因/結果)]"
        17 -> "N + [V-ing / V-en ...]"
        18 -> "[V-ing / V-en ...], S + V ..."
        19 -> "S + V ..., [V-ing / Being C / Having V-en ...]"
        else -> ""
    }

    private fun tagsFor(unitNumber: Int, drillNumber: Int): List<LinguisticTag> = when (unitNumber) {
        0 -> if (drillNumber <= 5) {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.LINKING_REDUCTION)
        } else {
            listOf(LinguisticTag.LINKING_REDUCTION)
        }
        1 -> if (drillNumber <= 6) {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.PRESENT_PAST)
        } else {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.AUX_INVERSION, LinguisticTag.PRESENT_PAST)
        }
        2 -> if (drillNumber <= 4) {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.PRESENT_PAST)
        } else {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.AUX_INVERSION, LinguisticTag.PRESENT_PAST)
        }
        3 -> when {
            drillNumber <= 3 -> listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.PRESENT_PAST)
            drillNumber <= 6 -> listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.PROGRESSIVE)
            else -> listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.AUX_INVERSION)
        }
        4 -> if (drillNumber <= 3) {
            listOf(LinguisticTag.CLAUSE_VALENCY)
        } else {
            listOf(LinguisticTag.CLAUSE_VALENCY, LinguisticTag.LINKING_REDUCTION)
        }
        5 -> listOf(LinguisticTag.CLAUSE_VALENCY)
        6 -> listOf(LinguisticTag.WH_MOVEMENT, LinguisticTag.AUX_INVERSION)
        7 -> listOf(LinguisticTag.WH_MOVEMENT, LinguisticTag.AUX_INVERSION)
        8 -> listOf(LinguisticTag.PASSIVE_VOICE, LinguisticTag.CLAUSE_VALENCY)
        9 -> listOf(LinguisticTag.PASSIVE_VOICE, LinguisticTag.AUX_INVERSION, LinguisticTag.WH_MOVEMENT)
        10 -> listOf(LinguisticTag.PERFECT_CONT, LinguisticTag.PROGRESSIVE)
        11 -> listOf(LinguisticTag.PERFECT_RESULT_EXP, LinguisticTag.PRESENT_PAST)
        12 -> listOf(LinguisticTag.IMPERATIVE_TAG_Q, LinguisticTag.AUX_INVERSION)
        13 -> listOf(LinguisticTag.INF_NOMINAL, LinguisticTag.CLAUSE_VALENCY)
        14 -> listOf(LinguisticTag.INF_VS_GERUND, LinguisticTag.INF_NOMINAL)
        15 -> listOf(LinguisticTag.INF_ADJECTIVAL)
        16 -> listOf(LinguisticTag.INF_ADVERBIAL)
        17 -> listOf(LinguisticTag.PARTICIPLE_MOD)
        18 -> listOf(LinguisticTag.PARTICIPLE_CLAUSE)
        19 -> listOf(LinguisticTag.PARTICIPLE_CLAUSE, LinguisticTag.PERFECT_RESULT_EXP)
        else -> emptyList()
    }
}
