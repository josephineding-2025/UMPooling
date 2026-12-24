package com.fopgang.umpooling.notifications

import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.coordination.CoordinationRepository
import com.fopgang.umpooling.data.repository.suspendRunCatching
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

private val destinationKeys = setOf("notification_id", "booking_id", "trip_id", "trip_offer_id", "message_id", "alert_id", "request_id")
internal fun notificationIdentity(payload: Map<String, String>): String =
    payload.filterKeys { it in destinationKeys }.toSortedMap().entries.joinToString("|") { "${it.key}=${it.value}" }

data class InboxSnapshot(val entries: List<Map<String, String>> = emptyList(), val read: Set<String> = emptySet())

interface NotificationGateway {
    fun observe(): Flow<InboxSnapshot>
    suspend fun record(payload: Map<String, String>): Result<Unit>
    suspend fun markRead(ids: Set<String>): Result<Unit>
    suspend fun resolve(payload: Map<String, String>): Result<String>
}

/** Inbox row as the screen reads it: payload values plus kind, texts and arrival time. */
internal fun InboxRow.entry(): Map<String, String> = values() + mapOf(
    "notification_id" to id, "kind" to kind, "_title" to title, "_body" to body,
    "_received_at" to (runCatching { OffsetDateTime.parse(createdAt).toInstant().toEpochMilli() }.getOrNull()?.toString() ?: ""),
)

/**
 * B-47: the server inbox (public.notifications), the same on every device. Reloads on open,
 * when [InboxLive] sees a change, and after marking rows read. Opening checks access again.
 */
class NotificationRepository(private val owner: String) : NotificationGateway {
    private val client get() = SupabaseClientProvider.client
    private val coordination = CoordinationRepository(owner)

    private suspend fun load(): InboxSnapshot {
        coordination.checkOwner()
        val rows = client.postgrest["notifications"].select {
            filter { eq("user_id", owner) }
            order("created_at", Order.DESCENDING)
            limit(100)
        }.decodeList<InboxRow>()
        val entries = rows.map { it.entry() }
        return InboxSnapshot(entries, rows.zip(entries).filter { it.first.readAt != null }.map { notificationIdentity(it.second) }.toSet())
    }

    override fun observe(): Flow<InboxSnapshot> = channelFlow {
        InboxLive.changes.onStart { emit(Unit) }.collectLatest { send(load()) }
    }

    /** The server already holds every row; a push needs no local copy. */
    override suspend fun record(payload: Map<String, String>): Result<Unit> = Result.success(Unit)

    override suspend fun markRead(ids: Set<String>): Result<Unit> = suspendRunCatching {
        coordination.checkOwner()
        val rowIds = ids.mapNotNull { identity ->
            identity.split('|').firstOrNull { it.startsWith("notification_id=") }?.substringAfter('=')
        }
        if (rowIds.isEmpty()) return@suspendRunCatching
        client.postgrest.rpc("mark_notifications_read", buildJsonObject {
            put("p_ids", JsonArray(rowIds.map { JsonPrimitive(it) }))
        })
        InboxLive.changes.tryEmit(Unit)
        Unit
    }

    override suspend fun resolve(payload: Map<String, String>): Result<String> {
        // A weekly CO2 summary opens the dashboard, or the suggested ride when it carries one (FR5.2).
        if (payload["kind"] == "weekly_summary" && payload["trip_offer_id"] == null) return Result.success("dashboard")
        // Reading the linked row first proves the user may still open it (RLS).
        val checked = coordination.resolveNotification(payload.filterKeys { it in destinationKeys && it != "notification_id" })
        return checked.map { fallback -> inboxRoute(payload) ?: fallback }
    }
}

/** Where an inbox row opens, by kind: the driver's ride, the passenger's ticket, the trip or its CO2 summary. */
internal fun inboxRoute(entry: Map<String, String>): String? {
    val offer = entry["trip_offer_id"]
    val booking = entry["booking_id"]
    val trip = entry["trip_id"]
    return when (entry["kind"]) {
        "booking_requested", "ride_offer_accepted", "price_accepted", "price_declined", "booking_cancelled", "ride_offer_declined" ->
            offer?.let { "driver_offer/$it" }
        "booking_accepted", "booking_declined", "price_proposed", "ride_cancelled", "driver_on_the_way", "driver_arrived" ->
            booking?.let { "confirmed_ticket/$it" }
        "trip_started", "trip_end_requested", "trip_cancelled", "passenger_confirmed_end" -> trip?.let { "trip/$it" }
        "trip_completed" -> trip?.let { "trip_impact/$it" }
        "ride_offered" -> "my_trips"
        "ride_posted" -> offer?.let { com.fopgang.umpooling.booking.BookingRoute.OfferDetails(it).encode() }
        "ride_request_nearby" -> "ride_requests"
        "weekly_summary" -> offer?.let { com.fopgang.umpooling.booking.BookingRoute.OfferDetails(it).encode() } ?: "dashboard"
        else -> null
    }
}
