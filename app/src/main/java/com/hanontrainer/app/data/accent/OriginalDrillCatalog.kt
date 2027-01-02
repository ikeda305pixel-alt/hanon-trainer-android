package com.hanontrainer.app.data.accent

import android.content.Context
import com.hanontrainer.app.domain.model.HanonCatalog
import com.hanontrainer.app.domain.model.LinguisticTag
import org.json.JSONObject

data class OriginalCueItem(
    val cue: String,
    val cueJa: String = "",
    val answer: String,
    val answerJa: String = "",
    val base: String = "",
    val baseJa: String = "",
)

data class OriginalDrillScript(
    val id: String,
    val unitNumber: Int,
    val patternIndex: Int,
    val title: String,
    val grammarFocus: String,
    val model: String,
    val modelJa: String = "",
    val tags: List<LinguisticTag> = emptyList(),
    val items: List<OriginalCueItem>,
    val grammarTier: Int = HanonCatalog.grammarTierForUnit(unitNumber),
)

/**
 * APK同梱 assets/original_drills_rich.json（初級 Unit 0〜19・40本）、
 * assets/standard_drills_rich.json（標準コア Unit 20〜36・34本）、および
 * assets/diagnostic_drills.json（診断・弱点ミックス・SRS復習専用の1パーツ変換ドリル・全37 Unit）
 * を読み込むカタログ。著作権保護のため、書籍の例文・訳文は一切含まない。
 */
class OriginalDrillCatalog(context: Context) {

    private val beginnerList: List<OriginalDrillScript> by lazy {
        val rich = loadFromAsset(context, "original_drills_rich.json")
        if (rich.isNotEmpty()) rich else loadFromAsset(context, "original_drills.json")
    }

    private val standardList: List<OriginalDrillScript> by lazy {
        loadFromAsset(context, "standard_drills_rich.json")
    }

    private val scripts: List<OriginalDrillScript> by lazy {
        beginnerList + standardList
    }

    private val diagnosticList: List<OriginalDrillScript> by lazy {
        loadFromAsset(context, "diagnostic_drills.json").ifEmpty { scripts }
    }

    private fun loadFromAsset(context: Context, assetName: String): List<OriginalDrillScript> =
        runCatching {
            val text = context.assets.open(assetName).bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.optJSONArray("drills") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val unitNumber = obj.getInt("unit_number")
                    val itemsArr = obj.optJSONArray("items")
                    val items = buildList {
                        if (itemsArr != null) {
                            for (j in 0 until itemsArr.length()) {
                                val itemObj = itemsArr.getJSONObject(j)
                                add(
                                    OriginalCueItem(
                                        cue = itemObj.getString("cue"),
                                        cueJa = itemObj.optString("cue_ja", ""),
                                        answer = itemObj.getString("answer"),
                                        answerJa = itemObj.optString("answer_ja", ""),
                                        base = itemObj.optString("base", ""),
                                        baseJa = itemObj.optString("base_ja", ""),
                                    )
                                )
                            }
                        }
                    }
                    val tagsArr = obj.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (k in 0 until tagsArr.length()) {
                                runCatching { LinguisticTag.valueOf(tagsArr.getString(k)) }
                                    .getOrNull()?.let { add(it) }
                            }
                        }
                    }
                    val tier = obj.optInt("grammar_tier", HanonCatalog.grammarTierForUnit(unitNumber))
                    add(
                        OriginalDrillScript(
                            id = obj.getString("id"),
                            unitNumber = unitNumber,
                            patternIndex = obj.getInt("pattern_index"),
                            title = obj.getString("title"),
                            grammarFocus = obj.getString("grammar_focus"),
                            model = obj.getString("model"),
                            modelJa = obj.optString("model_ja", ""),
                            tags = tags,
                            items = items,
                            grammarTier = tier,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

    private val scriptById: Map<String, OriginalDrillScript> by lazy {
        scripts.associateBy { it.id }
    }

    fun findByTrackId(trackId: String?): OriginalDrillScript? {
        if (trackId.isNullOrBlank()) return null
        val match = Regex("""^(U\d+_P\d+)""").find(trackId) ?: return null
        return scriptById[match.groupValues[1]]
    }

    fun findForUnit(unitNumber: Int): List<OriginalDrillScript> =
        scripts.filter { it.unitNumber == unitNumber }

    fun beginnerScripts(): List<OriginalDrillScript> = beginnerList

    fun standardScripts(): List<OriginalDrillScript> = standardList

    fun allScripts(): List<OriginalDrillScript> = scripts

    fun diagnosticScripts(): List<OriginalDrillScript> = diagnosticList
}
