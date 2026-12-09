
package com.fopgang.umpooling.safety

/**
 * User-entered rating information before submission.
 *
 * Trip eligibility, reviewer identity and duplicate-rating
 * prevention must be enforced by the backend.
 */
 
data class RatingDraft(
    val stars: Int,
    val tags: List<String>,
    val comment: String
) {
    fun validate(): Boolean =
        stars in 1..5 &&
        comment.length <= MAX_COMMENT_LENGTH &&
        tags.size <= MAX_TAGS &&
        tags.all { it.isNotBlank() }

    companion object {
        const val MAX_COMMENT_LENGTH = 1000
        const val MAX_TAGS = 6
    }
}
