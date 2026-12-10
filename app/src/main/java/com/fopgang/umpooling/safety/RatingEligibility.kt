
package com.fopgang.umpooling.safety

import com.fopgang.umpooling.coordination.BookingRecord
import com.fopgang.umpooling.coordination.TripRecord

/**
 * Determines possible reviewees for display in the Android UI.
 *
 * The server remains responsible for enforcing rating eligibility.
 */
internal object RatingEligibility {

    fun eligibleReviewees(
        currentUserId: String,
        trip: TripRecord,
        bookings: List<BookingRecord>
    ): List<String> {
        if (trip.status != "completed") return emptyList()

        val completedPassengers = bookings
            .filter {
                it.tripId == trip.id &&
                    it.status == "completed" &&
                    it.passengerId != trip.driverId
            }
            .map { it.passengerId }
            .distinct()

        return if (currentUserId == trip.driverId) {
            completedPassengers.filter { it != currentUserId }
        } else if (currentUserId in completedPassengers) {
            listOf(trip.driverId)
        } else {
            emptyList()
        }
    }
}
