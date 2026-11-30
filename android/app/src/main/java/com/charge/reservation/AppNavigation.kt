// Connects the role-specific navigation bars and screen destinations.
package com.charge.reservation

import android.util.Log
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.net.Uri
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.navArgument

import com.charge.reservation.reservation.BookingsScreen
import com.charge.reservation.owner.OwnerReservationsScreen
import com.charge.reservation.owner.OwnerCampsiteDetailsScreen
import com.charge.reservation.model.Campsite
import com.charge.reservation.owner.OwnerCampsiteListScreen
import com.charge.reservation.model.UserProfile
import com.charge.reservation.repository.CampsiteRepository
import com.charge.reservation.model.AvailabilityDay
import com.charge.reservation.owner.CreateCampsiteScreen
import com.charge.reservation.owner.EditCampsiteScreen
import com.charge.reservation.ui.AppBottomBar
import com.charge.reservation.profile.ProfileMenuScreen
import com.charge.reservation.admin.AdminMenuScreen
import com.charge.reservation.admin.OwnerPrivilegeScreen
import com.charge.reservation.repository.OwnerPrivilegeRepository
import com.charge.reservation.admin.ReviewModerationScreen
import com.charge.reservation.message.ReservationMessagingScreen
import com.charge.reservation.message.ReservationMessagesScreen
import com.charge.reservation.admin.AdminMessageLogsScreen
import com.charge.reservation.message.EntrantReservationMessagingScreen
import com.charge.reservation.entrant.ExploreCampsitesScreen
import com.charge.reservation.ui.CampsiteDetailsScreen
import com.charge.reservation.repository.LotteryLookupRepository
import com.charge.reservation.repository.FoundLottery
import com.charge.reservation.lottery.CreateLotteryScreen
import com.charge.reservation.repository.LotteryRepository
import com.charge.reservation.model.Lottery
import com.charge.reservation.owner.OwnerBookedDatesScreen
import com.charge.reservation.booking.InvitationBookingScreen
import com.charge.reservation.notifications.lotterynotifications.LotteryNotificationRoute
import com.charge.reservation.entrant.EntrantLotteriesScreen
import com.charge.reservation.profile.EditProfileScreen
import com.charge.reservation.repository.UserProfileRepository
import com.charge.reservation.notifications.NotificationsRoute
import com.charge.reservation.owner.OwnerLotteryEntrantsScreen
import com.charge.reservation.owner.OwnerLotteriesScreen
import com.charge.reservation.owner.ShareLotteryInvitationScreen
import com.charge.reservation.owner.JoinSharedLotteryScreen
import com.charge.reservation.profile.ProfileSettingsScreen
import com.charge.reservation.profile.PoliciesScreen
import com.charge.reservation.review.CreateReviewScreen
import com.charge.reservation.review.ReviewsScreen
import com.charge.reservation.notifications.CreateNotificationScreen
import com.charge.reservation.notifications.SentNotificationsScreen
import com.charge.reservation.admin.AdminImagesRoute
import com.charge.reservation.admin.AdminCampsitesRoute
import com.charge.reservation.admin.AdminProfilesRoute
import com.charge.reservation.admin.AdminNotificationLogsRoute

private const val LOTTERY_FORM_ROUTE = "createLottery/{campsiteId}?lotteryId={lotteryId}"
private const val BOOKINGS_ROUTE = "bookings?reservationId={reservationId}"

private val bottomTabRoutes = setOf(
    "home", "lotteries", "ownerCampsites", "ownerLotteries",
    "bookings", "profile", "adminCampsites", "admin"
)

