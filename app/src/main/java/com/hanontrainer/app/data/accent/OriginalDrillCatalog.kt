package com.hanontrainer.app.data.accent

import android.content.Context
import org.json.JSONObject

data class OriginalCueItem(
    val cue: String,
    val answer: String,
)

data class OriginalDrillScript(
    val id: String,
    val unitNumber: Int,
    val patternIndex: Int,
    val title: String,
    val grammarFocus: String,
    val model: String,
    val items: List<OriginalCueItem>,
)

/**
 * APK同梱 assets/original_drills.json から完全オリジナル類題スクリプト（Unit 1〜19 × 2）を読むカタログ。
 * 著作権保護のため、書籍の例文・訳文は一切含まない。
 */
class OriginalDrillCatalog(context: Context) {

    private val scripts: List<OriginalDrillScript> by lazy {
        runCatching {
            val text = context.assets.open("original_drills.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.optJSONArray("drills") ?: return@lazy emptyList()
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
                                        answer = itemObj.getString("answer"),
                                    )
                                )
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
                            items = items,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private val scriptById: Map<String, OriginalDrillScript> by lazy {
        scripts.associateBy { it.id }
    }

    fun findByTrackId(trackId: String?): OriginalDrillScript? {
        if (trackId.isNullOrBlank()) return null
        // 例: "U1_P1_uk_female" -> "U1_P1"
        val match = Regex("""^(U\d+_P\d+)""").find(trackId) ?: return null
        return scriptById[match.groupValues[1]]
    }

    fun findForUnit(unitNumber: Int): List<OriginalDrillScript> =
        scripts.filter { it.unitNumber == unitNumber }
}
