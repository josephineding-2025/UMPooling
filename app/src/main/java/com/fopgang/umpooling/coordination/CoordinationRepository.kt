package com.fopgang.umpooling.coordination

import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.*
import com.fopgang.umpooling.data.repository.*
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.*
import java.util.UUID

@Serializable data class BookingRecord(
 @SerialName("booking_id") val id:String,
 @SerialName("trip_offer_id") val offerId:String,
 @SerialName("trip_id") val tripId:String?=null,
 @SerialName("passenger_id") val passengerId:String,
 @SerialName("seats_booked") val seats:Int,
 val status:String,
 @SerialName("booking_reference") val reference:String?=null,
 @SerialName("cost_per_seat_snapshot") val costSnapshot:Double?=null,
 @SerialName("origin_zone_snapshot") val originSnapshot:String?=null,
 @SerialName("destination_zone_snapshot") val destinationSnapshot:String?=null,
 @SerialName("departure_time_snapshot") val departureSnapshot:String?=null,
 /** Where the passenger asked to be picked up (hex EWKB); may differ from the offer's start. */
 @SerialName("pickup_geo") val pickupGeo:String?=null,
 /** A new price the driver proposed; the booking waits ('price_proposed') until the passenger agrees. */
 @SerialName("proposed_cost_per_seat") val proposedCost:Double?=null,
 /** B-34: the driver is at this passenger's pickup point. */
 @SerialName("driver_arrived_at") val driverArrivedAt:String?=null,
 /** B-36: the driver entered this passenger's start code. */
 @SerialName("picked_up_at") val pickedUpAt:String?=null,
)

/** The passenger's own pickup point as a campus place, or null when it is not recorded. */
internal fun BookingRecord.pickupPlace():com.fopgang.umpooling.data.CampusLocation? =
 com.fopgang.umpooling.data.GeoPoint.nearestPlace(com.fopgang.umpooling.data.GeoPoint.parse(pickupGeo))

