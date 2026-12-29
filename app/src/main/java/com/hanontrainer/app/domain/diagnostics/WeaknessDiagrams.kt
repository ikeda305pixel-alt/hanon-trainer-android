package com.hanontrainer.app.domain.diagnostics

import com.hanontrainer.app.domain.model.LinguisticTag

enum class CognitiveVisualMode {
    VECTOR_VS_CYCLE,
    ACTIVE_VS_PASSIVE,
    CLAUSE_COMPRESSION,
}

data class SlotBox(
    val label: String,
    val role: String,
    val emphasized: Boolean = false,
)

sealed interface DiagramSpec {
    data class MovementDiagramSpec(
        val beforeSlots: List<String>,
        val afterSlots: List<String>,
        val moveFromIndex: Int,
        val moveToIndex: Int,
        val arrowLabel: String,
        val focusBadge: String,
    ) : DiagramSpec

    data class TimelineDiagramSpec(
        val pastLabel: String,
        val nowLabel: String,
        val futureLabel: String,
        val spanStart: Float,
        val spanEnd: Float,
        val isProgressiveWave: Boolean,
        val focusPoint: Float?,
        val caption: String,
    ) : DiagramSpec

    data class CognitiveImageDiagramSpec(
        val leftTitle: String,
        val leftSymbol: String,
        val leftCaption: String,
        val rightTitle: String,
        val rightSymbol: String,
        val rightCaption: String,
        val mode: CognitiveVisualMode,
        val bridgeNote: String,
    ) : DiagramSpec

    data class SlotStructureDiagramSpec(
        val slots: List<SlotBox>,
        val linkArcs: List<Pair<Int, Int>>,
        val caption: String,
    ) : DiagramSpec
}

data class LinguisticExplanation(
    val tag: LinguisticTag,
    val whyYouStumble: String,
    val breakthroughTip: String,
    val diagram: DiagramSpec,
)

/**
 * 全16言語学的タグに対する解説＆Compose Canvasベクター図解スペック。
 * 著作権保護のため、書籍例文・訳文は一切含めない（抽象スロット・言語理論のみ）。
 */
object LinguisticKnowledgeBase {

