package com.fopgang.umpooling.ui.matching

import com.fopgang.umpooling.R
import com.fopgang.umpooling.ai.Co2CalculationService
import com.fopgang.umpooling.ai.Co2EstimateResult
import com.fopgang.umpooling.ai.ICo2CalculationService
import com.fopgang.umpooling.data.CampusLocation
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.Haversine
import com.fopgang.umpooling.data.TripOffer
import com.fopgang.umpooling.booking.CAMPUS_ZONE
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class FeedTimeWindow(val label: String, val labelRes: Int) {
    ALL("All Times", R.string.all_times),
    MORNING("Morning (6AM–12PM)", R.string.morning_time_window),
    AFTERNOON("Afternoon (12PM–6PM)", R.string.afternoon_time_window),
    EVENING("Evening (6PM–11PM)", R.string.evening_time_window)
}

enum class FeedSortOption(val label: String, val labelRes: Int) {
    BEST_MATCH("Best match", R.string.sort_best_match),
    PROXIMITY("Nearest Pickup", R.string.sort_nearest_pickup),
    DEPARTURE_TIME("Earliest Time", R.string.sort_earliest_time),
    CO2_SAVED("Most CO₂ Saved", R.string.sort_most_co2_saved),
    LOWEST_COST("Lowest Cost", R.string.sort_lowest_cost)
}

data class FeedFilterCriteria(
    val referenceOrigin: CampusLocation? = null,
    val destinationLocation: CampusLocation? = null,
    val timeWindow: FeedTimeWindow = FeedTimeWindow.ALL,
    val sortBy: FeedSortOption = FeedSortOption.BEST_MATCH,
    val maxOriginRadiusKm: Double? = null,
    /** When the passenger wants to leave; null means "as soon as possible". */
    val preferredTime: java.time.Instant? = null,
)

data class EnrichedTripOffer(
    val offer: TripOffer,
    val originName: String,
    val destinationName: String,
    val proximityKm: Double?,
    val estimatedDistanceKm: Double,
    val co2Estimate: Co2EstimateResult,
    val formattedDeparture: String
)

/**
 * Pure Kotlin filtering, sorting, proximity ranking, and CO2 estimation engine for FR2.3.
 * Integrates Member 4's [ICo2CalculationService] to display point-of-decision CO2 savings.
 */
object FeedFilterEngine {

    private const val DEFAULT_CAMPUS_TRIP_KM = 5.0
    private val PLAIN_TIME_REGEX = Regex("""^(\d{2}):(\d{2})""")
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM", Locale.US)

    /**
     * Supabase returns timestamptz in UTC (e.g. "...T11:15:00+00:00"), so the wall-clock digits
     * in the string are not campus time. Convert to Asia/Kuala_Lumpur, as the booking screen does.
     */
    private fun campusTime(timestamp: String): ZonedDateTime? =
        runCatching { OffsetDateTime.parse(timestamp.trim()).atZoneSameInstant(CAMPUS_ZONE) }.getOrNull()

