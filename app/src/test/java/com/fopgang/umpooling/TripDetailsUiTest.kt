package com.fopgang.umpooling

import com.fopgang.umpooling.coordination.shortReference
import com.fopgang.umpooling.coordination.tripErrorFor
import com.fopgang.umpooling.coordination.tripStatusLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class TripDetailsUiTest {
    @Test fun statusesHaveReadableLabels() {
        assertEquals(R.string.trip_status_in_progress, tripStatusLabel("in_progress"))
        assertEquals(R.string.trip_status_open, tripStatusLabel("open"))
        assertEquals(R.string.trip_status_cancelled, tripStatusLabel("cancelled"))
        assertEquals(R.string.trip_status_pending, tripStatusLabel(null))
    }

    @Test fun longReferencesAreShortened() {
        assertEquals("UMP-CAA7F3A5", shortReference("UMP-CAA7F3A5E6F3459DAEE12ABC1B3FAA67", "x"))
        assertEquals("UMP-2841", shortReference("UMP-2841", "x"))
        assertEquals("UMP-0D513DF5", shortReference(null, "0d513df5-1111-2222-3333-444455556666"))
    }

    @Test fun serverRulesBecomeSpecificMessages() {
        val fallback = R.string.trips_error_update
        assertEquals(R.string.trip_error_too_early, tripErrorFor(Exception("ERROR: Too early to start this trip"), fallback))
        assertEquals(R.string.trip_error_no_passengers, tripErrorFor(Exception("There are no confirmed bookings to start"), fallback))
        assertEquals(R.string.trip_error_wait_passenger,
            tripErrorFor(Exception("At least one passenger must confirm the trip end first"), fallback))
        assertEquals(R.string.trip_error_state_changed, tripErrorFor(Exception("Only an open or full offer can be cancelled"), fallback))
        assertEquals(fallback, tripErrorFor(Exception("timeout"), fallback))
    }
}
