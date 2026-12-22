package com.fopgang.umpooling.driver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAction
import com.fopgang.umpooling.booking.RideHeader
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.RidePage
import com.fopgang.umpooling.booking.tripDepartureFull
import com.fopgang.umpooling.coordination.TripCard
import com.fopgang.umpooling.coordination.TripDeparture
import com.fopgang.umpooling.coordination.TripInfoRow
import com.fopgang.umpooling.coordination.TripStop
import com.fopgang.umpooling.data.GeoPoint
import com.fopgang.umpooling.data.RideRequest
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.theme.brandInk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class RideRequestsViewModel : ViewModel() {
    private val repository = RideRepository()
    var requests by mutableStateOf<List<RideRequest>?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    /** My open offers that have not departed: the rides I can offer on a request. */
    var myOffers by mutableStateOf<List<com.fopgang.umpooling.data.TripOffer>>(emptyList())
        private set
    var actionError by mutableStateOf<Int?>(null) // a string resource

    /** B-25: offer one of my rides on a passenger's request; the passenger then accepts or declines. */
    fun offer(driverId: String, requestId: String, offerId: String) {
        if (loading) return
        loading = true
        viewModelScope.launch {
            try {
                com.fopgang.umpooling.coordination.CoordinationRepository(driverId).offerRideForRequest(requestId, offerId)
                    .onFailure { actionError = com.fopgang.umpooling.coordination.tripErrorFor(it, R.string.trip_error_offer_request) }
            } finally {
                loading = false
            }
            refresh(driverId)
        }
    }

    /** Loads only when asked: on first open and when the driver taps refresh (no auto refresh). */
    fun refresh(driverId: String) {
        if (loading) return
        loading = true
        failed = false
        viewModelScope.launch {
            try {
                repository.getMatchedRideRequests(driverId).fold({ requests = it }, { android.util.Log.w("RideRequests", "Load failed", it); failed = true })
                val now = java.time.Instant.now()
                myOffers = repository.getMyTripOffers(driverId).getOrDefault(emptyList()).filter {
                    it.status == com.fopgang.umpooling.data.OfferStatus.OPEN && it.departureInstantOrNull()?.isAfter(now) == true
                }.sortedBy { it.departureTime }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                loading = false
            }
        }
    }
}

/** B-09: passengers' ride requests that overlap one of this driver's offers. */
@Composable
fun RideRequestsScreen(
    owner: String,
    back: () -> Unit,
    navigate: (String) -> Unit,
) {
    val model: RideRequestsViewModel = viewModel()
    LaunchedEffect(owner) { if (model.requests == null) model.refresh(owner) }
    val requests = model.requests

    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { RideHeader(stringResource(R.string.ride_requests_title), back) }
                IconButton({ model.refresh(owner) }, Modifier.padding(top = 38.dp), enabled = !model.loading) {
                    Icon(Icons.Filled.Refresh, stringResource(R.string.trip_refresh))
                }
            }
            Text(stringResource(R.string.ride_requests_subtitle), color = RideMuted.brandInk, fontSize = 14.sp)
            model.actionError?.let { error ->
                androidx.compose.material3.AlertDialog(onDismissRequest = { model.actionError = null },
                    title = { Text(stringResource(R.string.trip_error_title)) }, text = { Text(stringResource(error)) },
                    confirmButton = { androidx.compose.material3.TextButton({ model.actionError = null }) { Text(stringResource(R.string.close)) } })
            }
            if (model.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                model.failed -> Text(stringResource(R.string.ride_requests_failed), color = MaterialTheme.colorScheme.error)
                requests == null -> Unit
                requests.isEmpty() -> {
                    TripCard {
                        Text(stringResource(R.string.ride_requests_empty), fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                        Text(stringResource(R.string.ride_requests_empty_hint), color = RideMuted.brandInk, fontSize = 14.sp)
                    }
                    RideAction(stringResource(R.string.offer_ride)) { navigate("offer_ride") }
                }
                else -> {
                    requests.forEach { request ->
                        RideRequestCard(request, model.myOffers, enabled = !model.loading) { offerId ->
                            request.requestId?.let { model.offer(owner, it, offerId) }
                        }
                    }
                    RideAction(stringResource(R.string.offer_ride)) { navigate("offer_ride") }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun com.fopgang.umpooling.data.TripOffer.departureInstantOrNull() =
    runCatching { java.time.OffsetDateTime.parse(departureTime).toInstant() }.getOrNull()

@Composable
private fun RideRequestCard(
    request: RideRequest,
    myOffers: List<com.fopgang.umpooling.data.TripOffer>,
    enabled: Boolean,
    onOffer: (String) -> Unit,
) {
    var choosing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val fitting = myOffers.filter { it.availableSeats >= request.requestedSeats }
    val pickup = GeoPoint.nearestPlace(GeoPoint.parse(request.pickupGeo))?.name
    val destination = GeoPoint.nearestPlace(GeoPoint.parse(request.destinationGeo))?.name
    TripCard {
        TripDeparture(request.preferredTime?.let(::tripDepartureFull) ?: stringResource(R.string.ride_request_any_time))
        TripStop(stringResource(R.string.trip_label_pickup), pickup ?: stringResource(R.string.ride_request_unknown_place), destination = false)
        TripStop(stringResource(R.string.trip_label_destination), destination ?: stringResource(R.string.ride_request_unknown_place), destination = true)
        TripInfoRow(stringResource(R.string.trip_label_seats),
            pluralStringResource(R.plurals.ride_request_seats, request.requestedSeats, request.requestedSeats))
        when {
            request.tripOfferId != null && myOffers.any { it.tripOfferId == request.tripOfferId } ->
                Text(stringResource(R.string.ride_request_offered_waiting), color = RideMuted.brandInk, fontSize = 13.sp)
            request.tripOfferId != null -> Text(stringResource(R.string.ride_request_offered_other), color = RideMuted.brandInk, fontSize = 13.sp)
            fitting.isEmpty() -> Text(stringResource(R.string.ride_request_no_fitting_offer), color = RideMuted.brandInk, fontSize = 13.sp)
            else -> RideAction(stringResource(R.string.ride_request_offer_my_ride), enabled = enabled) { choosing = true }
        }
    }
    if (choosing) androidx.compose.material3.AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text(stringResource(R.string.ride_request_choose_offer)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ride_request_choose_hint), fontSize = 13.sp, color = RideMuted.brandInk)
                fitting.forEach { offer ->
                    androidx.compose.material3.OutlinedButton({ choosing = false; offer.tripOfferId?.let(onOffer) }, Modifier.fillMaxWidth()) {
                        Text(listOf(tripDepartureFull(offer.departureTime),
                            com.fopgang.umpooling.data.CampusLocationProvider.findById(offer.destinationZone.orEmpty())?.name ?: offer.destinationZone.orEmpty(),
                            pluralStringResource(R.plurals.trips_seats_available, offer.availableSeats, offer.availableSeats)).joinToString(" · "))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton({ choosing = false }) { Text(stringResource(R.string.change_role_keep)) } },
    )
}
