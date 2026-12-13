package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.example.data.model.OrgConstants
import com.example.data.model.UserProfile
import com.example.data.remote.AiSystemAction
import com.example.data.remote.FcmTokenSyncManager
import com.example.data.remote.ImgBBUploader
import com.example.data.remote.MarfatAiRouter
import com.example.data.remote.NotificationChannels
import com.example.data.remote.NotificationDeepLink
import com.example.data.remote.RealtimePresenceManager
import com.example.data.remote.StreamSessionManager
import com.example.data.remote.UiState
import com.example.data.remote.configureAppCheck
import com.example.data.repository.AuthRepository
import com.example.data.repository.OrganizationRepository
import com.example.data.repository.PendingRegistrationStore
import com.example.data.repository.ProfileLoadState
import com.example.ui.screens.*
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.MarfotiTheme
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private object AppRoutes {
    const val HOME = "home"
    const val SERVICES = "services"
    const val ACTIVITIES = "activities"
    const val NOTICES = "notices"
    const val PROFILE = "profile"

    const val BLOOD = "blood"
    const val MEDICAL = "medical"
    const val GALLERY = "gallery"
    const val ISLAMIC = "islamic"
    const val AI = "ai"
    const val MESSAGES = "messages"
    const val CHAT_PREFIX = "chat"
    const val CHAT = "chat/{cid}"
    const val FIRESTORE_CHAT_PREFIX = "fs_chat"
    const val FIRESTORE_CHAT = "fs_chat/{convId}"
    const val CALL_PREFIX = "call"
    const val CALL = "call/{callId}/{isVideo}"
    const val NOTIFICATIONS = "notifications"
    const val MEMBERS_DIR = "members_dir"
    const val FINANCE = "finance"
    const val ADMIN = "admin"
    const val DIAGNOSTICS = "diagnostics"
    const val ZAKAT = "zakat"
    const val ID_CARD = "id_card"
    const val PRAYER = "prayer"
    const val RELIEF = "relief"
}

