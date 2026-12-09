
package com.fopgang.umpooling.safety

import com.fopgang.umpooling.coordination.BookingRecord
import com.fopgang.umpooling.coordination.TripRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingEligibilityTest {

    private val trip = TripRecord(
        id = "trip-1",
        offerId = "offer-1",
        driverId = "driver-1",
        status = "completed"
    )

    private val bookings = listOf(
        BookingRecord(
            id = "booking-1",
            offerId = "offer-1",
            tripId = "trip-1",
            passengerId = "passenger-1",
            seats = 1,
            status = "completed"
        ),
        BookingRecord(
            id = "booking-2",
            offerId = "offer-1",
            tripId = "trip-1",
            passengerId = "passenger-2",
            seats = 1,
            status = "no_show"
        )
    )

    @Test
    fun passengerCanRateDriver() {
        assertEquals(
            listOf("driver-1"),
            RatingEligibility.eligibleReviewees(
                "passenger-1", trip, bookings
            )
        )
    }

    @Test
    fun driverCanRateCompletedPassengerOnly() {
        assertEquals(
            listOf("passenger-1"),
            RatingEligibility.eligibleReviewees(
                "driver-1", trip, bookings
            )
        )
    }

    @Test
    fun noShowPassengerCannotRate() {
        assertTrue(
            RatingEligibility.eligibleReviewees(
                "passenger-2", trip, bookings
            ).isEmpty()
        )
    }

    @Test
    fun incompleteTripCannotBeRated() {
        assertTrue(
            RatingEligibility.eligibleReviewees(
                "passenger-1",
                trip.copy(status = "in_progress"),
                bookings
            ).isEmpty()
        )
    }

    @Test
    fun unrelatedUserCannotRate() {
        assertTrue(
            RatingEligibility.eligibleReviewees(
                "unrelated-user", trip, bookings
            ).isEmpty()
        )
    }
}
