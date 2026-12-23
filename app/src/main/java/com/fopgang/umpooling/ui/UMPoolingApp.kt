package com.fopgang.umpooling.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.compose.ui.platform.LocalConfiguration
import com.fopgang.umpooling.booking.myTripItems
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.fopgang.umpooling.ui.components.LocalCommuterNavigationPadding
import com.fopgang.umpooling.R
import com.fopgang.umpooling.ai.VoiceRequestScreen
import com.fopgang.umpooling.data.CampusLocationProvider
import java.time.temporal.ChronoUnit
import com.fopgang.umpooling.auth.*
import com.fopgang.umpooling.booking.*
import com.fopgang.umpooling.booking.DemoRideIds
import com.fopgang.umpooling.booking.RideMatchScreen
import com.fopgang.umpooling.booking.BookingConfirmationScreen
import com.fopgang.umpooling.booking.OfferRideScreen
import com.fopgang.umpooling.booking.ScheduleRideScreen
import com.fopgang.umpooling.booking.ConfirmedTripTicketScreen
import com.fopgang.umpooling.booking.RequestFutureRideScreen
import com.fopgang.umpooling.home.HomeScreen
import com.fopgang.umpooling.notifications.LiveNotificationScreen
import com.fopgang.umpooling.matching.SavedRoutesScreen
import com.fopgang.umpooling.profile.DemoProfileGateway
import com.fopgang.umpooling.profile.DisplayPreferences
import com.fopgang.umpooling.profile.DisplaySettingsScreen
import com.fopgang.umpooling.profile.ProfileEditScreen
import com.fopgang.umpooling.profile.ProfileScreen
import com.fopgang.umpooling.profile.ProfileViewModel
import com.fopgang.umpooling.profile.RoleSetupScreen
import com.fopgang.umpooling.profile.ChangeRoleScreen
import com.fopgang.umpooling.profile.MyVehicleScreen
import com.fopgang.umpooling.profile.MyRidesScreen
import com.fopgang.umpooling.profile.MyRatingsScreen
import com.fopgang.umpooling.driver.RideRequestsScreen
import com.fopgang.umpooling.data.UserRole
import com.fopgang.umpooling.data.repository.ProfileRepository
import com.fopgang.umpooling.safety.*
import com.fopgang.umpooling.ui.components.CommuterNavigation
import com.fopgang.umpooling.ui.components.CommuterTab
import com.fopgang.umpooling.ui.components.LoadingState
import com.fopgang.umpooling.ui.components.PeachBackground
import com.fopgang.umpooling.ui.matching.FeedScreen
import java.time.Instant
import com.fopgang.umpooling.chat.ChatScreen
import com.fopgang.umpooling.dashboard.GreenCommuterTierScreen
import com.fopgang.umpooling.dashboard.SustainabilityDashboardScreen
import com.fopgang.umpooling.notifications.NotificationPreferences
import com.fopgang.umpooling.notifications.NotificationSettingsScreen

import android.net.Uri
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.*
import androidx.navigation.NavGraph.Companion.findStartDestination
import java.time.Clock
import com.fopgang.umpooling.coordination.*
import androidx.compose.ui.platform.LocalContext

/** Session access is decided before rendering destinations, including restored history. */
@Composable
internal fun UMPoolingApp(
    authViewModel: AuthViewModel,
    displayPreferences: State<DisplayPreferences>,
    saveDisplayPreferences: (DisplayPreferences) -> Unit
) {
    val state by authViewModel.state.collectAsState()
    if (state.access == AuthAccess.Restoring) {
        PeachBackground { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingState() } }
        return
    }
    val scopeKey = when (val access = state.access) {
        is AuthAccess.Authenticated -> "user/" + access.user.id
        is AuthAccess.VerificationRequired -> "verify/" + access.email
        AuthAccess.Demo -> "demo"
        else -> "signed-out"
    }
    // Discard the prior account's back stack and form state on every access-boundary change.
    key(scopeKey) { UMPoolingContent(authViewModel, state, displayPreferences, saveDisplayPreferences) }
}

