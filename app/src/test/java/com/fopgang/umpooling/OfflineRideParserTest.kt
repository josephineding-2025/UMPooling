package com.fopgang.umpooling

import com.fopgang.umpooling.ai.OfflineRideParser
import com.fopgang.umpooling.ai.malaysiaNow
import com.fopgang.umpooling.ai.parseInstant
import com.fopgang.umpooling.data.CampusLocationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** B-29: the offline parser used when the server parser cannot be reached. */
class OfflineRideParserTest {
    // Tuesday 22 Dec 2026, 10:00 in Kuala Lumpur.
    private val now = Instant.parse("2026-12-22T02:00:00Z")
    private fun name(id: String) = CampusLocationProvider.findById(id)!!.name

    @Test fun fromToTomorrowTimeAndSeats() {
        val r = OfflineRideParser.parse("From KK12 to FSKTM tomorrow at 8am for 2", now)
        assertEquals(name("kk12"), r.origin)
        assertEquals(name("fsktm"), r.destination)
        assertEquals(LocalDate.of(2026, 12, 23), r.date)
        assertEquals(LocalTime.of(8, 0), r.time)
        assertEquals(2, r.seats)
    }

    @Test fun screenExamplesParse() {
        val library = OfflineRideParser.parse("I want to go to UM Library today at 2pm, 1 seat.", now)
        assertEquals(LocalDate.of(2026, 12, 22), library.date)
        assertEquals(LocalTime.of(14, 0), library.time)
        assertEquals(1, library.seats)

        val friday = OfflineRideParser.parse("From KK1 to KL Sentral this Friday evening, 3 seats.", now)
        assertEquals(name("kk1"), friday.origin)
        assertEquals(LocalDate.of(2026, 12, 25), friday.date)
        assertNull(friday.time) // "evening" is too vague for a time
        assertEquals(3, friday.seats)
    }

    @Test fun spokenPhrasing() {
        val r = OfflineRideParser.parse("need a lift from kolej 12 to the engineering faculty tomorrow at half past eight in the morning for two of us", now)
        assertEquals(name("kk12"), r.origin)
        assertEquals(name("engineering"), r.destination)
        assertEquals(LocalDate.of(2026, 12, 23), r.date)
        assertEquals(LocalTime.of(8, 30), r.time)
        assertEquals(2, r.seats)
        assertEquals(LocalTime.of(8, 45), OfflineRideParser.parse("from kk1 to fsktm at quarter to nine", now).time)
        assertEquals(LocalTime.of(19, 0), OfflineRideParser.parse("from kk1 to fsktm at 7 in the evening", now).time)
    }

    @Test fun spokenMalay() {
        val r = OfflineRideParser.parse("esok pagi dari kk8 ke mid valley pukul 9 suku kami bertiga", now)
        assertEquals(name("kk8"), r.origin)
        assertEquals(name("mid_valley"), r.destination)
        assertEquals(LocalDate.of(2026, 12, 23), r.date)
        assertEquals(LocalTime.of(9, 15), r.time)
        assertEquals(3, r.seats)
        val evening = OfflineRideParser.parse("balik kolej 4 dari fakulti undang-undang lepas kelas petang ni dalam 5.30", now)
        assertEquals(LocalTime.of(17, 30), evening.time)
        assertEquals(name("law"), evening.origin)
    }

    @Test fun videoScriptSentence() {
        val r = OfflineRideParser.parse("Saya nak balik KK4 dari fakulti undang-undang petang ni pukul 5.30", now)
        assertEquals(name("law"), r.origin)
        assertEquals(name("kk4"), r.destination)
        assertEquals(LocalDate.of(2026, 12, 22), r.date)
        assertEquals(LocalTime.of(17, 30), r.time)
    }

    @Test fun malayAndTwentyFourHourTimes() {
        val r = OfflineRideParser.parse("dari KK2 ke Fakulti Kejuruteraan esok pukul 17:30 untuk 2 orang", now)
        assertEquals(name("kk2"), r.origin)
        assertEquals(LocalDate.of(2026, 12, 23), r.date)
        assertEquals(LocalTime.of(17, 30), r.time)
        assertEquals(2, r.seats)
    }

    @Test fun pmAndNoonAreConvertedAndBareNumbersAreNotTimes() {
        assertEquals(LocalTime.of(20, 15), OfflineRideParser.parse("to FSKTM at 8:15 pm", now).time)
        assertEquals(LocalTime.of(12, 0), OfflineRideParser.parse("to FSKTM at 12pm", now).time)
        assertNull(OfflineRideParser.parse("to FSKTM for 2", now).time)
        assertNull(OfflineRideParser.parse("hello there", now).origin)
    }

    @Test fun dottedAmPmFromSpeechIsRead() {
        // Speech recognition writes "8 a.m." with dots.
        assertEquals(LocalTime.of(8, 0), OfflineRideParser.parse("WM Central tomorrow at 8 a.m.", now).time)
        assertEquals(LocalTime.of(17, 0), OfflineRideParser.parse("to FSKTM at 5 p.m. today", now).time)
    }

    @Test fun offCampusHubsAreKnownPlaces() {
        val r = OfflineRideParser.parse("From KK1 to KL Sentral tomorrow at 8 a.m.", now)
        assertEquals(name("kl_sentral"), r.destination)
        assertEquals(name("mid_valley"), OfflineRideParser.parse("from FSKTM to Mid Valley at 6pm", now).destination)
        assertEquals("sunway_pyramid", CampusLocationProvider.resolve("Sunway")?.id)
    }

    // 01:20 on Sunday 3 Jan 2027 in Kuala Lumpur is still 2 Jan in UTC: the reference sent to the parser
    // must carry the Malaysian date, or "esok" (tomorrow) resolves to today.
    @Test fun referenceTimeIsMalaysianLocalTimeAfterMidnight() {
        val clock = java.time.Clock.fixed(Instant.parse("2027-01-02T17:20:00Z"), java.time.ZoneOffset.UTC)
        val ref = malaysiaNow(clock)
        assertEquals("2027-01-03T01:20:00+08:00", ref)
        assertEquals(Instant.parse("2027-01-02T17:20:00Z"), parseInstant(ref))
        assertEquals(Instant.parse("2027-01-02T17:20:00Z"), parseInstant("2027-01-02T17:20:00Z"))
        assertEquals(LocalDate.of(2027, 1, 4), OfflineRideParser.parse("Nak gerak ke FSKTM esok pukul 8 pagi", parseInstant(ref)!!).date)
    }
}
