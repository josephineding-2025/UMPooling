package com.fopgang.umpooling.coordination

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.booking.RideAccent
import com.fopgang.umpooling.booking.RideInk
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.ui.theme.brandInk
import com.fopgang.umpooling.ui.theme.brandSurface

private val DangerInk = Color(0xFFAB4934)

/** Readable label for a booking, trip or offer status from the database. */
@StringRes
internal fun tripStatusLabel(status: String?): Int = when (status) {
    "open" -> R.string.trip_status_open
    "full" -> R.string.trip_status_full
    "in_progress" -> R.string.trip_status_in_progress
    "completed" -> R.string.trip_status_completed
    "cancelled" -> R.string.trip_status_cancelled
    "confirmed" -> R.string.trip_status_confirmed
    "no_show" -> R.string.trip_status_no_show
    "rejected" -> R.string.trip_status_rejected
    "price_proposed" -> R.string.trip_status_price_proposed
    else -> R.string.trip_status_pending
}

/** Short booking reference for display: "UMP-" plus 8 characters instead of a full id. */
internal fun shortReference(reference: String?, fallbackId: String): String {
    val raw = reference?.trim()?.takeIf { it.isNotEmpty() } ?: return "UMP-" + fallbackId.replace("-", "").take(8).uppercase()
    val body = raw.removePrefix("UMP-")
    return if (body.length > 8) "UMP-" + body.take(8).uppercase() else raw
}

/** Maps the server's lifecycle error to a message that tells the user what to do (B-11). */
@StringRes
internal fun tripErrorFor(failure: Throwable, @StringRes fallback: Int): Int {
    val message = failure.message.orEmpty()
    return when {
        "Too early to start" in message -> R.string.trip_error_too_early
        "Wrong start code" in message -> R.string.trip_error_wrong_code
        "start code before starting" in message -> R.string.trip_wait_code_first
        "not confirmed your pickup" in message -> R.string.trip_wait_pickup
        "no confirmed passengers yet" in message -> R.string.trip_error_no_passengers
        "already picked up" in message || "This ride has ended" in message || "already started or ended" in message -> R.string.trip_error_state_changed
        "no confirmed bookings" in message -> R.string.trip_error_no_passengers
        "must confirm the trip end" in message -> R.string.trip_error_wait_passenger
        "already been started" in message || "already has a started trip" in message -> R.string.trip_error_already_started
        "can be cancelled" in message || "cannot be started" in message || "not in progress" in message -> R.string.trip_error_state_changed
        "no unconfirmed booking" in message -> R.string.trip_error_already_confirmed
        "no longer waiting for you" in message || "no ride offer to answer" in message -> R.string.trip_error_state_changed
        "no longer open" in message || "is not open" in message -> R.string.trip_error_offer_closed
        "Not enough seats" in message -> R.string.trip_error_no_seats
        "already offered a ride" in message -> R.string.trip_error_already_offered
        "not on your route" in message -> R.string.trip_error_not_on_route
        "already has a booking on that ride" in message -> R.string.trip_error_passenger_booked
        "already departed" in message -> R.string.booking_error_departed
        "booking already exists" in message -> R.string.booking_error_exists
        "Offer details changed" in message -> R.string.booking_error_changed
        else -> fallback
    }
}

/**
 * Why a lifecycle step cannot be taken yet, as (message, argument), or null when it can (B-22).
 * Start: needs a picked-up passenger (start code entered, B-36) and is allowed from 2 hours before departure.
 * Finish now: after the driver ended the trip, waits up to 10 minutes for the passengers to confirm (B-37).
 * Confirm trip ended: the driver must have entered this passenger's start code.
 */
internal fun lifecycleBlocker(
    action: TripAction,
    offer: com.fopgang.umpooling.data.TripOffer,
    trip: TripRecord?,
    bookings: List<BookingRecord>,
    now: java.time.Instant = java.time.Instant.now(),
    locale: java.util.Locale = java.util.Locale.getDefault(),
    booking: BookingRecord? = null,
): Pair<Int, String?>? = when (action) {
    TripAction.START -> {
        val departure = runCatching { java.time.OffsetDateTime.parse(offer.departureTime).toInstant() }.getOrNull()
        val opens = departure?.minus(java.time.Duration.ofHours(2))
        when {
            bookings.none { it.offerId == offer.tripOfferId && it.status == "confirmed" } -> R.string.trip_wait_no_passengers to null
            opens != null && now.isBefore(opens) -> R.string.trip_wait_too_early to opens.atZone(com.fopgang.umpooling.booking.CAMPUS_ZONE)
                .format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM, h:mm a", locale))
            bookings.none { it.offerId == offer.tripOfferId && it.status == "confirmed" && it.pickedUpAt != null } -> R.string.trip_wait_code_first to null
            else -> null
        }
    }
    TripAction.COMPLETE -> trip?.driverEndedAt?.let { ended ->
        val finishAt = runCatching { java.time.OffsetDateTime.parse(ended).toInstant().plus(java.time.Duration.ofMinutes(10)) }.getOrNull()
        if (finishAt != null && now.isBefore(finishAt)) R.string.trip_wait_passengers_finish to finishAt
            .atZone(com.fopgang.umpooling.booking.CAMPUS_ZONE).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", locale))
        else null
    }
    TripAction.CONFIRM_END -> if (booking != null && booking.pickedUpAt == null) R.string.trip_wait_pickup to null else null
    else -> null
}

@Composable
internal fun StatusPill(@StringRes label: Int) {
    Surface(shape = CircleShape, color = Color(0xFFFAD0AC)) {
        Text(stringResource(label), Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            color = Color(0xFFB65C28), fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** White ticket-style card used by every trip details section. */
@Composable
internal fun TripCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color(0xFFFFF4F1).brandSurface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
internal fun TripSectionTitle(text: String) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
}

@Composable
internal fun TripInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, Modifier.weight(.42f), color = RideMuted.brandInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(value, Modifier.weight(.58f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

/** Departure time as the headline of a trip card. */
@Composable
internal fun TripDeparture(value: String) {
    Column {
        Text(stringResource(R.string.trip_label_departure), color = RideMuted.brandInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
internal fun TripStop(label: String, place: String, destination: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.padding(top = 5.dp).size(14.dp)
            .background(if (destination) RideAccent else RideInk, if (destination) RoundedCornerShape(4.dp) else CircleShape))
        Column {
            Text(label, color = RideMuted.brandInk, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(place, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** Secondary action: outlined, same height as the primary black button. */
@Composable
internal fun TripSecondaryAction(label: String, enabled: Boolean = true, action: () -> Unit) {
    OutlinedButton(action, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = CircleShape,
        border = BorderStroke(1.dp, RideInk.copy(alpha = .35f))) {
        Text(label, color = RideInk.brandInk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** Destructive action in red. With a [confirmTitle] it asks before running. */
@Composable
internal fun TripDangerAction(
    label: String,
    enabled: Boolean = true,
    confirmTitle: String? = null,
    confirmBody: String? = null,
    action: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ if (confirmTitle == null) action() else asking = true },
        Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = CircleShape,
        border = BorderStroke(1.dp, RideAccent)) {
        Text(label, color = DangerInk, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
    if (asking && confirmTitle != null) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(confirmTitle) },
        text = confirmBody?.let { { Text(it) } },
        confirmButton = { TextButton({ asking = false; action() }) { Text(label, color = DangerInk) } },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.trip_keep)) } },
    )
}
