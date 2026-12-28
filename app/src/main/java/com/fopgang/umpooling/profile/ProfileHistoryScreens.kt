package com.fopgang.umpooling.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fopgang.umpooling.R
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.booking.RideHeader
import com.fopgang.umpooling.booking.RideMuted
import com.fopgang.umpooling.booking.RidePage
import com.fopgang.umpooling.booking.tripDepartureFull
import com.fopgang.umpooling.coordination.CoordinationData
import com.fopgang.umpooling.coordination.CoordinationRepository
import com.fopgang.umpooling.coordination.StatusPill
import com.fopgang.umpooling.coordination.TripCard
import com.fopgang.umpooling.coordination.TripInfoRow
import com.fopgang.umpooling.coordination.TripStop
import com.fopgang.umpooling.coordination.tripPassengerIds
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.TripStatus
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.theme.brandInk
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One completed trip in My rides (B-07). */
data class MyRide(
    val tripId: String,
    val asDriver: Boolean,
    val endedAt: String?,
    val originZone: String?,
    val destinationZone: String?,
    val passengerIds: List<String>,
    val co2Kg: Double?,
)

/** Completed trips the user drove or rode in, newest first. Pure, so it is unit tested. */
internal fun CoordinationData.myRides(owner: String): List<MyRide> = trips
    .filter { it.status == TripStatus.COMPLETED }
    .filter { trip -> trip.driverId == owner || owner in tripPassengerIds(trip, bookings) }
    .map { trip ->
        val offer = offers.firstOrNull { it.tripOfferId == trip.offerId }
        MyRide(
            tripId = trip.id,
            asDriver = trip.driverId == owner,
            endedAt = trip.endTime ?: trip.startTime,
            originZone = trip.originZone ?: offer?.originZone,
            destinationZone = trip.destinationZone ?: offer?.destinationZone,
            passengerIds = tripPassengerIds(trip, bookings),
            co2Kg = trip.co2SavedKg,
        )
    }
    .sortedByDescending { it.endedAt.orEmpty() }

internal class MyRidesViewModel : ViewModel() {
    var rides by mutableStateOf<List<MyRide>?>(null)
        private set
    var names by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun refresh(owner: String) {
        if (loading) return
        loading = true
        failed = false
        viewModelScope.launch {
            try {
                CoordinationRepository(owner).load().fold({ data ->
                    val list = data.myRides(owner)
                    names = RideRepository().getPublicProfiles(list.flatMap { it.passengerIds }.toSet())
                        .getOrDefault(emptyMap()).mapValues { it.value.displayName.orEmpty() }
                    rides = list
                }, { failed = true })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                loading = false
            }
        }
    }
}

@Composable
private fun HistoryHeader(title: Int, back: () -> Unit, refreshing: Boolean, refresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { RideHeader(stringResource(title), back) }
        IconButton(refresh, Modifier.padding(top = 38.dp), enabled = !refreshing) {
            Icon(Icons.Filled.Refresh, stringResource(R.string.trip_refresh))
        }
    }
    if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun EmptyCard(title: Int, hint: Int) {
    TripCard {
        Text(stringResource(title), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(hint), color = RideMuted.brandInk, fontSize = 14.sp)
    }
}

private fun placeName(zone: String?): String? = zone?.let { CampusLocationProvider.findById(it)?.name ?: it }