    private val explanations: Map<LinguisticTag, LinguisticExplanation> = mapOf(
        // === 統語 (SYNTAX) ===
        LinguisticTag.CLAUSE_VALENCY to LinguisticExplanation(
            tag = LinguisticTag.CLAUSE_VALENCY,
            whyYouStumble = "動詞を口に出す時点で「後ろに何個スロットが要るか（O / C / IO+DO）」が頭の中で確定しておらず、途中で語順が詰まります。",
            breakthroughTip = "単語ではなく「V + 空のスロット枠」を1セットで発声前に予約し、後から語句を流し込む感覚に切り替えましょう。",
            diagram = DiagramSpec.SlotStructureDiagramSpec(
                slots = listOf(
                    SlotBox("S", "主語"),
                    SlotBox("V", "結合価の核", emphasized = true),
                    SlotBox("IO / O", "相手・対象", emphasized = true),
                    SlotBox("DO / C", "モノ・状態", emphasized = true),
                ),
                linkArcs = listOf(1 to 2, 1 to 3),
                caption = "動詞（V）が決める必須スロットをひと塊で先取りする",
            ),
        ),
        LinguisticTag.AUX_INVERSION to LinguisticExplanation(
            tag = LinguisticTag.AUX_INVERSION,
            whyYouStumble = "平叙文の語順（S → Aux → V）で考え始めてしまい、疑問・強調のたびに「助動詞を主語の前へ出す操作」がワンテンポ遅れます。",
            breakthroughTip = "言い出しの0.2秒で「Aux + S」の2音節チャンク（Do you / Is he / Can we 等）を反射で先に置いてしまいましょう。",
            diagram = DiagramSpec.MovementDiagramSpec(
                beforeSlots = listOf("S", "Aux", "V", "···"),
                afterSlots = listOf("Aux", "S", "V", "···?"),
                moveFromIndex = 1,
                moveToIndex = 0,
                arrowLabel = "主語の前へ倒置",
                focusBadge = "疑問・倒置の核",
            ),
        ),
        LinguisticTag.WH_MOVEMENT to LinguisticExplanation(
            tag = LinguisticTag.WH_MOVEMENT,
            whyYouStumble = "疑問詞を文頭に置いた直後、それが「主語自身」なのか「目的語・副詞」なのかで倒置の有無が切り替わり、脳内で渋滞します。",
            breakthroughTip = "文頭の Wh の後ろに「元の位置が空洞になる」イメージを持ち、主語疑問ならそのまま V、それ以外なら Aux + S を反射投入します。",
            diagram = DiagramSpec.MovementDiagramSpec(
                beforeSlots = listOf("S", "Aux", "V", "[Wh]"),
                afterSlots = listOf("Wh", "Aux", "S", "V ___?"),
                moveFromIndex = 3,
                moveToIndex = 0,
                arrowLabel = "文頭へ移動＋空所保持",
                focusBadge = "Wh移動＋倒置",
            ),
        ),
        LinguisticTag.PASSIVE_VOICE to LinguisticExplanation(
            tag = LinguisticTag.PASSIVE_VOICE,
            whyYouStumble = "「動作を受けるモノ」を主語に据えた瞬間、能動の記憶に引っ張られて be動詞と過去分詞（V-en）のペアリングが崩れます。",
            breakthroughTip = "主語を先に言い切ってから「時制・人称を担う be」＋「出来事のラベル V-en」を2段階ではなく1ユニットで出しましょう。",
            diagram = DiagramSpec.MovementDiagramSpec(
                beforeSlots = listOf("Agent", "V", "Patient", "···"),
                afterSlots = listOf("Patient", "be", "V-en", "(by ···)"),
                moveFromIndex = 2,
                moveToIndex = 0,
                arrowLabel = "目的語を主語スロットへ",
                focusBadge = "視点の反転",
            ),
        ),
        LinguisticTag.IMPERATIVE_TAG_Q to LinguisticExplanation(
            tag = LinguisticTag.IMPERATIVE_TAG_Q,
            whyYouStumble = "文末の付加疑問では「前節の極性反転（肯定⇄否定）」「助動詞の種類」「代名詞一致」の3処理を同時要求されるため止まります。",
            breakthroughTip = "前節の主語と最初の助動詞だけをワーキングメモリにピン留めし、文末は「符号だけ反転した短いリズム」で締めくくります。",
            diagram = DiagramSpec.MovementDiagramSpec(
                beforeSlots = listOf("S", "Aux(+)", "V", "···"),
                afterSlots = listOf("···,", "Aux(-)", "Pron(S)?", "—"),
                moveFromIndex = 1,
                moveToIndex = 1,
                arrowLabel = "符号反転＋代名詞化",
                focusBadge = "極性ミラー",
            ),
        ),

        // === 時制・相 (TENSE_ASPECT) ===
        LinguisticTag.PRESENT_PAST to LinguisticExplanation(
            tag = LinguisticTag.PRESENT_PAST,
            whyYouStumble = "日本語と違い英語は毎回の発話で「今の事実か、切り離された過去の一点か」を動詞形・do/did で即確定する必要があり、三単現や不規則変化で迷います。",
            breakthroughTip = "時間枠（NOW 付近 vs 切り離された PAST 点）を先に頭の中で指差してから動詞を発声する癖をつけましょう。",
            diagram = DiagramSpec.TimelineDiagramSpec(
                pastLabel = "PAST（一点）",
                nowLabel = "NOW",
                futureLabel = "FUTURE",
                spanStart = 0.18f,
                spanEnd = 0.50f,
                isProgressiveWave = false,
                focusPoint = 0.50f,
                caption = "過去形は「今と切れた点」、現在形は「今を含む恒常範囲」",
            ),
        ),
        LinguisticTag.PROGRESSIVE to LinguisticExplanation(
            tag = LinguisticTag.PROGRESSIVE,
            whyYouStumble = "動作に集中しすぎて be 動詞が抜け落ちたり、状態動詞までうっかり進行形にしてしまって言い直しが増えます。",
            breakthroughTip = "「今まさに画面が動いている途中」の波形イメージで be + V-ing を1つの塊（例: I'm / She's + V-ing）として体に刻みましょう。",
            diagram = DiagramSpec.TimelineDiagramSpec(
                pastLabel = "PAST",
                nowLabel = "NOW（進行中）",
                futureLabel = "FUTURE",
                spanStart = 0.36f,
                spanEnd = 0.64f,
                isProgressiveWave = true,
                focusPoint = 0.50f,
                caption = "発話の瞬間をまたいで動きが継続している（be + V-ing）",
            ),
        ),
        LinguisticTag.PERFECT_CONT to LinguisticExplanation(
            tag = LinguisticTag.PERFECT_CONT,
            whyYouStumble = "日本語で「〜している」と言える継続表現を現在形や現在進行形にしてしまい、have/has + been + V-ing の長さで息切れします。",
            breakthroughTip = "「過去のある起点から今までずっと伸びる矢印」を感じたら、反射で I've / She's + (been V-ing) の頭出しを出します。",
            diagram = DiagramSpec.TimelineDiagramSpec(
                pastLabel = "起点(since)",
                nowLabel = "NOW（到達）",
                futureLabel = "FUTURE",
                spanStart = 0.18f,
                spanEnd = 0.50f,
                isProgressiveWave = true,
                focusPoint = 0.50f,
                caption = "過去から NOW まで途切れず続く矢印＋波形（for / since と相性◎）",
            ),
        ),
        LinguisticTag.PERFECT_RESULT_EXP to LinguisticExplanation(
            tag = LinguisticTag.PERFECT_RESULT_EXP,
            whyYouStumble = "「過去の出来事」と「今の手元に残っている状態・経験」の境界が曖昧で、過去形と have/has + V-en を言い直すロスが起きます。",
            breakthroughTip = "焦点を「いつ起きたか」ではなく「今どうなっているか（already / yet / ever）」に合わせ、現在完了のタグを先に立てましょう。",
            diagram = DiagramSpec.TimelineDiagramSpec(
                pastLabel = "出来事",
                nowLabel = "NOW（手元の結果）",
                futureLabel = "FUTURE",
                spanStart = 0.22f,
                spanEnd = 0.50f,
                isProgressiveWave = false,
                focusPoint = 0.50f,
                caption = "過去の出来事の矢印が「NOW の結果・経験」へ接続されている",
            ),
        ),

        // === 準動詞 (VERBAL) ===
        LinguisticTag.INF_NOMINAL to LinguisticExplanation(
            tag = LinguisticTag.INF_NOMINAL,
            whyYouStumble = "動詞の目的語位置などに [to V ...] の長い名詞句が入るため、後ろの要素まで一気に構想しきれず途中で止まります。",
            breakthroughTip = "主節の「S + V」をまず言い切り、to を「これから向かう矢印」の踏み台にして中身を後から継ぎ足しましょう。",
            diagram = DiagramSpec.CognitiveImageDiagramSpec(
                leftTitle = "S + V（枠）",
                leftSymbol = "S  V",
                leftCaption = "まず文の骨組みだけ確定",
                rightTitle = "to V（未来の箱）",
                rightSymbol = "→ to V",
                rightCaption = "向かう先・目標を箱で接続",
                mode = CognitiveVisualMode.VECTOR_VS_CYCLE,
                bridgeNote = "to は「これからそちらへ向かう」ベクトル",
            ),
        ),
        LinguisticTag.INF_VS_GERUND to LinguisticExplanation(
            tag = LinguisticTag.INF_VS_GERUND,
            whyYouStumble = "動詞ごとに後ろへ来るのが to V なのか V-ing なのかを暗記で検索しようとして、会話スピードに間に合いません。",
            breakthroughTip = "「未来へ伸びる矢印（to V）」か「現実・反復の丸い体験（V-ing）」かという認知イメージで動詞の相性を一発判定しましょう。",
            diagram = DiagramSpec.CognitiveImageDiagramSpec(
                leftTitle = "不定詞 (to V)",
                leftSymbol = "→ 未来志向",
                leftCaption = "これから向かう・目標・未実現",
                rightTitle = "動名詞 (V-ing)",
                rightSymbol = "◯ 現実・反復",
                rightCaption = "すでにある行為・経験・回避",
                mode = CognitiveVisualMode.VECTOR_VS_CYCLE,
                bridgeNote = "イメージの向きで瞬時に2択を絞る",
            ),
        ),
        LinguisticTag.INF_ADJECTIVAL to LinguisticExplanation(
            tag = LinguisticTag.INF_ADJECTIVAL,
            whyYouStumble = "日本語の「〜する[名詞]」という前置き語順に引っ張られ、名詞を言い切る前に修飾部分を先に出そうとしてフリーズします。",
            breakthroughTip = "まず裸の名詞を即座に言い切り、息継ぎなしで「to + 動詞」を背中から連結（後置修飾）する順序へ固定しましょう。",
            diagram = DiagramSpec.SlotStructureDiagramSpec(
                slots = listOf(
                    SlotBox("N", "先に名詞を確定", emphasized = true),
                    SlotBox("to V", "後置修飾①", emphasized = true),
                    SlotBox("(O / M / Prep)", "必要要素", emphasized = false),
                ),
                linkArcs = listOf(1 to 0, 2 to 0),
                caption = "名詞を先に言い切り、後ろから to V の塊で矢印を戻す",
            ),
        ),
        LinguisticTag.INF_ADVERBIAL to LinguisticExplanation(
            tag = LinguisticTag.INF_ADVERBIAL,
            whyYouStumble = "目的・感情の原因・結果など複数の意味を1つの文に詰め込もうとして、主節と to V 節の主語・順番が混乱します。",
            breakthroughTip = "「起きた事実（主節）」を最小限で完了させてから、to V を「矢印の先にある目的／理由」として軽く添えます。",
            diagram = DiagramSpec.SlotStructureDiagramSpec(
                slots = listOf(
                    SlotBox("S + V", "主節（確定）", emphasized = true),
                    SlotBox("···", "補語/目的語"),
                    SlotBox("to V", "目的/原因/結果", emphasized = true),
                ),
                linkArcs = listOf(0 to 2),
                caption = "主節を完結させた後、論理の矢印として to V を追加する",
            ),
        ),
        LinguisticTag.PARTICIPLE_MOD to LinguisticExplanation(
            tag = LinguisticTag.PARTICIPLE_MOD,
            whyYouStumble = "名詞の直後で「する側（V-ing）」か「される側（V-en）」かを瞬時に選ぶ判断が遅れ、関係代名詞を挟んで冗長になります。",
            breakthroughTip = "名詞から外へエネルギーが出るなら V-ing、名詞へ外から矢印が刺さるなら V-en。直後に2語チャンクで貼る練習を重ねましょう。",
            diagram = DiagramSpec.CognitiveImageDiagramSpec(
                leftTitle = "現在分詞 (V-ing)",
                leftSymbol = "N ⇢ 外向き",
                leftCaption = "能動：自ら動作を発する",
                rightTitle = "過去分詞 (V-en)",
                rightSymbol = "外向き ⇢ N",
                rightCaption = "受動・完了：外から作用を受ける",
                mode = CognitiveVisualMode.ACTIVE_VS_PASSIVE,
                bridgeNote = "関係節を挟まず、名詞直後に能動/受動を直結",
            ),
        ),
        LinguisticTag.PARTICIPLE_CLAUSE to LinguisticExplanation(
            tag = LinguisticTag.PARTICIPLE_CLAUSE,
            whyYouStumble = "接続詞＋主語＋動詞のフル節から分詞句へ圧縮する際、時制差（完了分詞）や主節との論理関係がぼやけて詰まります。",
            breakthroughTip = "「接続詞と共通主語を破線で消す→動詞を V-ing / V-en へ落とす」の1ステップ変換だけを反復し、文頭でも文末でも滑らかに接続します。",
            diagram = DiagramSpec.CognitiveImageDiagramSpec(
                leftTitle = "接続詞＋フル節",
                leftSymbol = "Conj + S + V",
                leftCaption = "意味は明確だが語数が長い",
                rightTitle = "分詞構文（圧縮）",
                rightSymbol = "V-ing / V-en",
                rightCaption = "同時・理由・付帯を1塊で接続",
                mode = CognitiveVisualMode.CLAUSE_COMPRESSION,
                bridgeNote = "共通の枠を削ぎ落とし、情景だけを圧縮して並べる",
            ),
        ),

        // === 音声 (PHONOLOGY) ===
        LinguisticTag.LINKING_REDUCTION to LinguisticExplanation(
            tag = LinguisticTag.LINKING_REDUCTION,
            whyYouStumble = "1語ずつスペル通りに切って発音しようとするため、ナチュラル速度の連結・弱形・脱落についていけず口が回りません。",
            breakthroughTip = "前置詞・代名詞・助動詞などの機能語は小さく弱く潰し、語尾の子音と次の語頭の母音を「1つの新しい音節」として繋げます。",
            diagram = DiagramSpec.SlotStructureDiagramSpec(
                slots = listOf(
                    SlotBox("内容語", "強く・長く", emphasized = true),
                    SlotBox("機能語", "弱形(ə)"),
                    SlotBox("語尾C+V", "連結・脱落", emphasized = true),
                    SlotBox("内容語", "強く・長く", emphasized = true),
                ),
                linkArcs = listOf(0 to 1, 1 to 2, 2 to 3),
                caption = "強弱のリズムと連結アークで、単語の境界を溶かして発声する",
            ),
        ),
    )

    fun explanationFor(tag: LinguisticTag): LinguisticExplanation =
        explanations.getValue(tag)

    fun allExplanations(): List<LinguisticExplanation> =
        LinguisticTag.entries.map { explanationFor(it) }
}
