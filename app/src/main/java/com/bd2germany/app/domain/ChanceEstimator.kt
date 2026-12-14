package com.bd2germany.app.domain

/**
 * A simple, transparent rule-based estimate. It is NOT a prediction from real
 * admission data: it compares the student's profile with each program's rough
 * competitive grade, language requirement and subject fit.
 */
object ChanceEstimator {

    data class Profile(
        val germanGrade: Double,
        val ielts: Double?,
        val ectsMatchPercent: Int,
        val workYears: Int,
        val hasGre: Boolean,
        val hasPublication: Boolean,
    )

    enum class Level(val label: String) {
        NotEligible("Not eligible yet"),
        Unlikely("Unlikely"),
        Ambitious("Ambitious"),
        GoodMatch("Good match"),
        Strong("Strong chance"),
    }

    data class Estimate(val score: Double, val level: Level, val reasons: List<String>)

    fun estimate(
        profile: Profile,
        competitiveGrade: Double?,
        ieltsMin: Double?,
        germanLevel: String? = null,
    ): Estimate {
        val reasons = mutableListOf<String>()
        if (germanLevel != null) reasons += "Taught in German: you need $germanLevel"

        if (ieltsMin != null && (profile.ielts == null || profile.ielts < ieltsMin)) {
            reasons += "Needs IELTS $ieltsMin (yours: ${profile.ielts ?: "none"})"
            return Estimate(0.0, Level.NotEligible, reasons)
        }

        val gradeScore = if (competitiveGrade == null) {
            0.6
        } else {
            val diff = competitiveGrade - profile.germanGrade // positive means better than typical
            when {
                diff >= 0.3 -> reasons += "Your grade is clearly better than typical admits"
                diff >= 0 -> reasons += "Your grade meets the typical level"
                diff > -0.3 -> reasons += "Your grade is slightly below the typical level"
                else -> reasons += "Your grade is well below the typical level"
            }
            (0.6 + diff * 0.5).coerceIn(0.0, 1.0)
        }

        val ectsScore = profile.ectsMatchPercent.coerceIn(0, 100) / 100.0
        if (profile.ectsMatchPercent < 70) reasons += "Subject match is low: check required ECTS"

        var score = 0.55 * gradeScore + 0.30 * ectsScore + 0.15 * 0.6
        score += minOf(profile.workYears, 3) * 0.03
        if (profile.hasGre) score += 0.04
        if (profile.hasPublication) score += 0.03
        if (ieltsMin != null && profile.ielts != null && profile.ielts >= ieltsMin + 1.0) score += 0.02
        if (profile.ectsMatchPercent < 50) score = minOf(score, 0.35)
        score = score.coerceIn(0.0, 1.0)

        val level = when {
            score >= 0.72 -> Level.Strong
            score >= 0.58 -> Level.GoodMatch
            score >= 0.42 -> Level.Ambitious
            else -> Level.Unlikely
        }
        return Estimate(score, level, reasons)
    }
}