@Composable
private fun UMPoolingContent(
    authViewModel: AuthViewModel,
    authState: AuthUiState,
    displayPreferences: State<DisplayPreferences>,
    saveDisplayPreferences: (DisplayPreferences) -> Unit
) {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedTab = CommuterTab.entries.firstOrNull { it.route == currentRoute }
    val start = when(authState.access) {
        is AuthAccess.Authenticated, AuthAccess.Demo -> "home"
        is AuthAccess.VerificationRequired -> "verify"
        else -> "welcome"
    }
    val demo = authState.access == AuthAccess.Demo
    val protected = demo || authState.access is AuthAccess.Authenticated
    var notice by rememberSaveable { mutableIntStateOf(0) }
    var scheduled by rememberSaveable { mutableStateOf(false) }
    // Only a search made on Home carries pickup, destination and date into the feed (B-17).
    var homeSearch by rememberSaveable { mutableStateOf(false) }
    var accessGate by rememberSaveable { mutableStateOf<AccessGate?>(null) }
    var pendingOffer by rememberSaveable(stateSaver = OfferRideDraftSaver) { mutableStateOf(OfferRideDraft()) }
    var criteria by rememberSaveable(stateSaver = FindRideCriteriaSaver) { mutableStateOf(FindRideCriteria()) }
    var transcript by rememberSaveable { mutableStateOf("") }
    var voiceHasDate by rememberSaveable { mutableStateOf(false) }
    var voiceHasTime by rememberSaveable { mutableStateOf(false) }
    var pendingGroups by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var activeBooking by rememberSaveable { mutableStateOf<String?>(null) }
    var completed by rememberSaveable { mutableStateOf(false) }
    var cancelled by rememberSaveable { mutableStateOf(false) }
    var bookedSeats by rememberSaveable { mutableIntStateOf(1) }
    val owner=(authState.access as? AuthAccess.Authenticated)?.user?.id
    val context=LocalContext.current
    val accountStoreOwner=remember {
        object: androidx.lifecycle.ViewModelStoreOwner {
            override val viewModelStore=androidx.lifecycle.ViewModelStore()
        }
    }
    DisposableEffect(accountStoreOwner) { onDispose {accountStoreOwner.viewModelStore.clear()} }
    val accountViewModel: AccountViewModel = androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner=accountStoreOwner,key="account/"+(owner ?: "demo"),
        factory=object: androidx.lifecycle.ViewModelProvider.Factory {
            override fun <T: androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return AccountViewModel(AccountStorage(context.applicationContext,owner ?: "demo"), owner) as T
            }
        })
    val profileViewModel: ProfileViewModel = androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner=accountStoreOwner,key="profile/"+(owner ?: "demo"),
        factory=object: androidx.lifecycle.ViewModelProvider.Factory {
            override fun <T: androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ProfileViewModel(if(owner!=null) ProfileRepository() else DemoProfileGateway()) as T
            }
        })
    val profile by profileViewModel.state.collectAsState()
    val staff = profile.profile?.usersRole == com.fopgang.umpooling.data.UserRole.STAFF_ANALYST
    var impact by remember(owner) { mutableStateOf<com.fopgang.umpooling.data.repository.PersonalImpact?>(null) }
    var impactLoaded by remember(owner) { mutableStateOf(false) }
    val routeEntry by nav.currentBackStackEntryAsState()
    LaunchedEffect(owner, routeEntry?.destination?.route) {
        if (owner != null) {
            profileViewModel.load()
            impactLoaded = false
            impact = null
            com.fopgang.umpooling.data.repository.ImpactRepository().personal()
                .onSuccess { impact = it; impactLoaded = true }
        }
    }
    val account by accountViewModel.state.collectAsState()
    val notificationPreferences=account.preferences
    val savePreferences:(NotificationPreferences)->Unit=accountViewModel::savePreferences
    val link by com.fopgang.umpooling.notifications.NotificationLinks.pending.collectAsState()
    val unavailable: () -> Unit = { notice = R.string.not_connected }
    val message: (Int) -> Unit = { notice = it }
    val navigate: (String) -> Unit = navigate@{ incoming ->
        var requested = incoming
        if(requested == "demo") { authViewModel.enterDemo(); return@navigate }
        if(requested == "find_ride") homeSearch = false
        if(requested.startsWith("saved_place/")) { requested = "find_ride"; homeSearch = true }
        val legacy = when(requested) {
            "ticket" -> "my_trips"
            "request_current_ride" -> if (demo) BookingRoute.OfferDetails(DemoRideIds.HOME_OFFER).encode() else "find_ride"
            else -> requested
        }
        val booking = BookingRoute.decode(legacy)
        val destination = if(booking != null) {
            val prefix = when(booking) {
                is BookingRoute.OfferDetails -> "offer_details"
                is BookingRoute.Confirmation -> "booking_confirmation"
                is BookingRoute.Ticket -> "confirmed_ticket"
            }
            prefix + "/" + Uri.encode(booking.resourceId)
        } else legacy
        val gated = authState.access.destinationFor(destination)
        // B-08, B-09: role and safety rules for booking and offering, checked once the profile is known.
        val signedInProfile = profile.profile
        if (owner != null && signedInProfile != null) {
            accessGateFor(gated, signedInProfile.usersRole, profile.contact != null)?.let { accessGate = it; return@navigate }
        }
        // Home is the root of every tab, so it is never "restored". With restoreState, the Navigation
        // library can file a popped non-tab screen (e.g. the Offer form after posting) under Home's
        // saved slot and bring it back when Home is tapped, so Home could not be reached (B-16).
        val root = nav.graph.findStartDestination()
        if (gated == root.route) {
            if (nav.currentDestination?.id != root.id && !nav.popBackStack(root.id, inclusive = false)) {
                nav.navigate(gated) { popUpTo(nav.graph.id) { inclusive = true }; launchSingleTop = true }
            }
            return@navigate
        }
        nav.navigate(gated) {
            launchSingleTop = true
            if(gated in setOf("my_trips","notifications","profile","dashboard")) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                restoreState = true
            } else if(gated in setOf("find_ride","offer_ride","search_rides") &&
                nav.currentDestination?.route in setOf("find_ride","offer_ride","search_rides")) {
                popUpTo(nav.currentDestination!!.id) { inclusive = true; saveState = true }
                restoreState = true
            }
        }
    }
    val back: () -> Unit = { nav.popBackStack(); Unit }
    val home: () -> Unit = { navigate("home") }
    val openOffer: (String) -> Unit = { navigate(BookingRoute.OfferDetails(it).encode()) }
    val holdApp = owner != null && (profile.profile?.needsRoleSetup == true || (profile.profile == null && !profile.loadFailed))
    // Wait until the app (and its screen history) is showing before opening a tapped notification.
    LaunchedEffect(link,owner,holdApp) {if(owner!=null && link!=null && !holdApp) navigate("notification_open")}
    val showNavigation = protected && !holdApp && (selectedTab != null || currentRoute == "dashboard")
    var navigationHeight by remember { mutableIntStateOf(0) }
    val navigationPadding = if (showNavigation) with(LocalDensity.current) { navigationHeight.toDp() } else 0.dp
    CompositionLocalProvider(LocalCommuterNavigationPadding provides navigationPadding) {
    PeachBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            if(demo) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp), verticalAlignment=Alignment.CenterVertically) {
                Text(stringResource(R.string.auth_demo_banner),Modifier.weight(1f))
                TextButton(authViewModel::logout) { Text(stringResource(R.string.auth_exit_demo)) }
            }
            if(authState.busy && protected) LinearProgressIndicator(Modifier.fillMaxWidth())
            Box(Modifier.widthIn(max = 600.dp).fillMaxWidth().weight(1f)) {
            // A signed-in commuter first waits for their profile (no flash of Home), then must confirm
            // a role once (B-01, B-02). A failed load does not lock anyone out.
            if (holdApp && profile.profile == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingState() }
            } else if (holdApp) {
                RoleSetupScreen(profile, profileViewModel::edit, profileViewModel::save, authViewModel::logout)
            } else {
            NavHost(navController=nav, startDestination=start, modifier=Modifier.fillMaxSize()) {
                if(!protected && authState.access !is AuthAccess.VerificationRequired) {
                    composable("welcome") { WelcomeScreen(navigate) }
                    composable("login") { AuthScreen(false,navigate,back,message,authState) { authViewModel.submit(false,it) } }
                    composable("register") { AuthScreen(true,navigate,back,message,authState) { authViewModel.submit(true,it) } }
                    composable("forgot") {
                        ForgotPasswordScreen(navigate,back,authState,authViewModel::requestReset,authViewModel::completeReset)
                    }
                } else if(authState.access is AuthAccess.VerificationRequired) {
                    composable("verify") { VerificationScreen(authViewModel::logout,message,navigate,authState,authViewModel::verify,authViewModel::resend) }
                } else {
                    composable("home") {
                        // A staff analyst does not ride, so their Home is the campus impact report.
                        if (staff) {
                            SustainabilityDashboardScreen(navigate, owner = owner, staff = true)
                            return@composable
                        }
                        // B-45: the user's own rides, reloaded each time Home opens.
                        val homeLocale = LocalConfiguration.current.locales[0]
                        var homeTripsAttempt by remember { mutableIntStateOf(0) }
                        LaunchedEffect(Unit) { com.fopgang.umpooling.notifications.InboxLive.inserts.collect { homeTripsAttempt++ } }
                        val homeTrips by produceState<Result<List<com.fopgang.umpooling.booking.MyTripItem>>?>(null, owner, demo, homeTripsAttempt) {
                            value = null
                            if (!demo && owner != null) value = com.fopgang.umpooling.coordination.CoordinationRepository(owner).load()
                                .map { it.myTripItems(owner, homeLocale) }
                        }
                        HomeScreen(
                            navigate, unavailable,
                            onSearch = { criteria = it; navigate("find_ride"); homeSearch = true },
                            onOfferWith = { c ->
                                // B-46 device feedback: Offer a Ride from Home pre-fills the two places.
                                pendingOffer = OfferRideDraft(
                                    origin = c.origin,
                                    destination = c.destination,
                                    departureDate = c.departureDate,
                                    seats = c.seats,
                                )
                                navigate("offer_ride")
                            },
                            showSampleRide = demo,
                            profileName = profile.profile?.displayName,
                            role = profile.profile?.usersRole,
                            upcomingTrips = homeTrips,
                            onRetryTrips = { homeTripsAttempt++ },
                        )
                    }
                    composable("find_ride") {
                        FeedScreen(
                            allowDemoFallback = demo,
                            onOfferClicked = { offer -> offer.tripOfferId?.let(openOffer) },
                            onBack = home,
                            onNeedRide = { navigate("search_rides") },
                            onOfferRide = { navigate("offer_ride") },
                            viewerId = owner,
                            initialCriteria = if (homeSearch) criteria.toFeedCriteria() else com.fopgang.umpooling.ui.matching.FeedFilterCriteria(),
                        )
                    }
                    composable("search_rides") {
                        ScheduleRideScreen(
                            back = home,
                            onModeChange = { navigate("offer_ride") },
                            onFind = { criteria = it },
                            // B-13: a scheduled request is saved and shown under My Trips, as passenger.
                            onRequestCreated = { showPassengerTrips(context, owner); scheduled = true; navigate("my_trips") },
                            initialCriteria = criteria,
                            requestText = transcript,
                            onAvailableRides = { navigate("find_ride") },
                            onOfferRide = { navigate("offer_ride") }
                        )
                    }
                    composable("offer_ride") {
                        // B-43: the seat limit follows the driver's saved vehicle (4 for a 5-seat car,
                        // 6 for a 7-seat car); the safe default of 4 applies until seats are set.
                        val vehicleSeats = profile.form.passengerSeats
                            .takeIf { it in com.fopgang.umpooling.profile.ProfileRules.passengerSeatOptions }
                            ?.coerceAtMost(6) ?: 4
                        OfferRideScreen(
                            back = home,
                            // B-43: seats are limited by the driver's vehicle.
                            screenState = com.fopgang.umpooling.booking.RideFormScreenState(policy = com.fopgang.umpooling.booking.RideFormPolicy(
                                maxSeats = profile.profile?.let { it.vehicleSeats ?: if (it.vehicleType == "motorcycle") 1 else 4 } ?: 4)),
                            onModeChange = { navigate("search_rides") },
                            onPost = { pendingOffer = it; if (demo) navigate("posted_offer") },
                            onOfferCreated = { showTripsSide(context, owner, com.fopgang.umpooling.booking.TripSide.DRIVER); navigate("my_trips") },
                            initialDraft = pendingOffer,
                            onAvailableRides = { navigate("find_ride") },
                            onNeedRide = { navigate("search_rides") },
                            screenState = RideFormScreenState(
                                policy = RideFormPolicy(maxSeats = vehicleSeats)
                            )
                        )
                    }
                    composable("posted_offer") {
                        FlowDestination("Offer preview",back,"Demo offer only. A live post requires the ride repository.",
                            listOf("View offer" to { openOffer(DemoRideIds.HOME_OFFER) }, stringResource(R.string.home) to home))
                    }
                    composable("live_offers") {
                        if (owner != null) {
                            val now = Instant.now()
                            FeedScreen(
                                onOfferClicked = { offer -> offer.tripOfferId?.let(openOffer) },
                                onBack = home,
                                onNeedRide = { navigate("search_rides") },
                                onOfferRide = { navigate("offer_ride") },
                                offerFilter = { offer ->
                                    val departure = offer.departureInstant()
                                    offer.tripOfferId != null &&
                                        offer.availableSeats >= criteria.seats &&
                                        departure != null && departure.isAfter(now) &&
                                        departure.atZone(CAMPUS_ZONE).toLocalDate() == criteria.departureDate
                                },
                                viewerId = owner,
                            )
                        }
                    }
                    composable("voice_offers") {
                        val pickup = voiceZoneIds(criteria.origin.name)
                        val destination = voiceZoneIds(criteria.destination.name)
                        FeedScreen(
                            allowDemoFallback = demo,
                            onOfferClicked = { offer -> offer.tripOfferId?.let(openOffer) },
                            onBack = back,
                            onNeedRide = { navigate("search_rides") },
                            onOfferRide = { navigate("offer_ride") },
                            offerFilter = { offer ->
                                val departure = offer.departureInstant()?.atZone(CAMPUS_ZONE)
                                offer.tripOfferId != null &&
                                    offer.availableSeats >= criteria.seats &&
                                    (pickup == null || offer.originZone in pickup) &&
                                    (destination == null || offer.destinationZone in destination) &&
                                    departure != null && (!voiceHasDate || departure.toLocalDate() == criteria.departureDate) &&
                                    (!voiceHasTime || kotlin.math.abs(ChronoUnit.MINUTES.between(
                                        criteria.departureTime, departure.toLocalTime()
                                    )) <= 60)
                            },
                            viewerId = owner,
                        )
                    }
                    composable("immediate_results") {
                        FlowDestination(stringResource(R.string.live_offer_feed),back,"Immediate ride results · demo listings",
                            listOf("View driver and ride details" to { openOffer(DemoRideIds.HOME_OFFER) },
                                "Adjust search" to back,"Save a route" to { navigate("saved") },
                                "Request a ride" to unavailable))
                    }
                    composable("request_future_ride") {
                        ScheduleRideScreen(
                            back = home,
                            onModeChange = { navigate("offer_ride") },
                            onFind = { criteria = it },
                            onRequestCreated = { showPassengerTrips(context, owner); scheduled = true; navigate("my_trips") },
                            initialCriteria = criteria,
                            onAvailableRides = { navigate("find_ride") },
                            onOfferRide = { navigate("offer_ride") }
                        )
                    }
                    composable("offer_details/{id}",arguments=listOf(navArgument("id"){type=NavType.StringType})) { entry ->
                        val id=entry.arguments!!.getString("id")!!
                        if (!demo && owner != null) {
                            LiveBookingScreen(
                                id, owner, criteria, reviewing = false, back = back,
                                onReview = { navigate(BookingRoute.Confirmation(id).encode()) },
                                // Only reached for a booking the passenger already has: open its ticket.
                                onBooked = { bookingId -> navigate(BookingRoute.Ticket(bookingId).encode()) }, onMyTrips = { navigate("my_trips") },
                            )
                        } else {
                            RideMatchScreen(id,back,{ navigate(BookingRoute.Confirmation(it).encode()) },
                                { navigate("chat/offer/"+Uri.encode(it)) },unavailable)
                        }
                    }
                    composable("booking_confirmation/{id}",arguments=listOf(navArgument("id"){type=NavType.StringType})) { entry ->
                        val id=entry.arguments!!.getString("id")!!
                        if (!demo && owner != null) {
                            LiveBookingScreen(
                                id, owner, criteria, reviewing = true, back = back, onReview = {},
                                onBooked = { bookingId ->
                                    nav.navigate("my_trips") { popUpTo("home"); launchSingleTop = true }
                                    navigate(BookingRoute.Ticket(bookingId).encode())
                                },
                                onMyTrips = { navigate("my_trips") },
                            )
                        } else {
                            BookingConfirmationScreen(id,back,{
                                if(demo) {
                                    completed=false;cancelled=false;bookedSeats=criteria.seats
                                    nav.navigate("my_trips") { popUpTo("home"); launchSingleTop=true }
                                    navigate(BookingRoute.Ticket(DemoRideIds.CONFIRMED_BOOKING).encode())
                                } else unavailable()
                            },{ navigate("chat/offer/"+Uri.encode(it)) },unavailable, requestedSeats=criteria.seats)
                        }
                    }
                    composable("confirmed_ticket/{id}",arguments=listOf(navArgument("id"){type=NavType.StringType})) { entry ->
                        val id=entry.arguments!!.getString("id")!!
                        if(!demo && owner!=null) LiveTripsScreen(owner,back,navigate,bookingId=id)
                        else ConfirmedTripTicketScreen(id,back,{navigate("chat/booking/"+Uri.encode(it))},{
                            if(activeBooking==it) navigate("sos/"+Uri.encode(it)) else navigate("active_trip/"+Uri.encode(it))
                        },reservedSeats=bookedSeats)
                    }
                    composable("my_trips") {
                        if(!demo && owner!=null) LiveTripsScreen(owner,back,navigate,role=profile.profile?.usersRole)
                        else {
                        val cards=demoTripItems().filterNot {it.status==MyTripStatus.Active && (completed || cancelled)}.map {item->
                            if(item.status==MyTripStatus.Confirmed) item.copy(
                                seats=bookedSeats,
                                status=when {cancelled->MyTripStatus.Cancelled;completed->MyTripStatus.Completed;else->item.status},
                                detailRoute=when {cancelled->"cancelled_trip";completed->"review";else->item.detailRoute})
                            else item
                        } + pendingGroups.map {id->
                            MyTripItem("group/"+id,MyTripStatus.Pending,stringResource(R.string.trips_pickup_group),id,
                                summary=stringResource(R.string.trips_no_driver),detailRoute="pending_group/"+Uri.encode(id))
                        }
                        MyTripsScreen(cards,navigate={route->
                            if(route=="active_trip/demo-active") activeBooking="demo-active"
                            navigate(route)
                        },onSos={_->
                            activeBooking="demo-active"
                            message(R.string.sos_demo)
                        })
                        }
                    }
                    composable("pending_group/{id}",arguments=listOf(navArgument("id"){type=NavType.StringType})) {
                        FlowDestination("Pending group",back,"No driver assigned. No seat has been reserved.",
                            listOf(stringResource(R.string.my_trips) to {navigate("my_trips")},"Adjust search" to {navigate("find_ride")}))
                    }
                    composable("active_trip/{id}",arguments=listOf(navArgument("id"){type=NavType.StringType})) { entry ->
                        val id=entry.arguments!!.getString("id")!!
                        FlowDestination("Trip status",back,if(activeBooking==id) "Active demo trip" else "The driver must start the trip before SOS is available.",
                            if(demo) listOf("Start demo trip" to {if(!completed && !cancelled) activeBooking=id else unavailable()},
                                "Cancel demo trip" to {activeBooking=null;cancelled=true;navigate("my_trips")},
                                "SOS" to {if(activeBooking==id) navigate("sos/"+Uri.encode(id)) else unavailable()},
                                "Complete demo trip" to {if(activeBooking==id){activeBooking=null;completed=true;navigate("review")} else unavailable()})
                            else emptyList())
                    }
                    composable("cancelled_trip") { FlowDestination("Cancelled trip",back,"This demo record is cancelled.",emptyList()) }
                    composable("notifications") {
                        if(!demo && owner!=null) LiveNotificationScreen(owner,back,navigate)
                        else com.fopgang.umpooling.notifications.DemoNotificationScreen(back,navigate)
                    }
                    composable("notification_open") { if(owner!=null) LiveNotificationScreen(owner,back,navigate,link?.payload) }
                    composable("driver_offer/{id}") {entry->if(owner!=null) LiveTripsScreen(owner,back,navigate,offerId=entry.arguments?.getString("id"))}
                    composable("trip/{id}") {entry->if(owner!=null) LiveTripsScreen(owner,back,navigate,tripId=entry.arguments?.getString("id"))}
                    composable("trip_impact/{id}") { entry ->
                        if (owner != null) TripImpactScreen(owner, entry.arguments?.getString("id").orEmpty(), back) {
                            navigate("dashboard")
                        }
                    }
                    composable(
                        "sos_trip/{id}?prepared={prepared}",
                        arguments = listOf(
                            navArgument("prepared") {
                                type = NavType.BoolType
                                defaultValue = false
                            }
                        )
                    ) { entry ->
                        if (owner != null) {
                            LiveTripsScreen(
                                owner = owner,
                                back = back,
                                navigate = navigate,
                                tripId = entry.arguments?.getString("id"),
                                sos = true,
                                sosPrepared = entry.arguments?.getBoolean("prepared") == true,
                                emergencyContact = profile.contact
                            )
                        }
                    }
                    composable("chat/trip/{id}") {entry->if(owner!=null) LiveChatScreen(owner,ConversationKind.TRIP,entry.arguments!!.getString("id")!!,back)}
                    composable("profile") {
                        LaunchedEffect(Unit) { profileViewModel.refreshImpact() }
                        ProfileScreen(navigate,unavailable,message,
                        notificationPreferences.push,{savePreferences(notificationPreferences.copy(push=it))},authViewModel::logout,
                        name=profile.profile?.displayName,role=profile.profile?.usersRole,impact=profile.impact,
                        email=profile.profile?.usersEmail, notificationsEditable=account.pushReady && !account.pushBusy) }
                    composable("interface_display") {
                        DisplaySettingsScreen(displayPreferences.value, saveDisplayPreferences, back)
                    }
                    composable("profile_setup") { ProfileEditScreen(profile,{profileViewModel.clearMessages();back()},profileViewModel::edit,{ profileViewModel.save() },profileViewModel::load,navigate) }
                    composable("change_role") {
                        ChangeRoleScreen(profile, { profileViewModel.clearMessages(); back() }, { profileViewModel.save(it) }, navigate)
                    }
                    composable("my_vehicle?role={role}", arguments = listOf(navArgument("role") { type = NavType.StringType; nullable = true; defaultValue = null })) { entry ->
                        val pendingRole = entry.arguments?.getString("role")?.takeIf { it in setOf(UserRole.DRIVERS, UserRole.BOTH) }
                        MyVehicleScreen(profile, pendingRole, { profileViewModel.clearMessages(); back() }, profileViewModel::edit,
                            { profileViewModel.save(it) },
                            onSwitched = {
                                profileViewModel.clearMessages()
                                if (!nav.popBackStack("profile", inclusive = false)) navigate("profile")
                            })
                    }
                    composable("ride_requests") { if (owner != null) RideRequestsScreen(owner, back, navigate) }
                    composable("my_rides") { if (owner != null) MyRidesScreen(owner, back, navigate) }
                    composable("my_ratings") { if (owner != null) MyRatingsScreen(owner, back) }
                    composable("emergency_contacts") { EmergencyContactScreen(owner ?: "demo",profile,{profileViewModel.clearMessages();back()},profileViewModel::saveContact,profileViewModel::load) }
                    composable("saved") {
                        // B-46: a saved route opens the feed filtered to it (passengers) or a filled-in offer (drivers).
                        SavedRoutesScreen(back, unavailable, onNavigate = navigate, showSamples = demo,
                            onFindRide = { criteria = it; navigate("find_ride"); homeSearch = true },
                            onOfferRide = { pendingOffer = it; navigate("offer_ride") },
                            canBook = profile.profile?.usersRole != com.fopgang.umpooling.data.UserRole.DRIVERS)
                    }
                    composable("voice") {
                        VoiceRequestScreen(
                            back = back,
                            unavailable = unavailable,
                            onManual = { transcript = it; navigate("search_rides") },
                            onConfirmCriteria = { newCriteria, query, hasDate, hasTime ->
                                transcript = query
                                criteria = newCriteria
                                voiceHasDate = hasDate
                                voiceHasTime = hasTime
                                // B-29: a parsed request opens Schedule a Ride with its fields filled in.
                                navigate("search_rides")
                            }
                        )
                    }
                    listOf("chat","chat/offer/{id}","chat/booking/{id}").forEach { path ->
                        composable(path) { entry ->
                            if(!demo && owner!=null && path=="chat/booking/{id}") LiveChatScreen(owner,ConversationKind.BOOKING,entry.arguments!!.getString("id")!!,back)
                            else if(!demo) FlowDestination("Conversation",back,"Open an existing booking or active trip to chat.",emptyList())
                            else ChatScreen(back,unavailable,conversationId=path+"/"+entry.arguments?.getString("id").orEmpty())
                        }
                    }
                    composable("sos/{id}") { entry ->
                        if(activeBooking==entry.arguments?.getString("id")) SosScreen(back,message)
                        else FlowDestination("SOS unavailable",back,"SOS is available during an active trip.",emptyList())
                    }

                    composable("review") {
                        ReviewScreen(
                            back = home,
                            message = message,
                            onSubmit = { _ ->
                                if (demo) home() else unavailable()
                            }
                        )
                    }

                    composable(
                        route = "review_trip/{tripId}/{revieweeId}",
                        arguments = listOf(
                            navArgument("tripId") {
                                type = NavType.StringType
                            },
                            navArgument("revieweeId") {
                                type = NavType.StringType
                            }
                        )
                    ) { entry ->
                        val tripId = entry.arguments?.getString("tripId")
                        val revieweeId = entry.arguments?.getString("revieweeId")

                        if (
                            !demo &&
                            owner != null &&
                            !tripId.isNullOrBlank() &&
                            !revieweeId.isNullOrBlank()
                        ) {
                            LiveRatingScreen(
                                owner = owner,
                                tripId = tripId,
                                revieweeId = revieweeId,
                                back = back,
                                message = message
                            )
                        } else {
                            FlowDestination(
                                "Review unavailable",
                                back,
                                "A valid completed trip is required.",
                                emptyList()
                            )
                        }
                    }
                    composable("dashboard") {
                        SustainabilityDashboardScreen(navigate, owner = owner, demo = demo,
                            staff = staff)
                    }
                    composable("tier") { GreenCommuterTierScreen(demo = demo, back = back) }
                    composable("notification_settings") {
                        LaunchedEffect(Unit) { accountViewModel.refreshPushPreferences() }
                        NotificationSettingsScreen(
                            preferences = notificationPreferences, change = savePreferences, back = back,
                            live = owner != null, ready = account.pushReady, busy = account.pushBusy,
                            failed = account.pushFailed, retry = accountViewModel::refreshPushPreferences,
                        )
                    }
                }
            }
            }
            // B-34, B-47: live ride updates (driver arrived, new booking, ...) while the app is open.
            if (owner != null && !demo && !holdApp) {
                val currentPath = routeEntry?.destination?.route?.let { route ->
                    routeEntry?.arguments?.getString("id")?.let { route.replace("{id}", it) } ?: route
                }
                com.fopgang.umpooling.notifications.InboxAlertHost(owner, currentPath, navigate, Modifier.align(Alignment.TopCenter))
            }
            if (showNavigation) {
                CommuterNavigation(selectedTab, navigate, staff = staff, modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .onSizeChanged { navigationHeight = it.height }
                        .padding(horizontal = 8.dp, vertical = 4.dp))
            }
            }
        }
    }
    }
    if(authState.issue!=null && authState.access is AuthAccess.Authenticated) AlertDialog(
        onDismissRequest=authViewModel::dismissMessage,text={Text(stringResource(authState.issue.stringId()))},
        confirmButton={TextButton(authViewModel::dismissMessage){Text(stringResource(R.string.close))}})
    accessGate?.let { gate ->
        val (title, body, action) = when (gate) {
            AccessGate.CONTACT -> Triple(R.string.gate_contact_title, R.string.gate_contact_body, R.string.gate_contact_action)
            AccessGate.STAFF -> Triple(R.string.gate_staff_title, R.string.gate_staff_body, R.string.close)
            AccessGate.PASSENGER_OFFER -> Triple(R.string.gate_passenger_offer_title, R.string.gate_passenger_offer_body, R.string.change_role_title)
            else -> Triple(R.string.gate_driver_book_title, R.string.gate_driver_book_body, R.string.change_role_title)
        }
        AlertDialog(onDismissRequest = { accessGate = null },
            title = { Text(stringResource(title)) }, text = { Text(stringResource(body)) },
            confirmButton = { TextButton({
                accessGate = null
                if (gate != AccessGate.STAFF) navigate(if (gate == AccessGate.CONTACT) "emergency_contacts" else "change_role")
            }) { Text(stringResource(action)) } },
            dismissButton = if (gate == AccessGate.STAFF) null else {
                { TextButton({ accessGate = null }) { Text(stringResource(R.string.gate_not_now)) } }
            })
    }
    if (scheduled) AlertDialog(onDismissRequest = { scheduled = false },
        title = { Text(stringResource(R.string.schedule_saved_title)) }, text = { Text(stringResource(R.string.schedule_saved)) },
        confirmButton = { TextButton({ scheduled = false }) { Text(stringResource(R.string.close)) } })
    if(notice!=0) AlertDialog(onDismissRequest={notice=0},title={Text(stringResource(R.string.notice_title))},
        text={Text(stringResource(notice))},confirmButton={TextButton({notice=0}){Text(stringResource(R.string.close))}})
}

