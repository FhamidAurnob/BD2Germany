package com.bd2germany.app.data.assistant

import android.content.Context
import com.bd2germany.app.data.guides.GuideContent
import com.bd2germany.app.data.programs.Program
import com.bd2germany.app.data.programs.ProgramRepository
import com.bd2germany.app.data.remote.DataFiles
import com.bd2germany.app.domain.AssistantMode
import com.bd2germany.app.domain.AssistantSearch
import com.bd2germany.app.domain.GuideHit
import com.bd2germany.app.domain.OfficialFact
import com.bd2germany.app.update.Http
import com.bd2germany.app.update.UpdateConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate

/** One question with its answer; [reply] is null while the answer is being written. */
data class AssistantTurn(
    val id: Int,
    val mode: AssistantMode,
    val question: String,
    val docWords: Int,
    /** Personal details taken out before sending, such as "1 email address". */
    val removed: String,
    val reply: AssistantReply? = null,
)

data class AssistantReply(
    /** Why there is no AI answer, if there is none. */
    val notice: String? = null,
    val facts: List<OfficialFact> = emptyList(),
    val advice: String = "",
    /** The service that wrote [advice]. */
    val service: String = "",
    /** Figures in the advice that are in none of our sources. */
    val unmatched: List<String> = emptyList(),
    val programs: List<Program> = emptyList(),
    /** Found by word search in our own list, not chosen by the AI. */
    val more: List<Program> = emptyList(),
    val guides: List<GuideHit> = emptyList(),
)

data class AssistantState(
    val turns: List<AssistantTurn> = emptyList(),
    val busy: Boolean = false,
    /** The AI service that answers, or null when it isn't available. */
    val service: String? = null,
    val checked: Boolean = false,
    val left: Int = DAILY_ANSWERS,
)

/** Fair share per phone: every student uses the same free daily allowance. */
const val DAILY_ANSWERS = 15

/**
 * The study assistant. The AI runs behind the website's /api/assistant, which also keeps its key. Without it
 * (allowance used up, offline) students still get matching official facts and guides from the phone.
 * The chat lives in memory only, so CVs never reach the phone's storage.
 */
