package com.fopgang.umpooling.ai

import com.fopgang.umpooling.booking.FindRideCriteria
import com.fopgang.umpooling.booking.RideLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalTime

/** FR5.1: the assistant asks for each missing detail and understands the answer. */
class VoiceFollowUpTest {
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private val fsktm = VoiceDraft.place("FSKTM")!!

    @Test fun asksForPickupThenDestinationThenTime() {
        var d = VoiceDraft(FindRideCriteria(origin = RideLocation(""), destination = RideLocation("")), "to campus", false, false)
        assertEquals(MissingDetail.ORIGIN, d.missing)
        d = d.answer("kolej 12", now)!!
        assertEquals(MissingDetail.DESTINATION, d.missing)
        d = d.answer("FSKTM", now)!!
        assertEquals(MissingDetail.TIME, d.missing)
        d = d.answer("pukul 5 petang", now)!!
        assertNull(d.missing)
        assertEquals(LocalTime.of(17, 0), d.criteria.departureTime)
    }

    @Test fun anUnknownPlaceIsAskedAgain() {
        val d = VoiceDraft(FindRideCriteria(origin = RideLocation("KLIA airport"), destination = fsktm), "q", true, true)
        assertEquals(MissingDetail.ORIGIN, d.missing) // a name without coordinates is not a known place
        assertNull(d.answer("the moon", now))
    }

    @Test fun timeAnswersAndLeaveNow() {
        val d = VoiceDraft(FindRideCriteria(origin = VoiceDraft.place("KK12")!!, destination = fsktm), "q", true, false)
        assertEquals(LocalTime.of(8, 30), d.answer("8.30 am", now)!!.criteria.departureTime)
        assertTrue(d.answer("sekarang", now)!!.criteria.leaveNow)
        assertTrue(d.leaveNow().criteria.leaveNow)
        assertNull(d.answer("whenever", now))
    }
}
