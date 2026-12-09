
package com.fopgang.umpooling.safety

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingDraftTest {

    @Test
    fun validRatingPasses() {
        val draft = RatingDraft(
            stars = 5,
            tags = listOf("Punctual", "Friendly"),
            comment = "Good experience"
        )

        assertTrue(draft.validate())
    }

    @Test
    fun invalidStarCountFails() {
        val draft = RatingDraft(
            stars = 6,
            tags = emptyList(),
            comment = ""
        )

        assertFalse(draft.validate())
    }

    @Test
    fun excessiveCommentLengthFails() {
        val draft = RatingDraft(
            stars = 4,
            tags = emptyList(),
            comment = "a".repeat(1001)
        )

        assertFalse(draft.validate())
    }

    @Test
    fun excessiveTagsFail() {
        val draft = RatingDraft(
            stars = 4,
            tags = List(7) { "Tag $it" },
            comment = ""
        )

        assertFalse(draft.validate())
    }
}
