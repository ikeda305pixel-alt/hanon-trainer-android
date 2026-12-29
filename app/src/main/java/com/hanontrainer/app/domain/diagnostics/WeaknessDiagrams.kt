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
    val theoreticalMechanism: String,
    val attentionChecklist: List<String>,
    val diagram: DiagramSpec,
)

/**
 * 全16言語学的タグに対する解説・理論メカニズム・意識チェックリスト・Compose Canvas図解スペック。
 * 著作権保護のため、書籍例文・訳文は一切含めない（抽象スロット・言語理論のみ）。
 */
object LinguisticKnowledgeBase {

    private val explanations: Map<LinguisticTag, LinguisticExplanation> = mapOf(
        // === 統語 (SYNTAX) ===
        LinguisticTag.CLAUSE_VALENCY to LinguisticExplanation(
            tag = LinguisticTag.CLAUSE_VALENCY,
            whyYouStumble = "動詞を口に出す時点で「後ろに何個スロットが要るか（O / C / IO+DO）」が頭の中で確定しておらず、途中で語順が詰まります。",
            breakthroughTip = "単語ではなく「V + 空のスロット枠」を1セットで発声前に予約し、後から語句を流し込む感覚に切り替えましょう。",
            theoreticalMechanism = "生成文法・結合価理論（Valency Theory）では、動詞は固有の必須項（Argument）スロット数と意味役割を指定します。日本語は述語後置のSOV型で助詞が役割を示すため、英語のように「動詞の瞬間に後続の項構造を確定する」処理がワーキングメモリ上の最大のボトルネックになります。",
            attentionChecklist = listOf(
                "動詞を選ぶ瞬間に「後ろに箱が1個か2個か」を頭の中で確定させる",
                "SVOO（相手→モノ）と SVOC（対象＝状態）の箱の区切りを音の間（ポーズ）で意識する",
                "冠詞や修飾語は後回しにし、まず S + V + 必須項 の骨格を言い切る",
            ),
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
            theoreticalMechanism = "統語論の T-to-C 移動（Subject-Auxiliary Inversion）では、時制・人称・法を担う要素（do/be/have/法助動詞）だけを節頭の C 位置へ繰り上げます。このとき動詞本体は原形へ戻る二重操作（移動＋原形化）が生じるため、平叙文を組み立ててから変換しようとすると処理遅延と三単現・過去形の消し忘れが起きます。",
            attentionChecklist = listOf(
                "文頭の「Aux + S」を1語のリズムチャンクとして即座に発声する",
                "do/does/did を先に出したら、後ろの動詞は必ず「無色の原形」に戻す",
                "be動詞・法助動詞があるときは do を絶対に割り込ませない",
            ),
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
            theoreticalMechanism = "Wh移動（Wh-Movement）では、本来は文中にあった要素を文頭（Spec-CP）へ移動させ、元の位置に痕跡（gap / trace）を残します。主語が疑問詞の場合は倒置が不要である一方、目的語・副詞の場合は Wh移動＋助動詞倒置の2段階変換が同時要求され、さらに移動元の前置詞や空所を保持し続けるため認知負荷が急上昇します。",
            attentionChecklist = listOf(
                "まず「その Wh は主語か？」だけ0.1秒で判定する（主語なら倒置ゼロ）",
                "目的語・副詞の Wh は「Wh + Aux + S」を3語セットで頭出しする",
                "文末の空所（gap）に余計な代名詞を二度言いしないよう意識する",
            ),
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
            theoreticalMechanism = "統語論の NP 移動（受動態化）では、動作対象（Theme/Patient）が目的語位置から主語位置へ昇格し、動詞は対格付与能力を失って過去分詞化します。その結果、時制・数一致・疑問倒置の負担がすべて be 動詞へ集中するため、「意味上の主語」と「文法上の主語」の不一致が言い直しを誘発します。",
            attentionChecklist = listOf(
                "「受け手」を主語スロットに置いたら、次の音は必ず be動詞（時制・数一致）にする",
                "疑問文・助動詞付き受動は「Aux + S + be + V-en」の並びで be の位置を固定する",
                "不規則動詞の過去分詞形を、音で即引き出せるペアとして固めておく",
            ),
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
            theoreticalMechanism = "命令文・否定疑問・付加疑問は、発話行為（Speech Act）のニュアンスと極性（Polarity）操作が重なる領域です。特に付加疑問は文末まで主節の主語と時制/助動詞を保持（遅延照合）しなければならず、さらに「肯定→否定 / 否定→肯定」の符号反転と名詞主語の代名詞化が同時に走るため、発話速度が上がると破綻しやすくなります。",
            attentionChecklist = listOf(
                "主節を言い始める時点で「主語の代名詞（he/she/they等）」を頭に残しておく",
                "一般動詞なら do/does/did、be・法助動詞なら同じ語をそのまま符号反転で再利用する",
                "否定疑問への応答は「事実が肯定なら Yes、否定なら No」で反射する",
            ),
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
            theoreticalMechanism = "ライヘンバッハの時制理論（Speech Time / Event Time / Reference Time）では、過去形は参照点と発話時が明確に分離（E=R<S）していることを要求します。英語は時制・数一致を節の必須文法標識として義務付けるため、「内容語を思いついた直後に形態素（-s / -ed / did）を付ける」段階での計算遅れがそのまま吃りになります。",
            attentionChecklist = listOf(
                "「今と切り離された過去の出来事」か「今の習慣・事実」かを先に決める",
                "3人称単数現在では主語と動詞を「She runs / He doesn't」のように音で連結記憶する",
                "didn't / did の直後で動詞を過去形にしないよう口癖でロックする",
            ),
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
            theoreticalMechanism = "相（Aspect）理論における進行相は、出来事の境界（開始・終了）をズームアウトして「途中の動的プロセス内部」を切り取る認知操作です。日本語の「〜している」は状態・継続・結果をすべて含むため、英語の「動的進行のみ（be + V-ing）」との写像ズレが be の脱落や状態動詞への誤用を引き起こします。",
            attentionChecklist = listOf(
                "主語＋be動詞の短縮形（I'm / We're / She's）を1音節の踏み台として必ず出す",
                "「今まさに変化・動作中」と映像が動くときだけ V-ing を選ぶ",
                "疑問文では be を文頭に跳ねさせ、残りは S + V-ing のまま保つ",
            ),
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
            theoreticalMechanism = "現在完了〈継続〉・完了進行相は、参照時点が NOW に置かれたまま開始点（since / for）を過去から引き寄せる「二重時間アンカー」構造です。日本語は現在時制のまま副詞で継続を表せるため、母語干渉で have/has + been の3語チェーンが落ちたり、for（期間）と since（起点）の選択が遅延します。",
            attentionChecklist = listOf(
                "「ずっと〜している（期間/起点あり）」と感じたら反射で I've / He's を置く",
                "have/has been V-ing は途切れさせず弱形（/bɪn/）で1リズムに圧縮する",
                "for＋長さ、since＋時点（または節）のペアを反射で切り替える",
            ),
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
            theoreticalMechanism = "現在完了〈完了・結果・経験〉は、言語学的に Current Relevance（現在との関連性）を標識化する構文です。過去の特定時刻副詞（yesterday 等）と共起できない制約があるため、発話中に「今の結果（手元にあるか）」と「過去の時点」のどちらに焦点があるかを瞬時に選ばないと、時制衝突が起こります。",
            attentionChecklist = listOf(
                "「いつ？」を言わない・今の状態や経験を語るときは have/has + V-en を選ぶ",
                "already / just は have と V-en の間、yet は文末へ定位置配置する",
                "疑問文は Have you ever / yet のセットを口が覚えるリズムで出す",
            ),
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
            theoreticalMechanism = "認知言語学において前置詞由来の to は「起点から目標点へ向かう到達ベクトル（Path）」を意味します。名詞的用法の to不定詞は、文を埋め込む（Embedding）階層構造を作るため、主節と従属節の2つのイベントを頭の中で入れ子処理する必要があり、特に It is ... to V の外置構文や目的語句で認知負荷が高まります。",
            attentionChecklist = listOf(
                "まず主節（S + V / It is Adj）だけを軽く言い切って確定させる",
                "to は弱形（/tə/）で踏み台にし、直後の動詞原形を滑らかに繋ぐ",
                "主節の動詞が否定なのか to不定詞側が否定（not to V）なのかを先に分ける",
            ),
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
            theoreticalMechanism = "認知文法（Langacker / Bolinger）の対立軸では、to不定詞は「これから起きる未実現・志向（potential / future-oriented）」、動名詞 V-ing は「すでに頭や経験の中にある現実・反復（actual / ongoing）」をプロファイルします。この意味的動機づけを使わずに丸暗記表を検索すると、類似動詞の切り替えで発話が停止します。",
            attentionChecklist = listOf(
                "「これからやる方向（decide / plan / promise）」→ to V と矢印で結ぶ",
                "「今・過去の行為そのもの（enjoy / avoid / consider / finish）」→ V-ing の輪で結ぶ",
                "迷ったら「動詞の後ろは未実現か？実体験か？」を0.1秒でイメージする",
            ),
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
            theoreticalMechanism = "類型論的に日本語は左枝分かれ（主要部後置）、英語の句修飾は右枝分かれ（主要部前置）という逆方向の語順原理に従います。特に名詞が不定詞内の前置詞の目的語になるパターン（例：N + to V + Prep）では、名詞と後置前置詞の意味関係を保持したまま文末まで言い切る必要があり、前置詞の落とし忘れが頻発します。",
            attentionChecklist = listOf(
                "「〜するための」を先に作らず、まず中心の名詞（N）を口から出す",
                "直後に to V を貼り付け、文末に前置詞（on / with / about 等）が要るか確認する",
                "名詞＋to V の直後で名詞自身をもう一度入れない（重複防止）",
            ),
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
            theoreticalMechanism = "副詞的用法の不定詞は、主節の出来事に対して「目的（結果へ向けたベクトル）」「感情の原因（刺激源への反応）」「判断の根拠」を後から接続する右方向修飾（Adjunction）です。日本語では理由・目的が文頭に来やすいため、主節を後回しにしてしまう思考順序のズレが発話の引っかかりを生みます。",
            attentionChecklist = listOf(
                "「何が起きたか / どう感じたか」の主節を真っ先に完了させる",
                "その直後に「→ 何のため / 何を見て」として to V を添える",
                "感情形容詞（glad / surprised / relieved 等）＋ to V を1セットで反射化する",
            ),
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
            theoreticalMechanism = "後置分詞修飾は、関係節（who/which + be）が縮約された高密度構造です。被修飾名詞と分詞の間の意味役割（動作主＝能動 V-ing vs 被動作主＝受動 V-en）を瞬時に判定しつつ、名詞句全体（長い主語）を言い終えてから本動詞を回収する長距離依存処理が要求されます。",
            attentionChecklist = listOf(
                "名詞を先に言い切り、その名詞が「する側」なら V-ing、「される側」なら V-en を直結",
                "分詞句が主語についたときは、主語の頭（単数/複数）を記憶して本動詞 be/V に一致させる",
                "間に関係代名詞を無理に挟まず、縮約された2語チャンクでテンポを保つ",
            ),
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
            theoreticalMechanism = "分詞構文は、複文から接続詞と主語・時制の冗長な標識を削ぎ落とした統語的圧縮（Clause Reduction）です。論理関係（同時・理由・結果・付帯・先行動作）を文脈推論へ委ねるため、発話時に「主節の主語と一致しているか」「時間差があれば Having V-en が要るか」を瞬時に管理しないと、言い直しの連続になります。",
            attentionChecklist = listOf(
                "まず「同じ主語の2つの動作」を確認し、片方の接続詞＋主語を頭の中で消去する",
                "同時・理由は V-ing、受け身は V-en、主節より明確に前の動作は Having V-en を選ぶ",
                "カンマの前後で息を軽く切り、2つの映像が並ぶリズムで発声する",
            ),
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
            theoreticalMechanism = "英語はモーラ拍（日本語）ではなく強勢拍（Stress-Timed）リズムで動作します。内容語（名詞・本動詞・形容詞）の強勢間隔を一定に保つため、間に挟まる機能語はシュワー（/ə/）へ弱化し、語境界で連結（Linking）・脱落（Elision）・同化（Assimilation）が発生します。スペル単位の記憶ではこの高速音声変換に追いつけません。",
            attentionChecklist = listOf(
                "内容語だけをはっきり高く・長く言い、前置詞や冠詞は極限まで弱く短く添える",
                "語尾の子音＋次の母音は切らずに1つの音節として滑らかに繋げて読む",
                "slow で音のつながり位置を確認し、すぐ natural でリズムごとコピーする",
            ),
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