private fun voiceZoneIds(name: String): Set<String>? {
    val query = name.trim().takeIf { it.isNotEmpty() } ?: return null
    val locations = CampusLocationProvider.allLocations
    val exact = locations.filter {
        it.id.equals(query, ignoreCase = true) || it.name.equals(query, ignoreCase = true) ||
            it.name.substringBefore('(').trim().equals(query, ignoreCase = true)
    }
    return exact.ifEmpty { CampusLocationProvider.search(query) }.mapTo(mutableSetOf()) { it.id }
}

internal enum class AccessGate { CONTACT, PASSENGER_OFFER, DRIVER_BOOK, STAFF }

/** The only screens a staff analyst can open: the report, notifications and their own account. */
private val STAFF_ROUTES = setOf("home", "dashboard", "notifications", "notification_open", "profile",
    "profile_setup", "interface_display", "notification_settings")

private val BOOKING_ROUTES = setOf("find_ride", "search_rides", "live_offers", "voice_offers", "request_future_ride", "voice")
private val BOOKING_PREFIXES = listOf("offer_details/", "booking_confirmation/")

/**
 * Why [destination] is closed to this user, or null when it is open.
 * B-09: Passenger cannot offer, Driver cannot book. B-08: booking or offering needs an emergency contact.
 */
