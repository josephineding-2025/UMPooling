package com.fopgang.umpooling.booking

import com.fopgang.umpooling.R
import com.fopgang.umpooling.coordination.CoordinationData
import com.fopgang.umpooling.coordination.shortReference
import com.fopgang.umpooling.coordination.pickupPlace
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.GeoPoint
import java.time.Instant

import com.fopgang.umpooling.booking.CAMPUS_ZONE
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun tripDeparture(value: String, locale: Locale = Locale.getDefault()): String = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(CAMPUS_ZONE)
        .format(DateTimeFormatter.ofPattern("EEE h:mm a", locale))
}.getOrDefault(value)
/** A recorded trip timestamp in Malaysia time; null when missing or malformed, never invented. */
internal fun tripRecordTime(value: String?, locale: Locale = Locale.getDefault()): String? =
    value?.takeIf { it.isNotBlank() }?.let {
        runCatching {
            OffsetDateTime.parse(it).atZoneSameInstant(CAMPUS_ZONE)
                .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", locale))
        }.getOrNull()
    }

/** Full campus-time departure for detail screens, e.g. "Mon, 21 Dec 2026, 8:15 PM". */
internal fun tripDepartureFull(value: String, locale: Locale = Locale.getDefault()): String = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(CAMPUS_ZONE)
        .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy, h:mm a", locale))
}.getOrDefault(value)

private fun place(zone: String?): String? = zone?.let { CampusLocationProvider.findById(it)?.name ?: it }
private fun geoPlace(geo: String?): String? = GeoPoint.nearestPlace(GeoPoint.parse(geo))?.name
private fun passed(time: String?, now: Instant): Boolean =
    time?.let { runCatching { OffsetDateTime.parse(it).toInstant() <= now }.getOrDefault(false) } ?: false

/**
 * Trips tab items (B-24, B-25, B-27). Passenger items: my bookings and my ride requests.
 * Driver items: my offers and the requests I offered a ride on. Never infer an active
 * reservation from a cancelled booking or fabricate missing profile data.
 */
