package com.bd2germany.app.domain

/**
 * German universities count a Bangladeshi bachelor's as 180 ECTS, however many
 * years it took (a 4-year degree is still 180, not 240). Credits are converted by
 * spreading the degree's total credits over those 180 ECTS:
 * 160 credits -> 180 ECTS, so 1 credit = 1.125 ECTS.
 */
object EctsCalculator {

    const val BACHELOR_ECTS = 180.0

    data class Category(val id: Long, val name: String, val requiredEcts: Double)
    data class Course(val id: Long, val name: String, val credits: Double, val categoryId: Long?)
    data class CategoryMatch(val category: Category, val matchedEcts: Double) {
        val isMet: Boolean get() = matchedEcts + 1e-9 >= category.requiredEcts
        val progress: Float get() = if (category.requiredEcts <= 0) 1f else (matchedEcts / category.requiredEcts).toFloat().coerceIn(0f, 1f)
    }

    fun factor(totalCredits: Double?): Double? {
        if (totalCredits == null || totalCredits <= 0) return null
        return BACHELOR_ECTS / totalCredits
    }

    fun match(categories: List<Category>, courses: List<Course>, factor: Double): List<CategoryMatch> =
        categories.map { cat ->
            CategoryMatch(cat, courses.filter { it.categoryId == cat.id }.sumOf { it.credits * factor })
        }

    /** Share of the required ECTS that is covered, counting each category only up to its requirement. */
    fun overallPercent(matches: List<CategoryMatch>): Int {
        val required = matches.sumOf { it.category.requiredEcts }
        if (required <= 0) return 0
        val covered = matches.sumOf { minOf(it.matchedEcts, it.category.requiredEcts) }
        return (covered / required * 100).toInt()
    }
}
