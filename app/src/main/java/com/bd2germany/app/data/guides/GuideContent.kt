package com.bd2germany.app.data.guides

import org.json.JSONArray
import org.json.JSONObject

/**
 * Guide content, from assets/guides.json (or the newer copy the app downloaded
 * from the website, see DataUpdater). Rules and amounts change: each guide points
 * students to the official source to confirm before they act.
 */
data class GuideStep(val title: String, val body: String)
data class ChecklistItem(val id: String, val text: String)

data class Guide(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val steps: List<GuideStep> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val source: String? = null,
)

const val PRONUNCIATION_GUIDE_ID = "pronunciation"

object GuideContent {
    /** Filled by BD2GermanyApplication at start-up, and again after a data update. */
    @Volatile
    var guides: List<Guide> = emptyList()
        private set

    fun replace(list: List<Guide>) {
        guides = list
    }

    fun byId(id: String): Guide? = guides.firstOrNull { it.id == id }

    /** Parses guides.json; throws if the file is broken, so a bad download is never used. */
    fun parse(json: String): List<Guide> {
        val arr = JSONObject(json).getJSONArray("guides")
        val list = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Guide(
                id = o.getString("id"),
                title = o.getString("title"),
                subtitle = o.optString("subtitle"),
                iconKey = o.optString("iconKey", "map"),
                steps = o.optJSONArray("steps").objects { GuideStep(it.getString("title"), it.getString("body")) },
                checklist = o.optJSONArray("checklist").objects { ChecklistItem(it.getString("id"), it.getString("text")) },
                source = o.optString("source").ifBlank { null },
            )
        }
        require(list.isNotEmpty()) { "guides.json has no guides" }
        return list
    }

    private fun <T> JSONArray?.objects(map: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else List(length()) { map(getJSONObject(it)) }
}