class AssistantRepository(context: Context, private val files: DataFiles, private val programs: ProgramRepository, private val scope: CoroutineScope) {
    private val prefs = context.applicationContext.getSharedPreferences("assistant", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(AssistantState())
    val state: StateFlow<AssistantState> = _state
    private var nextId = 0

    /** Asks the website whether the AI is available. Called when the page opens and before a question if that failed. */
    suspend fun refreshStatus() {
        val service = withContext(Dispatchers.IO) {
            runCatching { JSONObject(Http.getText(UpdateConfig.ASSISTANT_URL, noCache = true)).let { if (it.optBoolean("ready")) it.optString("service") else null } }.getOrNull()
        }
        _state.update { it.copy(service = service, checked = true, left = DAILY_ANSWERS - usedToday()) }
    }

    fun clear() = _state.update { if (it.busy) it else it.copy(turns = emptyList()) }

    /** Runs in the app's scope, so an answer still arrives when the student looks at another page meanwhile. */
    fun ask(mode: AssistantMode, question: String, doc: String) {
        if (_state.value.busy) return
        val (cleanQuestion, removed1) = AssistantSearch.redact(question.trim())
        val (cleanDoc, removed2) = AssistantSearch.redact(if (mode.needsDoc) doc.trim() else "")
        val removed = (removed1.keys + removed2.keys).associateWith { (removed1[it] ?: 0) + (removed2[it] ?: 0) }
        val history = _state.value.turns.filter { !it.reply?.advice.isNullOrEmpty() }.takeLast(AssistantSearch.MAX_TURNS)
        val turn = AssistantTurn(
            id = nextId++, mode = mode, question = cleanQuestion,
            docWords = cleanDoc.split(Regex("\\s+")).count { it.isNotEmpty() },
            removed = AssistantSearch.describe(removed),
        )
        _state.update { it.copy(turns = it.turns + turn, busy = true) }
        scope.launch {
            // Redaction can lengthen the text a little, so trim to what the server accepts.
            val body = JSONObject()
                .put("mode", mode.id)
                .put("question", cleanQuestion.take(AssistantSearch.MAX_QUESTION))
                .put("doc", cleanDoc.take(AssistantSearch.MAX_DOC))
                .put("history", JSONArray(history.map { t ->
                    JSONObject().put("question", t.question.ifEmpty { t.mode.label }).put("answer", t.reply!!.advice.take(AssistantSearch.MAX_TURN_TEXT))
                }))
            val query = "$cleanQuestion ${if (mode == AssistantMode.Rejection) cleanDoc.take(1500) else ""}"
            var reply = runCatching { answer(mode, query, body) }.getOrElse { AssistantReply(notice = UNAVAILABLE) }
            if (mode == AssistantMode.Programs) {
                // Reversed so that equally good matches favour the DAAD programmes: the starter list comes first in the file.
                val found = withContext(Dispatchers.Default) { AssistantSearch.findPrograms(programs.all().asReversed(), cleanQuestion, 12) }
                reply = reply.copy(more = found.filterNot { it in reply.programs }.take(8))
            }
            _state.update { s -> s.copy(busy = false, left = DAILY_ANSWERS - usedToday(), turns = s.turns.map { if (it.id == turn.id) it.copy(reply = reply) else it }) }
        }
    }

    private suspend fun answer(mode: AssistantMode, query: String, body: JSONObject): AssistantReply {
        if (_state.value.service == null) refreshStatus()
        if (_state.value.service == null) return fallback(mode, query, OFF)
        if (usedToday() >= DAILY_ANSWERS) return fallback(mode, query, FAIR)
        val (code, text) = try {
            // The server accepts questions only from BD2Germany's own pages; the app speaks for the same site.
            withContext(Dispatchers.IO) { Http.postJson(UpdateConfig.ASSISTANT_URL, body.toString(), UpdateConfig.WEBSITE, READ_TIMEOUT_MS) }
        } catch (e: IOException) {
            return fallback(mode, query, UNAVAILABLE)
        }
        val out = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        if (code != 200) {
            return fallback(mode, query, if (code == 429) BUSY else when (out.optString("error")) { "off" -> OFF; "limit" -> LIMIT; else -> UNAVAILABLE })
        }
        prefs.edit().putString(KEY_DAY, LocalDate.now().toString()).putInt(KEY_USED, usedToday() + 1).apply()
        val facts = facts().associateBy { it.id }
        val all = programs.all().associateBy { it.id }
        return AssistantReply(
            facts = out.optJSONArray("facts").texts().mapNotNull { facts[it] },
            advice = out.optString("advice"),
            service = out.optString("service"),
            unmatched = out.optJSONArray("unmatched").texts(),
            programs = out.optJSONArray("programs").texts().mapNotNull { all[it] },
        )
    }

    private suspend fun fallback(mode: AssistantMode, query: String, notice: String): AssistantReply {
        val facts = facts()
        return withContext(Dispatchers.Default) {
            AssistantReply(notice, facts = AssistantSearch.findFacts(facts, mode, query, 5), guides = AssistantSearch.findGuideSteps(GuideContent.guides, query, 4))
        }
    }

    private suspend fun facts(): List<OfficialFact> = withContext(Dispatchers.IO) { files.load(FILE) { parse(it) } }

    private fun usedToday(): Int = if (prefs.getString(KEY_DAY, null) == LocalDate.now().toString()) prefs.getInt(KEY_USED, 0) else 0

    private fun JSONArray?.texts(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }

    companion object {
        const val FILE = "official-facts.json"
        private const val KEY_DAY = "day"
        private const val KEY_USED = "used"

        /** The server itself gives up after about 25 seconds per service. */
        private const val READ_TIMEOUT_MS = 60_000

        private const val HAVE = "Here is what we already have on this topic."
        private const val OFF = "The AI is not available right now. $HAVE"
        private const val LIMIT = "Today's free AI answers are used up. They come back tomorrow. $HAVE"
        private const val FAIR = "You have used today's $DAILY_ANSWERS AI answers, so that other students get some too. $HAVE"
        private const val BUSY = "Too many questions in one minute. Wait a moment and ask again. $HAVE"
        private const val UNAVAILABLE = "The AI did not answer. Try again in a few minutes. $HAVE"

        fun parse(json: String): List<OfficialFact> = JSONObject(json).getJSONArray("facts").let { a ->
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                OfficialFact(o.getString("id"), o.getString("title"), o.getString("text"), o.getString("publisher"), o.getString("url"), o.getString("checked"), o.optString("keywords"))
            }
        }
    }
}
