package com.fopgang.umpooling.coordination

import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fopgang.umpooling.booking.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import com.fopgang.umpooling.R
import com.fopgang.umpooling.chat.*
import com.fopgang.umpooling.safety.LiveSosPanel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import com.fopgang.umpooling.booking.TripSide
import com.fopgang.umpooling.booking.TripCardAction
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.repository.RideRepository
import kotlinx.coroutines.launch
import java.util.UUID
import com.fopgang.umpooling.data.EmergencyContact
import com.fopgang.umpooling.safety.RatingEligibility
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.fopgang.umpooling.data.OfferStatus
import com.fopgang.umpooling.ui.theme.brandInk

@Composable

fun LiveTripsScreen(
    owner: String,
    back: () -> Unit,
    navigate: (String) -> Unit,
    bookingId: String? = null,
    tripId: String? = null,
    sos: Boolean = false,
    offerId: String? = null,
    sosPrepared: Boolean = false,
    emergencyContact: EmergencyContact? = null,
    role: String? = null,
) {
 val repo=remember(owner){CoordinationRepository(owner)}
 val vm:CoordinationViewModel=viewModel(factory=object:ViewModelProvider.Factory {
  override fun <T:ViewModel> create(modelClass:Class<T>):T { @Suppress("UNCHECKED_CAST") return CoordinationViewModel(repo) as T }
 })
 val state by vm.state.collectAsState()
 // B-26: load when the screen opens; after that only pull-down, the refresh button or an action reloads.
 LaunchedEffect(owner,bookingId,tripId,offerId) { vm.refresh() }
 val data=state.data
 val error = state.error?.let { stringResource(it) }
 // B-23: an action that fails explains why in a pop-up instead of a line that is easy to miss.
 state.error?.takeIf { data != null }?.let { message ->
  AlertDialog(onDismissRequest = vm::dismissError, title = { Text(stringResource(R.string.trip_error_title)) },
   text = { Text(stringResource(message)) },
   confirmButton = { TextButton(vm::dismissError) { Text(stringResource(R.string.close)) } })
 }
 if(bookingId==null && tripId==null && offerId==null) {
  val locale = LocalConfiguration.current.locales[0]
  val context = androidx.compose.ui.platform.LocalContext.current
  val prefs = remember(owner) { context.getSharedPreferences("trips_view", android.content.Context.MODE_PRIVATE) }
  // B-24: Both opens on the side used last.
  var side by remember(owner) { mutableStateOf(prefs.getString("side/$owner", null)?.let { runCatching { TripSide.valueOf(it) }.getOrNull() }) }
  MyTripsScreen(data?.myTripItems(owner, locale).orEmpty(),navigate,loading=state.loading,error=if (data == null) error else null,refresh=vm::refresh,
   role=role, side=side, onSideChange={ side = it; prefs.edit { putString("side/$owner", it.name) } },
   onAction={ item, action -> when (action) {
    TripCardAction.ACCEPT_RIDE_OFFER -> item.requestId?.let { vm.respondRideOffer(it, true) }
    TripCardAction.DECLINE_RIDE_OFFER -> item.requestId?.let { vm.respondRideOffer(it, false) }
    TripCardAction.CANCEL_REQUEST -> item.requestId?.let(vm::cancelRequest)
    TripCardAction.ACCEPT_PRICE -> item.bookingId?.let { vm.respondPrice(it, true) }
    TripCardAction.DECLINE_PRICE -> item.bookingId?.let { vm.respondPrice(it, false) }
   } })
  return
 }
 if(bookingId!=null && data!=null && !sos) {
  val booking=data.bookings.firstOrNull {it.id==bookingId}
  val offer=data.offers.firstOrNull {it.tripOfferId==booking?.offerId}
  val trip=data.trips.firstOrNull {it.id==booking?.tripId}
  if(booking!=null && offer!=null) {
   val active=trip?.status=="in_progress" && booking.status=="confirmed"
   var driverName by remember(owner, offer.driverId) { mutableStateOf<String?>(null) }
   LaunchedEffect(owner, offer.driverId) {
    driverName = RideRepository().getPublicProfiles(setOf(offer.driverId)).getOrNull()
     ?.get(offer.driverId)?.displayName?.takeIf { it.isNotBlank() }
   }
   ConfirmedTripTicketScreen(booking.id,back,
    {navigate("chat/booking/${booking.id}")},
    {if(active) navigate("sos_trip/${trip!!.id}")},reservedSeats=booking.seats,
    details=TicketDetails(
     status=stringResource(tripStatusLabel(trip?.status ?: booking.status)),
     departure=booking.departureSnapshot?.let { tripDeparture(it) } ?: "Departure snapshot unavailable",
     // The passenger's own pickup point, which may differ from where the driver starts.
     pickup=booking.pickupPlace()?.name ?: booking.originSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_pickup_missing),
     destination=booking.destinationSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_destination_missing),
     driverName=driverName ?: stringResource(R.string.feed_driver), vehicle=trip?.plate ?: "Vehicle details unavailable",
     passengerName=if(booking.passengerId==owner) "You" else "Passenger",
     costPerSeat=booking.costSnapshot,canSos=active,reference=shortReference(booking.reference,booking.id)),
    onTripControls=trip?.let {{navigate("trip/${it.id}")}},loading=state.loading || state.busy,error=error,
    onImpact=trip?.takeIf { it.status == "completed" && booking.status == "completed" }
     ?.let { finished -> { navigate("trip_impact/${finished.id}") } },
    onCancelBooking=if(booking.tripId==null && booking.status in setOf("pending","price_proposed","confirmed") && booking.passengerId==owner) {{vm.cancelBooking(booking.id)}} else null,
    waitingForDriver=booking.status=="pending",
    proposedPrice=booking.proposedCost?.takeIf { booking.status=="price_proposed" },
    onPriceAnswer={ accept -> vm.respondPrice(booking.id, accept) })
   return
  }
 }
 // B-39: the SOS page scrolls by itself, so it is shown on its own, never inside the scrolling
 // Trip details page (a scroll inside a scroll crashed the app after holding SOS).
 if (sos && data != null) {
  val sosTrip = data.trips.firstOrNull { it.id == tripId }
  val sosOffer = sosTrip?.let { t -> data.offers.firstOrNull { it.tripOfferId == t.offerId } }
  val participant = sosTrip != null && (sosTrip.driverId == owner || data.bookings.any { it.tripId == sosTrip.id && it.passengerId == owner })
  if (sosTrip?.status == "in_progress" && sosOffer != null && participant) {
   LiveSosPanel(repository = repo, trip = sosTrip, offer = sosOffer, back = back, prepared = sosPrepared, emergencyContact = emergencyContact)
   return
  }
 }
 RidePage {
  Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
   Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.weight(1f)) { RideHeader(stringResource(R.string.trip_details_title), back) }
    IconButton(vm::refresh, Modifier.padding(top = 38.dp), enabled = !state.loading && !state.busy) {
     Icon(Icons.Default.Refresh, stringResource(R.string.trip_refresh), tint = RideInk.brandInk)
    }
   }
   if (state.loading || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
   if (data == null) error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
   if (data != null) {
    val bookings = data.bookings.filter { bookingId == null || it.id == bookingId }
    if (bookingId != null && bookings.isEmpty()) Text(stringResource(R.string.trip_booking_not_found))
    val booking = if (bookingId != null) bookings.firstOrNull()
     else tripId?.let { id -> data.bookings.firstOrNull { it.tripId == id && it.passengerId == owner } }
    val trip = data.trips.firstOrNull { it.id == (tripId ?: booking?.tripId) || (offerId != null && it.offerId == offerId) }
    val offer = data.offers.firstOrNull { it.tripOfferId == (trip?.offerId ?: booking?.offerId ?: offerId) }
    val dash = stringResource(R.string.trip_record_not_recorded)
    val place = { id: String? -> id?.let { CampusLocationProvider.findById(it)?.name ?: it } ?: dash }
    val money = { value: Double -> String.format(java.util.Locale.getDefault(), "RM %.2f", value) }
    if (offer == null) {
     if (trip == null) Text(stringResource(R.string.trip_record_not_found))
     else {
      // FR4.1: a stored trip record stays readable even when its offer is gone.
      StatusPill(tripStatusLabel(trip.status))
      TripRecordCard(owner, trip, data.bookings, showRoute = true)
      Text(stringResource(R.string.trip_record_offer_gone), style = MaterialTheme.typography.bodySmall, color = RideMuted.brandInk)
     }
    } else {
     val isDriver = offer.driverId == owner
     val enabled = !state.busy && !state.loading
     val actions = permittedActions(owner, offer, booking, trip)
     StatusPill(tripStatusLabel(trip?.status ?: booking?.status ?: offer.status))
     TripCard {
      TripDeparture(tripDepartureFull(offer.departureTime))
      // A passenger sees their own pickup point; the driver sees where the ride starts.
      TripStop(stringResource(R.string.trip_label_pickup),
       booking?.takeIf { !isDriver }?.pickupPlace()?.name ?: place(offer.originZone), destination = false)
      TripStop(stringResource(R.string.trip_label_destination), place(offer.destinationZone), destination = true)
      HorizontalDivider(color = Color(0xFFF0CBBB))
      if (isDriver) {
       val riders = data.bookings.filter { it.offerId == offer.tripOfferId && it.status in setOf("confirmed", "completed") }
       TripInfoRow(stringResource(R.string.trip_label_seats_booked), riders.sumOf { it.seats }.toString())
       TripInfoRow(stringResource(R.string.trip_label_seats_left), offer.availableSeats.toString())
       TripInfoRow(stringResource(R.string.trip_label_contribution), stringResource(R.string.trip_per_seat, money(offer.costPerSeat)))
      } else booking?.let {
       TripInfoRow(stringResource(R.string.trip_label_seats), it.seats.toString())
       val cost = it.costSnapshot
       if (cost == null) TripInfoRow(stringResource(R.string.trip_label_contribution), stringResource(R.string.booking_snapshot_missing))
       else {
        TripInfoRow(stringResource(R.string.trip_label_contribution), stringResource(R.string.trip_per_seat, money(cost)))
        TripInfoRow(stringResource(R.string.trip_label_total), money(cost * it.seats))
       }
       TripInfoRow(stringResource(R.string.trip_label_booking_ref), shortReference(it.reference, it.id))
      }
     }
     trip?.let { record ->
      TripRecordCard(owner, record, data.bookings)
      if (record.status == "completed" && record.distanceKm != null && record.passengerCount != null && record.co2SavedKg != null) {
       TripCard { Text(stringResource(R.string.booking_completed_impact, record.distanceKm, record.passengerCount, record.co2SavedKg)) }
      }
     }

     // B-18: the driver answers bookings that are waiting for them.
     if (isDriver && trip == null) {
      val waiting = data.bookings.filter { it.offerId == offer.tripOfferId && it.status == "pending" }
      if (waiting.isNotEmpty()) PendingBookingsCard(waiting, offer, enabled, vm::respondBooking)
     }

     // Main lifecycle step, one black button. B-22: a step that is waiting for something else is
     // greyed out with the reason, instead of failing after the tap.
     actions.filter { it != TripAction.CANCEL }.forEach { action ->
      val label = when (action) {
       TripAction.START -> R.string.trip_action_start
       TripAction.CONFIRM_END -> R.string.trip_action_confirm_end
       else -> R.string.trip_action_complete
      }
      val blocked = lifecycleBlocker(action, offer, trip, data.bookings)
      RideAction(stringResource(label), enabled = enabled && blocked == null) {
       val actionId = if (action == TripAction.START) offer.tripOfferId!! else trip!!.id
       vm.act(action, actionId) { if (action == TripAction.COMPLETE) navigate("trip_impact/$actionId") }
      }
      blocked?.let { (reason, arg) ->
       Text(if (arg != null) stringResource(reason, arg) else stringResource(reason), color = RideMuted.brandInk, fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
      }
     }
     if (trip != null && trip.status == "completed") {
      RatingEligibility.eligibleReviewees(currentUserId = owner, trip = trip, bookings = data.bookings).forEach { revieweeId ->
       RideAction(stringResource(R.string.trip_rate)) { navigate("review_trip/${trip.id}/$revieweeId") }
      }
     }
     if (trip?.status == "completed" && (trip.driverId == owner || booking?.status == "completed")) {
      TripSecondaryAction(stringResource(R.string.impact_view_trip)) { navigate("trip_impact/${trip.id}") }
     }

     // Conversations.
     if (trip != null) TripSecondaryAction(stringResource(R.string.trip_conversation)) { navigate("chat/trip/${trip.id}") }
     else booking?.let { TripSecondaryAction(stringResource(R.string.trip_message_driver)) { navigate("chat/booking/${it.id}") } }
     if (isDriver) {
      data.bookings.filter { it.offerId == offer.tripOfferId && it.status in setOf("confirmed", "completed") }
       .forEach { passengerBooking ->
        TripSecondaryAction(stringResource(R.string.chat_message_passenger, shortReference(passengerBooking.reference, passengerBooking.id))) {
         navigate("chat/booking/${passengerBooking.id}")
        }
       }
     }

     // Safety and destructive actions last, in red.
     if (trip?.status == "in_progress" && (trip.driverId == owner || booking?.passengerId == owner)) {
      if (!sos) TripDangerAction(stringResource(R.string.trip_sos)) { navigate("sos_trip/${trip.id}") }
     } else if (sos) Text(stringResource(R.string.trip_sos_unavailable))
     if (TripAction.CANCEL in actions && trip != null) {
      TripDangerAction(stringResource(R.string.trip_action_cancel), enabled,
       stringResource(R.string.trip_cancel_trip_title), stringResource(R.string.trip_cancel_trip_body)) {
       vm.act(TripAction.CANCEL, trip.id)
      }
     }
     if (isDriver && trip == null && offer.status in setOf(OfferStatus.OPEN, OfferStatus.FULL)) {
      TripDangerAction(stringResource(R.string.trip_cancel_offer), enabled,
       stringResource(R.string.trip_cancel_offer_title), stringResource(R.string.trip_cancel_offer_body)) {
       offer.tripOfferId?.let(vm::cancelOffer)
      }
     }
    }
   }
  }
 }
}

