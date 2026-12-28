
package com.fopgang.umpooling.safety

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fopgang.umpooling.coordination.CoordinationRepository
import com.fopgang.umpooling.data.repository.RatingsRepository
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.coordination.TripRecord
import com.fopgang.umpooling.data.CampusLocationProvider
import kotlinx.coroutines.launch

@Composable
fun LiveRatingScreen(
    owner: String,
    tripId: String,
    revieweeId: String,
    back: () -> Unit,
    message: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val coordinationRepository = remember(owner) {
        CoordinationRepository(owner)
    }
    val ratingsRepository = remember { RatingsRepository() }

    var loading by remember(owner, tripId, revieweeId) {
        mutableStateOf(true)
    }
    var eligible by remember(owner, tripId, revieweeId) {
        mutableStateOf(false)
    }
    var loadFailed by remember(owner, tripId, revieweeId) {
        mutableStateOf(false)
    }
    var submitting by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var submissionFailed by remember { mutableStateOf(false) }
    // B-38: the real name of the person being rated and the trip, not the sample "Daniel".
    var revieweeName by remember(revieweeId) { mutableStateOf<String?>(null) }
    var tripSummary by remember(tripId) { mutableStateOf<String?>(null) }
    // A passenger rates the driver (car tags); a driver rates a passenger (pickup and manner tags).
    var rateDriver by remember(tripId, revieweeId) { mutableStateOf(true) }
    val fallbackName = androidx.compose.ui.res.stringResource(com.fopgang.umpooling.R.string.review_someone)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]

    LaunchedEffect(owner, tripId, revieweeId) {
        loading = true
        loadFailed = false

        val result = coordinationRepository.load()

        result.onSuccess { data ->
            val trip = data.trips.firstOrNull { it.id == tripId }
            val offer = trip?.let { t -> data.offers.firstOrNull { it.tripOfferId == t.offerId } }
            tripSummary = trip?.let { ratingTripSummary(it, offer?.departureTime, locale) }
            rateDriver = trip == null || trip.driverId == revieweeId
            revieweeName = RideRepository().getPublicProfiles(setOf(revieweeId)).getOrNull()
                ?.get(revieweeId)?.displayName?.trim()?.takeIf { it.isNotBlank() }

            eligible = trip != null &&
                revieweeId in RatingEligibility.eligibleReviewees(
                    currentUserId = owner,
                    trip = trip,
                    bookings = data.bookings
                )
        }.onFailure {
            loadFailed = true
        }

        loading = false
    }

    when {
        loading -> {
            Column(Modifier.padding(24.dp)) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Checking completed-trip eligibility...")
            }
        }

        loadFailed -> {
            Column(Modifier.padding(24.dp)) {
                Text("Unable to verify this trip. Please try again.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = back) {
                    Text("Back")
                }
            }
        }

        !eligible -> {
            Column(Modifier.padding(24.dp)) {
                Text("You are not eligible to review this trip.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = back) {
                    Text("Back")
                }
            }
        }

        submitted -> {
            Column(Modifier.padding(24.dp)) {
                Text("Your review has been submitted.")
                Spacer(Modifier.height(12.dp))
                Button(onClick = back) {
                    Text("Back to trip")
                }
            }
        }

        else -> {
            Column {
                if (submitting) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        "Submitting review...",
                        Modifier.padding(12.dp)
                    )
                }

                if (submissionFailed) {
                    Text(
                        "Review submission failed. " +
                            "Please check backend availability " +
                            "or whether this trip was already rated.",
                        Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                }

                ReviewScreen(
                    back = back,
                    message = message,
                    revieweeName = revieweeName ?: fallbackName,
                    tripSummary = tripSummary,
                    rateDriver = rateDriver,
                    onSubmit = { draft ->
                        if (!submitting && !submitted) {
                            submitting = true
                            submissionFailed = false

                            scope.launch {
                                try {
                                    val result = ratingsRepository.submit(
                                        tripId = tripId,
                                        revieweeId = revieweeId,
                                        draft = draft
                                    )

                                    if (result.isSuccess) {
                                        submitted = true
                                    } else {
                                        submissionFailed = true
                                    }
                                } finally {
                                    submitting = false
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

/** "Faculty of Computer Science and Information Technology → Faculty of Engineering · 22 Dec, 7:41 PM". */
internal fun ratingTripSummary(trip: TripRecord, departure: String?, locale: java.util.Locale): String {
    fun place(id: String?) = id?.let { CampusLocationProvider.findById(it)?.name ?: it }
    val route = listOfNotNull(place(trip.originZone), place(trip.destinationZone)).joinToString(" → ")
    val time = (trip.startTime ?: departure)?.let {
        runCatching {
            java.time.OffsetDateTime.parse(it).atZoneSameInstant(com.fopgang.umpooling.booking.CAMPUS_ZONE)
                .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, h:mm a", locale))
        }.getOrNull()
    }
    return listOfNotNull(route.ifBlank { null }, time).joinToString(" · ")
}
