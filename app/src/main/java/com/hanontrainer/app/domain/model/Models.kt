package com.hanontrainer.app.domain.model

enum class HanonPart(
    val title: String,
    val shortTitle: String,
    val isOfficial: Boolean = true,
) {
    FOUNDATION("Unit 0 基礎の確認", "基礎"),
    PART1("第1部 英語の基本構造を習得する", "第1部"),
    PART2("第2部 より豊かに英語を表現する", "第2部"),
    PART3("第3部 より高度に英語を表現する", "第3部"),
    STANDARD_TIER3("標準コア（Tier 3）接続・間接・比較・完了・話法", "標準T3", isOfficial = false),
    STANDARD_TIER4("標準コア（Tier 4）関係詞・仮定法", "標準T4", isOfficial = false),
}

enum class GrammarTier(
    val level: Int,
    val label: String,
    val shortLabel: String,
    val summary: String,
) {
    TIER_1(1, "Tier 1: 語・基本5文型・時制", "Tier 1", "品詞・英音法・SV/SVC/SVO/SVOO/SVOC・現在/過去/進行・助動詞"),
    TIER_2(2, "Tier 2: 疑問・受動・完了・準動詞", "Tier 2", "疑問詞・受動態・現在完了・命令/付加疑問・不定詞・分詞"),
    TIER_3(3, "Tier 3: 接続・間接・比較・完了拡張・話法", "Tier 3", "接続詞・名詞節・間接疑問・比較・過去/未来完了・間接話法"),
    TIER_4(4, "Tier 4: 関係詞・仮定法", "Tier 4", "関係代名詞・関係副詞・仮定法過去/過去完了・wish"),
    ;

    companion object {
        fun fromLevel(level: Int): GrammarTier =
            entries.firstOrNull { it.level == level } ?: TIER_1
    }
}

enum class MasteryStatus(val label: String, val shortLabel: String) {
    UNMASTERED("未定着", "未定着"),
    PROCEDURAL("手続き化中（遅延）", "遅延"),
    AUTOMATED("自動化済み", "自動化"),
}

enum class SpeedMode(val label: String) {
    STANDARD("標準"),
    SLOW("slow"),
    NATURAL("natural"),
}

enum class DrillRating(val symbol: String, val label: String) {
    NONE("—", "未評価"),
    GOOD("◎", "余裕"),
    FAIR("△", "やや詰まり"),
    POOR("×", "要反復"),
}

enum class LinguisticDomain(val label: String) {
    SYNTAX("統語"),
    TENSE_ASPECT("時制・相"),
    VERBAL("準動詞"),
    PHONOLOGY("音声"),
}

