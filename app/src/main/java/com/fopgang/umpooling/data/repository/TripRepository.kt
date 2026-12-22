package com.fopgang.umpooling.data.repository

import com.fopgang.umpooling.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Trip lifecycle. Each call is a database function that checks who is calling,
 * so the app cannot skip a step (see supabase/migrations/20261115000007_trip_lifecycle.sql).
 */
class TripRepository {

    /** Driver starts the trip for an offer. Returns the new trip id. */
    suspend fun startTrip(tripOfferId: String): Result<String> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc(
            "start_trip",
            buildJsonObject { put("p_trip_offer_id", tripOfferId) }
        ).decodeAs<String>()
    }

    /** A passenger confirms the trip ended. */
    suspend fun confirmTripEnd(tripId: String): Result<Unit> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc(
            "confirm_trip_end",
            buildJsonObject { put("p_trip_id", tripId) }
        )
        Unit
    }

    /**
     * Driver confirms the trip ended (B-37). Returns the passenger count once the trip is finished,
     * or 0 while picked-up passengers still have to confirm (calling again 10 minutes later finishes it).
     */
    suspend fun completeTrip(tripId: String): Result<Int> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc(
            "complete_trip",
            buildJsonObject { put("p_trip_id", tripId) }
        ).decodeAs<Int>()
    }

    /** Driver leaves for the pickup points (B-35). */
    suspend fun driverOnTheWay(tripOfferId: String): Result<Unit> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("driver_on_the_way", buildJsonObject { put("p_trip_offer_id", tripOfferId) })
        Unit
    }

    /** Driver is at one passenger's pickup point (B-34). */
    suspend fun driverArrived(bookingId: String): Result<Unit> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("driver_arrived", buildJsonObject { put("p_booking_id", bookingId) })
        Unit
    }

    /** Driver enters the passenger's start code; the server checks it (B-36). */
    suspend fun confirmPickup(bookingId: String, code: String): Result<Unit> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("confirm_pickup", buildJsonObject {
            put("p_booking_id", bookingId); put("p_code", code.trim())
        })
        Unit
    }

    /** The signed-in passenger's start code, shown on the ticket (B-36). */
    suspend fun myStartCode(): Result<String> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("my_start_code").decodeAs<String>()
    }

    /** Driver cancels a trip that is in progress. */
    suspend fun cancelTrip(tripId: String): Result<Unit> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc(
            "cancel_trip",
            buildJsonObject { put("p_trip_id", tripId) }
        )
        Unit
    }
}