@Serializable
data class TripRecord(
    @SerialName("trip_id")
    val id: String,

    @SerialName("trip_offer_id")
    val offerId: String,

    @SerialName("driver_id")
    val driverId: String,

    val status: String,

    @SerialName("vehicle_plate_snapshot")
    val plate: String? = null,

    @SerialName("origin_zone")
    val originZone: String? = null,

    @SerialName("destination_zone")
    val destinationZone: String? = null,

    @SerialName("start_time")
    val startTime: String? = null,

    @SerialName("end_time")
    val endTime: String? = null,

    @SerialName("distance_km")
    val distanceKm: Double? = null,

    @SerialName("confirmed_passenger_count")
    val passengerCount: Int? = null,

    @SerialName("co2_saved_kg")
    val co2SavedKg: Double? = null,

    /** B-37: the driver confirmed the trip ended; it finishes once the passengers confirm too. */
    @SerialName("driver_ended_at")
    val driverEndedAt: String? = null,
)
/** Everything the Trips tab and Trip details show. [requests]: the user's own ride requests and those the user offered a ride on. */
data class CoordinationData(
 val bookings:List<BookingRecord>,
 val offers:List<TripOffer>,
 val trips:List<TripRecord>,
 val requests:List<com.fopgang.umpooling.data.RideRequest> = emptyList(),
)
enum class ConversationKind(val column:String) { BOOKING("booking_id"), TRIP("trip_id") }
data class ConversationContext(val kind:ConversationKind,val id:String) {
 init { require(UUID.fromString(id).toString()==id.lowercase()) }
}
enum class TripAction { START, CONFIRM_END, COMPLETE, CANCEL }
fun permittedActions(userId:String,offer:TripOffer,booking:BookingRecord?,trip:TripRecord?):Set<TripAction> = buildSet {
 if(trip!=null && (trip.offerId!=offer.tripOfferId || trip.driverId!=offer.driverId)) return@buildSet
 if(booking!=null && (booking.offerId!=offer.tripOfferId || (trip!=null && booking.tripId!=trip.id))) return@buildSet
 if(offer.driverId==userId) {
  if(trip==null && offer.status in setOf(OfferStatus.OPEN,OfferStatus.FULL)) add(TripAction.START)
  if(trip?.status==TripStatus.IN_PROGRESS) {add(TripAction.COMPLETE);add(TripAction.CANCEL)}
 } else if(booking?.passengerId==userId && booking.status=="confirmed" && trip?.status==TripStatus.IN_PROGRESS) add(TripAction.CONFIRM_END)
}
@Serializable private data class OutgoingMessage(
 @SerialName("message_id") val id:String,
 @SerialName("sender_id") val sender:String,
 val content:String,
 @SerialName("booking_id") val booking:String?=null,
 @SerialName("trip_id") val trip:String?=null,
)
interface ChatGateway {
 suspend fun messages(context:ConversationContext):Result<List<Message>>
 suspend fun send(context:ConversationContext,id:String,text:String):Result<Unit>
}
class CoordinationRepository(val owner:String):ChatGateway {
 private val client get()=SupabaseClientProvider.client
 fun checkOwner() { check(client.auth.currentUserOrNull()?.id==owner) {"Session changed. Sign in again."} }
 suspend fun load():Result<CoordinationData> = suspendRunCatching {
  checkOwner()
  val bookings=client.postgrest["bookings"].select().decodeList<BookingRecord>()
  val trips=client.postgrest["trips"].select().decodeList<TripRecord>()
  val offers=mutableMapOf<String,TripOffer>()
  client.postgrest["trip_offers"].select { filter {eq("driver_id",owner)} }.decodeList<TripOffer>()
   .forEach { offers[it.tripOfferId!!]=it }
  // My ride requests, plus requests I offered one of my rides on (B-13, B-25).
  val requests=client.postgrest["ride_requests"].select { filter { eq("user_id",owner) } }.decodeList<com.fopgang.umpooling.data.RideRequest>() +
   if(offers.isEmpty()) emptyList() else client.postgrest["ride_requests"].select {
    filter { isIn("trip_offer_id",offers.keys.toList()); neq("user_id",owner) }
   }.decodeList<com.fopgang.umpooling.data.RideRequest>()
  (bookings.map {it.offerId}+trips.map {it.offerId}+requests.mapNotNull {it.tripOfferId}).distinct().forEach { id->
   if(id !in offers) client.postgrest["trip_offers"].select {filter {eq("trip_offer_id",id)}}.decodeList<TripOffer>().firstOrNull()?.let {offers[id]=it}
  }
  CoordinationData(bookings,offers.values.toList(),trips,requests.distinctBy { it.requestId })
 }
 suspend fun cancelBooking(id:String):Result<Unit> = suspendRunCatching {
  checkOwner()
  RideRepository().cancelBooking(id).getOrThrow()
  Unit
 }
 /** Driver cancels an open or full offer before the trip starts (server function cancel_offer). */
 suspend fun cancelOffer(id:String):Result<Unit> = suspendRunCatching {
  checkOwner()
  UUID.fromString(id)
  RideRepository().cancelTripOffer(id).getOrThrow()
  Unit
 }
 /** Driver accepts or rejects a passenger's pending booking (B-18). */
 suspend fun respondBooking(id:String,accept:Boolean,costPerSeat:Double?=null):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(id)
  client.postgrest.rpc("respond_booking", kotlinx.serialization.json.buildJsonObject {
   put("p_booking_id", kotlinx.serialization.json.JsonPrimitive(id)); put("p_accept", kotlinx.serialization.json.JsonPrimitive(accept))
   // A price set for a different pickup point (checked against the cap on the server).
   // Always sent (empty when unchanged) so the server picks the 3-argument version.
   put("p_cost_per_seat", costPerSeat?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: kotlinx.serialization.json.JsonNull) })
  Unit
 }
 /** Passenger accepts or declines a new price the driver proposed. */
 suspend fun respondPrice(id:String,accept:Boolean):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(id)
  client.postgrest.rpc("respond_price", kotlinx.serialization.json.buildJsonObject {
   put("p_booking_id", kotlinx.serialization.json.JsonPrimitive(id)); put("p_accept", kotlinx.serialization.json.JsonPrimitive(accept)) })
  Unit
 }
 /** Driver offers one of their open rides on a passenger's request (B-25). */
 suspend fun offerRideForRequest(requestId:String,offerId:String):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(requestId); UUID.fromString(offerId)
  client.postgrest.rpc("offer_ride_for_request", kotlinx.serialization.json.buildJsonObject {
   put("p_request_id", kotlinx.serialization.json.JsonPrimitive(requestId)); put("p_trip_offer_id", kotlinx.serialization.json.JsonPrimitive(offerId)) })
  Unit
 }
 /** Passenger accepts or declines a driver's ride offer on their request (B-25). */
 suspend fun respondRideOffer(requestId:String,accept:Boolean):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(requestId)
  client.postgrest.rpc("respond_ride_offer", kotlinx.serialization.json.buildJsonObject {
   put("p_request_id", kotlinx.serialization.json.JsonPrimitive(requestId)); put("p_accept", kotlinx.serialization.json.JsonPrimitive(accept)) })
  Unit
 }
 /** Passenger cancels a ride request that has no booking yet. */
 suspend fun cancelRequest(requestId:String):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(requestId)
  RideRepository().cancelRideRequest(requestId).getOrThrow()
  Unit
 }
 /** Runs a lifecycle step. For COMPLETE, returns the passenger count once the trip is finished, 0 while passengers still confirm. */
 suspend fun act(action:TripAction,id:String):Result<Int> = suspendRunCatching {
  checkOwner()
  UUID.fromString(id)
  val repository=TripRepository()
  when(action) {
   TripAction.START->{repository.startTrip(id).getOrThrow();0}
   TripAction.CONFIRM_END->{repository.confirmTripEnd(id).getOrThrow();0}
   TripAction.COMPLETE->repository.completeTrip(id).getOrThrow()
   TripAction.CANCEL->{repository.cancelTrip(id).getOrThrow();0}
  }
 }
 /** B-35: the driver leaves for the pickups; confirmed passengers are told. */
 suspend fun driverOnTheWay(offerId:String):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(offerId); TripRepository().driverOnTheWay(offerId).getOrThrow()
 }
 /** B-34: the driver is at this passenger's pickup point. */
 suspend fun driverArrived(bookingId:String):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(bookingId); TripRepository().driverArrived(bookingId).getOrThrow()
 }
 /** B-36: the driver enters the passenger's start code. */
 suspend fun confirmPickup(bookingId:String,code:String):Result<Unit> = suspendRunCatching {
  checkOwner(); UUID.fromString(bookingId); TripRepository().confirmPickup(bookingId,code).getOrThrow()
 }
 suspend fun myStartCode():Result<String> = suspendRunCatching { checkOwner(); TripRepository().myStartCode().getOrThrow() }
 /** The car to look for: shown to the driver and to passengers with a confirmed booking (migration 31). */
 suspend fun rideVehicle(offerId:String):Result<RideVehicle?> = suspendRunCatching {
  checkOwner()
  val raw=client.postgrest.rpc("ride_vehicle",kotlinx.serialization.json.buildJsonObject { put("p_trip_offer_id",kotlinx.serialization.json.JsonPrimitive(offerId)) }).data
  if(raw.isBlank() || raw=="null") null else kotlinx.serialization.json.Json { ignoreUnknownKeys=true }.decodeFromString<RideVehicle>(raw)
 }
 private suspend fun checkConversation(context:ConversationContext) {
  checkOwner()
  when(context.kind) {
   ConversationKind.BOOKING -> client.postgrest["bookings"].select {filter {eq("booking_id",context.id)}}.decodeSingle<BookingRecord>()
   ConversationKind.TRIP -> client.postgrest["trips"].select {filter {eq("trip_id",context.id)}}.decodeSingle<TripRecord>()
  }
 }
 suspend fun observeMessages(context: ConversationContext, refresh: suspend () -> Unit): Unit = coroutineScope {
  checkConversation(context)
  val channel = client.channel("chat:${context.kind.column}:${context.id}:${UUID.randomUUID()}")
  try {
   val changes = channel.postgresChangeFlow<PostgresAction.Insert>("public") {
    table = "messages"
    filter(context.kind.column, FilterOperator.EQ, context.id)
   }
   launch { changes.collect { refresh() } }
   // Postgres Changes does not replay messages missed while disconnected.
   launch { channel.status.filter { it == RealtimeChannel.Status.SUBSCRIBED }.collect { refresh() } }
   channel.subscribe(blockUntilSubscribed = true)
   awaitCancellation()
  } finally {
   withContext(NonCancellable) { client.realtime.removeChannel(channel) }
  }
 }
 override suspend fun messages(context:ConversationContext):Result<List<Message>> = suspendRunCatching {
  checkConversation(context)
  client.postgrest["messages"].select {
   filter { eq(context.kind.column, context.id) }
   order("sent_at", Order.DESCENDING)
   order("message_id", Order.DESCENDING)
  }.decodeList<Message>().asReversed()
 }
 override suspend fun send(context:ConversationContext,id:String,text:String):Result<Unit> = suspendRunCatching {
  checkConversation(context); UUID.fromString(id); require(text.isNotBlank() && text.length<=4000)
  // Retry the same ID. A timed-out successful insert must not create a second message.
  val existing=client.postgrest["messages"].select {filter {eq("message_id",id)}}.decodeList<Message>()
  existing.firstOrNull()?.let { require(it.senderId==owner && it.content==text &&
   it.bookingId==context.id.takeIf {context.kind==ConversationKind.BOOKING} &&
   it.tripId==context.id.takeIf {context.kind==ConversationKind.TRIP}) }
  if(existing.isEmpty()) client.postgrest["messages"].insert(OutgoingMessage(id,owner,text,
   booking=context.id.takeIf {context.kind==ConversationKind.BOOKING},
   trip=context.id.takeIf {context.kind==ConversationKind.TRIP}))
  Unit
 }
 private suspend fun resolveMessage(id:String):String {
  UUID.fromString(id)
  val m=client.postgrest["messages"].select {filter {eq("message_id",id)}}.decodeSingle<Message>()
  return if(m.bookingId!=null) "chat/booking/${m.bookingId}" else "chat/trip/${m.tripId}"
 }
 suspend fun resolveNotification(payload:Map<String,String>):Result<String> = suspendRunCatching {
  checkOwner()
  payload["request_id"]?.let { id ->
   UUID.fromString(id)
   client.postgrest["ride_requests"].select {filter {eq("request_id",id)}}.decodeSingle<RideRequest>()
   return@suspendRunCatching "offer_ride"
  }
  if(payload.containsKey("message_id")) return@suspendRunCatching resolveMessage(payload.getValue("message_id"))
  payload["booking_id"]?.let { id->UUID.fromString(id);client.postgrest["bookings"].select {filter {eq("booking_id",id)}}.decodeSingle<BookingRecord>();return@suspendRunCatching "confirmed_ticket/$id" }
  payload["trip_id"]?.let { id->UUID.fromString(id);client.postgrest["trips"].select {filter {eq("trip_id",id)}}.decodeSingle<TripRecord>();return@suspendRunCatching "trip/$id" }
  payload["trip_offer_id"]?.let { id->UUID.fromString(id);client.postgrest["trip_offers"].select {filter {eq("trip_offer_id",id)}}.decodeSingle<TripOffer>();return@suspendRunCatching "driver_offer/$id" }
  payload["message_id"]?.let { id->
   UUID.fromString(id)
   val m=client.postgrest["messages"].select {filter {eq("message_id",id)}}.decodeSingle<Message>()
   return@suspendRunCatching if(m.bookingId!=null) "chat/booking/${m.bookingId}" else "chat/trip/${m.tripId}"
  }
  payload["alert_id"]?.let { id->
   UUID.fromString(id)
   val row=client.postgrest["sos_alerts"].select {filter {eq("alert_id",id)}}.decodeSingle<kotlinx.serialization.json.JsonObject>()
   val trip=(row["trip_id"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: error("Trip unavailable")
   UUID.fromString(trip)
   return@suspendRunCatching "trip/$trip"
  }
  error("Notification has no supported destination")
 }
}
