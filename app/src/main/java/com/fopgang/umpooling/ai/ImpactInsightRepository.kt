package com.fopgang.umpooling.ai

import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.repository.suspendRunCatching
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.Clock

/**
 * FR5.3: an AI-written insight from the impact-insights Edge Function. [source] is "ai" when
 * Gemini wrote it and every number in it matched the data, or "rules" when the fixed-sentence fallback did.
 */
@Serializable
data class ImpactInsight(
    val source: String,
    val model: String? = null,
    val headline: String,
    val body: String,
    val points: List<String> = emptyList(),
    val action: String,
    /** A matching open ride on one of the commuter's saved routes, suggested in the action (FR5.2). */
    @kotlinx.serialization.SerialName("trip_offer_id") val tripOfferId: String? = null,
)

class ImpactInsightRepository {
    private val json = Json { ignoreUnknownKeys = true }

    /** The signed-in commuter's own week (FR5.2). [lang] is "en" or "ms". */
    suspend fun personal(lang: String): Result<ImpactInsight> = call(buildJsonObject {
        put("kind", "personal"); put("lang", lang)
    })

    /** This week's faculty and college trends, from the leaderboards every commuter sees (FR5.3b). */
    suspend fun community(lang: String): Result<ImpactInsight> = call(buildJsonObject {
        put("kind", "community"); put("lang", lang)
    })

    /** The anonymised campus briefing for one week (FR5.3, staff analysts only). */
    suspend fun campus(weekStart: LocalDate): Result<ImpactInsight> = call(buildJsonObject {
        put("kind", "campus"); put("week_start", weekStart.toString())
    })

    private suspend fun call(body: kotlinx.serialization.json.JsonObject): Result<ImpactInsight> = suspendRunCatching {
        val auth = SupabaseClientProvider.client.auth
        // Right after a cold start the saved session may still be loading or expired; the function then
        // sees no user and answers "Sign in first". Wait for it, refresh a stale token, retry once.
        auth.awaitInitialization()
        val session = auth.currentSessionOrNull()
        if (session != null && session.expiresAt < Clock.System.now() + 60.seconds) auth.refreshCurrentSession()
        suspend fun invoke() = json.decodeFromString<ImpactInsight>(
            SupabaseClientProvider.client.functions.invoke(function = "impact-insights", body = body).bodyAsText()
        )
        try {
            invoke()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (first: Exception) {
            if (auth.currentSessionOrNull() == null) throw first
            auth.refreshCurrentSession()
            invoke()
        }
    }
}
