package com.fopgang.umpooling.ai

import com.fopgang.umpooling.BuildConfig
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.repository.suspendRunCatching
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Repository for invoking the Supabase parse-ride-request Edge Function (FR5.1).
 * Maps server-side LLM extractions to UI-ready states and guarantees safe manual fallback.
 */
class RideParserRepository {

    private val configured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Parses a natural-language commuting query into structured ride fields.
     * Guaranteed never to throw; returns Result with [RideParserUiState] or graceful fallback.
     */
    suspend fun parseRideRequest(
        query: String,
        currentDatetime: String? = null
    ): Result<RideParserUiState> = suspendRunCatching {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return@suspendRunCatching createManualFallbackState(
                rawQuery = "",
                reason = "Please enter or speak your ride request."
            )
        }

        if (!configured) {
            // Local development / offline mode: return heuristic manual fallback without crashing
            return@suspendRunCatching fallbackHeuristicParse(trimmedQuery, currentDatetime)
        }

        // Malaysia local time with its offset, e.g. 2027-01-03T01:20:00+08:00. A UTC instant made
        // "esok" (tomorrow) resolve to today between midnight and 08:00, because the model reads
        // the date part as the local date.
        val refTime = currentDatetime ?: malaysiaNow()
        val payload = ParseRideRequestPayload(query = trimmedQuery, currentDatetime = refTime)

        try {
            val httpResponse = SupabaseClientProvider.client.functions.invoke(
                function = "parse-ride-request",
                body = payload
            )
            val responseText = httpResponse.bodyAsText()
            val response = json.decodeFromString<ParsedRideResponse>(responseText)

            val requiresManual = response.missingFields.isNotEmpty() ||
                    response.ambiguousFields.isNotEmpty() ||
                    response.confidence < 0.70

            RideParserUiState(
                origin = response.origin,
                destination = response.destination,
                departureDate = response.departureDate,
                departureTime = response.departureTime,
                seats = response.seats,
                missingFields = response.missingFields,
                ambiguousFields = response.ambiguousFields,
                confidence = response.confidence,
                isSuccess = true,
                requiresManualInput = requiresManual,
                errorMessage = null
            )
        } catch (e: Exception) {
            // Edge Function call failed (network, quota, etc.) -> graceful fallback to manual entry
            fallbackHeuristicParse(trimmedQuery, refTime, errorMsg = e.message)
        }
    }

    /**
     * Creates a fallback UI state allowing manual completion in Compose form.
     */
    fun createManualFallbackState(
        rawQuery: String = "",
        reason: String? = null
    ): RideParserUiState {
        return RideParserUiState(
            origin = null,
            destination = null,
            departureDate = null,
            departureTime = null,
            seats = 1,
            missingFields = listOf("origin", "destination", "departure_time"),
            ambiguousFields = emptyList(),
            confidence = 0.0,
            isSuccess = false,
            requiresManualInput = true,
            errorMessage = reason ?: "Unable to automatically parse ride. Please fill in details manually."
        )
    }

    /**
     * Local client heuristic for zero-config offline environments.
     */
    /**
     * Offline parser used when the server parser cannot be reached. Reads "from X to Y" (or Malay
     * "dari X ke Y"), today / tomorrow / lusa / weekday names, times like "8am", "8:30 pm" or
     * "20:00", and seats like "for 2", "2 seats", "3 pax". Places resolve to campus places.
     */
    fun fallbackHeuristicParse(
        query: String,
        refTime: String? = null,
        errorMsg: String? = null
    ): RideParserUiState {
        val parsed = OfflineRideParser.parse(query, refTime?.let { parseInstant(it) } ?: Instant.now())
        val missing = buildList {
            if (parsed.origin == null) add("origin")
            if (parsed.destination == null) add("destination")
            if (parsed.time == null) add("departure_time")
        }
        return RideParserUiState(
            origin = parsed.origin,
            destination = parsed.destination,
            departureDate = parsed.date?.toString(),
            departureTime = parsed.time?.toString(),
            seats = parsed.seats,
            missingFields = missing,
            ambiguousFields = emptyList(),
            confidence = if (missing.isEmpty()) 0.75 else 0.40,
            isSuccess = true,
            requiresManualInput = missing.isNotEmpty(),
            errorMessage = errorMsg
        )
    }
}

