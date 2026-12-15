package com.bd2germany.app.data.phrases

import com.bd2germany.app.data.remote.DataFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Phrase(val german: String, val pronunciation: String, val english: String, val bangla: String)

data class PhraseCategory(val id: String, val title: String, val icon: String, val phrases: List<Phrase>)

/** Everyday German sentences for students, from phrases.json (bundled or downloaded). */
class PhraseRepository(private val dataFiles: DataFiles) {
    private val mutex = Mutex()
    private var cache: List<PhraseCategory>? = null

    suspend fun categories(): List<PhraseCategory> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) { dataFiles.load(FILE) { parse(it) } }.also { cache = it }
    }

    suspend fun invalidate() = mutex.withLock { cache = null }

    companion object {
        const val FILE = "phrases.json"

        /** Parses phrases.json; throws if the file is broken. */
        fun parse(text: String): List<PhraseCategory> {
            val arr = JSONObject(text).getJSONArray("categories")
            return List(arr.length()) { i ->
                val c = arr.getJSONObject(i)
                val ps = c.getJSONArray("phrases")
                PhraseCategory(
                    id = c.getString("id"),
                    title = c.getString("title"),
                    icon = c.getString("icon"),
                    phrases = List(ps.length()) { j ->
                        val p = ps.getJSONObject(j)
                        Phrase(p.getString("de"), p.getString("pron"), p.getString("en"), p.getString("bn"))
                    },
                )
            }
        }
    }
}
