package com.fopgang.umpooling.coordination

import androidx.compose.runtime.*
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
    emergencyContact: EmergencyContact? = null
) {
 val repo=remember(owner){CoordinationRepository(owner)}
 val vm:CoordinationViewModel=viewModel(factory=object:ViewModelProvider.Factory {
  override fun <T:ViewModel> create(modelClass:Class<T>):T { @Suppress("UNCHECKED_CAST") return CoordinationViewModel(repo) as T }
 })
 val state by vm.state.collectAsState()
 val lifecycle=LocalLifecycleOwner.current.lifecycle
 LaunchedEffect(lifecycle,owner,bookingId,tripId,offerId) {lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){while(true){vm.refresh();delay(10000)}}}
 val data=state.data
 val error = state.error?.let { stringResource(it) }
 if(bookingId==null && tripId==null && offerId==null) {
  val locale = LocalConfiguration.current.locales[0]
  MyTripsScreen(data?.myTripItems(owner, locale).orEmpty(),navigate,loading=state.loading,error=error,refresh=vm::refresh)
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
     pickup=booking.originSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_pickup_missing),
     destination=booking.destinationSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_destination_missing),
     driverName=driverName ?: stringResource(R.string.feed_driver), vehicle=trip?.plate ?: "Vehicle details unavailable",
     passengerName=if(booking.passengerId==owner) "You" else "Passenger",
     costPerSeat=booking.costSnapshot,canSos=active,reference=shortReference(booking.reference,booking.id)),
    onTripControls=trip?.let {{navigate("trip/${it.id}")}},loading=state.loading || state.busy,error=error,
    onImpact=trip?.takeIf { it.status == "completed" && booking.status == "completed" }
     ?.let { finished -> { navigate("trip_impact/${finished.id}") } },
    onCancelBooking=if(booking.tripId==null && booking.status=="confirmed" && booking.passengerId==owner) {{vm.cancelBooking(booking.id)}} else null)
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
   error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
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
      Column {
       Text(stringResource(R.string.trip_label_departure), color = RideMuted.brandInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
       Text(tripDepartureFull(offer.departureTime), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
      }
      TripStop(stringResource(R.string.trip_label_pickup), place(offer.originZone), destination = false)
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

     // Main lifecycle step, one black button.
     actions.filter { it != TripAction.CANCEL }.forEach { action ->
      val label = when (action) {
       TripAction.START -> R.string.trip_action_start
       TripAction.CONFIRM_END -> R.string.trip_action_confirm_end
       else -> R.string.trip_action_complete
      }
      RideAction(stringResource(label), enabled = enabled) {
       val actionId = if (action == TripAction.START) offer.tripOfferId!! else trip!!.id
       vm.act(action, actionId) { if (action == TripAction.COMPLETE) navigate("trip_impact/$actionId") }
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
      if (sos) LiveSosPanel(repository = repo, trip = trip, offer = offer, back = back, prepared = sosPrepared, emergencyContact = emergencyContact)
      else TripDangerAction(stringResource(R.string.trip_sos)) { navigate("sos_trip/${trip.id}") }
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
