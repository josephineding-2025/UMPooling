package com.fopgang.umpooling

import com.fopgang.umpooling.coordination.*
import com.fopgang.umpooling.booking.*
import com.fopgang.umpooling.data.TripOffer
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

class MyTripsStateTest {
    private val offer=TripOffer("offer","driver",4.0,2,"full","2026-11-18T00:15:00Z","College","Faculty")
    private val booking=BookingRecord("booking","offer","trip","passenger",2,"confirmed")
    private val trip=TripRecord("trip","offer","driver","in_progress","WXY 1234")

    @Test fun driverDetailShowsCampusTimeNotUtc() {
        assertEquals("Mon, 21 Dec 2026, 8:15 PM", tripDepartureFull("2026-12-21T12:15:00+00:00", java.util.Locale.US))
    }
    @Test fun activeBookingKeepsTripAndChatContext() {
        val item=CoordinationData(listOf(booking),listOf(offer),listOf(trip)).myTripItems("passenger").single()
        assertEquals(MyTripStatus.Active,item.status)
        assertEquals("sos_trip/trip",item.sosRoute)
        assertEquals("chat/trip/trip",item.chatRoute)
        assertEquals("confirmed_ticket/booking",item.detailRoute)
        assertEquals("WXY 1234",item.vehicle)
    }
    @Test fun cancelledBookingNeverExposesActiveSos() {
        val item=CoordinationData(listOf(booking.copy(status="cancelled")),listOf(offer),listOf(trip))
            .myTripItems("passenger").single()
        assertEquals(MyTripStatus.Cancelled,item.status)
        assertNull(item.sosRoute)
    }
    @Test fun driverOfferUsesOfferIdAndDoesNotClaimPassengerBooking() {
        val item=CoordinationData(emptyList(),listOf(offer),emptyList()).myTripItems("driver").single()
        assertEquals("driver_offer/offer",item.detailRoute)
        assertEquals(R.string.trips_your_offer, item.statusLabelRes)
        assertEquals(MyTripStatus.Pending,item.status)
        assertNull(item.chatRoute)
        assertNull(item.sosRoute)
    }
    @Test fun missingOfferDoesNotFabricateRouteOrPrice() {
        val item=CoordinationData(listOf(booking.copy(tripId=null)),emptyList(),emptyList())
            .myTripItems("passenger").single()
        assertEquals(MyTripStatus.Confirmed,item.status)
        assertNull(item.origin)
        assertNull(item.costPerSeat)
        assertEquals("chat/booking/booking",item.chatRoute)
    }
    // FR4.1-UT01: Completed passenger trip preserves historical snapshots.
    @Test
    fun completedPassengerUsesHistoricalTripSnapshots() {
        val completedTrip = trip.copy(
            status = "completed",
            originZone = "Original College",
            destinationZone = "Original Faculty",
            startTime = "2026-12-10T08:00:00Z",
            endTime = "2026-12-10T08:30:00Z"
        )

        val completedBooking = booking.copy(
            status = "completed",
            originSnapshot = "Booking College",
            destinationSnapshot = "Booking Faculty",
            costSnapshot = 2.50,
            reference = "UMP-TEST-001"
        )

        val item = CoordinationData(
            bookings = listOf(completedBooking),
            offers = listOf(
                offer.copy(
                    originZone = "Changed College",
                    destinationZone = "Changed Faculty",
                    costPerSeat = 4.0
                )
            ),
            trips = listOf(completedTrip)
        ).myTripItems("passenger").single()

        assertEquals(MyTripStatus.Completed, item.status)
        assertEquals("Original College", item.origin)
        assertEquals("Original Faculty", item.destination)
        assertEquals(2.50, item.costPerSeat!!, 0.001)
        assertEquals("UMP-TEST-001", item.reference)
        assertEquals("WXY 1234", item.vehicle)
    }

    // FR4.1-UT02: Completed passengers reach their trip record.
    @Test
    fun completedPassengerOpensTripRecord() {
        val item = CoordinationData(
            bookings = listOf(booking.copy(status = "completed")),
            offers = listOf(offer),
            trips = listOf(trip.copy(status = "completed"))
        ).myTripItems("passenger").single()

        assertEquals(MyTripStatus.Completed, item.status)
        assertEquals("trip/trip", item.detailRoute)
        assertNull(item.sosRoute)
    }

