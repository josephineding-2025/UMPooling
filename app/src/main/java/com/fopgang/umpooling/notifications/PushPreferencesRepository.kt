package com.fopgang.umpooling.notifications

import com.fopgang.umpooling.SupabaseClientProvider
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val client get() = SupabaseClientProvider.client

internal class PushPreferencesRepository(private val owner: String) {
    suspend fun sync(preferences: NotificationPreferences, save: Boolean): NotificationPreferences {
        check(client.auth.currentUserOrNull()?.id == owner)
        val row = client.postgrest.rpc("sync_push_preferences", buildJsonObject {
            put("p_push_enabled", preferences.push)
            put("p_ride_requests", preferences.requests)
            put("p_booking_updates", preferences.confirmations)
            put("p_chat_messages", preferences.chat)
            put("p_quiet_hours", preferences.quiet)
            put("p_save", save)
            put("p_ride_suggestions", preferences.suggestions)
        }).decodeList<PushPreferencesRow>().single()

        check(row.userId == owner && client.auth.currentUserOrNull()?.id == owner)
        return preferences.copy(
            push = row.push,
            requests = row.requests,
            confirmations = row.confirmations,
            chat = row.chat,
            quiet = row.quiet,
            suggestions = row.suggestions,
        )
    }
}

@Serializable
private data class PushPreferencesRow(
    @SerialName("user_id") val userId: String,
    @SerialName("push_enabled") val push: Boolean,
    @SerialName("ride_requests") val requests: Boolean,
    @SerialName("booking_updates") val confirmations: Boolean,
    @SerialName("chat_messages") val chat: Boolean,
    @SerialName("quiet_hours") val quiet: Boolean,
    @SerialName("ride_suggestions") val suggestions: Boolean = true,
)
