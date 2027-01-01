package com.hanontrainer.app.domain.model

/**
 * 筑摩書房『英語のハノン 初級』公式音声構成メタデータ。
 * 著作権保護のため、公式音声・書籍例文・訳文は一切含めない。
 * 保持するのはユニット/ドリル番号、見出し、抽象スロット記号、言語学的タグのみ。
 */
object HanonCatalog {

    val units: List<HanonUnit> = listOf(
        HanonUnit(0, HanonPart.FOUNDATION, "基礎の確認（品詞／英音法）", 15, hasSlowNatural = false, grammarTier = 1),
        HanonUnit(1, HanonPart.PART1, "第1文型（SV）・現在形", 9, hasSlowNatural = true, grammarTier = 1),
        HanonUnit(2, HanonPart.PART1, "第2文型（SVC）・過去形", 6, hasSlowNatural = true, grammarTier = 1),
        HanonUnit(3, HanonPart.PART1, "第3文型（SVO）・現在進行形／助動詞", 8, hasSlowNatural = true, grammarTier = 1),
        HanonUnit(4, HanonPart.PART1, "第4文型（SVOO）", 5, hasSlowNatural = true, grammarTier = 1),
        HanonUnit(5, HanonPart.PART1, "第5文型（SVOC）", 6, hasSlowNatural = true, grammarTier = 1),
        HanonUnit(6, HanonPart.PART2, "疑問詞（1）疑問代名詞", 9, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(7, HanonPart.PART2, "疑問詞（2）疑問形容詞・疑問副詞", 11, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(8, HanonPart.PART2, "受動態（1）", 4, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(9, HanonPart.PART2, "受動態（2）", 6, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(10, HanonPart.PART2, "現在完了形（1）〈継続〉／現在完了進行形", 7, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(11, HanonPart.PART2, "現在完了形（2）〈完了（結果）・経験〉", 6, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(12, HanonPart.PART2, "命令文・否定疑問文・付加疑問文", 8, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(13, HanonPart.PART3, "不定詞（1）名詞的用法", 7, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(14, HanonPart.PART3, "不定詞（2）不定詞と動名詞", 6, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(15, HanonPart.PART3, "不定詞（3）形容詞的用法", 5, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(16, HanonPart.PART3, "不定詞（4）副詞的用法", 6, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(17, HanonPart.PART3, "分詞（1）形容詞的用法", 3, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(18, HanonPart.PART3, "分詞（2）副詞的用法（分詞構文）①", 3, hasSlowNatural = true, grammarTier = 2),
        HanonUnit(19, HanonPart.PART3, "分詞（2）副詞的用法（分詞構文）②", 4, hasSlowNatural = true, grammarTier = 2),
    )

    val standardUnits: List<HanonUnit> = listOf(
        // Tier 3: 接続・間接・比較・完了拡張・話法
        HanonUnit(20, HanonPart.STANDARD_TIER3, "接続詞（1）時・条件", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(21, HanonPart.STANDARD_TIER3, "接続詞（2）理由・譲歩", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(22, HanonPart.STANDARD_TIER3, "名詞節・that節", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(23, HanonPart.STANDARD_TIER3, "間接疑問文（1）疑問詞節", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(24, HanonPart.STANDARD_TIER3, "間接疑問文（2）whether / if 節", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(25, HanonPart.STANDARD_TIER3, "比較（1）原級・比較級", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(26, HanonPart.STANDARD_TIER3, "比較（2）最上級・比較強調", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(27, HanonPart.STANDARD_TIER3, "過去完了形（had + V-en）", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(28, HanonPart.STANDARD_TIER3, "未来完了形・未来進行形", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(29, HanonPart.STANDARD_TIER3, "時制の一致・間接話法（1）平叙文", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        HanonUnit(30, HanonPart.STANDARD_TIER3, "間接話法（2）疑問・依頼・命令", 2, hasSlowNatural = false, grammarTier = 3, isStandardExtension = true),
        // Tier 4: 関係詞・仮定法
        HanonUnit(31, HanonPart.STANDARD_TIER4, "関係代名詞（1）主格", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(32, HanonPart.STANDARD_TIER4, "関係代名詞（2）目的格・省略", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(33, HanonPart.STANDARD_TIER4, "関係代名詞（3）所有格 whose・非制限", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(34, HanonPart.STANDARD_TIER4, "関係副詞（where / when / why / way）", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(35, HanonPart.STANDARD_TIER4, "仮定法過去", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
        HanonUnit(36, HanonPart.STANDARD_TIER4, "仮定法過去完了・wish / as if", 2, hasSlowNatural = false, grammarTier = 4, isStandardExtension = true),
    )

    val allCurriculumUnits: List<HanonUnit> = units + standardUnits

    const val MAX_CURRICULUM_UNIT: Int = 36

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
                transformSchema = transformSchemaFor(unit.unitNumber, drillNumber),
                tags = tagsFor(unit.unitNumber, drillNumber),
            )
        }
    }

    private val unitMap: Map<Int, HanonUnit> = units.associateBy { it.unitNumber }
    private val curriculumUnitMap: Map<Int, HanonUnit> = allCurriculumUnits.associateBy { it.unitNumber }
    private val drillMap: Map<String, HanonDrill> = drills.associateBy { it.id }

    const val TOTAL_DRILLS: Int = 134
    // Unit 0: 15 (standard) + Unit 1-19: 119 * 2 (slow + natural) = 253
    const val EXPECTED_OFFICIAL_AUDIO_COUNT: Int = 253

    fun buildDrillId(unitNumber: Int, drillNumber: Int): String =
        "U${unitNumber}_${drillNumber.toString().padStart(2, '0')}"

    fun getUnit(unitNumber: Int): HanonUnit? = unitMap[unitNumber]

    fun getCurriculumUnit(unitNumber: Int): HanonUnit? = curriculumUnitMap[unitNumber]

    fun grammarTierForUnit(unitNumber: Int): Int =
        curriculumUnitMap[unitNumber]?.grammarTier ?: when {
            unitNumber <= 5 -> 1
            unitNumber <= 19 -> 2
            unitNumber <= 30 -> 3
            else -> 4
        }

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

    private fun transformSchemaFor(unitNumber: Int, drillNumber: Int): String = when (unitNumber) {
        0 -> if (drillNumber <= 5) {
            "語（品詞） → 文の要素スロット [S / V / O / C / M]"
        } else {
            "単語単独発音 → 連結(C+V) / 機能語弱形(ə) / 脱落・同化"
        }
        1 -> if (drillNumber <= 6) {
            "S + V (+ M)  →  S + don't/doesn't + V(原形)  /  Do/Does + S + V?"
        } else {
            "S + V (+ M)  →  Do/Does/Did + S + V(原形) (+ M)?"
        }
        2 -> if (drillNumber <= 4) {
            "S + be/linking V + C  →  S + was/were/V(過去) + C"
        } else {
            "S + was/were + C  →  Was/Were + S + C?  /  Did + S + V(原形) + C?"
        }
        3 -> when {
            drillNumber <= 3 -> "S + V + O  →  S + don't/doesn't/didn't + V(原形) + O"
            drillNumber <= 6 -> "S + V + O  →  S + be + V-ing + O  /  Be + S + V-ing + O?"
            else -> "S + V + O  →  S + Aux + V(原形) + O  /  Aux + S + V + O?"
        }
        4 -> "S + V + IO(相手) + DO(モノ)  →  S + V + DO + to/for + IO"
        5 -> "S + V + O + C(Adj/N/V)  →  O が C の状態になる枠を1息で配置"
        6 -> if (drillNumber <= 4) {
            "S(疑問対象) + V ...  →  Who/What + V ...?（倒置ゼロ）"
        } else {
            "S + Aux + V + [O]  →  Wh(O) + Aux + S + V ___?（移動＋倒置）"
        }
        7 -> if (drillNumber <= 5) {
            "S + Aux + V + [Wh N]  →  Which/Whose + N + Aux + S + V ___?"
        } else {
            "S + Aux + V + [場所/時/理由/頻度]  →  Wh(Adv) + Aux + S + V?"
        }
        8 -> "S(能動) + V + O  →  O(新S) + be(時制・数一致) + V-en (+ by S)"
        9 -> "O + be + V-en  →  Aux/Be + O + (be) + V-en?  /  Wh + Aux + O + be + V-en?"
        10 -> if (drillNumber <= 4) {
            "過去起点 + 今まで継続  →  S + have/has + V-en + for(期間)/since(起点)"
        } else {
            "S + have/has + been + V-ing  →  How long + have/has + S + been + V-ing?"
        }
        11 -> "出来事 → 今の結果・経験  →  S + have/has (+ already/just/ever/never) + V-en / yet?"
        12 -> when {
            drillNumber <= 3 -> "(You) V ...  →  Don't + V(原形) ...  /  Let's + V ..."
            drillNumber <= 5 -> "Aux + S + V?  →  Aux + n't + S + V ...?（確認・驚き）"
            else -> "S + Aux(±) + V ...,  →  ..., Aux(∓) + Pron(S)?（極性反転ミラー）"
        }
        13 -> "S + V + [O]  →  S + V + [to V ...]  /  It is + Adj + to V ..."
        14 -> "S + V + [to V (未来志向)]  ⇄  S + V + [V-ing (現実・反復)]"
        15 -> "[N] + (修飾したい内容)  →  N(先に確定) + [to V (+ O / Prep)]"
        16 -> "主節(先に完了) + 目的/感情原因/結果  →  S + V ... + [to V ...]"
        17 -> "N + who/which + be + V-ing/V-en  →  N + [V-ing(能動) / V-en(受動)]"
        18 -> "Conj + S + V ..., S + V ...  →  [V-ing / V-en ...], S + V ...（圧縮）"
        19 -> "S + V ...  →  S + V ..., [V-ing / Being C / Having V-en ...]（付帯・先行）"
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