    /** 24-hour campus clock hour [0..23] from an ISO-8601 timestamp or a plain HH:mm string. */
    fun extractHour24(timestamp: String): Int? =
        campusTime(timestamp)?.hour
            ?: PLAIN_TIME_REGEX.find(timestamp.trim())?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..23 }

    /** Readable campus-time label for a departure, e.g. "8:15 AM • 20 Nov". */
    fun formatDepartureDisplay(timestamp: String): String {
        campusTime(timestamp)?.let { return "${TIME_FORMAT.format(it)} • ${DATE_FORMAT.format(it)}" }
        val plain = runCatching { LocalTime.parse(timestamp.trim()) }.getOrNull() ?: return timestamp
        return TIME_FORMAT.format(plain)
    }

    /**
     * Checks whether a departure timestamp falls inside the selected [FeedTimeWindow].
     */
    fun matchesTimeWindow(timestamp: String, window: FeedTimeWindow): Boolean {
        if (window == FeedTimeWindow.ALL) return true
        val hour = extractHour24(timestamp) ?: return true
        return when (window) {
            FeedTimeWindow.ALL -> true
            FeedTimeWindow.MORNING -> hour in 6..11
            FeedTimeWindow.AFTERNOON -> hour in 12..17
            FeedTimeWindow.EVENING -> hour in 18..23
        }
    }

    /**
     * Resolves trip road distance in km, preferring [TripOffer.distanceKm] and falling back
     * to Haversine road-circuity estimation from campus coordinates via [ICo2CalculationService].
     */
    fun resolveTripDistanceKm(
        offer: TripOffer,
        co2Service: ICo2CalculationService = Co2CalculationService.instance
    ): Double {
        offer.distanceKm?.let { if (it > 0.0) return it }

        val origLoc = offer.originZone?.let { CampusLocationProvider.findById(it) }
        val destLoc = offer.destinationZone?.let { CampusLocationProvider.findById(it) }
        if (origLoc?.lat != null && origLoc.lng != null && destLoc?.lat != null && destLoc.lng != null) {
            val estimated = co2Service.estimateRoadDistanceKm(
                origLoc.lat, origLoc.lng,
                destLoc.lat, destLoc.lng
            )
            if (estimated > 0.0) return estimated
        }

        return DEFAULT_CAMPUS_TRIP_KM
    }

    /**
     * Computes point-of-decision CO2 savings for joining this offer as 1 passenger.
     */
    fun estimateOfferCo2(
        offer: TripOffer,
        co2Service: ICo2CalculationService = Co2CalculationService.instance
    ): Co2EstimateResult {
        val distanceKm = resolveTripDistanceKm(offer, co2Service)
        return co2Service.estimateCo2(
            distanceKm = distanceKm,
            passengers = 1
        )
    }

    /**
     * Enriches, filters, and sorts a list of [TripOffer] items according to [FeedFilterCriteria].
     */
    fun filterAndSort(
        offers: List<TripOffer>,
        criteria: FeedFilterCriteria,
        co2Service: ICo2CalculationService = Co2CalculationService.instance
    ): List<EnrichedTripOffer> {
        val refOrigin = criteria.referenceOrigin
        val targetDest = criteria.destinationLocation

        val enriched = offers.asSequence()
            .filter { offer ->
                targetDest == null || offer.destinationZone.equals(targetDest.id, ignoreCase = true)
            }
            .filter { offer ->
                matchesTimeWindow(offer.departureTime, criteria.timeWindow)
            }
            .map { offer ->
                val origLoc = offer.originZone?.let { CampusLocationProvider.findById(it) }
                val destLoc = offer.destinationZone?.let { CampusLocationProvider.findById(it) }

                val proximityKm = if (
                    refOrigin?.lat != null && refOrigin.lng != null &&
                    origLoc?.lat != null && origLoc.lng != null
                ) {
                    Haversine.haversineKm(refOrigin.lat, refOrigin.lng, origLoc.lat, origLoc.lng)
                } else {
                    null
                }

                val distKm = resolveTripDistanceKm(offer, co2Service)
                val co2 = co2Service.estimateCo2(distanceKm = distKm, passengers = 1)

                EnrichedTripOffer(
                    offer = offer,
                    originName = origLoc?.name ?: offer.originZone ?: "Pickup Location",
                    destinationName = destLoc?.name ?: offer.destinationZone ?: "Destination",
                    proximityKm = proximityKm,
                    estimatedDistanceKm = distKm,
                    co2Estimate = co2,
                    formattedDeparture = formatDepartureDisplay(offer.departureTime)
                )
            }
            .filter { item ->
                val maxR = criteria.maxOriginRadiusKm
                maxR == null || item.proximityKm == null || item.proximityKm <= maxR
            }
            .toList()

        return when (criteria.sortBy) {
            FeedSortOption.BEST_MATCH -> enriched.sortedWith(
                compareBy<EnrichedTripOffer> { matchScore(it, criteria.preferredTime) }.thenBy { it.offer.departureTime }
            )
            FeedSortOption.PROXIMITY -> enriched.sortedWith(
                compareBy<EnrichedTripOffer> { it.proximityKm ?: Double.MAX_VALUE }
                    .thenBy { it.offer.departureTime }
            )
            FeedSortOption.DEPARTURE_TIME -> enriched.sortedBy { it.offer.departureTime }
            FeedSortOption.CO2_SAVED -> enriched.sortedByDescending { it.co2Estimate.totalTripCo2Kg }
            FeedSortOption.LOWEST_COST -> enriched.sortedBy { it.offer.costPerSeat }
        }
    }

    /** One kilometre of extra walk to the pickup counts the same as 30 minutes of waiting. */
    private const val KM_PER_HOUR = 2.0

    /**
     * B-17: how well a ride fits, lower is better: distance to its pickup point plus how far its
     * departure is from the preferred time (or from now). Unknown distance counts as zero.
     */
    fun matchScore(item: EnrichedTripOffer, preferredTime: java.time.Instant?, now: java.time.Instant = java.time.Instant.now()): Double {
        val departure = campusTime(item.offer.departureTime)?.toInstant()
        val hours = departure?.let { kotlin.math.abs(java.time.Duration.between(preferredTime ?: now, it).toMinutes()) / 60.0 } ?: 24.0
        return (item.proximityKm ?: 0.0) + hours * KM_PER_HOUR
    }

    /**
     * B-17: a few rides closest to the passenger's pickup point and time, shown above the full list.
     * Only offered when a pickup point is known, so the suggestion is about the passenger, not just the clock.
     */
    fun recommendations(items: List<EnrichedTripOffer>, criteria: FeedFilterCriteria, limit: Int = 3,
                        now: java.time.Instant = java.time.Instant.now()): List<EnrichedTripOffer> {
        if (criteria.referenceOrigin == null || items.size <= limit) return emptyList()
        return items.filter { (it.proximityKm ?: Double.MAX_VALUE) <= 3.0 }
            .sortedBy { matchScore(it, criteria.preferredTime, now) }
            .take(limit)
    }
}