enum class LinguisticTag(
    val domain: LinguisticDomain,
    val title: String,
    val shortHint: String,
    val diagramType: DiagramType,
) {
    // 統語
    CLAUSE_VALENCY(
        domain = LinguisticDomain.SYNTAX,
        title = "文型・結合価",
        shortHint = "動詞が決める後ろのスロット数（SV / SVC / SVO / SVOO / SVOC）を先取りして組み立てる。",
        diagramType = DiagramType.SLOT_STRUCTURE,
    ),
    AUX_INVERSION(
        domain = LinguisticDomain.SYNTAX,
        title = "助動詞倒置",
        shortHint = "助動詞・be動詞を主語の前へ瞬時に移動させて疑問・強調の枠を先に作る。",
        diagramType = DiagramType.MOVEMENT_ARROW,
    ),
    WH_MOVEMENT(
        domain = LinguisticDomain.SYNTAX,
        title = "Wh移動",
        shortHint = "疑問詞を文頭に置きつつ、直後の語順（主語疑問 vs 目的語/副詞疑問）を切り替える。",
        diagramType = DiagramType.MOVEMENT_ARROW,
    ),
    PASSIVE_VOICE(
        domain = LinguisticDomain.SYNTAX,
        title = "受動態変換",
        shortHint = "目的語を主語スロットへ引き上げ、be + 過去分詞を即座にペアリングする。",
        diagramType = DiagramType.MOVEMENT_ARROW,
    ),
    IMPERATIVE_TAG_Q(
        domain = LinguisticDomain.SYNTAX,
        title = "命令・否定疑問・付加疑問",
        shortHint = "文末タグの肯定/否定反転と代名詞・助動詞一致を反射的に処理する。",
        diagramType = DiagramType.MOVEMENT_ARROW,
    ),

    // 時制・相
    PRESENT_PAST(
        domain = LinguisticDomain.TENSE_ASPECT,
        title = "現在・過去時制",
        shortHint = "基準時点（今 vs 過去の一点）に合わせて動詞形・do/didを即切り替え。",
        diagramType = DiagramType.TIMELINE,
    ),
    PROGRESSIVE(
        domain = LinguisticDomain.TENSE_ASPECT,
        title = "進行相",
        shortHint = "「今その最中」の躍動イメージで be + V-ing を一塊で出す。",
        diagramType = DiagramType.TIMELINE,
    ),
    PERFECT_CONT(
        domain = LinguisticDomain.TENSE_ASPECT,
        title = "現在完了〈継続〉・完了進行",
        shortHint = "過去から今へ伸びる矢印を意識し、have/has + been / 過去分詞を保持する。",
        diagramType = DiagramType.TIMELINE,
    ),
    PERFECT_RESULT_EXP(
        domain = LinguisticDomain.TENSE_ASPECT,
        title = "現在完了〈完了・経験〉",
        shortHint = "過去の出来事が「今の手元に残っている」感覚で完了形と過去形を使い分ける。",
        diagramType = DiagramType.TIMELINE,
    ),

    // 準動詞
    INF_NOMINAL(
        domain = LinguisticDomain.VERBAL,
        title = "不定詞・名詞的用法",
        shortHint = "to + V を「これから向かう先」の塊（主語・目的語・補語）として配置する。",
        diagramType = DiagramType.COGNITIVE_IMAGE,
    ),
    INF_VS_GERUND(
        domain = LinguisticDomain.VERBAL,
        title = "不定詞 vs 動名詞",
        shortHint = "動詞ごとに相性（未来志向の to V vs 現実・反復の V-ing）を反射で選ぶ。",
        diagramType = DiagramType.COGNITIVE_IMAGE,
    ),
    INF_ADJECTIVAL(
        domain = LinguisticDomain.VERBAL,
        title = "不定詞・形容詞的用法",
        shortHint = "名詞を先に言い切ってから後ろに to V を後置修飾で足す。",
        diagramType = DiagramType.SLOT_STRUCTURE,
    ),
    INF_ADVERBIAL(
        domain = LinguisticDomain.VERBAL,
        title = "不定詞・副詞的用法",
        shortHint = "主節を先に確定させ、目的・原因・結果の to V を後から接続する。",
        diagramType = DiagramType.SLOT_STRUCTURE,
    ),
    PARTICIPLE_MOD(
        domain = LinguisticDomain.VERBAL,
        title = "分詞後置修飾",
        shortHint = "名詞の直後に能動 V-ing / 受動 V-en の塊を素早く後付けする。",
        diagramType = DiagramType.COGNITIVE_IMAGE,
    ),
    PARTICIPLE_CLAUSE(
        domain = LinguisticDomain.VERBAL,
        title = "分詞構文",
        shortHint = "接続詞＋主語を削ぎ落とし、同時・理由・付帯状況を分詞句で圧縮する。",
        diagramType = DiagramType.COGNITIVE_IMAGE,
    ),

    // 音声
    LINKING_REDUCTION(
        domain = LinguisticDomain.PHONOLOGY,
        title = "連結・弱形・英音法",
        shortHint = "機能語の弱形・子音と母音の連結・脱落を塊のリズムとして真似る。",
        diagramType = DiagramType.SLOT_STRUCTURE,
    ),
}

enum class DiagramType {
    MOVEMENT_ARROW,
    TIMELINE,
    COGNITIVE_IMAGE,
    SLOT_STRUCTURE,
}

data class HanonUnit(
    val unitNumber: Int,
    val part: HanonPart,
    val title: String,
    val drillCount: Int,
    val hasSlowNatural: Boolean,
    val grammarTier: Int = 1,
    val isStandardExtension: Boolean = false,
)

data class HanonDrill(
    val id: String,
    val unitNumber: Int,
    val drillNumber: Int,
    val displayCode: String,
    val part: HanonPart,
    val unitTitle: String,
    val hasSlowNatural: Boolean,
    val slotPattern: String,
    val transformSchema: String,
    val tags: List<LinguisticTag>,
)

enum class PlaybackLoopMode(val label: String) {
    NORMAL("通常再生"),
    SINGLE_DRILL("1ドリルリピート"),
    WEAK_DRILLS("弱点ドリルループ"),
    PIN_FOCUS("ピン集中ループ"),
    TAG_TRAINING("弱点タグ特訓"),
    WEAKNESS_MIX("弱点ミックス交互特訓"),
}

data class DrillProgressSnapshot(
    val drillId: String,
    val rating: DrillRating,
    val stumbleCount: Int,
    val playCount: Int,
    val lastPlayedAt: Long,
    val stumbleMemo: String = "",
)

data class ResumePoint(
    val drillId: String,
    val speedMode: SpeedMode,
    val positionMs: Long,
    val playbackSpeed: Float,
    val updatedAt: Long,
)

enum class TextDisplayMode(val label: String, val shortLabel: String) {
    OPEN("開本（全文表示）", "開本"),
    PROMPT_ONLY("問題文のみ", "問題"),
    CLOSED("閉本（音声のみ）", "閉本"),
}

data class TranscriptSegment(
    val id: Long,
    val drillId: String,
    val speedMode: SpeedMode,
    val segmentIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isEdited: Boolean,
    val modelId: String,
)
