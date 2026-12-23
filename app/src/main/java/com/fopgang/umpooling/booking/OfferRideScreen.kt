package com.fopgang.umpooling.booking

import com.fopgang.umpooling.ui.theme.LocalBrandPalette
import com.fopgang.umpooling.ui.theme.darkBrandBackdrop
import com.fopgang.umpooling.ui.theme.darkBrandGlass
import com.fopgang.umpooling.ui.theme.darkBrandAction

import com.fopgang.umpooling.ui.theme.brandSurface
import com.fopgang.umpooling.ui.theme.brandInk
import com.fopgang.umpooling.ui.theme.lightBrandGlow

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.*
import com.fopgang.umpooling.R
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.CampusLocation
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.GeoPoint
import com.fopgang.umpooling.data.Haversine
import com.fopgang.umpooling.data.OsrmRoutingClient
import com.fopgang.umpooling.data.NewTripOffer
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.components.*
import com.fopgang.umpooling.ui.matching.LocationSelectorField
import com.fopgang.umpooling.ui.theme.UMPoolingTheme
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.*
import kotlin.math.roundToInt

/** Content-sized cards and a bounded reading width keep the reference layout usable on any window. */
@Composable
fun OfferRideScreen(
    back: () -> Unit = {},
    onModeChange: () -> Unit = {},
    onPost: (OfferRideDraft) -> Unit = {},
    screenState: RideFormScreenState = RideFormScreenState(),
    initialDraft: OfferRideDraft = OfferRideDraft(),
    repository: RideRepository = remember { RideRepository() },
    onOfferCreated: (() -> Unit)? = null,
    onAvailableRides: (() -> Unit)? = null,
    onNeedRide: (() -> Unit)? = null,
) {
    var draft by rememberSaveable(stateSaver = OfferRideDraftSaver) { mutableStateOf(initialDraft) }
    var attempted by rememberSaveable { mutableStateOf(false) }

    var originLocation by remember {
        // A blank draft name (B-43 follow-up: no pre-filled destination) means the field starts
        // empty, matching Schedule a Ride; a real name still restores its matching campus location.
        mutableStateOf<CampusLocation?>(
            draft.origin.name.takeIf { it.isNotBlank() }?.let { name ->
                CampusLocationProvider.allLocations.firstOrNull {
                    it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                }
            }
        )
    }
    var destinationLocation by remember {
        mutableStateOf<CampusLocation?>(
            draft.destination.name.takeIf { it.isNotBlank() }?.let { name ->
                CampusLocationProvider.allLocations.firstOrNull {
                    it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                }
            }
        )
    }

    val coroutineScope = rememberCoroutineScope()
    var isPosting by remember { mutableStateOf(false) }
    var submissionState by remember { mutableStateOf(screenState.submission) }
    var contributionCap by remember { mutableStateOf<Double?>(null) }
    var capAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(repository, capAttempt) {
        repository.maxCostPerSeat().fold(
            onSuccess = { contributionCap = it },
            onFailure = { }
        )
    }

    val orig = originLocation ?: CampusLocationProvider.allLocations.firstOrNull { it.name.equals(draft.origin.name, ignoreCase = true) }
    val dest = destinationLocation ?: CampusLocationProvider.allLocations.firstOrNull { it.name.equals(draft.destination.name, ignoreCase = true) }

    // Instant estimate: the calibrated Haversine fallback so the form shows something now.
    val estimatedDistanceKm = remember(orig, dest) {
        if (orig?.lat != null && orig.lng != null && dest?.lat != null && dest.lng != null) {
            Haversine.estimateRoadDistanceKm(orig.lat, orig.lng, dest.lat, dest.lng)
        } else null
    }
    // Real route distance (docs/co2-formula.md primary source): OSRM replaces the instant
    // fallback when the lookup succeeds. Only the selected location coordinates are sent -
    // no user identifier (see OsrmRoutingClient privacy note).
    var realRouteDistanceKm by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(orig, dest) {
        realRouteDistanceKm = null
        val o = orig; val d = dest
        if (o?.lat != null && o.lng != null && d?.lat != null && d.lng != null) {
            realRouteDistanceKm = OsrmRoutingClient.roadDistanceKm(o.lat, o.lng, d.lat, d.lng)
        }
    }
    // Display and suggestion use the real route when available, else the fallback.
    val effectiveDistanceKm = realRouteDistanceKm ?: estimatedDistanceKm

    val issues = if (attempted) draft.validate(screenState.policy) else emptyList()
    val enabled = !screenState.isLoading && !isPosting && submissionState != RideSubmissionState.Success

    val publishFailedMessage = stringResource(R.string.offer_publish_failed)
    // Plain remember (not rememberSaveable): the flag must reset every time the screen is
    // reopened, otherwise one manual slider move in an earlier session permanently disables
    // the auto-suggestion for every future route (B-46 device feedback).
    var amountEdited by remember { mutableStateOf(false) }
    var appliedForDistance by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(effectiveDistanceKm) {
        val suggested = effectiveDistanceKm?.let {
            (it * 0.32 * 2).roundToInt() / 2.0
        }?.coerceIn(0.0, screenState.policy.maxContributionSen / 100.0)
        if (suggested != null && suggested > 0 && effectiveDistanceKm != appliedForDistance) {
            // The route changed (or the first distance arrived): follow the suggestion.
            // A user adjustment only holds while the same route stays selected.
            draft = draft.copy(contributionSen = (suggested * 100).roundToInt())
            amountEdited = false
            appliedForDistance = effectiveDistanceKm
        }
    }
    val submit: () -> Unit = {
        if (enabled) {
            attempted = true
            val validationIssues = draft.validate(screenState.policy)
            if (validationIssues.isEmpty()) {
                val user = SupabaseClientProvider.client.auth.currentUserOrNull()
                val origLat = draft.origin.latitude
                val origLng = draft.origin.longitude
                val destLat = draft.destination.latitude
                val destLng = draft.destination.longitude

                val originGeo = orig?.ewkt ?: (
                    if (origLat != null && origLng != null) GeoPoint.ewkt(origLng, origLat) else null
                )
                val destGeo = dest?.ewkt ?: (
                    if (destLat != null && destLng != null) GeoPoint.ewkt(destLng, destLat) else null
                )

                if (user != null && originGeo != null && destGeo != null) {
                    isPosting = true
                    submissionState = RideSubmissionState.Loading
                    coroutineScope.launch {
                        val leaving = draft.postedDeparture()
                        val isoTimestamp = String.format(
                            Locale.US,
                            "%04d-%02d-%02dT%02d:%02d:00+08:00",
                            leaving.year,
                            leaving.monthValue,
                            leaving.dayOfMonth,
                            leaving.hour,
                            leaving.minute
                        )
                        val offer = NewTripOffer(
                            driverId = user.id,
                            originGeo = originGeo,
                            destinationGeo = destGeo,
                            costPerSeat = draft.contributionSen / 100.0,
                            availableSeats = draft.seats,
                            departureTime = isoTimestamp,
                            originZone = orig?.id,
                            destinationZone = dest?.id,
                            distanceKm = effectiveDistanceKm
                        )
                        repository.createTripOffer(offer).fold(
                            onSuccess = {
                                isPosting = false
                                submissionState = RideSubmissionState.Success
                                onPost(draft)
                                onOfferCreated?.invoke()
                            },
                            onFailure = { err ->
                                isPosting = false
                                submissionState = RideSubmissionState.Error(err.message ?: "Failed to publish offer")
                            }
                        )
                    }
                } else if (user == null) {
                    // Real session problem: stay here and say so instead of silently pretending
                    // the offer was posted (B-53: the old code navigated away with no message).
                    submissionState = RideSubmissionState.Error(publishFailedMessage)
                } else {
                    // Demo/preview mode: nothing is stored; hand the draft to the preview screen.
                    onPost(draft)
                    onOfferCreated?.invoke()
                }
            }
        }
    }

    val seats = draft.seats
    val amount = draft.contributionSen / 100f
    // B-46 feedback: the suggestion must be explainable. Fuel share per km =
    // RON95 RM 2.05/L (Malaysian government-set price) / ~13 km/L effective
    // consumption (UM commuter cars average ~15 km/L per docs/emission-factor.md,
    // minus ~15% tropical air-conditioning load) = RM 0.158/km fuel,
    // + ~RM 0.10/km tyre and servicing share + ~RM 0.06/km toll share
    // = RM 0.32/km. The suggested contribution therefore recovers cost, never
    // profit: n passengers x the suggestion cover the trip cost exactly, which
    // keeps the app inside cost-sharing law (no e-hailing licence, UMPooling.md).
    // Distance is the documented estimate: Haversine x 1.3 road circuity
    // (Haversine.estimateRoadDistanceKm; docs/co2-formula.md) - a navigation API
    // is the planned production source and is recorded as a limitation.
    val fuelSharePerKm = 0.32
    val suggestedAmount = effectiveDistanceKm?.let {
        (it * fuelSharePerKm * 2).roundToInt() / 2.0 // round to 50 sen
    }?.coerceIn(0.0, screenState.policy.maxContributionSen / 100.0)
    val context = LocalContext.current

    val dark = LocalBrandPalette.current.dark
    ProvideTextStyle(TextStyle(fontFamily = RideFont, color = RideInk.brandInk, fontSize = 14.sp, lineHeight = 19.sp)) {
        RidePage {
            Column(
                Modifier.padding(horizontal = 24.dp).padding(bottom = 29.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = back,
                        modifier = Modifier.darkBrandGlass(CircleShape),
                        shape = CircleShape,
                        color = if (dark) Color.Transparent else Color.White.copy(alpha = .85f).brandSurface,
                        border = if (dark) null else BorderStroke(1.dp, Color(0xFFF5D7CA))
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = RideInk.brandInk)
                        }
                    }
                    Text(
                        stringResource(R.string.offer_a_ride),
                        modifier = Modifier.weight(1f),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = RideInk.brandInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.size(44.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = if (dark) Color.Transparent else Color.White.copy(alpha = .65f),
                    border = if (dark) null else BorderStroke(1.dp, Color.White),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .darkBrandGlass(CircleShape)
                ) {
                    Row(Modifier.fillMaxWidth().padding(5.dp)) {
                        listOf(stringResource(R.string.available_rides), stringResource(R.string.need_a_ride), stringResource(R.string.offer_a_ride)).forEachIndexed { index, title ->
                            val selected = index == 2
                            Surface(
                                onClick = {
                                    if (!selected && enabled) {
                                        when (index) {
                                            0 -> onAvailableRides?.invoke() ?: onModeChange()
                                            1 -> onNeedRide?.invoke() ?: onModeChange()
                                        }
                                    }
                                },
                                enabled = enabled,
                                modifier = Modifier.weight(1f).then(if (selected) Modifier.darkBrandAction(CircleShape) else Modifier),
                                shape = CircleShape,
                                color = if (selected && !dark) RideInk else Color.Transparent,
                                shadowElevation = if (selected && !dark) 6.dp else 0.dp
                            ) {
                                Box(
                                    Modifier.heightIn(min = 38.dp)
                                        .background(
                                            if (selected && !dark) Brush.verticalGradient(
                                                listOf(
                                                    Color(0xFF5A514D),
                                                    Color(0xFF282321)
                                                )
                                            ) else Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Transparent)
                                            )
                                        )
                                        .padding(vertical = 5.dp, horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        title,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) { if (dark) MaterialTheme.colorScheme.onPrimary else Color.White } else RideInk.brandInk,
                                        textAlign = TextAlign.Center,
                                        maxLines = if (dark) 2 else 1,
                                        softWrap = dark,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(13.dp))
                Glass {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(Modifier.padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(12.dp).background(RideInk.brandInk, CircleShape))
                            Canvas(Modifier.size(2.dp, 64.dp)) { drawLine(Color(0xFFF0CBBB), Offset.Zero, Offset(0f, size.height), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))) }
                            Box(Modifier.size(14.dp).background(RideAccent, RoundedCornerShape(4.dp)))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LocationSelectorField(
                                label = stringResource(R.string.from),
                                selectedLocation = originLocation,
                                onLocationSelected = { loc ->
                                    originLocation = loc
                                    draft = draft.copy(origin = RideLocation(loc.name, loc.lat, loc.lng))
                                }
                            )
                            LocationSelectorField(
                                label = stringResource(R.string.to),
                                selectedLocation = destinationLocation,
                                onLocationSelected = { loc ->
                                    destinationLocation = loc
                                    draft = draft.copy(destination = RideLocation(loc.name, loc.lat, loc.lng))
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(13.dp))
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormChoice(stringResource(R.string.booking_date), draft.departureDate.rideLabel(), Icons.Default.DateRange, Modifier.weight(1f), enabled) {
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                draft = draft.copy(departureDate = LocalDate.of(y, m + 1, d))
                            },
                            draft.departureDate.year,
                            draft.departureDate.monthValue - 1,
                            draft.departureDate.dayOfMonth
                        ).show()
                    }
                    FormChoice(stringResource(R.string.live_departure),
                        if (draft.leaveNow) stringResource(R.string.schedule_now) else draft.departureTime.rideLabel(),
                        Icons.Default.DateRange, Modifier.weight(1f), enabled) {
                        TimePickerDialog(
                            context,
                            { _, h, m -> draft = draft.copy(departureTime = LocalTime.of(h, m), leaveNow = false) },
                            draft.departureTime.hour,
                            draft.departureTime.minute,
                            false
                        ).show()
                    }
                }
                Spacer(Modifier.height(10.dp))
                // "Leave now": the ride departs in a few minutes, so nearby passengers can still book it.
                LeaveNowChip(draft.leaveNow, enabled, stringResource(R.string.offer_leave_now, OfferRideDraft.LEAVE_NOW_MINUTES.toInt())) {
                    draft = if (draft.leaveNow) draft.copy(leaveNow = false)
                    else draft.copy(leaveNow = true, departureDate = LocalDate.now(CAMPUS_ZONE))
                }
                Spacer(Modifier.height(13.dp))
                Glass {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.available_seats_label), fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold)
                        Row(Modifier.widthIn(max = 106.dp).fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(screenState.policy.maxSeats) { Box(Modifier.weight(1f).height(8.dp).background(if (it < seats) RideInk.brandInk else Color(0xFFFCE1D5).brandSurface, CircleShape)) }
                        }
                    }
                    FilledIconButton(
                        { draft = draft.copy(seats = (seats - 1).coerceAtLeast(1)) },
                        Modifier.size(44.dp),
                        enabled = enabled && seats > 1,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White.brandSurface, contentColor = RideInk.brandInk)
                    ) {
                        Text("−", fontSize = 26.sp)
                    }
                    Text("$seats", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    FilledIconButton(
                        { draft = draft.copy(seats = (seats + 1).coerceAtMost(screenState.policy.maxSeats)) },
                        Modifier.size(46.dp),
                        enabled = enabled && seats < screenState.policy.maxSeats,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (dark) MaterialTheme.colorScheme.primary else Color.Black, contentColor = if (dark) MaterialTheme.colorScheme.onPrimary else Color.White)
                    ) {
                        Text("+", fontSize = 30.sp, lineHeight = 34.sp, color = LocalContentColor.current)
                    }
                    }
                }
                Spacer(Modifier.height(13.dp))
                Glass {
                Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
                    Text(stringResource(R.string.suggested_contribution_label), fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(String.format(Locale.ENGLISH, "RM %.2f", amount), fontSize = 30.sp, lineHeight = 39.sp, fontWeight = FontWeight.ExtraBold)
                        Text(" " + stringResource(R.string.per_seat), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = RideMuted.brandInk)
                        Box(Modifier.background(Color.White.brandSurface, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp)) {
                            Text(
                                effectiveDistanceKm?.let { String.format(Locale.US, "%.1f km", it) } ?: "",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = effectiveDistanceKm?.let {
                            String.format(Locale.US, "%.1f km x RM %.2f/km fuel share - you can adjust it.", it, fuelSharePerKm)
                        } ?: stringResource(R.string.offer_contribution_hint),
                        fontSize = 13.sp, lineHeight = 17.sp, color = Color(0xFF584B45).brandInk
                    )
                    Spacer(Modifier.height(10.dp))
                    GradientSlider(
                        value = amount,
                        onValueChange = { amountEdited = true; draft = draft.copy(contributionSen = (it * 100).roundToInt()) },
                        // Contribution may be anything from RM0 up to the server's cap (RM8).
                        valueRange = 0f..maxOf(.01f, screenState.policy.maxContributionSen / 100f),
                        enabled = enabled && screenState.policy.maxContributionSen > 0,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf(
                            "RM 0",
                            suggestedAmount?.let { String.format(Locale.getDefault(), "RM %.2f suggested", it) } ?: "",
                            String.format(Locale.getDefault(), "RM %.2f max", screenState.policy.maxContributionSen / 100f)
                        ).forEach { Text(it, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF594B44).brandInk) }
                    }
                }
                }
                Spacer(Modifier.height(21.dp))
                RideFormFeedback(issues, submissionState)
                RideAction(
                    if (isPosting) stringResource(R.string.publishing_offer) else stringResource(R.string.confirm_and_post_offer),
                    enabled = enabled,
                    action = submit
                )
            }
        }
    }
}