@Composable
fun LiveChatScreen(owner:String,kind:ConversationKind,id:String,back:()->Unit) {
 val context=remember(kind,id){runCatching{ConversationContext(kind,id)}.getOrNull()}
 if(context==null) {FlowDestination("Conversation",back,"Invalid conversation ID.",emptyList());return}
 val repository = remember(owner) { CoordinationRepository(owner) }
 val vm:ChatViewModel=viewModel(key = "$owner/$kind/$id", factory=object:ViewModelProvider.Factory {
  override fun <T:ViewModel> create(modelClass:Class<T>):T {@Suppress("UNCHECKED_CAST") return ChatViewModel(repository,context) as T}
 })
 val state by vm.state.collectAsState()
 val lifecycle=LocalLifecycleOwner.current.lifecycle
 LaunchedEffect(lifecycle, repository, context, vm) {
  lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
   launch {
    while (true) {
     vm.refresh()
     delay(30_000)
    }
   }
   while (true) {
    try {
     repository.observeMessages(context, vm::refresh)
    } catch (cancelled: CancellationException) {
     throw cancelled
    } catch (_: Exception) {
     // The REST refresh continues while Realtime reconnects.
    }
    delay(5_000)
   }
  }
 }
 Column {
  state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
  if(state.failedText!=null) Text("Your unsent message is retained.")
  ChatScreen(back,{},conversationId=kind.name+"/"+id,
   liveMessages=state.messages.map { message ->
    val time = message.sentAt?.let {
     runCatching {
      OffsetDateTime.parse(it).atZoneSameInstant(CAMPUS_ZONE).format(DateTimeFormatter.ofPattern("HH:mm"))
     }.getOrDefault("")
    }.orEmpty()
    ChatMessage(message.content, time, message.senderId == owner)
   },
   sending=state.sending,sendAcknowledgement=state.acknowledgement,onSendMessage=vm::send)
 }
}