/** Pure rule-based ride request parser (B-29), unit tested. */
/** Now as Malaysia local time with offset, the reference the parser function expects. */
internal fun malaysiaNow(clock: java.time.Clock = java.time.Clock.systemUTC()): String =
    java.time.OffsetDateTime.now(clock.withZone(java.time.ZoneId.of("Asia/Kuala_Lumpur")))
        .truncatedTo(java.time.temporal.ChronoUnit.SECONDS)
        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

/** Reads an ISO instant with or without an offset ("...Z" or "...+08:00"). */
internal fun parseInstant(value: String): Instant? =
    runCatching { java.time.OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(value) }.getOrNull()

internal object OfflineRideParser {
    data class Result(
        val origin: String?, val destination: String?,
        val date: java.time.LocalDate?, val time: java.time.LocalTime?, val seats: Int,
    )

    private val zone = java.time.ZoneId.of("Asia/Kuala_Lumpur")
    private val stop = "(?=\\s+(?:at|pukul|jam|on|this|next|today|tomorrow|tmr|esok|lusa|hari|for|untuk|by|around|sekitar)\\b|[,.]|$)"
    private val weekdays = mapOf(
        "monday" to 1, "isnin" to 1, "tuesday" to 2, "selasa" to 2, "wednesday" to 3, "rabu" to 3,
        "thursday" to 4, "khamis" to 4, "friday" to 5, "jumaat" to 5, "saturday" to 6, "sabtu" to 6,
        "sunday" to 7, "ahad" to 7,
    )

    private val numberWords = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")

    /**
     * Spoken forms become the written ones the rules read: "two" -> "2", "half past eight" -> "8:30",
     * "quarter to nine" -> "8:45", "8 o'clock" -> "8:00", "8:30 in the morning" -> "8:30 am".
     */
    internal fun normalise(text: String): String {
        var q = text.lowercase().replace(Regex("\\s+"), " ").trim()
        numberWords.forEachIndexed { i, word -> q = q.replace(Regex("\\b$word\\b"), (i + 1).toString()) }
        q = q.replace(Regex("\\bhalf past (\\d{1,2})\\b")) { "${it.groupValues[1]}:30" }
            .replace(Regex("\\bquarter past (\\d{1,2})\\b")) { "${it.groupValues[1]}:15" }
            .replace(Regex("\\bquarter to (\\d{1,2})\\b")) { m -> "${(m.groupValues[1].toInt() + 10) % 12 + 1}:45" }
            .replace(Regex("\\b(\\d{1,2}) o'?clock\\b")) { "${it.groupValues[1]}:00" }
            // Malay: "9 suku" is 9:15, "9 setengah" 9:30; "berdua/bertiga/berempat" are 2/3/4 people.
            .replace(Regex("\\b(\\d{1,2}) suku\\b")) { "${it.groupValues[1]}:15" }
            .replace(Regex("\\b(\\d{1,2}) (?:setengah|stengah)\\b")) { "${it.groupValues[1]}:30" }
            .replace(Regex("\\bberdua\\b"), "2 orang").replace(Regex("\\bbertiga\\b"), "3 orang").replace(Regex("\\bberempat\\b"), "4 orang")
            .replace(Regex("\\bpagi\\b(.*?)\\bpukul (\\d{1,2}(?::\\d{2})?)(?! ?(?:am|pm|pagi|petang|malam))")) { "pagi${it.groupValues[1]}pukul ${it.groupValues[2]} am" }
            // "petang ni dalam 5.30" / "malam ni pukul 8": an afternoon or evening word before a bare time means pm.
            .replace(Regex("\\b(petang|malam|tonight|this evening|this afternoon)\\b(.*?)\\b(\\d{1,2}(?:[:.]\\d{2})?)\\b(?! ?(?:am|pm|a\\.m\\.|p\\.m\\.|pagi|petang|malam|orang|seats?|pax|kerusi))")) { "${it.groupValues[1]}${it.groupValues[2]}${it.groupValues[3]} pm" }
            .replace(Regex("\\b(\\d{1,2}(?::\\d{2})?) in the morning\\b")) { "${it.groupValues[1]} am" }
            .replace(Regex("\\b(\\d{1,2}(?::\\d{2})?) (?:in the (?:afternoon|evening)|at night|tonight)\\b")) { "${it.groupValues[1]} pm" }
        return q
    }

