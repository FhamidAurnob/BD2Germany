package com.bd2germany.app.data.costs

import android.content.Context
import com.bd2germany.app.data.remote.DataFiles
import com.bd2germany.app.domain.CostCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Fees, exchange rate and sources from costs.json (bundled or downloaded), plus the student's own plan. */
class CostRepository(context: Context, private val dataFiles: DataFiles) {
    private val prefs = context.applicationContext.getSharedPreferences("cost_plan", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var cache: CostCalculator.Config? = null

    suspend fun config(): CostCalculator.Config = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) { dataFiles.load(FILE) { parse(it) } }.also { cache = it }
    }

    suspend fun invalidate() = mutex.withLock { cache = null }

    fun loadPlan(): CostCalculator.Plan =
        prefs.getString(KEY_PLAN, null)?.let { text -> runCatching { parsePlan(text) }.getOrNull() } ?: CostCalculator.Plan()

    fun savePlan(plan: CostCalculator.Plan) = prefs.edit().putString(KEY_PLAN, planJson(plan)).apply()

    companion object {
        const val FILE = "costs.json"
        private const val KEY_PLAN = "plan"

        private fun JSONObject.text(key: String): String? = if (has(key)) getString(key) else null
        private fun JSONObject.number(key: String): Double? = if (has(key)) getDouble(key) else null

        /** Parses costs.json; throws if the file is broken. */
        fun parse(text: String): CostCalculator.Config {
            val root = JSONObject(text)
            val rate = root.getJSONObject("rate")
            val rent = root.getJSONObject("rent")
            val groups = root.getJSONArray("groups")
            val items = root.getJSONArray("items")
            return CostCalculator.Config(
                updated = root.getString("updated"),
                note = root.getString("note"),
                bdtPerEur = rate.getDouble("bdtPerEur").also { require(it > 0) { "bdtPerEur must be above 0" } },
                rateSource = rate.getString("source"),
                rateUrl = rate.getString("url"),
                averageRent = rent.getDouble("average"),
                rentSource = rent.getString("source"),
                groups = List(groups.length()) { i ->
                    val g = groups.getJSONObject(i)
                    CostCalculator.Group(g.getString("id"), g.getString("title"), g.getString("icon"))
                },
                items = List(items.length()) { i ->
                    val o = items.getJSONObject(i)
                    CostCalculator.Item(
                        id = o.getString("id"),
                        group = o.getString("group"),
                        title = o.getString("title"),
                        official = o.getString("kind") == "official",
                        on = o.getBoolean("on"),
                        yours = o.optBoolean("yours"),
                        inTaka = o.getString("currency") == "BDT",
                        amount = o.getDouble("amount"),
                        followsRent = o.text("amountFrom") == "rent",
                        count = o.getInt("count"),
                        countLabel = o.text("countLabel"),
                        first = o.number("first"),
                        base = o.number("base"),
                        note = o.getString("note"),
                        source = o.text("source"),
                        url = o.text("url"),
                        checked = o.text("checked"),
                    )
                },
            )
        }

        fun planJson(plan: CostCalculator.Plan): String {
            val changes = JSONObject()
            plan.changes.forEach { (id, c) ->
                // JSONObject.put drops the key when the value is null
                changes.put(id, JSONObject().put("on", c.on).put("amount", c.amount).put("count", c.count))
            }
            return JSONObject().put("rate", plan.rate).put("city", plan.city).put("items", changes).toString()
        }

        fun parsePlan(text: String): CostCalculator.Plan {
            val root = JSONObject(text)
            val changes = root.getJSONObject("items")
            return CostCalculator.Plan(
                rate = root.text("rate"),
                city = root.text("city"),
                changes = changes.keys().asSequence().associateWith { id ->
                    val c = changes.getJSONObject(id)
                    CostCalculator.Change(if (c.has("on")) c.getBoolean("on") else null, c.text("amount"), c.text("count"))
                },
            )
        }
    }
}
