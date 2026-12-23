package com.fopgang.umpooling.matching

import com.fopgang.umpooling.ui.theme.brandSurface
import com.fopgang.umpooling.ui.theme.brandInk
import com.fopgang.umpooling.ui.theme.lightBrandGlow
import com.fopgang.umpooling.ui.theme.darkBrandBackdrop
import com.fopgang.umpooling.ui.theme.darkBrandGlass
import com.fopgang.umpooling.ui.theme.darkBrandAction
import com.fopgang.umpooling.ui.theme.LocalBrandPalette

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.fopgang.umpooling.R
import com.fopgang.umpooling.SupabaseClientProvider
import com.fopgang.umpooling.data.CampusLocation
import com.fopgang.umpooling.data.CampusLocationProvider
import com.fopgang.umpooling.data.Haversine
import com.fopgang.umpooling.data.NewSavedRoute
import com.fopgang.umpooling.data.SavedRoute
import com.fopgang.umpooling.data.repository.RideRepository
import com.fopgang.umpooling.ui.components.FigmaIcon
import com.fopgang.umpooling.ui.matching.LocationSelectorField
import com.fopgang.umpooling.ui.theme.UMPoolingTheme
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

/** Page background, used to make shadowed cards opaque (a translucent card shows its own shadow through it). */
private val PeachBase = Color(0xFFFCEBE3)
private val SavedInk = Color(0xFF25211F)
private val SavedMuted = Color(0xFF74635D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedRoutesScreen(
    back: () -> Unit = {},
    unavailable: () -> Unit = {},
    onNavigate: (String) -> Unit = { unavailable() },
    showSamples: Boolean = false,
    /** Passenger (or Both): a route opens Find a Carpool filtered to it. */
    onFindRide: (com.fopgang.umpooling.booking.FindRideCriteria) -> Unit = { onNavigate("find_ride") },
    /** Driver: a route opens Offer a Ride filled in. */
    onOfferRide: (com.fopgang.umpooling.booking.OfferRideDraft) -> Unit = { onNavigate("offer_ride") },
    canBook: Boolean = true,
    repository: RideRepository = remember { RideRepository() }
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var originLocation by remember { mutableStateOf<CampusLocation?>(null) }
    var destinationLocation by remember { mutableStateOf<CampusLocation?>(null) }
    var preferredTime by remember { mutableStateOf(java.time.LocalTime.of(8, 30)) }

    // B-46: routes live only in the database (saved_routes), so every device shows the same list.
    var savedRoutes by remember { mutableStateOf<List<SavedRoute>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SavedRoute?>(null) }
    var deleteFailed by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { java.time.format.DateTimeFormatter.ofPattern("h:mm a", locale) }

    /** A route's usual time, or 8:30 AM when it has none. */
    fun timeOf(route: SavedRoute): java.time.LocalTime =
        route.preferredTime?.let { runCatching { java.time.LocalTime.parse(it) }.getOrNull() } ?: java.time.LocalTime.of(8, 30)
    /** The next day the route's time is still ahead: today, or tomorrow once it has passed. */
    fun nextDate(time: java.time.LocalTime): java.time.LocalDate {
        val now = java.time.ZonedDateTime.now(com.fopgang.umpooling.booking.CAMPUS_ZONE)
        return if (now.toLocalTime().isBefore(time)) now.toLocalDate() else now.toLocalDate().plusDays(1)
    }
    fun place(loc: CampusLocation?) = loc?.let { com.fopgang.umpooling.booking.RideLocation(it.name, it.lat, it.lng) }
        ?: com.fopgang.umpooling.booking.RideLocation("")
    fun open(origin: CampusLocation?, destination: CampusLocation?, time: java.time.LocalTime) {
        val date = nextDate(time)
        if (canBook) onFindRide(com.fopgang.umpooling.booking.FindRideCriteria(place(origin), place(destination), date, time, seats = 1))
        else onOfferRide(com.fopgang.umpooling.booking.OfferRideDraft(place(origin), place(destination), date, time))
    }

    val coroutineScope = rememberCoroutineScope()

    val dark = LocalBrandPalette.current.dark
    val accent = if (dark) MaterialTheme.colorScheme.primary else Color(0xFF9C3924)
    val dashColor = if (dark) MaterialTheme.colorScheme.primary.copy(alpha = .85f) else Color(0xFFF0AE97)

    fun refreshRoutes() {
        val currentUserId = SupabaseClientProvider.client.auth.currentUserOrNull()?.id ?: return
        coroutineScope.launch {
            isLoading = true
            repository.getSavedRoutes(currentUserId).fold(
                onSuccess = { routes ->
                    savedRoutes = routes.sortedBy { it.preferredTime ?: "" }
                    loadFailed = false
                    isLoading = false
                },
                onFailure = {
                    loadFailed = true
                    isLoading = false
                }
            )
        }
    }

    LaunchedEffect(Unit) {
        refreshRoutes()
    }

    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(fontFamily = FontFamily.SansSerif, color = SavedInk.brandInk, fontSize = 15.sp),
        LocalMinimumInteractiveComponentSize provides 0.dp
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFFCEBE3).brandSurface).darkBrandBackdrop().lightBrandGlow {
                val light = Brush.radialGradient(listOf(Color.White, Color.Transparent), Offset.Zero, size.width * .8f)
                val peach = Brush.radialGradient(listOf(Color(0xFFF7C5B8), Color.Transparent),
                    Offset(size.width * .9f, size.height * .16f), size.width * .75f)
                val bottom = Brush.radialGradient(listOf(Color(0xFFFBD2C4), Color.Transparent),
                    Offset(0f, size.height), size.width * .65f)
                onDrawBehind { drawRect(light); drawRect(peach); drawRect(bottom) }
            }.verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 52.dp, bottom = 32.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.darkBrandGlass(CircleShape),
                    shape = CircleShape, color = if (dark) Color.Transparent else Color.White.copy(alpha = .85f).compositeOver(PeachBase).brandSurface,
                    border = if (dark) null else BorderStroke(1.dp, Color(0xFFF9D8CE)),
                    shadowElevation = if (dark) 0.dp else 3.dp
                ) {
                    IconButton(back, Modifier.size(46.dp)) {
                        FigmaIcon(R.drawable.saved_frame6, Modifier.size(19.dp), stringResource(R.string.back))
                    }
                }
                Text(stringResource(R.string.saved_routes), Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp)
                Surface(Modifier.darkBrandAction(CircleShape), shape = CircleShape,
                    color = if (dark) Color.Transparent else Color(0xFFF39C80).copy(alpha = .85f),
                    border = if (dark) null else BorderStroke(.75.dp, Color(0xFFFFD2BE))) {
                    val addRouteLabel = stringResource(R.string.save_new_route)
                    IconButton({ adding = true }, Modifier.size(if (dark) 48.dp else 44.dp)) {
                        SavedPlus(if (dark) MaterialTheme.colorScheme.onPrimary else SavedInk, Modifier.size(20.dp)
                            .semantics { contentDescription = addRouteLabel })
                    }
                }
            }
            Spacer(Modifier.height(13.dp))
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                val routes = listOf(
                    Triple(R.string.saved_route1, R.string.saved_meta1, R.drawable.saved_frame),
                    Triple(R.string.saved_route2, R.string.saved_meta2, R.drawable.saved_frame1),
                    Triple(R.string.saved_route3, R.string.saved_meta3, R.drawable.saved_frame2)
                )
                if (showSamples) {
                    Surface(
                        shape = CircleShape,
                        color = if (dark) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFFFE2D3),
                        border = BorderStroke(1.dp, if (dark) MaterialTheme.colorScheme.primary.copy(alpha = .5f) else Color(0xFFF3AC95)),
                    ) {
                        Text(
                            stringResource(R.string.sample_data_badge),
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (dark) MaterialTheme.colorScheme.primary else Color(0xFF85412B),
                        )
                    }
                    routes.forEachIndexed { index, (title, subtitle, icon) ->
                        SavedRouteRow(
                            stringResource(title), stringResource(subtitle), icon,
                            if (index == 1) stringResource(R.string.offer_ride).replace("a Ride", "ride")
                            else stringResource(R.string.find_ride), { onNavigate(if (index == 1) "offer_ride" else "find_ride") }
                        )
                    }
                }

                if (loadFailed) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.saved_load_failed), Modifier.weight(1f), color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                    TextButton({ refreshRoutes() }) { Text(stringResource(R.string.booking_retry), fontWeight = FontWeight.Bold) }
                }
                if (isLoading && savedRoutes.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!showSamples && !isLoading && !loadFailed && savedRoutes.isEmpty())
                    Text(stringResource(R.string.saved_empty), Modifier.padding(horizontal = 4.dp), color = SavedMuted.brandInk, fontSize = 14.sp, lineHeight = 20.sp)
                savedRoutes.forEach { route ->
                    val originLoc = route.originZone?.let { CampusLocationProvider.findById(it) }
                    val destLoc = route.destinationZone?.let { CampusLocationProvider.findById(it) }
                    val time = timeOf(route)
                    val title = "${originLoc?.name ?: route.originZone.orEmpty()} → ${destLoc?.name ?: route.destinationZone.orEmpty()}"
                    val distance = route.distanceKm?.takeIf { it > 0 }?.let { String.format(locale, "%.1f km", it) }
                    val subtitle = listOfNotNull(stringResource(R.string.saved_usually, time.format(timeFormat)), distance).joinToString(" · ")
                    SavedRouteRow(
                        title, subtitle, R.drawable.saved_frame1,
                        stringResource(if (canBook) R.string.find_ride else R.string.saved_offer_ride), { open(originLoc, destLoc, time) },
                        onDelete = { deleting = route },
                    )
                }
            }
            Spacer(Modifier.height(17.dp))
            Text(stringResource(R.string.saved_places), Modifier.padding(start = 4.dp),
                fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp)
            Spacer(Modifier.height(9.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(R.string.kk11, R.string.fsktm, R.string.library, R.string.kl_sentral).forEachIndexed { index, place ->
                    val placeName = stringResource(place)
                    Surface(
                        // B-46: a saved place starts a search (or an offer) from that place.
                        onClick = { open(CampusLocationProvider.resolve(placeName), null, java.time.LocalTime.now(com.fopgang.umpooling.booking.CAMPUS_ZONE).plusMinutes(15)) },
                        shape = CircleShape,
                        modifier = Modifier.darkBrandGlass(CircleShape),
                        color = if (dark) Color.Transparent else Color.White.copy(alpha = .8f).compositeOver(PeachBase).brandSurface,
                        border = if (dark) null else BorderStroke(1.dp, Color.White),
                        shadowElevation = if (dark) 0.dp else 4.dp
                    ) {
                        Row(
                            Modifier.heightIn(min = 38.dp).padding(horizontal = 15.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painterResource(if (index == 0) R.drawable.saved_frame else R.drawable.saved_frame4),
                                null, Modifier.size(12.dp),
                                colorFilter = ColorFilter.tint(if (dark) MaterialTheme.colorScheme.primary else Color(0xFFCF482B))
                            )
                            Text(stringResource(place), fontSize = 14.sp, lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val addLabel = stringResource(R.string.save_new_route)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp)
                    .clip(CircleShape).darkBrandGlass(CircleShape, outlined = false)
                    .background(if (dark) Color.Transparent else Color.White.copy(alpha = .4f))
                    .drawWithCache {
                        val stroke = Stroke(width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                        onDrawBehind {
                            val inset = stroke.width / 2
                            drawRoundRect(dashColor, Offset(inset, inset),
                                Size(size.width - stroke.width, size.height - stroke.width),
                                CornerRadius(size.height / 2), style = stroke)
                        }
                    }.clickable { adding = true }.padding(horizontal = 16.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                SavedPlus(accent, Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text(addLabel, fontSize = 16.sp, lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold, color = accent)
            }
        }
    }

    deleting?.let { route ->
        val name = listOfNotNull(route.originZone?.let { CampusLocationProvider.findById(it)?.name ?: it },
            route.destinationZone?.let { CampusLocationProvider.findById(it)?.name ?: it }).joinToString(" → ")
        AlertDialog(
            onDismissRequest = { deleting = null; deleteFailed = false },
            title = { Text(stringResource(R.string.saved_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.saved_delete_body, name))
                    if (deleteFailed) Text(stringResource(R.string.saved_delete_failed), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton({
                    val id = route.routeId ?: return@TextButton
                    coroutineScope.launch {
                        repository.deleteSavedRoute(id).fold(
                            onSuccess = { deleting = null; deleteFailed = false; refreshRoutes() },
                            onFailure = { deleteFailed = true },
                        )
                    }
                }) { Text(stringResource(R.string.saved_delete_confirm), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ deleting = null; deleteFailed = false }) { Text(stringResource(R.string.gate_not_now)) } },
        )
    }

    if (adding) {
        Dialog(onDismissRequest = { adding = false; saveFailed = false }) {
            val colors = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(28.dp)
            val canSave = !isSaving && originLocation != null && destinationLocation != null
            Surface(
                shape = shape,
                color = if (dark) Color.Transparent else Color(0xFFFFF7F5).brandSurface,
                border = if (dark) null else BorderStroke(1.dp, Color(0xFFF9D8CE)),
                shadowElevation = if (dark) 0.dp else 16.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp).darkBrandGlass(shape, highlighted = true)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.saved_dialog_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = SavedInk.brandInk
                    )
                    Text(
                        text = stringResource(R.string.saved_dialog_body),
                        fontSize = 13.sp,
                        color = SavedMuted.brandInk,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = stringResource(R.string.saved_from_label),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SavedMuted.brandInk
                    )
                    LocationSelectorField(
                        label = stringResource(R.string.saved_choose_place),
                        selectedLocation = originLocation,
                        onLocationSelected = { originLocation = it }
                    )

                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = stringResource(R.string.saved_to_label),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SavedMuted.brandInk
                    )
                    LocationSelectorField(
                        label = stringResource(R.string.saved_choose_place),
                        selectedLocation = destinationLocation,
                        onLocationSelected = { destinationLocation = it }
                    )

                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = stringResource(R.string.saved_time_label),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SavedMuted.brandInk
                    )
                    // B-46: a clock picker instead of free text.
                    Surface(
                        onClick = {
                            android.app.TimePickerDialog(context, { _, hour, minute -> preferredTime = java.time.LocalTime.of(hour, minute) },
                                preferredTime.hour, preferredTime.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                        },
                        shape = CircleShape, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        color = if (dark) colors.surface else Color.White,
                        border = BorderStroke(1.dp, if (dark) colors.outline else Color(0xFFF2CDBF)),
                    ) {
                        Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), contentAlignment = Alignment.CenterStart) {
                            Text(preferredTime.format(timeFormat), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (saveFailed) Text(stringResource(R.string.saved_save_failed), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val orig = originLocation
                            val dest = destinationLocation
                            if (orig != null && dest != null) {
                                val distanceKm = if (orig.lat != null && orig.lng != null && dest.lat != null && dest.lng != null) {
                                    Haversine.estimateRoadDistanceKm(orig.lat, orig.lng, dest.lat, dest.lng)
                                } else 0.0

                                val user = SupabaseClientProvider.client.auth.currentUserOrNull()
                                if (user == null || orig.ewkt == null || dest.ewkt == null) saveFailed = true
                                else {
                                isSaving = true
                                saveFailed = false
                                coroutineScope.launch {
                                    val newRoute = NewSavedRoute(
                                        userId = user.id,
                                        originGeo = orig.ewkt!!,
                                        destinationGeo = dest.ewkt!!,
                                        originZone = orig.id,
                                        destinationZone = dest.id,
                                        distanceKm = distanceKm,
                                        preferredTime = preferredTime.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                                    )
                                    repository.createSavedRoute(newRoute).fold(
                                        onSuccess = {
                                            isSaving = false
                                            adding = false
                                            originLocation = null
                                            destinationLocation = null
                                            refreshRoutes()
                                        },
                                        onFailure = {
                                            // Keep the dialog open and say why, instead of closing silently.
                                            android.util.Log.w("SavedRoutes", "Save failed", it)
                                            isSaving = false
                                            saveFailed = true
                                        }
                                    )
                                }
                                }
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .then(if (canSave) Modifier.darkBrandAction(CircleShape) else Modifier),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dark) Color.Transparent else Color.Black,
                            contentColor = if (dark) colors.onPrimary else Color.White
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = if (dark) colors.primary else Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.saved_save),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dark) LocalContentColor.current else Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedRouteRow(title: String, subtitle: String, icon: Int, action: String, onAction: () -> Unit, onDelete: (() -> Unit)? = null) {
    val dark = LocalBrandPalette.current.dark
    val shape = RoundedCornerShape(28.dp)
    Surface(
        Modifier.fillMaxWidth().darkBrandGlass(shape, highlighted = true), shape = shape,
        color = if (dark) Color.Transparent else Color.White.copy(alpha = .82f).compositeOver(PeachBase).brandSurface,
        border = if (dark) null else BorderStroke(1.dp, Color.White),
        shadowElevation = if (dark) 0.dp else 9.dp
    ) {
        Row(
            Modifier.heightIn(min = 75.dp).padding(horizontal = 17.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(40.dp).background(
                    if (icon == R.drawable.saved_frame) Color(0xFF2B2623) else Color(0xFFFFE1D3),
                    RoundedCornerShape(13.dp)
                ), contentAlignment = Alignment.Center
            ) { FigmaIcon(icon, Modifier.size(18.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 16.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-.45).sp)
                Text(subtitle, fontSize = 13.sp, lineHeight = 16.sp, color = SavedMuted.brandInk, letterSpacing = (-.25).sp)
            }
            Button(
                onAction, Modifier.heightIn(min = 34.dp).darkBrandAction(CircleShape), shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (dark) Color.Transparent else Color.Black)
            ) {
                Text(action, fontFamily = FontFamily.SansSerif, color = if (dark) MaterialTheme.colorScheme.onPrimary else Color.White,
                    fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            onDelete?.let {
                IconButton(it, Modifier.size(36.dp)) {
                    Icon(androidx.compose.material.icons.Icons.Filled.Delete, stringResource(R.string.saved_delete), tint = SavedMuted.brandInk)
                }
            }
        }
    }
}

@Composable
private fun SavedPlus(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val width = 1.8.dp.toPx()
        drawLine(color, Offset(size.width * .2f, size.height / 2), Offset(size.width * .8f, size.height / 2),
            width, StrokeCap.Round)
        drawLine(color, Offset(size.width / 2, size.height * .2f), Offset(size.width / 2, size.height * .8f),
            width, StrokeCap.Round)
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun SavedPreview() { UMPoolingTheme { SavedRoutesScreen({}, {}, showSamples = true) } }

@Preview(name = "Saved routes dark", widthDp = 390, heightDp = 844, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SavedRoutesDarkPreview() {
    UMPoolingTheme { SavedRoutesScreen(showSamples = false) }
}