internal fun accessGateFor(destination: String, role: String, hasContact: Boolean): AccessGate? {
    val booking = destination in BOOKING_ROUTES || BOOKING_PREFIXES.any { destination.startsWith(it) }
    val offering = destination == "offer_ride"
    if (role == UserRole.STAFF_ANALYST) {
        return if (destination.substringBefore('/').substringBefore('?') in STAFF_ROUTES) null else AccessGate.STAFF
    }
    return when {
        offering && role == UserRole.PASSENGERS -> AccessGate.PASSENGER_OFFER
        booking && role == UserRole.DRIVERS -> AccessGate.DRIVER_BOOK
        (booking || offering) && !hasContact -> AccessGate.CONTACT
        else -> null
    }
}

/** Opens the Trips tab on [side], e.g. passenger after scheduling a request, driver after posting an offer. */
private fun showTripsSide(context: android.content.Context, owner: String?, side: com.fopgang.umpooling.booking.TripSide) {
    if (owner == null) return
    context.getSharedPreferences("trips_view", android.content.Context.MODE_PRIVATE).edit { putString("side/$owner", side.name) }
}

private fun showPassengerTrips(context: android.content.Context, owner: String?) =
    showTripsSide(context, owner, com.fopgang.umpooling.booking.TripSide.PASSENGER)

/** B-17: carry the Home search (pickup, destination, date) into the ride feed. Today means "as soon as possible". */
private fun FindRideCriteria.toFeedCriteria(): com.fopgang.umpooling.ui.matching.FeedFilterCriteria {
    fun locate(name: String) = name.trim().takeIf { it.isNotEmpty() }?.let { n ->
        CampusLocationProvider.allLocations.firstOrNull { it.name.equals(n, true) || it.id.equals(n, true) }
    }
    val today = java.time.LocalDate.now(CAMPUS_ZONE)
    return com.fopgang.umpooling.ui.matching.FeedFilterCriteria(
        referenceOrigin = locate(origin.name),
        destinationLocation = locate(destination.name),
        preferredTime = departureDate.takeIf { !leaveNow && it.isAfter(today) }?.atTime(departureTime)?.atZone(CAMPUS_ZONE)?.toInstant(),
    )
}
