package com.bd2germany.app.domain

import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Germany budget in euros and taka. Amounts, fees and the exchange rate come from costs.json;
 * the student can change any of them. Same rules as the website's docs/js/costs.js.
 */
object CostCalculator {
    data class Group(val id: String, val title: String, val icon: String)

    data class Item(
        val id: String,
        val group: String,
        val title: String,
        /** True when the amount comes from the authority or provider that charges it. */
        val official: Boolean,
        val on: Boolean,
        /** Money that comes back to the student (blocked account, rent deposit). */
        val yours: Boolean,
        val inTaka: Boolean,
        val amount: Double,
        /** The amount follows the rent of the chosen city. */
        val followsRent: Boolean,
        val count: Int,
        val countLabel: String?,
        /** The first unit has its own price (uni-assist). */
        val first: Double?,
        /** A one-off fee on top (blocked account set-up). */
        val base: Double?,
        val note: String,
        val source: String?,
        val url: String?,
        val checked: String?,
    )

    data class Config(
        val updated: String,
        val note: String,
        val bdtPerEur: Double,
        val rateSource: String,
        val rateUrl: String,
        val averageRent: Double,
        val rentSource: String,
        val groups: List<Group>,
        val items: List<Item>,
    )

    /** What the student changed on one line, as typed; null keeps the suggested value. */
    data class Change(val on: Boolean? = null, val amount: String? = null, val count: String? = null)

    data class Plan(val rate: String? = null, val city: String? = null, val changes: Map<String, Change> = emptyMap())

    data class Line(val item: Item, val amount: Double, val count: Int, val on: Boolean, val total: Double, val eur: Double)

    data class Monthly(val income: Double, val rent: Double, val insurance: Double) {
        val left: Double get() = income - rent - insurance
    }

    data class Summary(
        val rate: Double,
        val lines: List<Line>,
        val groupEur: Map<String, Double>,
        val eur: Double,
        val yoursEur: Double,
        /** Null when the student doesn't use a blocked account. */
        val monthly: Monthly?,
    ) {
        val spentEur: Double get() = eur - yoursEur
        fun bdt(eur: Double): Double = eur * rate
    }

    /** An empty or broken number field counts as 0, never negative. */
    private fun positive(text: String?): Double =
        text?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: 0.0

    fun summary(config: Config, plan: Plan = Plan(), cityRent: Double? = null): Summary {
        val rate = positive(plan.rate).takeIf { it > 0 } ?: config.bdtPerEur
        val rent = cityRent ?: config.averageRent
        val lines = config.items.map { item ->
            val change = plan.changes[item.id] ?: Change()
            val amount = if (change.amount != null) positive(change.amount) else if (item.followsRent) rent else item.amount
            val count = if (change.count != null) floor(positive(change.count)).toInt() else item.count
            val total = when {
                count < 1 -> 0.0
                item.first != null -> item.first + amount * (count - 1) + (item.base ?: 0.0)
                else -> amount * count + (item.base ?: 0.0)
            }
            Line(item, amount, count, change.on ?: item.on, total, if (item.inTaka) total / rate else total)
        }
        val active = lines.filter { it.on }
        val blocked = active.firstOrNull { it.item.id == "blocked" }
        return Summary(
            rate = rate,
            lines = lines,
            groupEur = config.groups.associate { g -> g.id to active.filter { it.item.group == g.id }.sumOf { it.eur } },
            eur = active.sumOf { it.eur },
            yoursEur = active.filter { it.item.yours }.sumOf { it.eur },
            monthly = blocked?.let { Monthly(it.amount, rent, lines.firstOrNull { l -> l.item.id == "insurance_public" }?.amount ?: 0.0) },
        )
    }

    fun formatEur(v: Double): String = "€" + String.format(java.util.Locale.US, "%,d", v.roundToLong())

    /** Taka with lakh grouping: ৳18,45,000. */
    fun formatBdt(v: Double): String {
        val digits = v.roundToLong().toString()
        if (digits.length <= 3) return "৳$digits"
        val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "৳$head,${digits.takeLast(3)}"
    }

    /** 30.0 as "30", 148.86 as "148.86". */
    fun plain(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
}
