package com.bd2germany.app.domain

import kotlin.math.floor

/**
 * Converts a foreign grade to the German scale with the "modified Bavarian formula",
 * the method uni-assist and most German universities use:
 *
 *   German grade = 1 + 3 × (Nmax − Nd) / (Nmax − Nmin)
 *
 * Nmax = best possible grade, Nmin = lowest passing grade, Nd = your grade.
 * 1.0 is the best German grade and 4.0 the lowest pass.
 */
object GradeConverter {

    sealed interface Result {
        data class Ok(val exact: Double, val truncated: Double, val band: Band) : Result
        data class Invalid(val reason: String) : Result
    }

    enum class Band(val german: String, val english: String) {
        VeryGood("sehr gut", "Very good"),
        Good("gut", "Good"),
        Satisfactory("befriedigend", "Satisfactory"),
        Sufficient("ausreichend", "Sufficient"),
    }

    fun convert(yourGrade: Double?, maxGrade: Double?, minPassing: Double?): Result {
        if (yourGrade == null || maxGrade == null || minPassing == null) return Result.Invalid("Enter all three values")
        if (maxGrade <= minPassing) return Result.Invalid("Best grade must be higher than the passing grade")
        if (yourGrade > maxGrade) return Result.Invalid("Your grade can't be above the best grade")
        if (yourGrade < minPassing) return Result.Invalid("Your grade is below the passing grade")
        val exact = (1 + 3 * (maxGrade - yourGrade) / (maxGrade - minPassing)).coerceIn(1.0, 4.0)
        // uni-assist cuts the result after the first decimal (2.37 -> 2.3); tiny epsilon avoids 2.2999 float issues
        val truncated = floor(exact * 10 + 1e-9) / 10
        return Result.Ok(exact, truncated, bandFor(truncated))
    }

    fun bandFor(grade: Double): Band = when {
        grade <= 1.5 -> Band.VeryGood
        grade <= 2.5 -> Band.Good
        grade <= 3.5 -> Band.Satisfactory
        else -> Band.Sufficient
    }
}
