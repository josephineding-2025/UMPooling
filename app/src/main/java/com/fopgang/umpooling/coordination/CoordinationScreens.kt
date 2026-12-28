package com.fopgang.umpooling.coordination

import androidx.compose.runtime.*
import androidx.compose.ui.focus.focusRequester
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
 // A new ride update (passenger confirmed, driver arrived, ...) reloads the open screen at once.
 LaunchedEffect(vm) { com.fopgang.umpooling.notifications.InboxLive.inserts.collect { vm.refresh() } }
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
   // B-36: the code the driver types to start; needed only while the passenger is not picked up yet.
   val needsCode = booking.status == "confirmed" && booking.pickedUpAt == null && booking.passengerId == owner &&
    trip?.status != "completed" && trip?.status != "cancelled"
   var startCode by remember(owner) { mutableStateOf<String?>(null) }
   LaunchedEffect(owner, needsCode) { if (needsCode && startCode == null) startCode = repo.myStartCode().getOrNull() }
   // The car to look for at pickup, once the driver has accepted (migration 31).
   val car by produceState<String?>(null, booking.offerId, booking.status, trip?.plate) {
    value = if (booking.status in setOf("confirmed", "completed")) repo.rideVehicle(booking.offerId).getOrNull()?.describe(trip?.plate) else null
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
     driverName=driverName ?: stringResource(R.string.feed_driver), vehicle=car ?: trip?.plate ?: stringResource(R.string.ticket_vehicle_at_start),
     passengerName=if(booking.passengerId==owner) "You" else "Passenger",
     costPerSeat=booking.costSnapshot,canSos=active,reference=shortReference(booking.reference,booking.id)),
    onTripControls=trip?.let {{navigate("trip/${it.id}")}},loading=state.loading || state.busy,error=error,
    onImpact=trip?.takeIf { it.status == "completed" && booking.status == "completed" }
     ?.let { finished -> { navigate("trip_impact/${finished.id}") } },
    onCancelBooking=if(booking.tripId==null && booking.status in setOf("pending","price_proposed","confirmed") && booking.passengerId==owner) {{vm.cancelBooking(booking.id)}} else null,
    waitingForDriver=booking.status=="pending",
    proposedPrice=booking.proposedCost?.takeIf { booking.status=="price_proposed" },
    onPriceAnswer={ accept -> vm.respondPrice(booking.id, accept) },
    startCode=startCode?.takeIf { needsCode },
    progress=when {
     booking.status != "confirmed" || trip?.status == "completed" -> null
     booking.pickedUpAt != null -> R.string.ticket_progress_picked_up
     booking.driverArrivedAt != null -> R.string.ticket_progress_arrived
     offer.onTheWayAt != null -> R.string.ticket_progress_on_the_way
     else -> null
    })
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
    // U-02 (usability tests, 3 of 8 had to scroll for it): during an active trip SOS is the first
    // action on the page, visible without scrolling.
    val inTrip = trip?.status == "in_progress" && (trip.driverId == owner || booking?.passengerId == owner)
    if (inTrip && !sos) TripDangerAction(stringResource(R.string.trip_sos)) { navigate("sos_trip/${trip!!.id}") }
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
       // The passenger sees which car to look for once the driver has accepted (migration 31).
       val car by produceState<String?>(null, it.offerId, it.status, trip?.plate) {
        value = if (it.status in setOf("confirmed", "completed")) repo.rideVehicle(it.offerId).getOrNull()?.describe(trip?.plate) else null
       }
       car?.let { c -> TripInfoRow(stringResource(R.string.trip_label_vehicle), c) }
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
     // B-34 to B-36: on the way, arrived and start codes, before the trip and for later pickups during it.
     if (isDriver && (trip == null || trip.status == "in_progress") && offer.status in setOf(OfferStatus.OPEN, OfferStatus.FULL)) {
      val riders = data.bookings.filter { it.offerId == offer.tripOfferId && it.status == "confirmed" && (trip == null || it.tripId == trip.id) }
      val opensAt = runCatching { java.time.OffsetDateTime.parse(offer.departureTime).toInstant().minus(java.time.Duration.ofHours(2)) }.getOrNull()
      if (riders.isNotEmpty()) PickupsCard(riders, offer, tripStarted = trip != null, enabled = enabled, opensAt = opensAt,
       onTheWay = { offer.tripOfferId?.let(vm::driverOnTheWay) }, arrived = vm::driverArrived, confirm = vm::confirmPickup)
     }
     // B-37: one side has confirmed the end; the trip finishes when the other side does too.
     if (trip?.status == "in_progress") {
      val waitingNote = when {
       isDriver && trip.driverEndedAt != null -> R.string.trip_ended_waiting_passengers
       !isDriver && booking?.status == "completed" -> R.string.trip_ended_waiting_driver
       else -> null
      }
      waitingNote?.let { TripCard { Text(stringResource(it), color = RideInk.brandInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) } }
     }

     // Main lifecycle step, one black button. B-22: a step that is waiting for something else is
     // greyed out with the reason, instead of failing after the tap.
     actions.filter { it != TripAction.CANCEL }.forEach { action ->
      val label = when (action) {
       TripAction.START -> R.string.trip_action_start
       TripAction.CONFIRM_END -> R.string.trip_action_confirm_end
       else -> if (trip?.driverEndedAt == null) R.string.trip_action_end else R.string.trip_action_finish_now
      }
      val blocked = lifecycleBlocker(action, offer, trip, data.bookings, booking = booking)
      RideAction(stringResource(label), enabled = enabled && blocked == null) {
       val actionId = if (action == TripAction.START) offer.tripOfferId!! else trip!!.id
       // The driver sees the CO2 summary as soon as the trip is finished (both sides confirmed).
       vm.act(action, actionId) { passengers -> if (action == TripAction.COMPLETE && passengers > 0) navigate("trip_impact/$actionId") }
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

     // Destructive actions last, in red (SOS is pinned at the top during a trip, U-02).
     if (sos && !inTrip) Text(stringResource(R.string.trip_sos_unavailable))
     if (TripAction.CANCEL in actions && trip != null) {
      TripDangerAction(stringResource(R.string.trip_action_cancel), enabled,
       stringResource(R.string.trip_cancel_trip_title), stringResource(R.string.trip_cancel_trip_body)) {
       vm.act(TripAction.CANCEL, trip.id)
      }
     }
     if (isDriver && trip == null && offer.status in setOf(OfferStatus.OPEN, OfferStatus.FULL)) {
      // B-51: an offer past its departure time is expired - label it and take no actions on it.
      val expired = runCatching { java.time.OffsetDateTime.parse(offer.departureTime).toInstant() }
       .getOrNull()?.isBefore(java.time.Instant.now()) == true
      if (expired) {
       TripCard { Text(stringResource(R.string.trip_offer_expired_note), color = RideInk.brandInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
      } else {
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
 // B-33: the header names the other person (or the passengers, for the driver of a trip chat) and the ride.
 var header by remember(kind, id) { mutableStateOf<Pair<String, String>?>(null) }
 val locale = LocalConfiguration.current.locales[0]
 val fallbackName = stringResource(R.string.inbox_someone)
 LaunchedEffect(owner, kind, id) {
  repository.load().onSuccess { data ->
   val booking = if (kind == ConversationKind.BOOKING) data.bookings.firstOrNull { it.id == id } else null
   val trip = if (kind == ConversationKind.TRIP) data.trips.firstOrNull { it.id == id } else data.trips.firstOrNull { it.id == booking?.tripId }
   val offer = data.offers.firstOrNull { it.tripOfferId == (booking?.offerId ?: trip?.offerId) } ?: return@onSuccess
   val others = if (offer.driverId == owner) {
    data.bookings.filter { b -> if (booking != null) b.id == booking.id else b.tripId == trip?.id && b.status in setOf("confirmed", "completed") }
     .map { it.passengerId }.distinct()
   } else listOf(offer.driverId)
   val names = RideRepository().getPublicProfiles(others.toSet()).getOrNull().orEmpty()
   val title = others.map { names[it]?.displayName?.takeIf { n -> n.isNotBlank() } ?: fallbackName }.joinToString(", ")
   val route = listOf(place(offer.originZone), place(offer.destinationZone)).joinToString(" → ")
   header = title to "$route · ${tripDeparture(offer.departureTime, locale)}"
  }
 }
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
   sending=state.sending,sendAcknowledgement=state.acknowledgement,onSendMessage=vm::send,
   title=header?.first, subtitle=header?.second)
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

private fun clockTime(value: String?, locale: java.util.Locale): String? = value?.let {
 runCatching { java.time.OffsetDateTime.parse(it).atZoneSameInstant(com.fopgang.umpooling.booking.CAMPUS_ZONE)
  .format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", locale)) }.getOrNull()
}

/**
 * B-34, B-35, B-36: the driver tells the passengers they have left ("I'm on my way"), marks
 * arrival at each pickup point and enters each passenger's start code. The server checks the code.
 */
@Composable
private fun PickupsCard(
 riders: List<BookingRecord>,
 offer: com.fopgang.umpooling.data.TripOffer,
 tripStarted: Boolean,
 enabled: Boolean,
 /** Before this time (2 hours before departure) the pickup steps are not open yet. */
 opensAt: java.time.Instant?,
 onTheWay: () -> Unit,
 arrived: (String) -> Unit,
 confirm: (String, String) -> Unit,
) {
 val locale = LocalConfiguration.current.locales[0]
 var names by remember(riders.map { it.passengerId }) { mutableStateOf<Map<String, String>>(emptyMap()) }
 LaunchedEffect(riders.map { it.passengerId }) {
  names = RideRepository().getPublicProfiles(riders.map { it.passengerId }.toSet()).getOrDefault(emptyMap())
   .mapValues { it.value.displayName.orEmpty() }
 }
 var codeFor by remember { mutableStateOf<Pair<BookingRecord, String>?>(null) }
 val tooEarly = !tripStarted && opensAt != null && java.time.Instant.now().isBefore(opensAt)
 @Suppress("NAME_SHADOWING") val enabled = enabled && !tooEarly
 TripCard {
  TripSectionTitle(stringResource(R.string.pickup_title))
  if (tooEarly) Text(stringResource(R.string.pickup_too_early, opensAt!!.atZone(com.fopgang.umpooling.booking.CAMPUS_ZONE)
   .format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM, h:mm a", locale))), color = RideMuted.brandInk, fontSize = 13.sp)
  else if (!tripStarted) {
   val since = clockTime(offer.onTheWayAt, locale)
   if (since == null) {
    Text(stringResource(R.string.pickup_on_the_way_hint), color = RideMuted.brandInk, fontSize = 13.sp)
    RideAction(stringResource(R.string.pickup_on_the_way), enabled = enabled) { onTheWay() }
   } else Text(stringResource(R.string.pickup_on_the_way_since, since), color = Color(0xFF2F6B4F), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
  }
  riders.forEachIndexed { index, booking ->
   val name = names[booking.passengerId]?.takeIf { it.isNotBlank() } ?: stringResource(R.string.trip_record_passenger_n, index + 1)
   HorizontalDivider(color = Color(0xFFF0CBBB))
   Row(verticalAlignment = Alignment.CenterVertically) {
    Text(name, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RideInk.brandInk)
    val (label, tone) = when {
     booking.pickedUpAt != null -> R.string.pickup_state_picked_up to Color(0xFFD9F0E3)
     booking.driverArrivedAt != null -> R.string.pickup_state_arrived to Color(0xFFFAD0AC)
     else -> R.string.pickup_state_waiting to Color(0xFFF3E7E2)
    }
    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = tone) {
     Text(stringResource(label), Modifier.padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RideInk)
    }
   }
   TripInfoRow(stringResource(R.string.trip_label_pickup_point), booking.pickupPlace()?.name ?: place(offer.originZone))
   if (booking.pickedUpAt == null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    if (booking.driverArrivedAt == null) Box(Modifier.weight(1f)) {
     TripSecondaryAction(stringResource(R.string.pickup_arrived), enabled) { arrived(booking.id) }
    }
    Box(Modifier.weight(1f)) { RideAction(stringResource(R.string.pickup_enter_code), enabled = enabled) { codeFor = booking to name } }
   }
  }
 }
 codeFor?.let { (booking, name) ->
  var code by rememberSaveable(booking.id) { mutableStateOf("") }
  val focus = remember { androidx.compose.ui.focus.FocusRequester() }
  LaunchedEffect(booking.id) { focus.requestFocus() }
  AlertDialog(onDismissRequest = { codeFor = null },
   title = { Text(stringResource(R.string.pickup_code_title)) },
   text = {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
     Text(stringResource(R.string.pickup_code_body, name))
     OutlinedTextField(code, { value -> code = value.filter { it.isLetterOrDigit() }.take(4).uppercase() },
      label = { Text(stringResource(R.string.pickup_code_label)) }, singleLine = true,
      modifier = Modifier.focusRequester(focus),
      textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp),
      keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
       capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters,
       keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
       imeAction = androidx.compose.ui.text.input.ImeAction.Done),
      keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = {
       if (code.length == 4) { confirm(booking.id, code); codeFor = null }
      }))
    }
   },
   confirmButton = { TextButton({ confirm(booking.id, code); codeFor = null }, enabled = code.length == 4) { Text(stringResource(R.string.pickup_code_confirm)) } },
   dismissButton = { TextButton({ codeFor = null }) { Text(stringResource(R.string.gate_not_now)) } })
 }
}