private data class BottomTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val PRIMARY_TABS = listOf(
    BottomTabItem(AppRoutes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTabItem(AppRoutes.SERVICES, R.string.nav_services, Icons.Filled.VolunteerActivism, Icons.Outlined.VolunteerActivism, "nav_services"),
    BottomTabItem(AppRoutes.ACTIVITIES, R.string.nav_activities, Icons.Filled.Campaign, Icons.Outlined.Campaign, "nav_activities"),
    BottomTabItem(AppRoutes.NOTICES, R.string.nav_notices, Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_notices"),
    BottomTabItem(AppRoutes.PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

private val PRIMARY_ROUTE_SET = PRIMARY_TABS.map { it.route }.toSet()

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        NotificationChannels.ensureNotificationChannels(applicationContext)
        FcmTokenSyncManager.setPendingDeepLink(
            NotificationChannels.parseDeepLinkFromIntent(intent)
        )
        setContent {
            MarfotiTheme {
                MarfotiAppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        FcmTokenSyncManager.setPendingDeepLink(
            NotificationChannels.parseDeepLinkFromIntent(intent)
        )
    }
}

@Composable
private fun MarfotiAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        LaunchedEffect(Unit) {
            StreamSessionManager.disconnect()
        }
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(user.uid) {
        val authRepo = remember(context) { AuthRepository(context.applicationContext) }
        val imgUploader = remember { ImgBBUploader() }
        val authViewModel: AuthViewModel = viewModel(
            key = "auth_${user.uid}",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AuthViewModel(authRepo, imgUploader, user.uid) as T
                }
            }
        )

        val profileState by authViewModel.profileState.collectAsStateWithLifecycle()
        val isSubmitting by authViewModel.isSubmitting.collectAsStateWithLifecycle()
        val authStatusMsg by authViewModel.statusMessage.collectAsStateWithLifecycle()
        val isEmailVerified by authViewModel.isEmailVerified.collectAsStateWithLifecycle()
        val isRegisteringEmailProfile by PendingRegistrationStore.isRegistering.collectAsStateWithLifecycle()

        val performSignOut: () -> Unit = {
            RealtimePresenceManager.goOffline(user.uid)
            scope.launch(NonCancellable) {
                FcmTokenSyncManager.clearOnSignOut()
                StreamSessionManager.disconnect()
            }
            signOutUser(credentialManager, scope)
        }

        when (val st = profileState) {
            is ProfileLoadState.Loading -> SplashScreen()

            is ProfileLoadState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(20.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyStateCard(
                            icon = Icons.Outlined.ErrorOutline,
                            title = "প্রোফাইল লোড করা যায়নি",
                            subtitle = st.message,
                            actionLabel = "সাইন আউট করুন",
                            onAction = performSignOut
                        )
                    }
                }
            }

            is ProfileLoadState.NeedsOnboarding -> {
                if (isRegisteringEmailProfile) {
                    SplashScreen(statusText = "নতুন অ্যাকাউন্ট প্রস্তুত হচ্ছে...")
                } else {
                    ProfileOnboardingScreen(
                        defaultName = user.displayName.orEmpty(),
                        defaultEmail = user.email.orEmpty(),
                        defaultPhotoUrl = user.photoUrl?.toString(),
                        isSubmitting = isSubmitting,
                        statusMessage = authStatusMsg,
                        onClearMessage = authViewModel::clearMessage,
                        onSubmit = { name, phone, uri ->
                            authViewModel.completeRegistration(
                                context = context,
                                name = name,
                                phone = phone,
                                selectedPhotoUri = uri,
                                googleFallbackPhotoUrl = user.photoUrl?.toString()
                            )
                        },
                        onSignOut = performSignOut
                    )
                }
            }

            is ProfileLoadState.Ready -> {
                val profile = st.profile
                LaunchedEffect(profile.userId, profile.name, profile.role) {
                    RealtimePresenceManager.goOnline(
                        uid = profile.userId,
                        name = profile.name,
                        role = profile.role
                    )
                }
                LaunchedEffect(profile.userId, profile.name, profile.photoURL) {
                    StreamSessionManager.ensureConnected(
                        context = context,
                        userId = profile.userId,
                        name = profile.name,
                        photoUrl = profile.photoURL
                    )
                }
                LaunchedEffect(profile.userId) {
                    FcmTokenSyncManager.syncForSignedInUser(
                        context = context.applicationContext,
                        profile = profile,
                        authRepo = authRepo
                    )
                }

                key(profile.userId) {
                    MainAppShell(
                        profile = profile,
                        isEmailVerified = isEmailVerified || user.isEmailVerified,
                        authRepo = authRepo,
                        imgUploader = imgUploader,
                        authViewModel = authViewModel,
                        onSignOut = performSignOut
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppShell(
    profile: UserProfile,
    isEmailVerified: Boolean,
    authRepo: AuthRepository,
    imgUploader: ImgBBUploader,
    authViewModel: AuthViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val orgRepo = remember(context) { OrganizationRepository(context.applicationContext) }
    val aiRouter = remember { MarfatAiRouter() }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_${profile.userId}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(
                    repo = orgRepo,
                    authRepo = authRepo,
                    imgUploader = imgUploader,
                    aiRouter = aiRouter,
                    currentUserId = profile.userId,
                    userProfile = profile
                ) as T
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.HOME
    val showMainChrome = currentRoute in PRIMARY_ROUTE_SET

    val snackbarHostState = remember { SnackbarHostState() }
    val toastMsg by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val authMsg by authViewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearToast()
        }
    }
    LaunchedEffect(authMsg) {
        authMsg?.let {
            snackbarHostState.showSnackbar(it)
            authViewModel.clearMessage()
        }
    }

    val servicesState by mainViewModel.services.collectAsStateWithLifecycle()
    val serviceRequestsState by mainViewModel.serviceRequests.collectAsStateWithLifecycle()
    val activitiesState by mainViewModel.activities.collectAsStateWithLifecycle()
    val bloodDonorsState by mainViewModel.bloodDonors.collectAsStateWithLifecycle()
    val bloodRequestsState by mainViewModel.bloodRequests.collectAsStateWithLifecycle()
    val medicalCasesState by mainViewModel.medicalCases.collectAsStateWithLifecycle()
    val membersPublicState by mainViewModel.memberPublics.collectAsStateWithLifecycle()
    val positionsState by mainViewModel.positions.collectAsStateWithLifecycle()
    val volunteersState by mainViewModel.volunteers.collectAsStateWithLifecycle()
    val volunteerPublicsState by mainViewModel.volunteerPublics.collectAsStateWithLifecycle()
    val zakatState by mainViewModel.zakatRecords.collectAsStateWithLifecycle()
    val reliefState by mainViewModel.reliefDistributions.collectAsStateWithLifecycle()
    val onlineUsers by mainViewModel.onlineUsers.collectAsStateWithLifecycle()
    val botStatus by mainViewModel.botStatus.collectAsStateWithLifecycle()
    val dailyAiUsage by mainViewModel.dailyAiUsage.collectAsStateWithLifecycle()
    val dailyGeminiLimit by mainViewModel.dailyGeminiLimit.collectAsStateWithLifecycle()
    val aiPrefillPrompt by mainViewModel.aiPrefillPrompt.collectAsStateWithLifecycle()
    val noticesState by mainViewModel.notices.collectAsStateWithLifecycle()
    val eventsState by mainViewModel.events.collectAsStateWithLifecycle()
    val contributionsState by mainViewModel.contributions.collectAsStateWithLifecycle()
    val financialSummary by mainViewModel.financialSummary.collectAsStateWithLifecycle()
    val directoryState by mainViewModel.chatDirectory.collectAsStateWithLifecycle()
    val conversationsState by mainViewModel.conversations.collectAsStateWithLifecycle()
    val currentChatMessagesState by mainViewModel.currentMessages.collectAsStateWithLifecycle()
    val activeCallsState by mainViewModel.activeCalls.collectAsStateWithLifecycle()
    val notificationsState by mainViewModel.notifications.collectAsStateWithLifecycle()
    val aiMessages by mainViewModel.aiMessages.collectAsStateWithLifecycle()
    val aiLoading by mainViewModel.aiLoading.collectAsStateWithLifecycle()
    val actionLoading by mainViewModel.actionLoading.collectAsStateWithLifecycle()
    val isUpdatingProfile by authViewModel.isSubmitting.collectAsStateWithLifecycle()

    val unreadNotifs = (notificationsState as? UiState.Success)?.data
        ?.count { profile.userId !in it.readBy } ?: 0

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Android 13+ post-sign-in notification permission prompt
    var showNotifPrompt by remember(profile.userId) {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationChannels.hasNotificationPermission(context)
        )
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        showNotifPrompt = false
        if (granted) {
            scope.launch {
                FcmTokenSyncManager.syncForSignedInUser(
                    context = context.applicationContext,
                    profile = profile,
                    authRepo = authRepo
                )
            }
        }
    }

    // Handle FCM notification tap deep-linking
    val pendingDeepLink by FcmTokenSyncManager.pendingDeepLink.collectAsStateWithLifecycle()
    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        when (link) {
            is NotificationDeepLink.Blood -> navController.navigate(AppRoutes.BLOOD)
            is NotificationDeepLink.DirectChat -> {
                navController.navigate("${AppRoutes.CHAT_PREFIX}/${Uri.encode(link.channelCid)}")
            }
            is NotificationDeepLink.MessagesHub -> navController.navigate(AppRoutes.MESSAGES)
            is NotificationDeepLink.Notices -> navigateTab(AppRoutes.NOTICES)
        }
        FcmTokenSyncManager.consumePendingDeepLink()
    }

    if (showNotifPrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AlertDialog(
            onDismissRequest = { showNotifPrompt = false },
            icon = {
                Icon(
                    Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("তাৎক্ষণিক পুশ নোটিফিকেশন চালু করুন") },
            text = {
                Text(
                    "জরুরি রক্তের অনুরোধ, সদস্যদের সরাসরি বার্তা এবং অ্যাডমিন ঘোষণা সাথে সাথে পেতে নোটিফিকেশন অনুমতি দিন।"
                )
            },
            confirmButton = {
                Button(
                    onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.testTag("allow_notifications_dialog_btn")
                ) {
                    Text("চালু করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifPrompt = false }) {
                    Text("পরে")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (showMainChrome) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.org_logo_emblem_1797083093076),
                                    contentDescription = stringResource(R.string.cd_org_logo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = OrgConstants.ORG_NAME,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = OrgConstants.ORG_MOTTO,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navController.navigate(AppRoutes.MESSAGES) },
                                modifier = Modifier.testTag("topbar_messages_btn")
                            ) {
                                Icon(Icons.Outlined.Forum, contentDescription = "বার্তা ও কল")
                            }
                            IconButton(
                                onClick = { navController.navigate(AppRoutes.NOTIFICATIONS) },
                                modifier = Modifier.testTag("topbar_notifications_btn")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifs > 0) {
                                            Badge { Text(unreadNotifs.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "নোটিফিকেশন")
                                }
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape)
                                    .clickable { navigateTab(AppRoutes.PROFILE) }
                                    .testTag("topbar_profile_avatar")
                            ) {
                                if (profile.photoURL.isNotBlank()) {
                                    AsyncImage(
                                        model = profile.photoURL,
                                        contentDescription = profile.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = "প্রোফাইল",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (showMainChrome && !isWide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        PRIMARY_TABS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainChrome && isWide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        PRIMARY_TABS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable(AppRoutes.HOME) {
                        HomeScreen(
                            userProfile = profile,
                            servicesState = servicesState,
                            activitiesState = activitiesState,
                            bloodRequestsState = bloodRequestsState,
                            membersState = membersPublicState,
                            volunteersState = volunteersState,
                            onOpenServices = { navigateTab(AppRoutes.SERVICES) },
                            onOpenBlood = { navController.navigate(AppRoutes.BLOOD) },
                            onOpenAi = { navController.navigate(AppRoutes.AI) },
                            onOpenMessages = { navController.navigate(AppRoutes.MESSAGES) },
                            onOpenActivities = { navigateTab(AppRoutes.ACTIVITIES) },
                            onOpenAdmin = {
                                if (profile.isAnyAdmin()) navController.navigate(AppRoutes.ADMIN)
                            },
                            onOpenZakat = { navController.navigate(AppRoutes.ZAKAT) },
                            onOpenIdCard = { navController.navigate(AppRoutes.ID_CARD) },
                            onOpenPrayer = { navController.navigate(AppRoutes.PRAYER) },
                            onOpenRelief = { navController.navigate(AppRoutes.RELIEF) },
                            onServiceSelected = { svc ->
                                when (svc.iconKey.lowercase()) {
                                    "blood" -> navController.navigate(AppRoutes.BLOOD)
                                    "medical" -> navController.navigate(AppRoutes.MEDICAL)
                                    "gallery" -> navController.navigate(AppRoutes.GALLERY)
                                    "islamic" -> navController.navigate(AppRoutes.ISLAMIC)
                                    "relief" -> navController.navigate(AppRoutes.RELIEF)
                                    "volunteer" -> navController.navigate(AppRoutes.ID_CARD)
                                    "ai" -> navController.navigate(AppRoutes.AI)
                                    else -> navigateTab(AppRoutes.SERVICES)
                                }
                            }
                        )
                    }

                    composable(AppRoutes.SERVICES) {
                        ServicesScreen(
                            userProfile = profile,
                            servicesState = servicesState,
                            requestsState = serviceRequestsState,
                            onServiceSelected = { svc ->
                                when (svc.iconKey.lowercase()) {
                                    "blood" -> navController.navigate(AppRoutes.BLOOD)
                                    "medical" -> navController.navigate(AppRoutes.MEDICAL)
                                    "gallery" -> navController.navigate(AppRoutes.GALLERY)
                                    "islamic" -> navController.navigate(AppRoutes.ISLAMIC)
                                    "ai" -> navController.navigate(AppRoutes.AI)
                                    else -> Unit
                                }
                            },
                            onSubmitRequest = mainViewModel::submitServiceRequest,
                            onOpenAdminServices = {
                                if (profile.isAnyAdmin()) navController.navigate(AppRoutes.ADMIN)
                            }
                        )
                    }

                    composable(AppRoutes.ACTIVITIES) {
                        ActivitiesScreen(activitiesState = activitiesState)
                    }

                    composable(AppRoutes.NOTICES) {
                        NoticesEventsScreen(
                            noticesState = noticesState,
                            eventsState = eventsState
                        )
                    }

                    composable(AppRoutes.PROFILE) {
                        ProfileScreen(
                            userProfile = profile,
                            isEmailVerified = isEmailVerified,
                            isUpdating = isUpdatingProfile,
                            onUpdateProfile = { name, phone, uri ->
                                authViewModel.updateProfile(
                                    context = context,
                                    name = name,
                                    phone = phone,
                                    selectedPhotoUri = uri,
                                    currentPhotoUrl = profile.photoURL
                                )
                            },
                            onUpdateNotificationPrefs = mainViewModel::updateNotificationPreferences,
                            onSendVerificationEmail = authViewModel::sendVerificationEmail,
                            onRefreshEmailVerification = authViewModel::refreshEmailVerification,
                            onOpenIdCard = { navController.navigate(AppRoutes.ID_CARD) },
                            onOpenZakat = { navController.navigate(AppRoutes.ZAKAT) },
                            onOpenPrayer = { navController.navigate(AppRoutes.PRAYER) },
                            onOpenRelief = { navController.navigate(AppRoutes.RELIEF) },
                            onOpenMembersDirectory = { navController.navigate(AppRoutes.MEMBERS_DIR) },
                            onOpenFinance = { navController.navigate(AppRoutes.FINANCE) },
                            onOpenAdmin = {
                                if (profile.isAnyAdmin()) navController.navigate(AppRoutes.ADMIN)
                            },
                            onOpenDiagnostics = { navController.navigate(AppRoutes.DIAGNOSTICS) },
                            onSignOut = onSignOut
                        )
                    }

                    composable(AppRoutes.BLOOD) {
                        BloodDonationScreen(
                            userProfile = profile,
                            donorsState = bloodDonorsState,
                            requestsState = bloodRequestsState,
                            onBack = { navController.popBackStack() },
                            onCreateRequest = mainViewModel::createBloodRequest,
                            onUpdateRequestStatus = mainViewModel::updateBloodRequestStatus,
                            onRegisterDonor = mainViewModel::registerAsBloodDonor
                        )
                    }

                    composable(AppRoutes.MEDICAL) {
                        MedicalCasesScreen(
                            userProfile = profile,
                            casesState = medicalCasesState,
                            actionLoading = actionLoading,
                            onBack = { navController.popBackStack() },
                            onSubmitCase = { patient, diag, hosp, cost, phone, docUri ->
                                mainViewModel.submitMedicalCase(context, patient, diag, hosp, cost, phone, docUri)
                            }
                        )
                    }

                    composable(AppRoutes.GALLERY) {
                        GalleryScreen(
                            activitiesState = activitiesState,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ISLAMIC) {
                        IslamicTopicsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenAi = { navController.navigate(AppRoutes.AI) }
                        )
                    }

                    composable(AppRoutes.AI) {
                        MarfatAiScreen(
                            messages = aiMessages,
                            isLoading = aiLoading,
                            usedToday = dailyAiUsage?.geminiCount ?: 0L,
                            dailyLimit = dailyGeminiLimit,
                            botStatus = botStatus,
                            prefillPrompt = aiPrefillPrompt,
                            onConsumePrefill = { mainViewModel.consumeAiPrefillPrompt() },
                            onBack = { navController.popBackStack() },
                            onSendMessage = mainViewModel::askMarfatAi,
                            onSystemAction = { action ->
                                when (action) {
                                    AiSystemAction.OPEN_BLOOD -> navController.navigate(AppRoutes.BLOOD)
                                    AiSystemAction.OPEN_SERVICES -> navigateTab(AppRoutes.SERVICES)
                                    AiSystemAction.OPEN_ACTIVITIES -> navigateTab(AppRoutes.ACTIVITIES)
                                    AiSystemAction.OPEN_NOTICES -> navigateTab(AppRoutes.NOTICES)
                                    AiSystemAction.OPEN_MESSAGES -> navController.navigate(AppRoutes.MESSAGES)
                                    AiSystemAction.OPEN_FINANCE -> navController.navigate(AppRoutes.FINANCE)
                                    AiSystemAction.OPEN_ZAKAT -> navController.navigate(AppRoutes.ZAKAT)
                                    AiSystemAction.OPEN_RELIEF -> navController.navigate(AppRoutes.RELIEF)
                                    AiSystemAction.OPEN_ID_CARD -> navController.navigate(AppRoutes.ID_CARD)
                                    AiSystemAction.OPEN_PRAYER -> navController.navigate(AppRoutes.PRAYER)
                                    AiSystemAction.OPEN_ADMIN -> {
                                        if (profile.isAnyAdmin()) navController.navigate(AppRoutes.ADMIN)
                                    }
                                }
                            }
                        )
                    }

                    composable(AppRoutes.MESSAGES) {
                        MessagesAndCallsHubScreen(
                            userProfile = profile,
                            directoryState = directoryState,
                            conversationsState = conversationsState,
                            activeCallsState = activeCallsState,
                            onlineUsers = onlineUsers,
                            onBack = { navController.popBackStack() },
                            onRetryStream = {
                                scope.launch {
                                    StreamSessionManager.ensureConnected(
                                        context = context,
                                        userId = profile.userId,
                                        name = profile.name,
                                        photoUrl = profile.photoURL
                                    )
                                }
                            },
                            onOpenStreamChannel = { cid ->
                                navController.navigate("${AppRoutes.CHAT_PREFIX}/${Uri.encode(cid)}")
                            },
                            onOpenFirestoreChat = { conv ->
                                mainViewModel.selectConversation(conv.id)
                                navController.navigate("${AppRoutes.FIRESTORE_CHAT_PREFIX}/${Uri.encode(conv.id)}")
                            },
                            onStartFirestoreChat = { member ->
                                mainViewModel.openOrStartConversation(member) { convId ->
                                    navController.navigate("${AppRoutes.FIRESTORE_CHAT_PREFIX}/${Uri.encode(convId)}")
                                }
                            },
                            onStartGroupCall = { title, callType ->
                                mainViewModel.startGroupCall(title, callType) { callId ->
                                    navController.navigate("${AppRoutes.CALL_PREFIX}/${Uri.encode(callId)}/${callType == "video"}")
                                }
                            },
                            onJoinGroupCall = { callId, isVideo ->
                                mainViewModel.joinOrLeaveCall(callId, join = true)
                                navController.navigate("${AppRoutes.CALL_PREFIX}/${Uri.encode(callId)}/$isVideo")
                            },
                            onEndGroupCall = mainViewModel::endCall,
                            onShowError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.CHAT,
                        arguments = listOf(navArgument("cid") { type = NavType.StringType })
                    ) { entry ->
                        val cid = Uri.decode(entry.arguments?.getString("cid").orEmpty())
                        StreamChatMessagesScreen(
                            channelId = cid,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.FIRESTORE_CHAT,
                        arguments = listOf(navArgument("convId") { type = NavType.StringType })
                    ) { entry ->
                        val convId = Uri.decode(entry.arguments?.getString("convId").orEmpty())
                        FirestoreChatScreen(
                            conversationId = convId,
                            userProfile = profile,
                            conversationsState = conversationsState,
                            messagesState = currentChatMessagesState,
                            onlineUsers = onlineUsers,
                            actionLoading = actionLoading,
                            onSelectConversation = mainViewModel::selectConversation,
                            onMarkSeen = mainViewModel::markMessagesSeen,
                            onSendMessage = { participantIds, text, imageUri ->
                                mainViewModel.sendChatMessage(
                                    context = context,
                                    conversationId = convId,
                                    participantIds = participantIds,
                                    text = text,
                                    imageUri = imageUri
                                )
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.CALL,
                        arguments = listOf(
                            navArgument("callId") { type = NavType.StringType },
                            navArgument("isVideo") { type = NavType.BoolType }
                        )
                    ) { entry ->
                        val callId = Uri.decode(entry.arguments?.getString("callId").orEmpty())
                        val isVideo = entry.arguments?.getBoolean("isVideo") ?: true
                        StreamVideoCallScreen(
                            callId = callId,
                            isVideo = isVideo,
                            onLeave = {
                                mainViewModel.joinOrLeaveCall(callId, join = false)
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(AppRoutes.NOTIFICATIONS) {
                        NotificationsScreen(
                            userId = profile.userId,
                            notificationsState = notificationsState,
                            onBack = { navController.popBackStack() },
                            onMarkRead = mainViewModel::markNotificationRead
                        )
                    }

                    composable(AppRoutes.MEMBERS_DIR) {
                        MembersDirectoryScreen(
                            positionsState = positionsState,
                            membersState = membersPublicState,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.FINANCE) {
                        FinanceUserScreen(
                            userProfile = profile,
                            contributionsState = contributionsState,
                            summary = financialSummary,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ADMIN) {
                        AdminDashboardScreen(
                            viewModel = mainViewModel,
                            onOpenDiagnostics = { navController.navigate(AppRoutes.DIAGNOSTICS) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.DIAGNOSTICS) {
                        SystemDiagnosticsScreen(
                            viewModel = mainViewModel,
                            isEmailVerified = isEmailVerified,
                            onRetryStream = {
                                scope.launch {
                                    StreamSessionManager.ensureConnected(
                                        context = context,
                                        userId = profile.userId,
                                        name = profile.name,
                                        photoUrl = profile.photoURL
                                    )
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.ZAKAT) {
                        ZakatAndFundScreen(
                            userProfile = profile,
                            zakatState = zakatState,
                            actionLoading = actionLoading,
                            onBack = { navController.popBackStack() },
                            onSubmitZakat = mainViewModel::submitZakatRecord,
                            onVerifyZakat = mainViewModel::verifyZakatRecord
                        )
                    }

                    composable(AppRoutes.ID_CARD) {
                        MemberIdAndVolunteersScreen(
                            userProfile = profile,
                            volunteersState = volunteerPublicsState,
                            onlineUsers = onlineUsers,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(AppRoutes.PRAYER) {
                        PrayerAndHadithScreen(
                            onBack = { navController.popBackStack() },
                            onAskAiReflection = { prompt ->
                                mainViewModel.setAiPrefillPrompt(prompt)
                                navController.navigate(AppRoutes.AI)
                            }
                        )
                    }

                    composable(AppRoutes.RELIEF) {
                        ReliefVerificationScreen(
                            userProfile = profile,
                            reliefState = reliefState,
                            actionLoading = actionLoading,
                            onBack = { navController.popBackStack() },
                            onSubmitRelief = mainViewModel::submitReliefDistribution,
                            onUpdateReliefStatus = mainViewModel::updateReliefStatus
                        )
                    }
                }
            }
        }
    }
}
