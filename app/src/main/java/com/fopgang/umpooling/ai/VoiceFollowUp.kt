package com.fopgang.umpooling.ai

import com.fopgang.umpooling.booking.FindRideCriteria
import com.fopgang.umpooling.booking.RideLocation
import com.fopgang.umpooling.data.CampusLocationProvider
import java.time.Instant
import java.time.LocalTime

/** FR5.1: a detail the assistant still has to ask for, in the order it asks. */
enum class MissingDetail { ORIGIN, DESTINATION, TIME }

/** A parsed request still being completed by follow-up questions. */
data class VoiceDraft(val criteria: FindRideCriteria, val query: String, val hasDate: Boolean, val hasTime: Boolean) {
    /** The next detail to ask for: a place counts only when it is a known UM place with coordinates. */
    val missing: MissingDetail?
        get() = when {
            criteria.origin.latitude == null -> MissingDetail.ORIGIN
            criteria.destination.latitude == null -> MissingDetail.DESTINATION
            !hasTime -> MissingDetail.TIME
            else -> null
        }

    /**
     * Applies a spoken or typed answer to the question for [missing]. Returns null when the answer
     * could not be understood, so the assistant asks again.
     */
    fun answer(text: String, now: Instant = Instant.now()): VoiceDraft? = when (missing) {
        MissingDetail.ORIGIN -> place(text)?.let { copy(criteria = criteria.copy(origin = it)) }
        MissingDetail.DESTINATION -> place(text)?.let { copy(criteria = criteria.copy(destination = it)) }
        MissingDetail.TIME -> when {
            NOW_WORDS.containsMatchIn(text) -> leaveNow()
            else -> time(text, now)?.let { copy(criteria = criteria.copy(departureTime = it, leaveNow = false), hasTime = true) }
        }
        null -> this
    }

    /** "Leave now": the earliest suitable ride today. */
    fun leaveNow(): VoiceDraft = copy(criteria = criteria.copy(leaveNow = true), hasTime = true)

    companion object {
        private val NOW_WORDS = Regex("\\b(now|right now|asap|sekarang|terus)\\b", RegexOption.IGNORE_CASE)

        fun place(text: String): RideLocation? =
            (CampusLocationProvider.resolve(text) ?: CampusLocationProvider.findIn(text))
                ?.let { RideLocation(it.name, it.lat, it.lng) }

        /** "8.30", "8:30 am", "pukul 5 petang", "half past eight" (the offline parser's time rules). */
        fun time(text: String, now: Instant): LocalTime? =
            OfflineRideParser.parse(text, now).time
                ?: OfflineRideParser.parse("at $text", now).time
    }
}