    fun parse(query: String, now: Instant): Result {
        val q = normalise(query)
        val today = now.atZone(zone).toLocalDate()
        fun place(text: String?) = text?.trim()?.let {
            (com.fopgang.umpooling.data.CampusLocationProvider.resolve(it) ?: com.fopgang.umpooling.data.CampusLocationProvider.findIn(it))?.name
        }
        // The pickup ends at "to"/"ke" or, when no destination is given, at a time or date word.
        val origin = place(Regex("(?:from|dari)\\s+(.+?)(?=\\s+(?:to|ke)\\s|$stop)").find(q)?.groupValues?.get(1))
        // "balik KK4" / "pulang ke KK4" (going back to) also name the destination; it ends before "dari"/"from".
        val destination = place(Regex("(?:\\bto|\\bke|go to|pergi ke|\\bbalik(?: ke)?|\\bpulang(?: ke)?)\\s+(?!dari\\b|from\\b)(.+?)(?:(?=\\s+(?:dari|from)\\b)|$stop)").find(q)?.groupValues?.get(1))

        val date = when {
            Regex("\\b(day after tomorrow|lusa)\\b").containsMatchIn(q) -> today.plusDays(2)
            Regex("\\b(tomorrow|tmr|esok)\\b").containsMatchIn(q) -> today.plusDays(1)
            Regex("\\b(today|tonight|(?:hari|pagi|petang|malam) (?:ini|ni))\\b").containsMatchIn(q) -> today
            else -> weekdays.entries.firstOrNull { Regex("\\b${it.key}\\b").containsMatchIn(q) }?.let { (_, day) ->
                var d = today.plusDays(1)
                while (d.dayOfWeek.value != day) d = d.plusDays(1)
                d
            }
        }

        val time = Regex("\\b(\\d{1,2})(?:[:.](\\d{2}))?\\s*(a\\.m\\.|p\\.m\\.|am|pm|pagi|petang|malam)?(?![a-z])").findAll(q)
            .mapNotNull { m ->
                val hour = m.groupValues[1].toInt()
                val minute = m.groupValues[2].toIntOrNull() ?: 0
                val suffix = m.groupValues[3]
                // A bare number is a time only with minutes ("20:00"); "for 2" is seats.
                if (suffix.isEmpty() && m.groupValues[2].isEmpty()) return@mapNotNull null
                val h = when {
                    suffix.startsWith("p") || suffix == "petang" || suffix == "malam" -> if (hour % 12 == 0) 12 else hour % 12 + 12
                    suffix.startsWith("a") || suffix == "pagi" -> hour % 12
                    else -> hour
                }
                if (h in 0..23 && minute in 0..59) java.time.LocalTime.of(h, minute) else null
            }.firstOrNull()

        val seats = (Regex("\\b(\\d)\\s*(?:seats?|pax|orang|people|persons?|kerusi|of us)\\b").find(q)
            ?: Regex("\\b(?:for|untuk)\\s+(\\d)\\b(?!\\s*(?:am|pm|:))").find(q))
            ?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 6) ?: 1
        return Result(origin, destination, date, time, seats)
    }
}