/**
 * Bookings waiting for the driver, each with Accept and Reject (B-18). When a passenger's pickup
 * point is not where the driver starts, it is highlighted and the driver can set the price per
 * seat for that booking before accepting (checked against the cap on the server).
 */
@Composable
private fun PendingBookingsCard(
 waiting: List<BookingRecord>,
 offer: com.fopgang.umpooling.data.TripOffer,
 enabled: Boolean,
 respond: (String, Boolean, Double?) -> Unit,
) {
 var names by remember(waiting.map { it.passengerId }) { mutableStateOf<Map<String, String>>(emptyMap()) }
 var cap by remember { mutableStateOf(8.0) }
 LaunchedEffect(waiting.map { it.passengerId }) {
  names = RideRepository().getPublicProfiles(waiting.map { it.passengerId }.toSet()).getOrDefault(emptyMap())
   .mapValues { it.value.displayName.orEmpty() }
  RideRepository().maxCostPerSeat().onSuccess { cap = it }
 }
 val money = { value: Double -> String.format(java.util.Locale.getDefault(), "RM %.2f", value) }
 TripCard {
  TripSectionTitle(stringResource(R.string.trip_pending_bookings_title))
  Text(stringResource(R.string.trip_pending_bookings_hint), color = RideMuted.brandInk, fontSize = 13.sp)
  waiting.forEachIndexed { index, booking ->
   val pickup = booking.pickupPlace()
   val differs = pickup != null && pickup.id != offer.originZone
   var price by rememberSaveable(booking.id) { mutableStateOf(booking.costSnapshot ?: offer.costPerSeat) }
   HorizontalDivider(color = Color(0xFFF0CBBB))
   TripInfoRow(names[booking.passengerId]?.takeIf { it.isNotBlank() } ?: stringResource(R.string.trip_record_passenger_n, index + 1),
    androidx.compose.ui.res.pluralStringResource(R.plurals.home_seats, booking.seats, booking.seats))
   TripInfoRow(stringResource(R.string.trip_label_pickup_point), pickup?.name ?: place(offer.originZone))
   if (differs) {
    Text(stringResource(R.string.trip_pickup_differs, place(offer.originZone)), color = Color(0xFFAB4934), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Row(verticalAlignment = Alignment.CenterVertically) {
     Text(stringResource(R.string.trip_price_for_pickup), Modifier.weight(1f), color = RideMuted.brandInk, fontSize = 13.sp, fontWeight = FontWeight.Bold)
     OutlinedButton({ price = (price - .5).coerceAtLeast(0.0) }, Modifier.size(40.dp), enabled = enabled && price > 0,
      shape = androidx.compose.foundation.shape.CircleShape, contentPadding = PaddingValues(0.dp)) { Text("−") }
     Text(money(price), Modifier.padding(horizontal = 12.dp), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
     OutlinedButton({ price = (price + .5).coerceAtMost(cap) }, Modifier.size(40.dp), enabled = enabled && price < cap,
      shape = androidx.compose.foundation.shape.CircleShape, contentPadding = PaddingValues(0.dp)) { Text("+") }
    }
   }
   Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(Modifier.weight(1f)) { TripSecondaryAction(stringResource(R.string.trip_reject), enabled) { respond(booking.id, false, null) } }
    Box(Modifier.weight(1f)) { RideAction(stringResource(R.string.trip_accept), enabled = enabled) {
     respond(booking.id, true, price.takeIf { differs && it != (booking.costSnapshot ?: offer.costPerSeat) })
    } }
   }
  }
 }
}

private fun place(zone: String?): String = zone?.let { CampusLocationProvider.findById(it)?.name ?: it } ?: "-"
