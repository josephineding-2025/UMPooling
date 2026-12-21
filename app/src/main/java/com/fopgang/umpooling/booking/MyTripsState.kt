package com.fopgang.umpooling.booking

import com.fopgang.umpooling.R
import com.fopgang.umpooling.coordination.CoordinationData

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

/** Never infer an active reservation from a cancelled booking or fabricate missing profile data. */
internal fun CoordinationData.myTripItems(owner: String, locale: Locale = Locale.getDefault()): List<MyTripItem> {
    fun status(booking:String?,trip:String?,offer:String?) = when {
        booking=="cancelled" || trip=="cancelled" || offer=="cancelled" -> MyTripStatus.Cancelled
        trip=="in_progress" -> MyTripStatus.Active
        trip=="completed" || offer=="completed" -> MyTripStatus.Completed
        booking=="confirmed" -> MyTripStatus.Confirmed
        else -> MyTripStatus.Pending
    }
    val passenger=bookings.filter {it.passengerId==owner}.map {booking->
        val offer=offers.firstOrNull {it.tripOfferId==booking.offerId}
        val trip=trips.firstOrNull {it.id==booking.tripId}
        val state=status(booking.status,trip?.status,offer?.status)
MyTripItem(
    id = "booking/" + booking.id,
    status = state,

    origin = trip?.originZone
        ?: booking.originSnapshot
        ?: offer?.originZone,

    destination = trip?.destinationZone
        ?: booking.destinationSnapshot
        ?: offer?.destinationZone,

    departure = (
        booking.departureSnapshot ?: offer?.departureTime
    )?.let { tripDeparture(it, locale) }.orEmpty(),

    reference = booking.reference
        ?: booking.id.take(8).uppercase(),

    vehicle = trip?.plate.orEmpty(),
    seats = booking.seats,

    costPerSeat = booking.costSnapshot ?: offer?.costPerSeat,

    statusLabelRes = if (state == MyTripStatus.Pending)
        R.string.trips_pending_booking else null,

    detailRoute = if (
        state == MyTripStatus.Completed && trip != null
    ) {
        "trip/${trip.id}"
    } else {
        "confirmed_ticket/${booking.id}"
    },

    chatRoute = if (trip != null)
        "chat/trip/${trip.id}"
    else
        "chat/booking/${booking.id}",

    sosRoute = trip
        ?.takeIf { state == MyTripStatus.Active }
        ?.let { "sos_trip/${it.id}" },
)
    }
    val driver=offers.filter {it.driverId==owner}.mapNotNull {offer->
        val id=offer.tripOfferId ?: return@mapNotNull null
        val trip=trips.firstOrNull {it.offerId==id}
        val state=status(null,trip?.status,offer.status)
MyTripItem(
    id = "offer/" + id,
    status = state,

    origin = trip?.originZone ?: offer.originZone,
    destination = trip?.destinationZone ?: offer.destinationZone,

    departure = tripDeparture(offer.departureTime, locale),

    reference = id.take(8).uppercase(),
    vehicle = trip?.plate.orEmpty(),

    statusLabelRes = if (state == MyTripStatus.Pending)
        R.string.trips_your_offer
    else
        R.string.trips_your_trip,

    availableSeats = offer.availableSeats,
    costPerSeat = offer.costPerSeat,

    detailRoute = if (
        state == MyTripStatus.Completed && trip != null
    ) {
        "trip/${trip.id}"
    } else {
        "driver_offer/$id"
    },

    chatRoute = trip?.let { "chat/trip/${it.id}" },

    sosRoute = trip
        ?.takeIf { state == MyTripStatus.Active }
        ?.let { "sos_trip/${it.id}" },
)
    }
    return passenger+driver
}
