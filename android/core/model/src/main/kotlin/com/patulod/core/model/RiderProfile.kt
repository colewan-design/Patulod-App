package com.patulod.core.model

import java.time.LocalDateTime

/** One customer's rating of a rider. Reviewers stay anonymous. */
data class RiderReview(
    val rating: Int,
    val comment: String?,
    val category: ErrandCategory?,
    val at: LocalDateTime,
)

/**
 * A rider as a customer choosing between offers sees them (plan §5.1, "Open
 * rider profile"): the offer card's summary, how long they have ridden with
 * Patulod, how their stars spread, and what recent customers wrote.
 */
data class RiderProfile(
    val rider: Rider,
    /** When Patulod approved them; null while they aren't approved. */
    val ridingSince: LocalDateTime?,
    /** Stars (5 down to 1) to how many customers gave that many. */
    val breakdown: Map<Int, Int>,
    val reviews: List<RiderReview>,
) {
    /** The share of ratings at [stars], 0 to 1, for drawing the bars. */
    fun share(stars: Int): Float {
        val total = breakdown.values.sum()
        return if (total == 0) 0f else (breakdown[stars] ?: 0).toFloat() / total
    }
}