@Composable
private fun Modifier.offerSurface(shape: Shape = RoundedCornerShape(30.dp)): Modifier =
    if (LocalBrandPalette.current.dark) darkBrandGlass(shape, highlighted = true)
    else shadow(14.dp, shape, clip = false, ambientColor = Color(0xFFAE9180).copy(alpha = .7f), spotColor = Color(0xFFAE9180).copy(alpha = .7f))
        .background(Brush.linearGradient(listOf(Color(0xFFFFFCFA).copy(alpha = .88f).brandSurface, Color(0xFFFDE7DE).copy(alpha = .7f).brandSurface)), shape)
        .border(1.dp, Color.White, shape)
        .padding(1.dp).border(.7.dp, Color(0xFFF0CEBF), shape)

@Composable
private fun OfferChoice(label: String, value: String, modifier: Modifier, compact: Boolean = false, enabled: Boolean = true, click: () -> Unit) {
    Row(
        modifier.fillMaxHeight().offerSurface().clickable(enabled = enabled, onClick = click).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!compact) Box(Modifier.size(40.dp).background(Color(0xFFFCE0D2), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            if (label == "Date") FeatureIcon(FeatureSymbol.Calendar, Modifier.size(18.dp), tint = RideInk)
            else Canvas(Modifier.size(17.dp)) {
                drawCircle(RideInk, style = Stroke(1.5.dp.toPx()))
                drawLine(RideInk, Offset(size.width / 2, size.height / 2), Offset(size.width / 2, size.height * .2f), 1.5.dp.toPx())
                drawLine(RideInk, Offset(size.width / 2, size.height / 2), Offset(size.width * .7f, size.height * .65f), 1.5.dp.toPx())
            }
        }
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = RideMuted.brandInk)
            Text(value, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Preview(name = "Reference", widthDp = 390, heightDp = 844)
@Preview(name = "Small phone", widthDp = 320, heightDp = 640, fontScale = 1.15f)
@Preview(name = "Tablet", widthDp = 800, heightDp = 1000)
@Preview(name = "Dark", widthDp = 390, heightDp = 844, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun OfferRidePreview() { UMPoolingTheme { OfferRideScreen({}, {}, {}) } }

@Preview(name = "Submitting", widthDp = 390, heightDp = 1000)
@Composable
private fun OfferRideLoadingPreview() {
    UMPoolingTheme { OfferRideScreen({}, {}, {}, screenState = RideFormScreenState(RideSubmissionState.Loading)) }
}
