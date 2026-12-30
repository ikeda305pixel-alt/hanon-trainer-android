package com.hanontrainer.app.data.accent

import android.content.Context
import com.hanontrainer.app.domain.model.LinguisticTag
import org.json.JSONObject

data class OriginalCueItem(
    val cue: String,
    val cueJa: String = "",
    val answer: String,
    val answerJa: String = "",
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
)

/**
 * APK同梱 assets/original_drills_rich.json（優先）および original_drills.json から
 * Unit 0〜19 全40本の完全オリジナル類題スクリプト（和訳・文法タグ付き）を読み込むカタログ。
 * 著作権保護のため、書籍の例文・訳文は一切含まない。
 */
class OriginalDrillCatalog(context: Context) {

    private val scripts: List<OriginalDrillScript> by lazy {
        val rich = loadFromAsset(context, "original_drills_rich.json")
        if (rich.isNotEmpty()) rich else loadFromAsset(context, "original_drills.json")
    }

    private fun loadFromAsset(context: Context, assetName: String): List<OriginalDrillScript> =
        runCatching {
            val text = context.assets.open(assetName).bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.optJSONArray("drills") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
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
                    add(
                        OriginalDrillScript(
                            id = obj.getString("id"),
                            unitNumber = obj.getInt("unit_number"),
                            patternIndex = obj.getInt("pattern_index"),
                            title = obj.getString("title"),
                            grammarFocus = obj.getString("grammar_focus"),
                            model = obj.getString("model"),
                            modelJa = obj.optString("model_ja", ""),
                            tags = tags,
                            items = items,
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

    fun allScripts(): List<OriginalDrillScript> = scripts
}
