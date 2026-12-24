package com.fopgang.umpooling.booking

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fopgang.umpooling.R
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.CampusLocation
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.coordination.StatusPill
import com.fopgang.umpooling.coordination.TripCard
import com.fopgang.umpooling.coordination.TripDeparture
import com.fopgang.umpooling.coordination.TripInfoRow
import com.fopgang.umpooling.coordination.TripSectionTitle
import com.fopgang.umpooling.coordination.TripStop
import com.fopgang.umpooling.coordination.tripStatusLabel
import com.fopgang.umpooling.data.OfferStatus
import com.fopgang.umpooling.data.PublicProfile
import com.fopgang.umpooling.data.TripOffer
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.matching.LocationSelectorField
import com.fopgang.umpooling.ui.theme.UMPoolingTheme
import com.fopgang.umpooling.ui.theme.brandInk
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import kotlinx.coroutines.launch

internal fun TripOffer.departureInstant(): Instant? =
    runCatching { OffsetDateTime.parse(departureTime).toInstant() }.getOrNull()

internal class LiveBookingViewModel : ViewModel() {
    private val repository = RideRepository()
    var offer by mutableStateOf<TripOffer?>(null)
        private set
    var driver by mutableStateOf<PublicProfile?>(null)
        private set
    var working by mutableStateOf(false)
        private set
    var issue by mutableIntStateOf(0)
        private set
    var bookingId by mutableStateOf<String?>(null)
        private set
    /** The passenger's active booking on this ride, if they already have one. */
    var existingBookingId by mutableStateOf<String?>(null)
        private set

    var selectedPickup by mutableStateOf<CampusLocation?>(null)

    fun refresh(offerId: String, owner: String) {
        if (working || bookingId != null) return
        working = true
        issue = 0
        viewModelScope.launch {
            try {
                val client = SupabaseClientProvider.client
                check(client.auth.currentUserOrNull()?.id == owner)
                val loaded = client.postgrest["trip_offers"].select {
                    filter { eq("trip_offer_id", offerId) }
                }.decodeSingle<TripOffer>()
                check(client.auth.currentUserOrNull()?.id == owner)
                offer = loaded
                driver = repository.getPublicProfiles(setOf(loaded.driverId)).getOrNull()?.get(loaded.driverId)
                existingBookingId = client.postgrest["bookings"].select(io.github.jan.supabase.postgrest.query.Columns.list("booking_id", "status")) {
                    filter { eq("trip_offer_id", offerId); eq("passenger_id", owner) }
                }.decodeList<kotlinx.serialization.json.JsonObject>()
                    .firstOrNull { it["status"]?.toString()?.trim('"') in setOf("pending", "confirmed", "completed") }
                    ?.get("booking_id")?.toString()?.trim('"')
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                offer = null
                issue = R.string.live_offer_load_failed
            } finally {
                working = false
            }
        }
    }

    fun dismissIssue() { issue = 0 }

    fun reserve(owner: String, seats: Int, longitude: Double, latitude: Double) {
        val row = offer ?: return
        val id = row.tripOfferId ?: return
        if (working || bookingId != null || issue != 0 || !row.canBook(owner, seats)) return
        working = true
        viewModelScope.launch {
            try {
                val client = SupabaseClientProvider.client
                check(client.auth.currentUserOrNull()?.id == owner)
                val idFromServer = repository.bookSeat(id, seats, longitude, latitude, row.quoteVersion).getOrThrow()
                check(client.auth.currentUserOrNull()?.id == owner)
                bookingId = idFromServer
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // B-14: say why the server refused instead of one generic message.
                android.util.Log.w("LiveBooking", "Booking failed", failure)
                issue = com.fopgang.umpooling.coordination.tripErrorFor(failure, R.string.live_booking_failed)
            } finally {
                working = false
            }
        }
    }
}

/** B-10: the specific reason an offer cannot be booked, or null when it can. */
internal fun TripOffer.unavailableReason(owner: String, seats: Int, now: Instant = Instant.now()): Int? = when {
    driverId == owner -> R.string.booking_own_offer
    departureInstant()?.isAfter(now) != true -> R.string.booking_error_departed
    status != OfferStatus.OPEN -> R.string.trip_error_offer_closed
    seats > availableSeats -> R.string.trip_error_no_seats
    else -> null
}

private fun TripOffer.canBook(owner: String, seats: Int): Boolean =
    tripOfferId != null && driverId != owner && status == OfferStatus.OPEN &&
        seats > 0 && availableSeats >= seats && departureInstant()?.isAfter(Instant.now()) == true

