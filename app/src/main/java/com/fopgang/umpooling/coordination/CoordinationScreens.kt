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
     status=trip?.status ?: booking.status,
     departure=booking.departureSnapshot?.let { tripDeparture(it) } ?: "Departure snapshot unavailable",
     pickup=booking.originSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_pickup_missing),
     destination=booking.destinationSnapshot?.let { CampusLocationProvider.findById(it)?.name ?: it }
      ?: stringResource(R.string.trips_destination_missing),
     driverName=driverName ?: stringResource(R.string.feed_driver), vehicle=trip?.plate ?: "Vehicle details unavailable",
     passengerName=if(booking.passengerId==owner) "You" else "Passenger",
     costPerSeat=booking.costSnapshot,canSos=active,reference=booking.reference),
    onTripControls=trip?.let {{navigate("trip/${it.id}")}},loading=state.loading || state.busy,error=error,
    onImpact=trip?.takeIf { it.status == "completed" && booking.status == "completed" }
     ?.let { finished -> { navigate("trip_impact/${finished.id}") } },
    onCancelBooking=if(booking.tripId==null && booking.status=="confirmed" && booking.passengerId==owner) {{vm.cancelBooking(booking.id)}} else null)
   return
  }
 }
 RidePage {
  Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
   RideHeader("Trip Details",back)
   if(state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
   error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
   RideAction("Refresh",enabled=!state.loading && !state.busy,action=vm::refresh)
   if(data!=null) {
    val bookings=data.bookings.filter {bookingId==null || it.id==bookingId}
    if(bookingId!=null && bookings.isEmpty()) Text("Booking not found or access denied.")
     val booking = if (bookingId != null) bookings.firstOrNull()
      else tripId?.let { id -> data.bookings.firstOrNull { it.tripId == id && it.passengerId == owner } }
     val trip=data.trips.firstOrNull {it.id==(tripId ?: booking?.tripId) || (offerId!=null && it.offerId==offerId)}
     val offer=data.offers.firstOrNull {it.tripOfferId==(trip?.offerId ?: booking?.offerId ?: offerId)}
if (offer == null) {
    if (trip == null) {
        Text("Trip not found or access denied.")
    } else {
        // FR4.1: A stored trip record remains readable
        // even when its original offer is unavailable.
        Glass {
            Text(
                "Trip Record",
                style = MaterialTheme.typography.titleMedium
            )

            Text("Trip ID: ${trip.id}")
            Text("Vehicle registration: ${trip.plate ?: "Not available"}")
            Text("Origin zone: ${trip.originZone ?: "Not recorded"}")
            Text("Destination zone: ${trip.destinationZone ?: "Not recorded"}")
            Text("Driver ID: ${trip.driverId}")

            val passengerIds = data.bookings
                .filter {
                    it.tripId == trip.id &&
                        it.status in setOf("confirmed", "completed", "no_show")
                }
                .map { it.passengerId }
                .distinct()

            Text(
                "Accessible passenger IDs",
                style = MaterialTheme.typography.titleSmall
            )

            if (passengerIds.isEmpty()) {
                Text("No authorised passenger records available.")
            } else {
                passengerIds.forEach { passengerId ->
                    Text(passengerId)
                }
            }

            Text(
                "Only passenger records you are authorised to view are shown.",
                style = MaterialTheme.typography.bodySmall
            )

            Text("Start time (MYT): ${tripRecordTime(trip.startTime)}")

            val endTimeLabel = if (
                trip.endTime == null && trip.status == "in_progress"
            ) {
                "Trip in progress"
            } else {
                tripRecordTime(trip.endTime)
            }

            Text("End time (MYT): $endTimeLabel")
            Text("Status: ${trip.status}")

            Text(
                "Trip offer unavailable. Showing stored trip details only.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
} else {
      Glass {
       Text("${offer.originZone ?: "Pickup"} â†’ ${offer.destinationZone ?: "Destination"}")
       Text("Departure: ${offer.departureTime}")
       Text("Status: ${trip?.status ?: booking?.status ?: offer.status}")
       booking?.let {
        if (it.costSnapshot==null) Text(stringResource(R.string.booking_snapshot_missing))
        else Text(stringResource(R.string.booking_snapshot_total,it.costSnapshot))
        Text("Booking: ${it.reference ?: it.id}")
}
trip?.let { record ->
    HorizontalDivider()

    Text(
        text = "Trip Record",
        style = MaterialTheme.typography.titleMedium
    )

    Text("Trip ID: ${record.id}")
    Text("Vehicle registration: ${record.plate ?: "Not available"}")

    Text("Origin zone: ${record.originZone ?: "Not recorded"}")
    Text("Destination zone: ${record.destinationZone ?: "Not recorded"}")

    Text("Driver ID: ${record.driverId}")

    val passengerIds = data.bookings
        .filter { it.tripId == record.id && it.status in setOf(
            "confirmed", "completed", "no_show"
        ) }
        .map { it.passengerId }
        .distinct()
Text(
    text = "Accessible passenger IDs",
    style = MaterialTheme.typography.titleSmall
)

if (passengerIds.isEmpty()) {
    Text("No authorised passenger records available.")
} else {
    passengerIds.forEach { passengerId ->
        Text(passengerId)
    }
}

Text(
    text = "Only passenger records you are authorised to view are shown.",
    style = MaterialTheme.typography.bodySmall
)


Text("Start time (MYT): ${tripRecordTime(record.startTime)}")

Text(
    "End time (MYT): " +
        if (record.endTime == null &&
            record.status == "in_progress"
        ) {
            "Trip in progress"
        } else {
            tripRecordTime(record.endTime)
        }
)

    Text("Status: ${record.status}")

    if (
        record.status == "completed" &&
        record.distanceKm != null &&
        record.passengerCount != null &&
        record.co2SavedKg != null
    ) {
        HorizontalDivider()

        Text(
            stringResource(
                R.string.booking_completed_impact,
                record.distanceKm,
                record.passengerCount,
                record.co2SavedKg
            )
        )
    }
}
      }
      permittedActions(owner,offer,booking,trip).forEach {action->
       RideAction(when(action){TripAction.START->"Start trip";TripAction.CONFIRM_END->"Confirm trip ended";TripAction.COMPLETE->"Finalize completed trip";TripAction.CANCEL->"Cancel active trip"},
        enabled=!state.busy && !state.loading) {
         val actionId = if(action==TripAction.START) offer.tripOfferId!! else trip!!.id
         vm.act(action, actionId) {
          if (action == TripAction.COMPLETE) navigate("trip_impact/$actionId")
         }
        }
      }
      if (trip?.status == "completed" && (trip.driverId == owner || booking?.status == "completed")) {
       RideAction(stringResource(R.string.impact_view_trip)) { navigate("trip_impact/${trip.id}") }
      }
      if (offer.driverId == owner) {
       data.bookings.filter { it.offerId == offer.tripOfferId && it.status in setOf("confirmed", "completed") }
        .forEach { passengerBooking ->
         val reference = passengerBooking.id.take(8).uppercase()
         RideAction(stringResource(R.string.chat_message_passenger, reference)) {
          navigate("chat/booking/${passengerBooking.id}")
         }
        }
      }
      if (trip != null && trip.status == "completed") {
          val reviewees = RatingEligibility.eligibleReviewees(
              currentUserId = owner,
              trip = trip,
              bookings = data.bookings
          )

          reviewees.forEach { revieweeId ->
              RideAction("Rate & Review") {
                  navigate("review_trip/${trip.id}/$revieweeId")
              }
          }
      }
      if(trip!=null) RideAction("Trip conversation"){navigate("chat/trip/${trip.id}")}
      else booking?.let {RideAction("Message driver"){navigate("chat/booking/${it.id}")}}
      if(trip?.status=="in_progress" && (trip.driverId==owner || booking?.passengerId==owner)) {
       if (sos) {
    LiveSosPanel(
        repository = repo,
        trip = trip,
        offer = offer,
        back = back,
        prepared = sosPrepared,
        emergencyContact = emergencyContact
    )
}
       else RideAction("SOS"){navigate("sos_trip/${trip.id}")}
      } else if(sos) Text("SOS is available only during an active trip.")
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