/**
 * Connects role navigation with profile, campsite, lottery, and booking screens.
 *
 * @param profile signed-in user's profile used for role and ownership checks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    profile: UserProfile,
    onProfileUpdated: (UserProfile) -> Unit,
    onNotificationPreferenceUpdated: (userId: String, enabled: Boolean) -> Unit,
    onProfileDeleted: () -> Unit
) {
    val navController = rememberNavController()
    val currentScreenEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentScreenEntry?.destination?.route
    var selectedTabRoute by rememberSaveable(profile.id) { mutableStateOf("home") }

    // Detail screens keep the tab that was selected before they opened.
    DisposableEffect(navController, profile.id) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val route = destination.route?.substringBefore('?')
            if (route != null && route in bottomTabRoutes) {
                selectedTabRoute = route
            }
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }

    val showBackButton = currentRoute in listOf(
        "ownerCampsiteDetails/{campsiteId}",
        "shareLotteryInvitation/{lotteryId}",
        "joinSharedLottery/{campsiteId}",
        "ownerLotteryEntrants/{lotteryId}",
        "ownerBookedDates/{campsiteId}",
        "reservationMessaging/{campsiteId}",
        "entrantReservationMessaging/{reservationId}",
        "createCampsite",
        "editCampsite/{campsiteId}",
        LOTTERY_FORM_ROUTE,
        "lotteryNotification/{lotteryId}",
        "personalInfo",
        "notifications",
        "sentNotifications",
        "createNotification",
        "settings",
        "messages",
        "policies",
        "campsiteReviews/{campsiteId}",
        "createReview/{campsiteId}",
        "createReview/{campsiteId}",
        "adminCampsites",
        "adminOwnerPrivileges",
        "adminReviewModeration",
        "adminProfiles",
        "adminImages",
        "adminNotificationLogs",
        "adminMessageLogs"
    ) && navController.previousBackStackEntry != null
    val campsiteRepository = remember { CampsiteRepository() }
    val userProfileRepository = remember {
        UserProfileRepository()
    }

    LaunchedEffect(profile.id, profile.isAdmin, profile.isEntrant, profile.isOwner, profile.removed) {
        if (profile.isAdmin && !profile.removed && (!profile.isEntrant || !profile.isOwner)) {
            userProfileRepository.ensureAdminRoles(
                userId = profile.id,
                onSuccess = { onProfileUpdated(profile.copy(isEntrant = true, isOwner = true)) },
                onFailure = { exception -> Log.e("AdminRoles", "Could not enable admin roles", exception) }
            )
        }
    }
    val lotteryLookupRepository = remember { LotteryLookupRepository() }
    val lotteryRepository = remember { LotteryRepository() }
    var isSavingNotificationPreference by remember(profile.id) { mutableStateOf(false) }
    var notificationPreferenceError by remember(profile.id) { mutableStateOf("") }
    var isDeletingProfile by remember(profile.id) { mutableStateOf(false) }
    var deleteProfileError by remember(profile.id) { mutableStateOf("") }

    val availableRoles = buildList<String> {
        if (!profile.removed) {
            if (profile.isEntrant) add("Entrant")
            if (profile.isOwner) add("Owner")
            if (profile.isAdmin) add("Admin")
        }
    }

    var selectedRole by rememberSaveable(profile.id) {
        mutableStateOf(
            if ("Owner" in availableRoles) {
                "Owner"
            } else {
                availableRoles.firstOrNull().orEmpty()
            }
        )
    }

    // Check the role selection against the profile's current roles.
    val activeRole = selectedRole.takeIf { it in availableRoles }
        ?: availableRoles.firstOrNull()

    var showRoleMenu by remember(profile.id) {
        mutableStateOf(false)
    }

    var ownerCampsites by remember(profile.id) {
        mutableStateOf<List<Campsite>>(emptyList())
    }
    var isLoadingOwnerCampsites by remember(profile.id) {
        mutableStateOf(true)
    }
    var ownerCampsitesError by remember(profile.id) {
        mutableStateOf("")
    }
    var ownerListRetry by remember(profile.id) {
        mutableStateOf(0)
    }

    if (profile.isOwner && !profile.removed) {
        DisposableEffect(profile.id, campsiteRepository, ownerListRetry) {
            isLoadingOwnerCampsites = true
            ownerCampsitesError = ""

            val listener = campsiteRepository.listenToOwnerCampsites(
                ownerId = profile.id,
                onSuccess = { campsites ->
                    ownerCampsites = campsites
                    ownerCampsitesError = ""
                    isLoadingOwnerCampsites = false
                },
                onFailure = { exception ->
                    Log.e("OwnerCampsites","Can not load owner campsites",exception)

                    ownerCampsites = emptyList()
                    ownerCampsitesError = "Can not load your campsites. Please try again."
                    isLoadingOwnerCampsites = false
                }
            )

            onDispose { listener.remove() }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text("Reservation App")
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = { navController.popBackStack() }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_nav_back),
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            navController.navigate("notifications") {
                                launchSingleTop = true
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(
                                R.drawable.ic_nav_notifications
                            ),
                            contentDescription = "Notifications"
                        )
                    }
                    Box {
                        TextButton(
                            enabled = availableRoles.size > 1,
                            onClick = { showRoleMenu = true }
                        ) {
                            Text("Role: ${activeRole ?: "None"}")
                        }

                        DropdownMenu(
                            expanded = showRoleMenu,
                            onDismissRequest = { showRoleMenu = false }
                        ) {
                            availableRoles.forEach { role ->
                                DropdownMenuItem(
                                    text = { Text(role) },
                                    onClick = {
                                        showRoleMenu = false

                                        if (role != activeRole) {
                                            selectedRole = role

                                            navController.navigate("home") {
                                                popUpTo("home") {
                                                    inclusive = true
                                                }
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            AppBottomBar(
                activeRole = activeRole,
                selectedRoute = selectedTabRoute,
                onNavigate = { route ->
                    if (currentRoute?.substringBefore('?') != route) {
                        navController.navigate(route) {
                            popUpTo("home")
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.Center
        ) {

            composable("home") {
                ExploreCampsitesScreen(
                    navController = navController,
                    onCampsiteClick = { campsite ->
                        navController.navigate(
                            "entrantCampsiteDetails/${Uri.encode(campsite.id)}"
                        )
                    },
                    onCampsiteQrScanned = if (profile.isEntrant && !profile.removed) {
                        { campsiteId ->
                            navController.navigate("entrantCampsiteDetails/${Uri.encode(campsiteId)}")
                        }
                    } else {
                        null
                    }
                )
            }

            composable("entrantCampsiteDetails/{campsiteId}") { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId").orEmpty()

                var selectedCampsite by remember(campsiteId) {
                    mutableStateOf<Campsite?>(null)
                }
                var isLoadingCampsite by remember(campsiteId) {
                    mutableStateOf(true)
                }
                var campsiteError by remember(campsiteId) {
                    mutableStateOf("")
                }

                DisposableEffect(campsiteId) {
                    val listener = campsiteRepository.listenToActiveCampsites(
                        onSuccess = { campsites ->
                            selectedCampsite = campsites.find { it.id == campsiteId }
                            isLoadingCampsite = false
                            campsiteError = ""
                        },
                        onFailure = { exception ->
                            campsiteError = exception.message ?: "Could not load campsite"
                            isLoadingCampsite = false
                        }
                    )

                    onDispose { listener.remove() }
                }

                when {
                    isLoadingCampsite -> CircularProgressIndicator()
                    campsiteError.isNotEmpty() -> Text("Could not load campsite: $campsiteError")
                    selectedCampsite == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("This campsite is unavailable.")
                        TextButton(onClick = { navController.popBackStack() }) {
                            Text("Back to campsites")
                        }
                    }
                    else -> {
                        selectedCampsite?.let { campsite ->
                            var foundLotteries by remember(campsite.id) {
                                mutableStateOf<List<FoundLottery>>(emptyList())
                            }
                            var selectedLotteryId by rememberSaveable(campsite.id) {
                                mutableStateOf<String?>(null)
                            }

                            var isLoadingLottery by remember(campsite.id) {
                                mutableStateOf(true)
                            }

                            var lotteryError by remember(campsite.id) {
                                mutableStateOf("")
                            }

                            var availabilityDays by remember(campsite.id) {
                                mutableStateOf<List<AvailabilityDay>>(emptyList())
                            }

                            var isLoadingAvailability by remember(campsite.id) {
                                mutableStateOf(true)
                            }

                            var availabilityError by remember(campsite.id) {
                                mutableStateOf("")
                            }

                            val foundLottery = foundLotteries.firstOrNull {
                                it.lottery.id == selectedLotteryId
                            } ?: foundLotteries.firstOrNull()

                            val lotteryAction = rememberLotteryAction(
                                lottery = foundLottery?.lottery,
                                waitlistCount = foundLottery?.waitlistCount ?: 0,
                                entrantId = profile.id
                            )

                            DisposableEffect(campsite.id) {
                                isLoadingLottery = true
                                lotteryError = ""

                                val listener = lotteryLookupRepository.listenToCampsiteLotteries(
                                    campsiteId = campsite.id,
                                    onSuccess = { result ->
                                        foundLotteries = result
                                        isLoadingLottery = false
                                        lotteryError = ""
                                    },
                                    onFailure = { exception ->
                                        Log.e("LotteryLookup", "Failed to load lottery", exception)
                                        foundLotteries = emptyList()
                                        isLoadingLottery = false
                                        lotteryError =
                                            "Lottery information is unavailable. " +
                                                    "Please check your internet connection and try again."
                                    }
                                )

                                onDispose { listener.remove() }
                            }

                            DisposableEffect(campsite.id) {
                                var active = true

                                isLoadingAvailability = true
                                availabilityError = ""

                                campsiteRepository.getAvailability(
                                    campsiteId = campsite.id,
                                    onSuccess = { days ->
                                        if (active) {
                                            availabilityDays = days
                                            isLoadingAvailability = false
                                        }
                                    },
                                    onFailure = { exception ->
                                        if (active) {
                                            Log.e("CampsiteAvailability", "Failed to load dates", exception)

                                            availabilityError = "Could not load available dates. Please try again."
                                            isLoadingAvailability = false
                                        }
                                    }
                                )

                                onDispose { active = false }
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                if (isLoadingLottery) {
                                    Text("Loading lottery...")
                                } else if (lotteryError.isNotEmpty()) {
                                    Text(lotteryError)
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    CampsiteDetailsScreen(
                                        campsite = campsite,
                                        onBack = { navController.popBackStack() },
                                        lottery = foundLottery?.lottery,
                                        lotteryChoices = foundLotteries.map { it.lottery },
                                        onSelectLottery = { selectedLotteryId = it },
                                        waitlistCount = lotteryAction.waitlistCount,
                                        lotteryButtonState = lotteryAction.buttonState,
                                        isLotteryActionWorking = lotteryAction.isWorking,
                                        lotteryActionError = lotteryAction.error,
                                        now = lotteryAction.now,
                                        onLotteryAction = lotteryAction.onClick,

                                        availabilityDays = availabilityDays,
                                        isLoadingAvailability = isLoadingAvailability,
                                        availabilityError = availabilityError,

                                        onRatingClick = {
                                            navController.navigate(
                                                "campsiteReviews/${Uri.encode(campsite.id)}"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // All ratings count toward the average; only written reviews are listed.
            composable(
                route = "campsiteReviews/{campsiteId}",
                arguments = listOf(
                    navArgument("campsiteId") { type = NavType.StringType }
                )
            ) { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId").orEmpty()

                if (campsiteId.isBlank()) {
                    Text("Campsite not found.")
                } else {
                    ReviewsScreen(
                        campsiteId = campsiteId,
                        userId = profile.id,
                        onWriteReviewClick = {
                            navController.navigate(
                                "createReview/${Uri.encode(campsiteId)}"
                            )
                        }
                    )
                }
            }

            composable(
                route = "createReview/{campsiteId}",
                arguments = listOf(
                    navArgument("campsiteId") { type = NavType.StringType }
                )
            ) { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId").orEmpty()

                when {
                    !profile.isEntrant || profile.removed -> {
                        Text("Only entrants can write reviews.")
                    }

                    campsiteId.isBlank() -> Text("Campsite not found.")

                    else -> CreateReviewScreen(
                        campsiteId = campsiteId,
                        userId = profile.id,
                        onReviewPosted = {
                            // Return to the reviews only if this form is still open.
                            if (navController.currentBackStackEntry == entry) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }

            composable("lotteries") {
                if (profile.isEntrant && !profile.removed) {
                    EntrantLotteriesScreen(
                        entrantId = profile.id,
                        onOpenLottery = { lotteryId ->
                            navController.navigate("lotteryNotification/${Uri.encode(lotteryId)}")
                        }
                    )
                } else {
                    Text("Only entrants can view this page.")
                }
            }

            composable(
                // campsiteId is optional: it preselects a campsite when the lottery has several.
                route = "invitation/{lotteryId}?campsiteId={campsiteId}",
                arguments = listOf(
                    navArgument("lotteryId") { type = NavType.StringType },
                    navArgument("campsiteId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val lotteryId = entry.arguments?.getString("lotteryId")
                val campsiteId = entry.arguments?.getString("campsiteId")
                if (lotteryId == null || !profile.isEntrant || profile.removed) {
                    Text("Only entrants can open invitations.")
                } else {
                    InvitationBookingScreen(
                        lotteryId = lotteryId,
                        initialCampsiteId = campsiteId,
                        onBack = { navController.popBackStack() },
                        onBooked = { navController.popBackStack() },
                        onViewBooking = { reservationId ->
                            selectedRole = "Entrant"
                            navController.navigate("bookings?reservationId=${Uri.encode(reservationId)}") {
                                popUpTo("home")
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }

            // Opened from a lottery notification's "View lottery" button. Shows the
            // result (won / lost / deadline passed / booked / ...) and, for winners,
            // the decline button and the way into the invitation booking flow.
            composable(
                route = "lotteryNotification/{lotteryId}",
                arguments = listOf(navArgument("lotteryId") { type = NavType.StringType })
            ) { entry ->
                val lotteryId = entry.arguments?.getString("lotteryId")
                if (lotteryId == null || !profile.isEntrant || profile.removed) {
                    Text("Only entrants can view lottery notifications.")
                } else {
                    LotteryNotificationRoute(
                        lotteryId = lotteryId,
                        entrantId = profile.id,
                        backLabel = remember(entry) {
                            if (navController.previousBackStackEntry?.destination?.route == "lotteries") {
                                "Back to lotteries"
                            } else {
                                "Back to notifications"
                            }
                        },
                        onOpenInvitation = { id, campsiteId ->
                            val query = campsiteId?.let { "?campsiteId=${Uri.encode(it)}" }.orEmpty()
                            navController.navigate("invitation/${Uri.encode(id)}$query")
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(
                route = BOOKINGS_ROUTE,
                arguments = listOf(
                    navArgument("reservationId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val reservationId = entry.arguments?.getString("reservationId")
                if (activeRole == "Owner" && profile.isOwner && !profile.removed) {
                    when {
                        isLoadingOwnerCampsites -> CircularProgressIndicator()
                        ownerCampsitesError.isNotEmpty() -> Column {
                            Text(ownerCampsitesError)
                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                        else -> OwnerReservationsScreen(
                            ownerId = profile.id,
                            campsites = ownerCampsites
                        )
                    }
                } else if (profile.isEntrant && !profile.removed) {
                    BookingsScreen(
                        entrantId = profile.id,
                        initialReservationId = reservationId,
                        onMessageOwnerClick = { id ->
                            navController.navigate(
                                "entrantReservationMessaging/${Uri.encode(id)}"
                            )
                        },
                        onBackClick = {
                            // Return to the existing Home destination.
                            navController.navigate("home") {
                                popUpTo("home")
                                launchSingleTop = true
                            }
                        }
                    )
                } else {
                    Text("Only entrants can view bookings.")
                }
            }

            composable("profile") {
                ProfileMenuScreen(
                    onPersonalInfoClick = { navController.navigate("personalInfo") },
                    onNotificationsClick = { navController.navigate("notifications") },
                    onSettingsClick = { navController.navigate("settings") },
                    onPoliciesClick = { navController.navigate("policies") },
                    onMessagesClick = { navController.navigate("messages") }
                )
            }

            composable("settings") {
                ProfileSettingsScreen(
                    notificationEnabled = profile.notificationEnabled,
                    isSavingNotificationPreference = isSavingNotificationPreference,
                    notificationSaveError = notificationPreferenceError,
                    onNotificationEnabledChange = if (profile.isEntrant && !profile.removed) {
                        { enabled ->
                            if (!isSavingNotificationPreference) {
                                isSavingNotificationPreference = true
                                notificationPreferenceError = ""

                                userProfileRepository.updateNotificationPreference(
                                    userId = profile.id,
                                    enabled = enabled,
                                    onSuccess = {
                                        onNotificationPreferenceUpdated(profile.id, enabled)
                                        isSavingNotificationPreference = false
                                    },
                                    onFailure = { exception ->
                                        Log.e(
                                            "NotificationSettings",
                                            "Could not save notification preference",
                                            exception
                                        )
                                        notificationPreferenceError =
                                            "Could not save your preference. Please try again."
                                        isSavingNotificationPreference = false
                                    }
                                )
                            }
                        }
                    } else {
                        null
                    },
                    isDeletingProfile = isDeletingProfile,
                    deleteProfileError = deleteProfileError,
                    onDeleteProfileConfirmed = {
                        if (!isDeletingProfile) {
                            isDeletingProfile = true
                            deleteProfileError = ""

                            userProfileRepository.deleteProfile(
                                userId = profile.id,
                                onSuccess = {
                                    isDeletingProfile = false
                                    onProfileDeleted()
                                },
                                onFailure = { exception ->
                                    Log.e(
                                        "ProfileDeletion",
                                        "Could not delete profile",
                                        exception
                                    )
                                    isDeletingProfile = false
                                    deleteProfileError =
                                        "Could not delete your profile. Please try again."
                                }
                            )
                        }
                    }
                )
            }

            // Save personal information and update the app's current profile.
            composable("personalInfo") { entry ->
                var isSaving by remember { mutableStateOf(false) }
                var saveError by remember { mutableStateOf("") }

                EditProfileScreen(
                    profile = profile,
                    isSaving = isSaving,
                    saveError = saveError,
                    onRemoveImage = {
                        if (!isSaving) {
                            isSaving = true
                            saveError = ""

                            userProfileRepository.removeProfileImage(
                                profile = profile,
                                onSuccess = { updatedProfile ->
                                    isSaving = false
                                    onProfileUpdated(updatedProfile)
                                },
                                onFailure = { exception ->
                                    isSaving = false
                                    Log.e(
                                        "ProfileImage",
                                        "Could not remove profile picture",
                                        exception
                                    )
                                    saveError = "Could not remove profile picture."
                                }
                            )
                        }
                    },
                    onSave = { name, email, phoneNumber, imageUri ->
                        if (!isSaving) {
                            isSaving = true
                            saveError = ""

                            userProfileRepository.updateProfile(
                                profile = profile,
                                name = name,
                                email = email,
                                phoneNumber = phoneNumber,
                                imageUri = imageUri,
                                onSuccess = { updatedProfile ->
                                    isSaving = false
                                    onProfileUpdated(updatedProfile)

                                    // Navigate back only if this editor is still open.
                                    if (navController.currentBackStackEntry == entry) {
                                        navController.popBackStack()
                                    }
                                },
                                onFailure = { exception ->
                                    isSaving = false

                                    Log.e(
                                        "ProfileUpdate",
                                        "Could not update profile",
                                        exception
                                    )

                                    saveError =
                                        if (exception is IllegalArgumentException) {
                                            exception.message
                                                ?: "Please check your information."
                                        } else {
                                            "Could not save your profile. Please try again."
                                        }
                                }
                            )
                        }
                    }
                )
            }

            composable("reservationMessaging/{campsiteId}") { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId").orEmpty()
                if (profile.isOwner && !profile.removed &&
                    ownerCampsites.any { it.id == campsiteId }) {
                    ReservationMessagingScreen(campsiteId)
                } else {
                    Text("Access denied.")
                }
            }

            composable(
                route = "entrantReservationMessaging/{reservationId}",
                arguments = listOf(
                    navArgument("reservationId") { type = NavType.StringType }
                )
            ) { entry ->
                val reservationId = entry.arguments?.getString("reservationId").orEmpty()
                if (profile.isEntrant && !profile.removed && reservationId.isNotBlank()) {
                    EntrantReservationMessagingScreen(
                        reservationId = reservationId,
                        onBackClick = { navController.popBackStack() }
                    )
                } else {
                    Text("Only entrants can message campsite owners.")
                }
            }

            composable("messages") {
                ReservationMessagesScreen(userId = profile.id)
            }

            composable("policies") {
                PoliciesScreen()
            }

            composable("notifications") {
                NotificationsRoute(
                    userId = profile.id,
                    onOpenLottery = { lotteryId ->
                        navController.navigate("lotteryNotification/${Uri.encode(lotteryId)}")
                    },
                    navController = navController,
                    // Only shown while the user is acting as an owner.
                    onSentNotificationsClick =
                        if (activeRole == "Owner" && profile.isOwner && !profile.removed) {
                            { navController.navigate("sentNotifications") }
                        } else {
                            null
                        }
                )
            }

            composable("sentNotifications") {
                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can view sent notifications.")
                    }

                    isLoadingOwnerCampsites -> CircularProgressIndicator()

                    ownerCampsitesError.isNotEmpty() -> {
                        Column {
                            Text(ownerCampsitesError)
                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                    }

                    else -> SentNotificationsScreen(
                        ownerId = profile.id,
                        campsites = ownerCampsites,
                        onCreateNotificationClick = {
                            navController.navigate("createNotification")
                        }
                    )
                }
            }

            composable("createNotification") { entry ->
                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can send notifications.")
                    }

                    isLoadingOwnerCampsites -> CircularProgressIndicator()

                    ownerCampsitesError.isNotEmpty() -> {
                        Column {
                            Text(ownerCampsitesError)
                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                    }

                    else -> CreateNotificationScreen(
                        ownerId = profile.id,
                        campsites = ownerCampsites,
                        onNotificationSent = {
                            // Return to the sent list only if this form is still open.
                            if (navController.currentBackStackEntry == entry) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }

            composable("adminCampsites") {
                if (profile.isAdmin && !profile.removed) {
                    AdminCampsitesRoute()
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("admin") {
                if (profile.isAdmin && !profile.removed) {
                    AdminMenuScreen(
                        onCampsitesClick = { navController.navigate("adminCampsites") },
                        onProfilesClick = {
                            navController.navigate("adminProfiles")
                        },
                        onImagesClick = {
                            navController.navigate("adminImages")
                        },
                        onNotificationLogsClick = {
                            navController.navigate("adminNotificationLogs")
                        },
                        onOwnerPrivilegesClick = {
                            navController.navigate("adminOwnerPrivileges")
                        },
                        onReviewModerationClick = {
                            navController.navigate("adminReviewModeration")
                        },
                        onMessageLogsClick = {
                            navController.navigate("adminMessageLogs")
                        }
                    )
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminOwnerPrivileges") {
                if (profile.isAdmin && !profile.removed) {
                    OwnerPrivilegeScreen(
                        onRemoveOwner = OwnerPrivilegeRepository()::removeOwnerPrivileges
                    )
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminReviewModeration") {
                if (profile.isAdmin && !profile.removed) {
                    ReviewModerationScreen()
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminProfiles") {
                if (profile.isAdmin && !profile.removed) {
                    AdminProfilesRoute()
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminImages") {
                if (profile.isAdmin && !profile.removed) {
                    AdminImagesRoute()
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminNotificationLogs") {
                if (profile.isAdmin && !profile.removed) {
                    AdminNotificationLogsRoute()
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable("adminMessageLogs") {
                if (profile.isAdmin && !profile.removed) {
                    AdminMessageLogsScreen(userId = profile.id)
                } else {
                    Text("Only administrators can view this page.")
                }
            }

            composable ("ownerCampsites"){
                if (!profile.isOwner || profile.removed) {
                    Text("Only owners can view their campsite listings.")
                } else {
                    when {
                        isLoadingOwnerCampsites -> {
                            CircularProgressIndicator()
                        }

                        ownerCampsitesError.isNotEmpty() -> {
                            Column {
                                Text(ownerCampsitesError)

                                Button(
                                    onClick = { ownerListRetry++ }
                                ) {
                                    Text("Retry")
                                }
                            }
                        }

                        else -> {
                            OwnerCampsiteListScreen(
                                currentOwnerId = profile.id,
                                campsites = ownerCampsites,
                                onCampsiteClick = { campsiteId ->
                                    navController.navigate(
                                        "ownerCampsiteDetails/${Uri.encode(campsiteId)}"
                                    )
                                },
                                onRegisterCampsiteClick = {
                                    navController.navigate("createCampsite")
                                }
                            )
                        }
                    }


                }
            }

            composable("ownerLotteries") {
                if (profile.isOwner && !profile.removed) {
                    OwnerLotteriesScreen(
                        ownerId = profile.id,
                        campsites = ownerCampsites,
                        repository = lotteryRepository,
                        onCampsiteClick = { campsiteId ->
                            navController.navigate("ownerCampsiteDetails/${Uri.encode(campsiteId)}")
                        }
                    )
                } else {
                    Text("Only campsite owners can view their lotteries.")
                }
            }

            composable("shareLotteryInvitation/{lotteryId}") { entry ->
                val lotteryId = entry.arguments?.getString("lotteryId").orEmpty()
                if (profile.isOwner && !profile.removed && lotteryId.isNotBlank()) {
                    ShareLotteryInvitationScreen(lotteryId, lotteryRepository)
                } else {
                    Text("This lottery invitation is unavailable.")
                }
            }

            composable("joinSharedLottery/{campsiteId}") { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId")
                val campsite = ownerCampsites.firstOrNull {
                    it.id == campsiteId && it.ownerId == profile.id && !it.removed
                }
                when {
                    !profile.isOwner || profile.removed -> Text("Only campsite owners can join.")
                    isLoadingOwnerCampsites -> CircularProgressIndicator()
                    ownerCampsitesError.isNotEmpty() -> Column {
                        Text(ownerCampsitesError)
                        Button(onClick = { ownerListRetry++ }) { Text("Retry") }
                    }
                    campsite == null -> Text("Campsite unavailable.")
                    else -> JoinSharedLotteryScreen(campsite, lotteryRepository) {
                        if (navController.currentBackStackEntry == entry) {
                            navController.popBackStack()
                        }
                    }
                }
            }

            composable("ownerCampsiteDetails/{campsiteId}") { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId")

                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can view their campsite listings.")
                    }

                    isLoadingOwnerCampsites -> {
                        CircularProgressIndicator()
                    }

                    ownerCampsitesError.isNotEmpty() -> {
                        Column {
                            Text(ownerCampsitesError)

                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                    }

                    else -> {
                        val campsite = ownerCampsites.find {
                            it.id == campsiteId
                        }

                        var availabilityDays by remember(campsite?.id) {
                            mutableStateOf<List<AvailabilityDay>>(emptyList())
                        }
                        var isLoadingAvailability by remember(campsite?.id) {
                            mutableStateOf(true)
                        }
                        var availabilityError by remember(campsite?.id) {
                            mutableStateOf("")
                        }
                        var availabilityRetry by remember(campsite?.id) {
                            mutableStateOf(0)
                        }

                        var lotteries by remember(profile.id, campsite?.id) {
                            mutableStateOf<List<Lottery>>(emptyList())
                        }

                        var isLoadingLotteries by remember(profile.id, campsite?.id) {
                            mutableStateOf(true)
                        }

                        var lotteriesError by remember(profile.id, campsite?.id) {
                            mutableStateOf("")
                        }

                        var lotteriesRetry by remember(profile.id, campsite?.id) {
                            mutableStateOf(0)
                        }

                        if (campsite != null) {
                            DisposableEffect(campsite.id, availabilityRetry) {
                                var active = true

                                isLoadingAvailability = true
                                availabilityError = ""

                                campsiteRepository.getAvailability(
                                    campsiteId = campsite.id,
                                    onSuccess = { days ->
                                        if (active) {
                                            availabilityDays = days
                                            isLoadingAvailability = false
                                        }
                                    },
                                    onFailure = { exception ->
                                        if (active) {
                                            Log.e(
                                                "CampsiteAvailability",
                                                "Can not load availability",
                                                exception
                                            )

                                            availabilityDays = emptyList()
                                            availabilityError =
                                                "Can not load availability. Please try again."
                                            isLoadingAvailability = false
                                        }
                                    }
                                )

                                onDispose { active = false }
                            }

                            DisposableEffect(
                                profile.id,
                                campsite.id,
                                lotteriesRetry,
                                currentScreenEntry
                            ) {
                                var active = true

                                // Reload when returning to this campsite's details.
                                if (currentScreenEntry == entry) {
                                    isLoadingLotteries = true
                                    lotteriesError = ""

                                    lotteryRepository.getOwnerCampsiteLotteries(
                                        ownerId = profile.id,
                                        campsiteId = campsite.id,
                                        onSuccess = { savedLotteries ->
                                            if (active) {
                                                lotteries = savedLotteries
                                                isLoadingLotteries = false
                                            }
                                        },
                                        onFailure = { exception ->
                                            if (active) {
                                                Log.e(
                                                    "CampsiteLotteries",
                                                    "Can not load campsite lotteries",
                                                    exception
                                                )

                                                lotteries = emptyList()
                                                lotteriesError =
                                                    "Can not load lotteries. Please try again."
                                                isLoadingLotteries = false
                                            }
                                        }
                                    )
                                }

                                // Ignore results after this request's effect is disposed.
                                onDispose { active = false }
                            }
                        }

                        OwnerCampsiteDetailsScreen(
                            campsite = campsite,
                            availabilityDays = availabilityDays,
                            isLoadingAvailability = isLoadingAvailability,
                            availabilityError = availabilityError,
                            lotteries = lotteries,
                            isLoadingLotteries = isLoadingLotteries,
                            lotteriesError = lotteriesError,
                            onRetryLotteries = { lotteriesRetry++ },
                            onRetryAvailability = { availabilityRetry++ },
                            onMessageReservationClick = {
                                campsite?.let {
                                    navController.navigate("reservationMessaging/${Uri.encode(it.id)}")
                                }
                            },
                            onViewBookedDatesClick = {
                                campsite?.let {
                                    navController.navigate(
                                        "ownerBookedDates/${Uri.encode(it.id)}"
                                    )
                                }
                            },
                            onEditCampsiteClick = {
                                campsite?.let {
                                    navController.navigate("editCampsite/${Uri.encode(it.id)}")
                                }
                            },
                            onViewEntrantsClick = { lotteryId ->
                                navController.navigate(
                                    "ownerLotteryEntrants/${Uri.encode(lotteryId)}"
                                )
                            },
                            onEditLotteryClick = { lotteryId ->
                                if (campsite != null) {
                                    navController.navigate(
                                        "createLottery/${Uri.encode(campsite.id)}" +
                                                "?lotteryId=${Uri.encode(lotteryId)}"
                                    )
                                }
                            },
                            onShareLotteryClick = { lotteryId ->
                                navController.navigate(
                                    "shareLotteryInvitation/${Uri.encode(lotteryId)}"
                                )
                            },
                            onJoinSharedLotteryClick = {
                                campsite?.let {
                                    navController.navigate("joinSharedLottery/${Uri.encode(it.id)}")
                                }
                            },
                            onCreateLotteryClick = {
                                if (campsite != null) {
                                    navController.navigate(
                                        "createLottery/${Uri.encode(campsite.id)}"
                                    )
                                }
                            }
                        )
                    }
                }
            }

            composable(
                route = "ownerLotteryEntrants/{lotteryId}",
                arguments = listOf(
                    navArgument("lotteryId") { type = NavType.StringType }
                )
            ) { entry ->
                val lotteryId = entry.arguments?.getString("lotteryId")

                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can view lottery entrants.")
                    }

                    lotteryId == null || lotteryId.isBlank() -> {
                        Text("Lottery not found.")
                    }

                    else -> OwnerLotteryEntrantsScreen(
                        lotteryId = lotteryId,
                        ownerId = profile.id
                    )
                }
            }

            composable(
                route = "ownerBookedDates/{campsiteId}",
                arguments = listOf(
                    navArgument("campsiteId") { type = NavType.StringType }
                )
            ) { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId")
                val campsite = ownerCampsites.firstOrNull {
                    it.id == campsiteId && it.ownerId == profile.id && !it.removed
                }

                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can view booked dates.")
                    }

                    isLoadingOwnerCampsites -> CircularProgressIndicator()

                    ownerCampsitesError.isNotEmpty() -> {
                        Column {
                            Text(ownerCampsitesError)
                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                    }

                    campsite == null -> Text("Campsite not found.")

                    else -> OwnerBookedDatesScreen(
                        campsiteId = campsite.id,
                        campsiteName = campsite.name
                    )
                }
            }

            composable(
                route = LOTTERY_FORM_ROUTE,
                arguments = listOf(
                    navArgument("campsiteId") { type = NavType.StringType },
                    navArgument("lotteryId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId")
                val editingLotteryId = entry.arguments?.getString("lotteryId")

                val campsite = ownerCampsites.find {
                    it.id == campsiteId &&
                            it.ownerId == profile.id &&
                            !it.removed
                }

                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can publish or edit lotteries.")
                    }

                    isLoadingOwnerCampsites -> {
                        CircularProgressIndicator()
                    }

                    ownerCampsitesError.isNotEmpty() -> {
                        Column {
                            Text(ownerCampsitesError)

                            Button(onClick = { ownerListRetry++ }) {
                                Text("Retry")
                            }
                        }
                    }

                    campsite == null -> {
                        Text("Campsite not found.")
                    }

                    else -> {
                        val lotteryId = rememberSaveable(profile.id, campsite.id, editingLotteryId) {
                            editingLotteryId ?: lotteryRepository.generateLotteryId()
                        }

                        var savedLottery by remember(lotteryId, profile.id) {
                            mutableStateOf<Lottery?>(null)
                        }
                        var loadError by remember(lotteryId, profile.id) { mutableStateOf("") }
                        var loadAttempt by remember(lotteryId, profile.id) { mutableStateOf(0) }

                        if (editingLotteryId != null) {
                            DisposableEffect(editingLotteryId, profile.id, loadAttempt) {
                                var active = true
                                loadError = ""
                                lotteryRepository.getOwnerLottery(
                                    lotteryId = editingLotteryId,
                                    ownerId = profile.id,
                                    onSuccess = { lottery ->
                                        if (active) savedLottery = lottery
                                    },
                                    onFailure = { exception ->
                                        if (active) {
                                            Log.e("LotteryEdit", "Cannot load lottery", exception)
                                            loadError = lotteryErrorMessage(
                                                exception,
                                                "Could not load the lottery. Try again."
                                            )
                                        }
                                    }
                                )
                                onDispose { active = false }
                            }

                            if (loadError.isNotEmpty()) {
                                Column {
                                    Text(loadError)
                                    Button(onClick = { loadAttempt++ }) { Text("Retry") }
                                }
                                return@composable
                            }
                            if (savedLottery == null) {
                                CircularProgressIndicator()
                                return@composable
                            }
                            if (savedLottery?.drawCompletedAt != null) {
                                Text("This lottery has already been drawn and can no longer be edited.")
                                return@composable
                            }
                        }

                        var isSaving by remember(lotteryId) {
                            mutableStateOf(false)
                        }

                        var errorMessage by remember(lotteryId) {
                            mutableStateOf("")
                        }

                        val isEditing = editingLotteryId != null
                        val saveLottery: (Lottery, () -> Unit, (Exception) -> Unit) -> Unit =
                            if (isEditing) lotteryRepository::updateLottery
                            else lotteryRepository::createLottery

                        CreateLotteryScreen(
                            campsite = campsite,
                            availableCampsites = ownerCampsites,
                            lotteryId = lotteryId,
                            isSaving = isSaving,
                            errorMessage = errorMessage,
                            savedLottery = savedLottery,
                            onCreateLottery = { lottery ->
                                if (!isSaving) {
                                    isSaving = true
                                    errorMessage = ""

                                    saveLottery(
                                        lottery,
                                        {
                                            isSaving = false

                                            if (navController.currentBackStackEntry == entry) {
                                                navController.popBackStack()
                                                if (campsite.id !in lottery.campsiteIds) {
                                                    val firstCampsiteId = lottery.campsiteIds.first()
                                                    navController.navigate(
                                                        "ownerCampsiteDetails/${Uri.encode(firstCampsiteId)}"
                                                    )
                                                }
                                            }
                                        },
                                        { exception ->
                                            Log.e(
                                                "LotteryForm",
                                                "Cannot save lottery",
                                                exception
                                            )

                                            isSaving = false
                                            errorMessage = lotteryErrorMessage(
                                                exception,
                                                if (isEditing) "Cannot save changes. Please try again."
                                                else "Cannot publish lottery. Please try again."
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }

            composable("editCampsite/{campsiteId}") { entry ->
                val campsiteId = entry.arguments?.getString("campsiteId")
                val campsite = ownerCampsites.firstOrNull {
                    it.id == campsiteId && it.ownerId == profile.id && !it.removed
                }

                when {
                    !profile.isOwner || profile.removed -> {
                        Text("Only campsite owners can edit their listings.")
                    }
                    isLoadingOwnerCampsites -> CircularProgressIndicator()
                    ownerCampsitesError.isNotEmpty() -> Column {
                        Text(ownerCampsitesError)
                        Button(onClick = { ownerListRetry++ }) { Text("Retry") }
                    }
                    campsite == null -> Text("Campsite unavailable.")
                    else -> {
                        var isSaving by remember { mutableStateOf(false) }
                        var errorMessage by rememberSaveable(campsite.id) { mutableStateOf("") }

                        EditCampsiteScreen(campsite, isSaving, errorMessage) { listing, fields, imageUri ->
                            if (!isSaving) {
                                isSaving = true
                                errorMessage = ""
                                campsiteRepository.updateCampsite(
                                    campsite = listing,
                                    editedFields = fields,
                                    imageUri = imageUri,
                                    onSuccess = {
                                        isSaving = false
                                        if (navController.currentBackStackEntry == entry) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onFailure = { exception ->
                                        Log.e("CampsiteEdit", "Could not update campsite", exception)
                                        isSaving = false
                                        errorMessage = (exception as? IllegalArgumentException)?.message
                                            ?: "Could not save changes. Please try again."
                                    }
                                )
                            }
                        }
                    }
                }
            }

            composable("createCampsite") { entry ->
                if (!profile.isOwner || profile.removed) {
                    Text("Only campsite owners can register a campsite.")
                } else {
                    val campsiteId = rememberSaveable(profile.id) {
                        campsiteRepository.generateCampsiteId()
                    }

                    var isSaving by remember { mutableStateOf(false) }
                    var errorMessage by remember { mutableStateOf("") }

                    CreateCampsiteScreen(
                        ownerId = profile.id,
                        campsiteId = campsiteId,
                        isSaving = isSaving,
                        errorMessage = errorMessage,
                        onCreateCampsite = { campsite, availabilityDays, imageUri ->
                            if (!isSaving) {
                                isSaving = true
                                errorMessage = ""

                                campsiteRepository.createCampsite(
                                    campsite = campsite,
                                    availabilityDays = availabilityDays,
                                    imageUri = imageUri,
                                    onSuccess = {
                                        isSaving = false

                                        if (navController.currentBackStackEntry == entry) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onFailure = { exception ->
                                        Log.e("CampsiteCreation", "Can not create campsite", exception)

                                        isSaving = false
                                        errorMessage =
                                            if (exception is IllegalArgumentException) {
                                                exception.message
                                                    ?: "Please check the campsite details."
                                            } else {
                                                "Can not create campsite. Please try again."
                                            }
                                    }
                                )
                            }
                        }
                    )
                }

            }
        }
    }
}

/** Finds a validation message even when Firestore wraps a transaction failure. */
private fun lotteryErrorMessage(exception: Exception, fallback: String): String =
    generateSequence<Throwable>(exception) { it.cause }
        .filterIsInstance<IllegalArgumentException>()
        .firstOrNull()?.message ?: fallback