    // FR4.1-UT03: Completed drivers reach the same trip record.
    @Test
    fun completedDriverOpensTripRecord() {
        val item = CoordinationData(
            bookings = listOf(booking.copy(status = "completed")),
            offers = listOf(offer),
            trips = listOf(trip.copy(
                status = "completed",
                originZone = "Historical Origin",
                destinationZone = "Historical Destination"
            ))
        ).myTripItems("driver").single()

        assertEquals(MyTripStatus.Completed, item.status)
        assertEquals("trip/trip", item.detailRoute)
        assertEquals("Historical Origin", item.origin)
        assertEquals("Historical Destination", item.destination)
        assertNull(item.sosRoute)
    }

    // FR4.1-UT04: Existing active-trip behaviour remains unchanged.
    @Test
    fun activePassengerKeepsExistingNavigation() {
        val item = CoordinationData(
            bookings = listOf(booking),
            offers = listOf(offer),
            trips = listOf(trip)
        ).myTripItems("passenger").single()

        assertEquals(MyTripStatus.Active, item.status)
        assertEquals("confirmed_ticket/booking", item.detailRoute)
        assertEquals("sos_trip/trip", item.sosRoute)
    }

    // FR4.1-UT05: Booking snapshots remain usable when an offer is missing.
    @Test
    fun completedTripUsesBookingSnapshotsWhenOfferMissing() {
        val savedBooking = booking.copy(
            status = "completed",
            originSnapshot = "Saved Origin",
            destinationSnapshot = "Saved Destination",
            costSnapshot = 3.0
        )

        val item = CoordinationData(
            bookings = listOf(savedBooking),
            offers = emptyList(),
            trips = listOf(trip.copy(status = "completed"))
        ).myTripItems("passenger").single()

        assertEquals("Saved Origin", item.origin)
        assertEquals("Saved Destination", item.destination)
        assertEquals(3.0, item.costPerSeat!!, 0.001)
        assertEquals("trip/trip", item.detailRoute)
    }

    // FR4.1-UT06: Supabase trip record fields decode correctly.
    @Test
    fun tripRecordDecodesHistoricalSafetyFields() {
        val json = """
            {
                "trip_id": "trip-123",
                "trip_offer_id": "offer-123",
                "driver_id": "driver-123",
                "status": "completed",
                "vehicle_plate_snapshot": "WXY 1234",
                "origin_zone": "KK10",
                "destination_zone": "FSKTM",
                "start_time": "2026-12-10T08:00:00Z",
                "end_time": "2026-12-10T08:30:00Z"
            }
        """.trimIndent()

        val record = Json.decodeFromString<TripRecord>(json)

        assertEquals("trip-123", record.id)
        assertEquals("WXY 1234", record.plate)
        assertEquals("KK10", record.originZone)
        assertEquals("FSKTM", record.destinationZone)
        assertEquals("driver-123", record.driverId)
        assertEquals("2026-12-10T08:00:00Z", record.startTime)
        assertEquals("2026-12-10T08:30:00Z", record.endTime)
    }
    @Test
    fun tripRecordTimeConvertsUtcToMalaysiaTime() {
        val result = tripRecordTime(
            "2026-12-10T08:00:00Z",
            java.util.Locale.ENGLISH
        )

        assertEquals("10 Dec 2026, 4:00 PM", result)
    }

    @Test
    fun missingTripTimeIsNotFabricated() {
        assertNull(tripRecordTime(null))
        assertNull(tripRecordTime(" "))
    }

    @Test
    fun malformedTripTimeIsHandledSafely() {
        assertNull(tripRecordTime("not-a-timestamp"))
    }

    // FR4.1: only recorded bookings on this trip are listed, each passenger once.
    @Test
    fun tripRecordListsRecordedPassengersOnce() {
        val bookings = listOf(
            booking.copy(id = "b1", passengerId = "p1", status = "completed"),
            booking.copy(id = "b2", passengerId = "p1", status = "confirmed"),
            booking.copy(id = "b3", passengerId = "p2", status = "no_show"),
            booking.copy(id = "b4", passengerId = "p3", status = "cancelled"),
            booking.copy(id = "b5", passengerId = "p4", tripId = "other-trip", status = "completed"),
        )
        assertEquals(listOf("p1", "p2"), tripPassengerIds(trip, bookings))
    }
}