@Composable
internal fun LiveBookingScreen(
    offerId: String,
    owner: String,
    criteria: FindRideCriteria,
    reviewing: Boolean,
    back: () -> Unit,
    onReview: () -> Unit,
    onBooked: (String) -> Unit,
    onMyTrips: () -> Unit,
    model: LiveBookingViewModel = viewModel(),
) {
    LiveBookingScreenContent(
        offerId = offerId,
        owner = owner,
        criteria = criteria,
        reviewing = reviewing,
        back = back,
        onReview = onReview,
        onBooked = onBooked,
        onMyTrips = onMyTrips,
        offer = model.offer,
        driver = model.driver,
        working = model.working,
        issue = model.issue,
        bookingId = model.bookingId,
        existingBookingId = model.existingBookingId,
        onDismissIssue = model::dismissIssue,
        selectedPickup = model.selectedPickup,
        onRefresh = { model.refresh(offerId, owner) },
        onSelectPickup = { model.selectedPickup = it },
        onReserve = { seats, longitude, latitude -> model.reserve(owner, seats, longitude, latitude) },
    )
}

@Composable
internal fun LiveBookingScreenContent(
    offerId: String,
    owner: String,
    criteria: FindRideCriteria,
    reviewing: Boolean,
    back: () -> Unit,
    onReview: () -> Unit,
    onBooked: (String) -> Unit,
    onMyTrips: () -> Unit,
    offer: TripOffer?,
    driver: PublicProfile?,
    working: Boolean,
    issue: Int,
    bookingId: String?,
    existingBookingId: String? = null,
    onDismissIssue: () -> Unit = {},
    selectedPickup: CampusLocation?,
    onRefresh: () -> Unit,
    onSelectPickup: (CampusLocation?) -> Unit,
    onReserve: (seats: Int, longitude: Double, latitude: Double) -> Unit,
) {
    var seats by rememberSaveable(offerId) { mutableIntStateOf(criteria.seats.coerceAtLeast(1)) }
    // The pickup starts at where the ride starts; the passenger changes it here. It is never taken
    // from an earlier search, which could silently replace the place the passenger picked.
    val pickup = selectedPickup ?: offer?.originZone?.let(CampusLocationProvider::findById)
    val latitude = pickup?.pickupLat
    val longitude = pickup?.pickupLng

    LaunchedEffect(owner, offerId) { if (issue == 0 && offer == null) onRefresh() }
    LaunchedEffect(bookingId) { bookingId?.let(onBooked) }
    BackHandler(enabled = reviewing && working) { }

    RidePage {
        Column(
            Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RideHeader(
                stringResource(if (reviewing) R.string.live_booking_review else R.string.trip_details),
                { if (!reviewing || !working) back() },
            )
            if (working) LinearProgressIndicator()
            if (issue == R.string.live_offer_load_failed) {
                Text(stringResource(issue), color = MaterialTheme.colorScheme.error)
                RideAction(stringResource(R.string.live_offer_refresh), enabled = !working, action = onRefresh)
            } else if (issue != 0) {
                // B-23: a booking that fails explains why in a pop-up.
                androidx.compose.material3.AlertDialog(onDismissRequest = onDismissIssue,
                    title = { Text(stringResource(R.string.trip_error_title)) },
                    text = { Text(stringResource(issue)) },
                    confirmButton = { androidx.compose.material3.TextButton({ onDismissIssue(); onMyTrips() }) { Text(stringResource(R.string.my_trips)) } },
                    dismissButton = { androidx.compose.material3.TextButton(onDismissIssue) { Text(stringResource(R.string.close)) } })
            }
            offer?.let { offer ->
                val ownOffer = offer.driverId == owner
                val eligible = offer.canBook(owner, seats)
                val money = { value: Double -> String.format(Locale.getDefault(), "RM %.2f", value) }
                StatusPill(tripStatusLabel(offer.status))
                TripCard {
                    TripDeparture(tripDepartureFull(offer.departureTime))
                    TripStop(stringResource(R.string.trip_label_pickup), zoneName(offer.originZone, R.string.live_pickup), false)
                    TripStop(stringResource(R.string.trip_label_destination), zoneName(offer.destinationZone, R.string.live_destination), true)
                    HorizontalDivider(color = RideMuted.copy(alpha = .18f))
                    driver?.let { profile ->
                        val name = profile.displayName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.booking_driver_unnamed)
                        TripInfoRow(stringResource(R.string.trip_label_driver),
                            profile.trustRating?.let { "$name · ★ %.1f".format(Locale.getDefault(), it) } ?: name)
                    }
                    TripInfoRow(stringResource(R.string.trip_label_seats_left), offer.availableSeats.toString())
                    TripInfoRow(stringResource(R.string.trip_label_contribution), stringResource(R.string.trip_per_seat, money(offer.costPerSeat)))
                }
                if (ownOffer) {
                    Text(stringResource(R.string.booking_own_offer), color = RideMuted.brandInk)
                    RideAction(stringResource(R.string.my_trips), action = onMyTrips)
                    return@let
                }
                // Already booked: say so and open that booking instead of offering a second one.
                if (existingBookingId != null && bookingId == null) {
                    Text(stringResource(R.string.booking_already_booked), color = RideMuted.brandInk, fontWeight = FontWeight.SemiBold)
                    RideAction(stringResource(R.string.booking_open_existing)) { onBooked(existingBookingId) }
                    return@let
                }
                TripCard {
                    TripSectionTitle(stringResource(R.string.booking_your_booking))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.trip_label_seats), Modifier.weight(1f),
                            color = RideMuted.brandInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        if (reviewing) SeatStepper(seats, !working, offer.availableSeats) { seats = it }
                        else Text(seats.toString(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (reviewing) {
                        LocationSelectorField(stringResource(R.string.booking_pickup), pickup, {
                            if (!working) onSelectPickup(it)
                        })
                        if (latitude == null || longitude == null) {
                            Text(stringResource(R.string.live_pickup_required), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        } else if (pickup.pickupName != pickup.name) {
                            TripInfoRow(stringResource(R.string.booking_pickup_point), pickup.pickupName)
                        }
                    }
                    HorizontalDivider(color = RideMuted.copy(alpha = .18f))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.trip_label_total), Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Text(money(offer.costPerSeat * seats), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    // U-01 (usability tests, 3 of 8 were unsure how many seats they were booking): spell it out.
                    Text(pluralStringResource(R.plurals.booking_seats_breakdown, seats, seats, money(offer.costPerSeat), money(offer.costPerSeat * seats)),
                        color = RideMuted.brandInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                if (!eligible) Text(stringResource(offer.unavailableReason(owner, seats) ?: R.string.booking_not_open), color = MaterialTheme.colorScheme.error)
                if (reviewing) {
                    RideAction(
                        pluralStringResource(R.plurals.live_booking_confirm_seats, seats, seats),
                        enabled = !working && issue == 0 && bookingId == null &&
                            eligible && latitude != null && longitude != null,
                    ) { if (latitude != null && longitude != null) onReserve(seats, longitude, latitude) }
                } else {
                    RideAction(stringResource(R.string.live_booking_review), enabled = !working && eligible, action = onReview)
                }
            }
        }
    }
}

@Composable
private fun zoneName(zone: String?, @StringRes fallback: Int): String =
    zone?.let { CampusLocationProvider.findById(it)?.name ?: it } ?: stringResource(fallback)

/** Compact minus / count / plus control for the seats requested, labelled for first-time users and TalkBack. */
@Composable
private fun SeatStepper(seats: Int, enabled: Boolean, max: Int, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.seats_selector_label),
            fontSize = 11.sp, fontWeight = FontWeight.Bold,
            color = RideMuted.brandInk, textAlign = TextAlign.Center,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            StepButton("−", enabled && seats > 1, context.getString(R.string.seat_minus_desc)) { onChange(seats - 1) }
            Text(
                seats.toString(),
                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { contentDescription = context.getString(R.string.seat_count_desc, seats, max) },
            )
            StepButton("+", enabled && seats < max, context.getString(R.string.seat_plus_desc)) { onChange(seats + 1) }
        }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, description: String, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.size(40.dp).semantics { contentDescription = description }, enabled = enabled, shape = CircleShape,
        contentPadding = PaddingValues(0.dp), border = BorderStroke(1.dp, RideInk.copy(alpha = if (enabled) .35f else .12f))) {
        Text(label, color = RideInk.brandInk.copy(alpha = if (enabled) 1f else .35f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Preview(name = "Live Booking Review", widthDp = 390, heightDp = 844)
@Preview(name = "Live Booking Details", widthDp = 390, heightDp = 844)
@Composable
private fun LiveBookingScreenPreview() {
    val sampleOffer = TripOffer(
        tripOfferId = "demo-1",
        driverId = "demo-driver-1",
        costPerSeat = 2.50,
        availableSeats = 3,
        status = OfferStatus.OPEN,
        departureTime = "2099-01-01T08:15:00+08:00",
        originZone = "kk11",
        destinationZone = "engineering",
    )
    UMPoolingTheme {
        LiveBookingScreenContent(
            offerId = "demo-1",
            owner = "demo-user",
            criteria = FindRideCriteria(),
            reviewing = true,
            back = {},
            onReview = {},
            onBooked = {},
            onMyTrips = {},
            offer = sampleOffer,
            driver = PublicProfile("demo-driver-1", "Aina", 4.8),
            working = false,
            issue = 0,
            bookingId = null,
            selectedPickup = null,
            onRefresh = {},
            onSelectPickup = {},
            onReserve = { _, _, _ -> },
        )
    }
}