internal fun CoordinationData.myTripItems(owner: String, locale: Locale = Locale.getDefault(), now: Instant = Instant.now()): List<MyTripItem> {
    val passenger = bookings.filter { it.passengerId == owner }.map { booking ->
        val offer = offers.firstOrNull { it.tripOfferId == booking.offerId }
        val trip = trips.firstOrNull { it.id == booking.tripId }
        val departure = booking.departureSnapshot ?: offer?.departureTime
        val (state, label) = when {
            booking.status == "rejected" -> MyTripStatus.Cancelled to R.string.trips_label_declined
            booking.status == "cancelled" || trip?.status == "cancelled" || offer?.status == "cancelled" -> MyTripStatus.Cancelled to R.string.trips_cancelled_label
            trip?.status == "in_progress" && booking.status == "confirmed" -> MyTripStatus.Active to R.string.trips_active_label
            trip?.status == "completed" || booking.status in setOf("completed", "no_show") -> MyTripStatus.Completed to R.string.trips_completed_label
            booking.status in setOf("pending", "price_proposed") && passed(departure, now) -> MyTripStatus.Expired to R.string.trips_label_not_accepted
            // Confirmed but the trip never started, well after departure.
            trip == null && passed(departure, now.minus(java.time.Duration.ofHours(2))) -> MyTripStatus.Expired to R.string.trips_label_not_started
            booking.status == "price_proposed" -> MyTripStatus.Pending to R.string.trips_label_new_price
            booking.status == "pending" -> MyTripStatus.Pending to R.string.trips_label_waiting_driver
            else -> MyTripStatus.Confirmed to R.string.trips_confirmed_label
        }
        MyTripItem(
            id = "booking/" + booking.id,
            status = state,
            side = TripSide.PASSENGER,
            // The passenger's own pickup point, which may differ from where the driver starts.
            origin = booking.pickupPlace()?.name ?: place(trip?.originZone ?: booking.originSnapshot ?: offer?.originZone),
            destination = place(trip?.destinationZone ?: booking.destinationSnapshot ?: offer?.destinationZone),
            departure = departure?.let { tripDeparture(it, locale) }.orEmpty(),
            departureAt = departure,
            reference = shortReference(booking.reference, booking.id),
            vehicle = trip?.plate.orEmpty(),
            seats = booking.seats,
            // While a new price waits for the passenger, show that price.
            costPerSeat = booking.proposedCost?.takeIf { booking.status == "price_proposed" } ?: booking.costSnapshot ?: offer?.costPerSeat,
            statusLabelRes = label,
            bookingId = booking.id,
            actions = if (booking.status == "price_proposed" && state == MyTripStatus.Pending)
                listOf(TripCardAction.DECLINE_PRICE, TripCardAction.ACCEPT_PRICE) else emptyList(),
            detailRoute = if (state == MyTripStatus.Completed && trip != null) "trip/${trip.id}" else "confirmed_ticket/${booking.id}",
            chatRoute = when {
                state !in setOf(MyTripStatus.Confirmed, MyTripStatus.Active, MyTripStatus.Pending) -> null
                trip != null -> "chat/trip/${trip.id}"
                else -> "chat/booking/${booking.id}"
            },
            sosRoute = trip?.takeIf { state == MyTripStatus.Active }?.let { "sos_trip/${it.id}" },
        )
    }
    val myRequests = requests.filter { it.userId == owner && it.requestId != null }.mapNotNull { request ->
        val offer = offers.firstOrNull { it.tripOfferId == request.tripOfferId }
        val (state, label) = when {
            request.status == "accepted" -> return@mapNotNull null
            request.status in setOf("cancelled", "rejected") -> MyTripStatus.Cancelled to R.string.trips_cancelled_label
            offer != null && passed(offer.departureTime, now) -> MyTripStatus.Expired to R.string.trips_label_expired
            offer != null -> MyTripStatus.Pending to R.string.trips_label_driver_offered
            passed(request.preferredTime, now) -> MyTripStatus.Expired to R.string.trips_label_expired
            else -> MyTripStatus.Posted to R.string.trips_label_request_posted
        }
        MyTripItem(
            id = "request/" + request.requestId,
            status = state,
            side = TripSide.PASSENGER,
            origin = geoPlace(request.pickupGeo),
            destination = geoPlace(request.destinationGeo),
            departure = (offer?.departureTime ?: request.preferredTime)?.let { tripDeparture(it, locale) }.orEmpty(),
            departureAt = offer?.departureTime ?: request.preferredTime,
            seats = request.requestedSeats,
            costPerSeat = offer?.costPerSeat,
            statusLabelRes = label,
            detailRoute = "",
            requestId = request.requestId,
            actions = when (state) {
                MyTripStatus.Pending -> listOf(TripCardAction.DECLINE_RIDE_OFFER, TripCardAction.ACCEPT_RIDE_OFFER)
                MyTripStatus.Posted -> listOf(TripCardAction.CANCEL_REQUEST)
                else -> emptyList()
            },
        )
    }
    val driver = offers.filter { it.driverId == owner }.mapNotNull { offer ->
        val id = offer.tripOfferId ?: return@mapNotNull null
        val trip = trips.firstOrNull { it.offerId == id && it.status != "cancelled" } ?: trips.firstOrNull { it.offerId == id }
        val onOffer = bookings.filter { it.offerId == id }
        val waiting = onOffer.count { it.status == "pending" }
        val priceAsked = onOffer.count { it.status == "price_proposed" }
        val confirmed = onOffer.filter { it.status in setOf("confirmed", "completed") }
        val (state, label) = when {
            offer.status == "cancelled" || trip?.status == "cancelled" -> MyTripStatus.Cancelled to R.string.trips_cancelled_label
            trip?.status == "in_progress" -> MyTripStatus.Active to R.string.trips_active_label
            trip?.status == "completed" || offer.status == "completed" -> MyTripStatus.Completed to R.string.trips_completed_label
            waiting > 0 && !passed(offer.departureTime, now) -> MyTripStatus.Pending to R.string.trips_label_needs_answer
            priceAsked > 0 && !passed(offer.departureTime, now) -> MyTripStatus.Pending to R.string.trips_label_waiting_passenger
            confirmed.isNotEmpty() && trip == null && passed(offer.departureTime, now.minus(java.time.Duration.ofHours(2))) ->
                MyTripStatus.Expired to R.string.trips_label_not_started
            confirmed.isNotEmpty() -> MyTripStatus.Confirmed to R.string.trips_label_passengers_confirmed
            passed(offer.departureTime, now) -> MyTripStatus.Expired to R.string.trips_label_expired
            else -> MyTripStatus.Posted to R.string.trips_label_offer_posted
        }
        MyTripItem(
            id = "offer/$id",
            status = state,
            side = TripSide.DRIVER,
            origin = place(trip?.originZone ?: offer.originZone),
            destination = place(trip?.destinationZone ?: offer.destinationZone),
            departure = tripDeparture(offer.departureTime, locale),
            departureAt = offer.departureTime,
            reference = shortReference(null, id),
            vehicle = trip?.plate.orEmpty(),
            seats = confirmed.sumOf { it.seats },
            costPerSeat = offer.costPerSeat,
            statusLabelRes = label,
            availableSeats = offer.availableSeats,
            waitingCount = waiting,
            detailRoute = if (state == MyTripStatus.Completed && trip != null) "trip/${trip.id}" else "driver_offer/$id",
            chatRoute = trip?.takeIf { state == MyTripStatus.Active }?.let { "chat/trip/${it.id}" },
            sosRoute = trip?.takeIf { state == MyTripStatus.Active }?.let { "sos_trip/${it.id}" },
        )
    }
    val myOfferIds = offers.filter { it.driverId == owner }.mapNotNull { it.tripOfferId }.toSet()
    val offeredRequests = requests.filter { it.userId != owner && it.tripOfferId in myOfferIds && it.status == "pending" && it.requestId != null }
        .map { request ->
            val offer = offers.first { it.tripOfferId == request.tripOfferId }
            MyTripItem(
                id = "offered/" + request.requestId,
                status = if (passed(offer.departureTime, now)) MyTripStatus.Expired else MyTripStatus.Pending,
                side = TripSide.DRIVER,
                origin = geoPlace(request.pickupGeo),
                destination = geoPlace(request.destinationGeo),
                departure = tripDeparture(offer.departureTime, locale),
                departureAt = offer.departureTime,
                seats = request.requestedSeats,
                costPerSeat = offer.costPerSeat,
                statusLabelRes = if (passed(offer.departureTime, now)) R.string.trips_label_expired else R.string.trips_label_waiting_passenger,
                detailRoute = "driver_offer/${offer.tripOfferId}",
            )
        }
    return passenger + myRequests + driver + offeredRequests
}

/** B-45: what Home shows under Quick Actions: rides still to happen or happening now, soonest first, active on top. */
internal fun List<MyTripItem>.homeUpcoming(role: String?, now: Instant = Instant.now()): List<MyTripItem> = filter { item ->
    item.status in setOf(MyTripStatus.Active, MyTripStatus.Confirmed, MyTripStatus.Pending, MyTripStatus.Posted) &&
        // A ride that never started is no longer "upcoming" 2 hours after its departure time.
        (item.status == MyTripStatus.Active || !passed(item.departureAt, now.minus(java.time.Duration.ofHours(2)))) &&
        when (role) {
            "passengers" -> item.side == TripSide.PASSENGER
            "drivers" -> item.side == TripSide.DRIVER
            else -> true
        }
}.sortedWith(compareBy<MyTripItem> { it.status != MyTripStatus.Active }
    .thenBy { it.departureAt?.let { t -> runCatching { java.time.OffsetDateTime.parse(t).toInstant() }.getOrNull() } ?: Instant.MAX })
