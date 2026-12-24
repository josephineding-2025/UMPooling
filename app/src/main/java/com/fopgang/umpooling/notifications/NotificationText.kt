package com.fopgang.umpooling.notifications

import android.content.res.Resources
import com.fopgang.umpooling.R
import com.fopgang.umpooling.data.CampusLocationProvider

/** Localised title and text of an inbox row, from its kind and payload. Null for kinds this app does not know. */
internal data class InboxText(val title: String, val body: String, val category: NotificationCategory, val glyph: NotificationGlyph, val action: String)

private fun place(zone: String?): String? = zone?.let { CampusLocationProvider.findById(it)?.name ?: it }

internal fun inboxText(entry: Map<String, String>, resources: Resources): InboxText? {
    val kind = entry["kind"] ?: return null
    val name = entry["name"]?.takeIf { it.isNotBlank() } ?: resources.getString(R.string.inbox_someone)
    val route = listOfNotNull(place(entry["origin_zone"]), place(entry["destination_zone"])).joinToString(" → ")
        .ifBlank { resources.getString(R.string.inbox_your_ride) }
    fun s(id: Int, vararg args: Any) = resources.getString(id, *args)
    val booking = NotificationCategory.Bookings
    val viewBooking = s(R.string.notif_view_booking)
    val viewTrip = s(R.string.ui_view_trip)
    val viewRide = s(R.string.inbox_view_ride)
    return when (kind) {
        "booking_requested" -> InboxText(s(R.string.inbox_booking_requested), s(R.string.inbox_booking_requested_body, name, route), booking, NotificationGlyph.Car, s(R.string.trips_action_review))
        "ride_offer_accepted" -> InboxText(s(R.string.inbox_ride_offer_accepted), s(R.string.inbox_ride_offer_accepted_body, name, route), NotificationCategory.Matches, NotificationGlyph.Check, viewRide)
        "booking_accepted" -> InboxText(s(R.string.inbox_booking_accepted), s(R.string.inbox_booking_accepted_body, route), booking, NotificationGlyph.Check, viewBooking)
        "price_accepted" -> InboxText(s(R.string.inbox_price_accepted), s(R.string.inbox_price_accepted_body, name), booking, NotificationGlyph.Check, viewRide)
        "price_proposed" -> InboxText(s(R.string.inbox_price_proposed),
            s(R.string.inbox_price_proposed_body, entry["price"]?.toDoubleOrNull()?.let { com.fopgang.umpooling.booking.money(it) } ?: "-"), booking, NotificationGlyph.Car, viewBooking)
        "booking_declined" -> InboxText(s(R.string.inbox_booking_declined), s(R.string.inbox_booking_declined_body, route), booking, NotificationGlyph.Car, viewBooking)
        "booking_cancelled" -> InboxText(s(R.string.inbox_booking_cancelled), s(R.string.inbox_booking_cancelled_body, name), booking, NotificationGlyph.Car, viewRide)
        "price_declined" -> InboxText(s(R.string.inbox_price_declined), s(R.string.inbox_price_declined_body, name), booking, NotificationGlyph.Car, viewRide)
        "ride_cancelled" -> InboxText(s(R.string.inbox_ride_cancelled), s(R.string.inbox_ride_cancelled_body, route), booking, NotificationGlyph.Car, viewBooking)
        "driver_on_the_way" -> InboxText(s(R.string.inbox_driver_on_the_way), s(R.string.inbox_driver_on_the_way_body), booking, NotificationGlyph.Car, viewBooking)
        "driver_arrived" -> InboxText(s(R.string.inbox_driver_arrived), s(R.string.inbox_driver_arrived_body), booking, NotificationGlyph.Car, viewBooking)
        "message" -> InboxText(s(R.string.inbox_message, name), entry["preview"].orEmpty(), NotificationCategory.Messages, NotificationGlyph.Message, s(R.string.notif_open_messages))
        "ride_request_nearby" -> {
            // FR2.2 (migration 28): departure time, destination, seats and this driver's CO2 estimate.
            val departs = entry["departure_time"]?.let { runCatching { java.time.OffsetDateTime.parse(it) }.getOrNull() }
                ?.atZoneSameInstant(java.time.ZoneId.of("Asia/Kuala_Lumpur"))
                ?.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", resources.configuration.locales[0]))
            val seats = entry["seats"]?.toIntOrNull() ?: 1
            val co2 = entry["co2_kg"]?.toDoubleOrNull()
            val body = if (departs != null && co2 != null) {
                s(R.string.notif_request_summary, departs, place(entry["destination"]) ?: s(R.string.notif_campus),
                    resources.getQuantityString(R.plurals.home_seats, seats, seats), String.format(resources.configuration.locales[0], "%.2f", co2))
            } else s(R.string.inbox_ride_request_nearby_body)
            InboxText(s(R.string.inbox_ride_request_nearby), body, NotificationCategory.Matches, NotificationGlyph.Group, s(R.string.notif_view_match))
        }
        "ride_posted" -> {
            // FR2.1 (migration 29b): a new ride matches one of the user's saved routes.
            val departs = entry["departure_time"]?.let { runCatching { java.time.OffsetDateTime.parse(it) }.getOrNull() }
                ?.atZoneSameInstant(java.time.ZoneId.of("Asia/Kuala_Lumpur"))
                ?.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", resources.configuration.locales[0]))
            val price = entry["cost_per_seat"]?.toDoubleOrNull()?.let { com.fopgang.umpooling.booking.money(it) }
            val body = if (departs != null) s(R.string.inbox_ride_posted_body, departs,
                place(entry["destination"]) ?: s(R.string.notif_campus), price ?: "-") else s(R.string.inbox_ride_posted_generic)
            InboxText(s(R.string.inbox_ride_posted), body, NotificationCategory.Matches, NotificationGlyph.Car, s(R.string.notif_view_offer))
        }
        "ride_offered" -> InboxText(s(R.string.inbox_ride_offered), s(R.string.inbox_ride_offered_body, name), NotificationCategory.Matches, NotificationGlyph.Group, s(R.string.my_trips))
        "ride_offer_declined" -> InboxText(s(R.string.inbox_ride_offer_declined), s(R.string.inbox_ride_offer_declined_body, name), NotificationCategory.Matches, NotificationGlyph.Group, viewRide)
        "trip_started" -> InboxText(s(R.string.inbox_trip_started), s(R.string.inbox_trip_started_body), booking, NotificationGlyph.Car, viewTrip)
        "passenger_confirmed_end" -> InboxText(s(R.string.inbox_passenger_confirmed_end), s(R.string.inbox_passenger_confirmed_end_body, name), booking, NotificationGlyph.Check, viewTrip)
        "trip_end_requested" -> InboxText(s(R.string.inbox_trip_end_requested), s(R.string.inbox_trip_end_requested_body), booking, NotificationGlyph.Check, viewTrip)
        "trip_completed" -> InboxText(s(R.string.inbox_trip_completed), s(R.string.inbox_trip_completed_body), booking, NotificationGlyph.Star, s(R.string.inbox_see_co2))
        "weekly_summary" -> {
            val trips = entry["trips"]?.toIntOrNull() ?: 0
            val co2 = entry["co2_kg"]?.toDoubleOrNull() ?: 0.0
            val total = entry["total_co2_kg"]?.toDoubleOrNull() ?: co2
            val week = entry["week_start"]?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
                ?.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)) ?: ""
            // SDG 13.3 education: the tip moves from starting out to making it a habit.
            val tip = s(if (trips >= 3) R.string.weekly_tip_habit else R.string.weekly_tip_more)
            // FR5.2: the AI-written text from the server when there is one, else the template in the user's language.
            val body = entry["ai_body"]?.takeIf { it.isNotBlank() }
                ?: (resources.getQuantityString(R.plurals.inbox_weekly_summary_body, trips, week, co2, trips, total) + " " + tip)
            InboxText(s(R.string.inbox_weekly_summary), body, booking, NotificationGlyph.Star,
                s(if (entry["trip_offer_id"] != null) R.string.inbox_see_suggested_ride else R.string.inbox_see_dashboard))
        }
        "trip_cancelled" -> InboxText(s(R.string.inbox_trip_cancelled), s(R.string.inbox_trip_cancelled_body), booking, NotificationGlyph.Car, viewTrip)
        else -> null
    }
}

/** Kinds that need the user now: shown as a pop-up while the app is open (B-34). */
internal val INBOX_DIALOG_KINDS = setOf("driver_arrived", "trip_end_requested", "price_proposed", "ride_offered")
