
package com.fopgang.umpooling.data.repository

import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.safety.RatingDraft
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Submits a rating through an authenticated, server-validated RPC.
 *
 * The function is defined in supabase/migrations/20261210000015_submit_trip_rating.sql:
 * public.submit_trip_rating(
 *   p_trip_id uuid,
 *   p_reviewee_id uuid,
 *   p_rate integer,
 *   p_comment text
 * )
 *
 * No direct INSERT into ratings or UPDATE to users.trust_rating.
 */
class RatingsRepository {

    suspend fun submit(
        tripId: String,
        revieweeId: String,
        draft: RatingDraft
    ): Result<Unit> = suspendRunCatching {
        val client = SupabaseClientProvider.client

        val reviewerId = client.auth.currentUserOrNull()?.id
            ?: error("Sign in before submitting a rating.")

        require(UUID.fromString(tripId).toString() == tripId.lowercase()) {
            "Invalid trip ID."
        }

        require(
            UUID.fromString(revieweeId).toString() ==
                revieweeId.lowercase()
        ) {
            "Invalid review recipient."
        }

        require(reviewerId != revieweeId) {
            "You cannot rate yourself."
        }

        require(draft.validate()) {
            "Invalid rating."
        }

        // Existing ratings schema has no separate tags column.
        // Preserve selected tags in the comment until the team
        // approves a dedicated structured-tags field.
        val tagLine = if (draft.tags.isEmpty()) {
            ""
        } else {
            "Tags: ${draft.tags.joinToString(", ")}"
        }

        val storedComment = listOf(
            tagLine,
            draft.comment.trim()
        ).filter { it.isNotBlank() }
            .joinToString("\n")

        require(storedComment.length <= RatingDraft.MAX_COMMENT_LENGTH) {
            "Review exceeds the storage limit."
        }

        client.postgrest.rpc(
            "submit_trip_rating",
            buildJsonObject {
                put("p_trip_id", tripId)
                put("p_reviewee_id", revieweeId)
                put("p_rate", draft.stars)
                put("p_comment", storedComment)
            }
        )

        Unit
    }
}
