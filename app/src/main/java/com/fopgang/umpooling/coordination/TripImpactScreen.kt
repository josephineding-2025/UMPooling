package com.fopgang.umpooling.coordination

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fopgang.umpooling.R
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.booking.Glass
import com.fopgang.umpooling.booking.RideAction
import com.fopgang.umpooling.booking.RideHeader
import com.fopgang.umpooling.booking.RidePage
import com.fopgang.umpooling.data.repository.ImpactCredit
import com.fopgang.umpooling.data.repository.ImpactRepository
import com.fopgang.umpooling.data.repository.suspendRunCatching
import io.github.jan.supabase.postgrest.postgrest
import java.util.UUID

@Composable
fun TripImpactScreen(owner: String, tripId: String, back: () -> Unit, dashboard: () -> Unit) {
    var retry by remember { mutableIntStateOf(0) }
    val result by produceState<Result<Pair<TripRecord, ImpactCredit?>>?>(null, owner, tripId, retry) {
        value = null
        value = suspendRunCatching {
            UUID.fromString(tripId)
            CoordinationRepository(owner).checkOwner()
            val trip = SupabaseClientProvider.client.postgrest["trips"].select {
                filter { eq("trip_id", tripId); eq("status", "completed") }
            }.decodeSingle<TripRecord>()
            trip to ImpactRepository().tripCredit(owner, tripId).getOrThrow()
        }
    }
    RidePage {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RideHeader(stringResource(R.string.impact_trip_title), back)
            val current = result
            val record = current?.getOrNull()
            when {
                current == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                record == null -> {
                    Text(stringResource(R.string.impact_trip_load_error), color = MaterialTheme.colorScheme.error)
                    RideAction(stringResource(R.string.impact_retry)) { retry++ }
                }
                else -> {
                    val (trip, credit) = record
                    Glass(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.trips_completed_label), style = MaterialTheme.typography.titleLarge)
                        val distance = trip.distanceKm
                        val passengers = trip.passengerCount
                        val co2 = trip.co2SavedKg
                        if (distance != null && passengers != null && co2 != null) {
                            Text(stringResource(R.string.booking_completed_impact, distance, passengers, co2))
                        } else {
                            Text(stringResource(R.string.impact_trip_legacy))
                        }
                        if (credit != null) {
                            Text(stringResource(R.string.impact_trip_credit, credit.co2Kg))
                            if (!credit.credited) Text(stringResource(R.string.impact_trip_no_credit))
                        }
                    }
                    RideAction(stringResource(R.string.four_your_impact), action = dashboard)
                }
            }
        }
    }
}
