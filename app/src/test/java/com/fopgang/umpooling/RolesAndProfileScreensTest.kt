package com.fopgang.umpooling

import com.fopgang.umpooling.coordination.BookingRecord
import com.fopgang.umpooling.coordination.CoordinationData
import com.fopgang.umpooling.coordination.TripRecord
import com.fopgang.umpooling.data.GeoPoint
import com.fopgang.umpooling.data.TripOffer
import com.fopgang.umpooling.data.UserRole
import com.fopgang.umpooling.profile.ProfileForm
import com.fopgang.umpooling.profile.ReceivedRating
import com.fopgang.umpooling.profile.averageRating
import com.fopgang.umpooling.profile.hasCompleteVehicle
import com.fopgang.umpooling.profile.myRides
import com.fopgang.umpooling.profile.splitRatingComment
import com.fopgang.umpooling.ui.AccessGate
import com.fopgang.umpooling.ui.accessGateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RolesAndProfileScreensTest {

    // ---- B-08, B-09: who may book or offer ----

    @Test fun passengerCannotOfferAndDriverCannotBook() {
        assertEquals(AccessGate.PASSENGER_OFFER, accessGateFor("offer_ride", UserRole.PASSENGERS, hasContact = true))
        listOf("find_ride", "search_rides", "live_offers", "offer_details/abc", "booking_confirmation/abc").forEach {
            assertEquals(it, AccessGate.DRIVER_BOOK, accessGateFor(it, UserRole.DRIVERS, hasContact = true))
        }
        assertNull(accessGateFor("offer_ride", UserRole.DRIVERS, hasContact = true))
        assertNull(accessGateFor("find_ride", UserRole.PASSENGERS, hasContact = true))
    }

    @Test fun bothMayBookAndOffer() {
        assertNull(accessGateFor("offer_ride", UserRole.BOTH, hasContact = true))
        assertNull(accessGateFor("find_ride", UserRole.BOTH, hasContact = true))
    }

    @Test fun staffAnalystOnlyReachesReportNotificationsAndAccount() {
        listOf("find_ride", "offer_ride", "my_trips", "voice", "saved", "my_rides", "tier", "change_role",
            "emergency_contacts", "offer_details/abc", "trip/abc", "my_vehicle?role=both").forEach {
            assertEquals(it, AccessGate.STAFF, accessGateFor(it, UserRole.STAFF_ANALYST, hasContact = true))
        }
        listOf("home", "dashboard", "notifications", "notification_open", "profile", "profile_setup",
            "interface_display", "notification_settings").forEach {
            assertNull(it, accessGateFor(it, UserRole.STAFF_ANALYST, hasContact = false))
        }
    }

    @Test fun bookingAndOfferingNeedAnEmergencyContact() {
        listOf("find_ride", "search_rides", "offer_ride").forEach {
            assertEquals(it, AccessGate.CONTACT, accessGateFor(it, UserRole.BOTH, hasContact = false))
        }
        // Other screens stay open, including the one where the contact is added.
        listOf("home", "profile", "my_trips", "emergency_contacts", "ride_requests").forEach {
            assertNull(it, accessGateFor(it, UserRole.BOTH, hasContact = false))
        }
    }

    @Test fun roleRuleIsShownBeforeTheContactRule() {
        // A Driver without a contact who tries to book is told about the role, which is the real blocker.
        assertEquals(AccessGate.DRIVER_BOOK, accessGateFor("find_ride", UserRole.DRIVERS, hasContact = false))
    }

    // ---- B-06: switching to Driver needs the full vehicle ----

    @Test fun completeVehicleIsTypePlateModelColourAndFuel() {
        val full = ProfileForm(displayName = "Aina", vehicleType = "car", vehiclePlate = "VAB1234",
            vehicleModel = "Myvi", vehicleColour = "Silver", fuelCategory = "petrol")
        assertTrue(full.hasCompleteVehicle())
        assertFalse(full.copy(vehicleColour = "").hasCompleteVehicle())
        assertFalse(full.copy(vehiclePlate = "123").hasCompleteVehicle())
        // A missing name is not a vehicle problem.
        assertTrue(full.copy(displayName = "").hasCompleteVehicle())
    }

    // ---- ride request locations ----

    @Test fun readsPointsFromHexEwkbAndText() {
        // SRID 4326 point (101.6553, 3.1209), little endian, as PostgREST returns geography.
        val hex = "0101000020E6100000" + le(101.6553) + le(3.1209)
        val (lng, lat) = GeoPoint.parse(hex)!!
        assertEquals(101.6553, lng, 1e-9)
        assertEquals(3.1209, lat, 1e-9)
        assertEquals(101.65 to 3.12, GeoPoint.parse("SRID=4326;POINT(101.65 3.12)"))
        assertNull(GeoPoint.parse(null))
        assertNull(GeoPoint.parse("not a point"))
        assertNull(GeoPoint.parse("0102000020E6100000")) // a line, not a point
    }

    @Test fun nearestPlaceNamesARawLocation() {
        val place = com.fopgang.umpooling.data.CampusLocationProvider.allLocations.first { it.lat != null && it.lng != null }
        assertEquals(place.id, GeoPoint.nearestPlace(place.lng!! to place.lat!!)?.id)
        assertNull(GeoPoint.nearestPlace(null))
    }

    @Test fun everyPickupPointNamesItsOwnPlace() {
        // A booking stores the chosen place's pickup point; it must read back as that place (not a neighbour).
        com.fopgang.umpooling.data.CampusLocationProvider.allLocations.filter { it.pickupLat != null && it.pickupLng != null }.forEach { place ->
            assertEquals(place.name, place.id, GeoPoint.nearestPlace(place.pickupLng!! to place.pickupLat!!)?.id)
        }
    }

    private fun le(value: Double): String {
        val bits = java.lang.Double.doubleToLongBits(value)
        return (0 until 8).joinToString("") { "%02X".format((bits shr (8 * it)) and 0xFF) }
    }

    // ---- B-07: My rides and My ratings ----

    private fun trip(id: String, driver: String, status: String = "completed", end: String) =
        TripRecord(id, "offer-$id", driver, status, originZone = "fsktm", destinationZone = "engineering",
            endTime = end, co2SavedKg = 0.4)

    private fun booking(trip: String, passenger: String, status: String = "completed") =
        BookingRecord("b-$trip-$passenger", "offer-$trip", trip, passenger, 1, status)

    @Test fun myRidesListsCompletedTripsIDroveOrRodeNewestFirst() {
        val data = CoordinationData(
            bookings = listOf(booking("t2", "me"), booking("t1", "p1"), booking("t3", "other")),
            offers = emptyList<TripOffer>(),
            trips = listOf(
                trip("t1", driver = "me", end = "2026-12-20T10:00:00+00:00"),
                trip("t2", driver = "d2", end = "2026-12-21T10:00:00+00:00"),
                trip("t3", driver = "d3", end = "2026-12-22T10:00:00+00:00"), // not mine
                trip("t4", driver = "me", status = "in_progress", end = "2026-12-22T11:00:00+00:00"), // not finished
            ),
        )
        val rides = data.myRides("me")
        assertEquals(listOf("t2", "t1"), rides.map { it.tripId })
        assertFalse(rides[0].asDriver)
        assertTrue(rides[1].asDriver)
        assertEquals(listOf("p1"), rides[1].passengerIds)
        assertEquals(0.4, rides[1].co2Kg!!, 1e-9)
    }

    @Test fun averageRatingIsRoundedAndEmptyHasNone() {
        assertNull(averageRating(emptyList()))
        assertEquals(4.7, averageRating(listOf(ReceivedRating(5), ReceivedRating(5), ReceivedRating(4)))!!, 1e-9)
    }

    @Test fun ratingTagsAreSplitFromTheWrittenComment() {
        assertEquals(listOf("punctual", "clean_car") to "Great ride", splitRatingComment("Tags: punctual, clean_car\nGreat ride"))
        assertEquals(emptyList<String>() to "Just text", splitRatingComment("Just text"))
        assertEquals(emptyList<String>() to "", splitRatingComment(null))
    }

    // ---- B-29: parser names to campus places ----

    @Test fun parserNamesResolveToCampusPlaces() {
        val r = com.fopgang.umpooling.data.CampusLocationProvider::resolve
        assertEquals("kk12", r("KK12")?.id)
        assertEquals("kk2", r("Kolej Kediaman 2")?.id)
        assertEquals("fsktm", r("FSKTM")?.id)
        assertEquals("fsktm", r("Computer Science")?.id)
        assertEquals("engineering", r("Faculty of Engineering")?.id)
        assertEquals("main_library", r("Main Library")?.id)
        assertEquals("tiara_damansara", r("Tiara Damansara")?.id)
        assertEquals("lrt_universiti", r("KL Gateway")?.id)
        assertNull(r(""))
        assertNull(r(null))
        assertNull(r("Kuala Lumpur International Airport"))
    }

    @Test fun speechErrorsGetSpecificMessages() {
        assertEquals(R.string.voice_error_permission, com.fopgang.umpooling.ai.speechErrorMessage(android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(R.string.voice_error_network, com.fopgang.umpooling.ai.speechErrorMessage(android.speech.SpeechRecognizer.ERROR_NETWORK))
        assertEquals(R.string.voice_no_speech, com.fopgang.umpooling.ai.speechErrorMessage(android.speech.SpeechRecognizer.ERROR_NO_MATCH))
    }
}
