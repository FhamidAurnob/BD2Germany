package com.bd2germany.app.update

/** Compares version names like "0.4.0" (a leading "v", as in GitHub tags, is ignored). */
object Versions {
    /** True if [candidate] (like "v0.4.0") is a higher version than [current] (like "0.3.0"). */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').split('.').map { p -> p.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * The version in a GitHub release page address, such as
     * https://github.com/owner/repo/releases/tag/v0.5.0 → "0.5.0"; null if it isn't one.
     */
    fun fromReleaseUrl(url: String): String? {
        val tag = url.substringBefore('?').substringBefore('#').trimEnd('/')
            .substringAfter("/releases/tag/", missingDelimiterValue = "")
        if (tag.isBlank()) return null
        return java.net.URLDecoder.decode(tag, "UTF-8").trim().removePrefix("v").removePrefix("V").ifBlank { null }
    }
}
