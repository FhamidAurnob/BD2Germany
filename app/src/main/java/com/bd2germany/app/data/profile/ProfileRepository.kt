package com.bd2germany.app.data.profile

import android.content.Context
import android.content.SharedPreferences
import com.bd2germany.app.data.account.SyncedStore
import com.bd2germany.app.domain.SyncRules
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/** What a student entered for the admission chances. Numbers stay as typed, so half-finished ones survive. */
data class ChanceProfile(
    val grade: String,
    val ielts: String = "6.5",
    val ects: Int = 80,
    val work: Int = 0,
    val gre: Boolean = false,
    val pub: Boolean = false,
    val field: String? = null,
)

/** The German grade and the profile for admission chances, stored in the website's format. */
class ProfileRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("student_profile", Context.MODE_PRIVATE)
    private val profile = JsonPreference("profile", prefs)
    private val germanGrade = JsonPreference("germanGrade", prefs)
    val synced: List<SyncedStore> = listOf(profile, germanGrade)

    /** Changes whenever [chances] would return something else. */
    val profileJson = profile.json

    fun chances(): ChanceProfile {
        val o = profile.json.value?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
        val d = ChanceProfile(grade = germanGrade.json.value?.trim('"') ?: "2.5")
        return ChanceProfile(
            grade = o.optString("grade", d.grade),
            ielts = o.optString("ielts", d.ielts),
            ects = o.optInt("ects", d.ects),
            work = o.optInt("work", d.work),
            gre = o.optBoolean("gre", d.gre),
            pub = o.optBoolean("pub", d.pub),
            field = o.optString("field").ifBlank { null },
        )
    }

    fun saveChances(p: ChanceProfile) = profile.edit { old ->
        (old?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject())
            .put("grade", p.grade).put("ielts", p.ielts).put("ects", p.ects).put("work", p.work)
            .put("gre", p.gre).put("pub", p.pub).put("field", p.field.orEmpty()).toString()
    }

    fun saveGermanGrade(grade: Double) = germanGrade.edit { JSONObject.numberToString(grade) }
}

/** A JSON text in SharedPreferences that can be read at once and synced. */
private class JsonPreference(override val key: String, private val prefs: SharedPreferences) : SyncedStore {
    override val json = MutableStateFlow(prefs.getString(key, null))

    @Synchronized
    fun edit(change: (String?) -> String?) {
        val new = change(json.value)
        prefs.edit().putString(key, new).apply()
        json.value = new
    }

    override suspend fun swap(expected: String?, new: String?): Boolean = swapNow(expected, new)

    @Synchronized
    private fun swapNow(expected: String?, new: String?): Boolean {
        if (SyncRules.canonical(json.value) != SyncRules.canonical(expected)) return false
        edit { new }
        return true
    }
}
