package com.fopgang.umpooling.notifications

import com.fopgang.umpooling.SupabaseClientProvider
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** One row of the server inbox (public.notifications, migration 23). */
@Serializable
data class InboxRow(
    @SerialName("notification_id") val id: String,
    val kind: String,
    val title: String,
    val body: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at") val createdAt: String,
    @SerialName("read_at") val readAt: String? = null,
) {
    /** Payload values as text, e.g. booking_id, name, origin_zone. */
    fun values(): Map<String, String> = payload.mapNotNull { (key, value) ->
        (value as? JsonPrimitive)?.takeUnless { it.content == "null" }?.let { key to it.content }
    }.toMap()
}

/**
 * B-47: one Realtime listener for the signed-in user's inbox while the app is open. New rows
 * drive in-app alerts ([inserts]) and refresh the Notifications tab ([changes]).
 */
object InboxLive {
    val inserts = MutableSharedFlow<InboxRow>(extraBufferCapacity = 16)
    val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val json = Json { ignoreUnknownKeys = true }

    /** Listens until cancelled, reconnecting after failures. */
    suspend fun listen(owner: String) {
        while (true) {
            try {
                subscribe(owner)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Reconnect below; the Notifications tab also reloads when opened.
            }
            delay(5_000)
        }
    }

    private suspend fun subscribe(owner: String): Unit = coroutineScope {
        val client = SupabaseClientProvider.client
        val channel = client.channel("inbox:$owner:${UUID.randomUUID()}")
        try {
            val inserted = channel.postgresChangeFlow<PostgresAction.Insert>("public") {
                table = "notifications"
                filter("user_id", FilterOperator.EQ, owner)
            }
            launch {
                inserted.collect { action ->
                    runCatching { json.decodeFromJsonElement(InboxRow.serializer(), action.record) }
                        .onSuccess { inserts.emit(it) }
                    changes.emit(Unit)
                }
            }
            // Rows added while disconnected are not replayed: reload once connected.
            launch { channel.status.filter { it == RealtimeChannel.Status.SUBSCRIBED }.collect { changes.emit(Unit) } }
            channel.subscribe(blockUntilSubscribed = true)
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { client.realtime.removeChannel(channel) }
        }
    }
}
