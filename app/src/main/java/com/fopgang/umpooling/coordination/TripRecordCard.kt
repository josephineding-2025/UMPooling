package com.fopgang.umpooling.coordination

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.tripRecordTime
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.theme.brandInk

private val RECORDED_BOOKING_STATES = setOf("confirmed", "completed", "no_show")

/** Passengers on this trip whose bookings the caller can read (RLS decides which rows arrive). */
internal fun tripPassengerIds(trip: TripRecord, bookings: List<BookingRecord>): List<String> =
    bookings.filter { it.tripId == trip.id && it.status in RECORDED_BOOKING_STATES }
        .map { it.passengerId }
        .distinct()

/** FR4.1 trip record: who travelled, in which vehicle, between which places and when. */
@Composable
internal fun TripRecordCard(owner: String, trip: TripRecord, bookings: List<BookingRecord>, showRoute: Boolean = false) {
    val passengerIds = remember(trip.id, bookings) { tripPassengerIds(trip, bookings) }
    var names by remember(trip.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(trip.id, passengerIds) {
        names = RideRepository().getPublicProfiles((passengerIds + trip.driverId).toSet()).getOrNull()
            ?.mapNotNull { (id, profile) -> profile.displayName?.takeIf { it.isNotBlank() }?.let { id to it } }
            ?.toMap()
            .orEmpty()
    }
    val locale = LocalConfiguration.current.locales[0]
    val you = stringResource(R.string.trip_record_you)
    val notRecorded = stringResource(R.string.trip_record_not_recorded)
    fun place(id: String?) = id?.let { CampusLocationProvider.findById(it)?.name ?: it } ?: notRecorded

    TripCard {
        TripSectionTitle(stringResource(R.string.trip_record_title))
        if (showRoute) {
            TripStop(stringResource(R.string.trip_label_pickup), place(trip.originZone), destination = false)
            TripStop(stringResource(R.string.trip_label_destination), place(trip.destinationZone), destination = true)
        }
        TripInfoRow(stringResource(R.string.trip_label_status), stringResource(tripStatusLabel(trip.status)))
        TripInfoRow(stringResource(R.string.trip_label_reference), trip.id.take(8).uppercase())
        TripInfoRow(stringResource(R.string.trip_label_vehicle), trip.plate ?: stringResource(R.string.trip_record_not_available))
        val driver = if (trip.driverId == owner) you else names[trip.driverId] ?: stringResource(R.string.feed_driver)
        TripInfoRow(stringResource(R.string.trip_label_driver), driver)
        val passengers = passengerIds.mapIndexed { index, id ->
            if (id == owner) you else names[id] ?: stringResource(R.string.trip_record_passenger_n, index + 1)
        }
        TripInfoRow(stringResource(R.string.trip_record_passengers),
            passengers.joinToString("\n").ifEmpty { stringResource(R.string.trip_record_no_passengers) })
        TripInfoRow(stringResource(R.string.trip_label_started), tripRecordTime(trip.startTime, locale) ?: notRecorded)
        val end = when {
            trip.endTime == null && trip.status == "in_progress" -> stringResource(R.string.trip_record_in_progress)
            else -> tripRecordTime(trip.endTime, locale) ?: notRecorded
        }
        TripInfoRow(stringResource(R.string.trip_label_ended), end)
        Text(stringResource(R.string.trip_record_privacy), style = MaterialTheme.typography.bodySmall, color = RideMuted.brandInk)
    }
}