/** B-07: my completed rides with date, route, passengers and CO2 per trip. Also used as Ride history. */
@Composable
fun MyRidesScreen(owner: String, back: () -> Unit, navigate: (String) -> Unit) {
    val model: MyRidesViewModel = viewModel()
    LaunchedEffect(owner) { if (model.rides == null) model.refresh(owner) }
    val rides = model.rides
    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            HistoryHeader(R.string.my_rides_title, back, model.loading) { model.refresh(owner) }
            when {
                model.failed -> Text(stringResource(R.string.my_rides_failed), color = MaterialTheme.colorScheme.error)
                rides == null -> Unit
                rides.isEmpty() -> EmptyCard(R.string.my_rides_empty, R.string.my_rides_empty_hint)
                else -> rides.forEach { ride ->
                    Column(Modifier.clip(RoundedCornerShape(28.dp)).clickable { navigate("trip/" + ride.tripId) }) {
                        TripCard {
                            StatusPill(if (ride.asDriver) R.string.my_rides_as_driver else R.string.my_rides_as_passenger)
                            Text(ride.endedAt?.let(::tripDepartureFull).orEmpty(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            TripStop(stringResource(R.string.trip_label_pickup), placeName(ride.originZone) ?: "-", destination = false)
                            TripStop(stringResource(R.string.trip_label_destination), placeName(ride.destinationZone) ?: "-", destination = true)
                            val others = ride.passengerIds.filter { it != owner }
                            TripInfoRow(
                                pluralStringResource(R.plurals.my_rides_passengers, ride.passengerIds.size, ride.passengerIds.size),
                                others.mapIndexed { i, id -> model.names[id]?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.trip_record_passenger_n, i + 1) }
                                    .joinToString(", ").ifEmpty { stringResource(R.string.my_rides_you) },
                            )
                            TripInfoRow(stringResource(R.string.my_rides_co2),
                                ride.co2Kg?.let { String.format(java.util.Locale.getDefault(), "%.2f kg", it) } ?: "-")
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Serializable
data class ReceivedRating(
    val rate: Int,
    val comment: String? = null,
    @SerialName("createdTime") val createdTime: String? = null,
)

internal class MyRatingsViewModel : ViewModel() {
    var ratings by mutableStateOf<List<ReceivedRating>?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun refresh(owner: String) {
        if (loading) return
        loading = true
        failed = false
        viewModelScope.launch {
            try {
                // Reviewer ids are not read: ratings stay anonymous on this screen.
                ratings = SupabaseClientProvider.client.postgrest["ratings"]
                    .select(Columns.list("rate", "comment", "createdTime")) {
                        filter { eq("reviewee_id", owner) }
                        order("createdTime", order = Order.DESCENDING)
                    }.decodeList<ReceivedRating>()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }
}

/**
 * The ratings table has no tags column, so RatingsRepository stores them as a first line
 * "Tags: punctual, clean_car". Splits that back into tag ids and the written comment.
 */
internal fun splitRatingComment(comment: String?): Pair<List<String>, String> {
    val lines = comment.orEmpty().lines()
    val tagLine = lines.firstOrNull { it.startsWith("Tags:") }
    val tags = tagLine?.removePrefix("Tags:")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    val text = lines.filter { it !== tagLine }.joinToString("\n").trim()
    return tags to text
}

private fun ratingTagLabel(tag: String): Int? = when (tag) {
    "punctual" -> R.string.punctual
    "friendly" -> R.string.friendly
    "safe_driving" -> R.string.safe_driving
    "clean_car" -> R.string.clean_car
    "good_conversation" -> R.string.good_conversation
    "fair_price" -> R.string.fair_price
    "ready_at_pickup" -> R.string.ready_at_pickup
    "respectful" -> R.string.respectful
    else -> null
}

/** Average of [ratings] to one decimal place, or null when there are none. */
internal fun averageRating(ratings: List<ReceivedRating>): Double? =
    ratings.takeIf { it.isNotEmpty() }?.map { it.rate }?.average()?.let { Math.round(it * 10) / 10.0 }

/** B-07: ratings I received, newest first, without reviewer names. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyRatingsScreen(owner: String, back: () -> Unit) {
    val model: MyRatingsViewModel = viewModel()
    LaunchedEffect(owner) { if (model.ratings == null) model.refresh(owner) }
    val ratings = model.ratings
    RidePage {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            HistoryHeader(R.string.my_ratings_title, back, model.loading) { model.refresh(owner) }
            when {
                model.failed -> Text(stringResource(R.string.my_ratings_failed), color = MaterialTheme.colorScheme.error)
                ratings == null -> Unit
                ratings.isEmpty() -> EmptyCard(R.string.my_ratings_empty, R.string.my_ratings_empty_hint)
                else -> {
                    TripCard {
                        Text(stringResource(R.string.my_ratings_average), color = RideMuted.brandInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("★ " + String.format(java.util.Locale.getDefault(), "%.1f", averageRating(ratings)), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                        Text(pluralStringResource(R.plurals.my_ratings_count, ratings.size, ratings.size), color = RideMuted.brandInk, fontSize = 14.sp)
                    }
                    ratings.forEach { rating ->
                        TripCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("★".repeat(rating.rate) + "☆".repeat(5 - rating.rate), Modifier.weight(1f), fontSize = 18.sp)
                                Text(rating.createdTime?.let(::tripDepartureFull).orEmpty(), color = RideMuted.brandInk, fontSize = 12.sp)
                            }
                            val (tags, text) = splitRatingComment(rating.comment)
                            val labels = tags.mapNotNull(::ratingTagLabel)
                            if (labels.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                labels.forEach { label ->
                                    Surface(shape = CircleShape, color = Color(0xFFFAD0AC)) {
                                        Text(stringResource(label), Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            color = Color(0xFF8A4A22), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (text.isNotBlank()) Text(text, fontSize = 15.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
