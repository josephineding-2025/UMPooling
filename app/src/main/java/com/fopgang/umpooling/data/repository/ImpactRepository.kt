package com.fopgang.umpooling.data.repository

import com.fopgang.umpooling.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class PersonalImpact(
    @SerialName("user_id") val userId: String,
    @SerialName("total_trips") val totalTrips: Int? = null,
    @SerialName("total_distance_km") val distanceKm: Double? = null,
    @SerialName("total_co2_saved_kg") val co2Kg: Double? = null,
    @SerialName("current_tier_level") val tierLevel: Int = 0,
    @SerialName("current_tier_name") val tierName: String = "No Badge",
)
@Serializable
data class StaffImpactCell(
    @SerialName("week_start") val weekStart: String,
    @SerialName("group_type") val groupType: String,
    @SerialName("group_name") val groupName: String,
    @SerialName("active_user_count") val users: Int,
    @SerialName("trip_count") val trips: Int,
    @SerialName("total_distance_km") val distanceKm: Double,
    @SerialName("total_co2_saved_kg") val co2Kg: Double,
)
@Serializable
data class StaffImpactWeek(
    @SerialName("week_start") val weekStart: String,
    @SerialName("active_user_count") val users: Int,
    @SerialName("trip_count") val trips: Int,
    @SerialName("total_distance_km") val distanceKm: Double,
    @SerialName("total_co2_saved_kg") val co2Kg: Double,
)
@Serializable
data class ImpactCredit(
    @SerialName("trip_day") val day: String,
    @SerialName("co2_kg") val co2Kg: Double,
    val credited: Boolean
)

@Serializable
data class CommunityImpactRow(
    @SerialName("group_type") val groupType: String,
    @SerialName("group_name") val groupName: String,
    @SerialName("total_co2_saved_kg") val co2Kg: Double,
)

@Serializable
data class CampusImpactTotals(
    @SerialName("trip_count") val trips: Long,
    @SerialName("total_co2_saved_kg") val co2Kg: Double,
)

/** Both raw-table and view access are independently protected by database RLS. */
class ImpactRepository {
    suspend fun personal(): Result<PersonalImpact?> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest["user_impact_stats"].select().decodeList<PersonalImpact>().singleOrNull()
    }
    suspend fun credits(owner: String, start: LocalDate, end: LocalDate): Result<List<ImpactCredit>> =
        suspendRunCatching {
            SupabaseClientProvider.client.postgrest["trip_impact_credits"]
                .select(Columns.list("trip_day", "co2_kg", "credited")) {
                    filter {
                        eq("user_id", owner)
                        eq("credited", true)
                        gte("trip_day", start.toString())
                        lte("trip_day", end.toString())
                    }
                }.decodeList<ImpactCredit>()
        }

    suspend fun tripCredit(owner: String, tripId: String): Result<ImpactCredit?> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest["trip_impact_credits"]
            .select(Columns.list("trip_day", "co2_kg", "credited")) {
                filter { eq("user_id", owner); eq("trip_id", tripId) }
            }.decodeList<ImpactCredit>().singleOrNull()
    }

    suspend fun community(): Result<List<CommunityImpactRow>> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("community_impact_leaderboards")
            .decodeList<CommunityImpactRow>()
    }

    suspend fun campus(): Result<CampusImpactTotals?> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("campus_impact_summary")
            .decodeList<CampusImpactTotals>().singleOrNull()
    }

    /** Campus totals per week for staff analysts; weeks with fewer than 5 commuters are left out. */
    suspend fun staffWeeks(from: LocalDate, to: LocalDate): Result<List<StaffImpactWeek>> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest.rpc("staff_impact_weeks", buildJsonObject {
            put("p_from", from.toString())
            put("p_to", to.toString())
        }).decodeList<StaffImpactWeek>()
    }

    suspend fun staffCells(weekStart: LocalDate): Result<List<StaffImpactCell>> = suspendRunCatching {
        SupabaseClientProvider.client.postgrest["staff_impact_dashboard"].select {
            filter { eq("week_start", weekStart.toString()) }
            order("group_type", Order.ASCENDING)
            order("group_name", Order.ASCENDING)
        }.decodeList<StaffImpactCell>()
    }
}
