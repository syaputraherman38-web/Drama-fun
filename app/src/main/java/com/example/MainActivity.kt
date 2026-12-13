package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.model.*
import com.example.data.repository.FunDramaRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.seed.DemoCatalogSeeder
import com.example.ui.components.FunDramaBottomBar
import com.example.ui.components.MainNavTab
import com.example.ui.screens.*
import com.example.ui.state.CatalogSortMode
import com.example.ui.state.FunDramaViewModel
import com.example.ui.state.PlayerStreamState
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.FunDramaTheme
import com.example.ui.theme.ObsidianBlack
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FunDramaTheme {
                FunDramaRoot()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun FunDramaRoot() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepository = remember(context) { PreferencesRepository(context.applicationContext) }
    val prefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var showSplash by remember { mutableStateOf(true) }

    when {
        showSplash -> {
            SplashScreen(onFinished = { showSplash = false })
        }
        prefs == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CrimsonRed)
            }
        }
        prefs?.onboardingSeen == false -> {
            OnboardingScreen(
                onComplete = {
                    scope.launch { prefsRepository.setOnboardingSeen(true) }
                }
            )
        }
        authUser == null -> {
            AuthScreen(onAuthSuccess = { /* authStateFlow advances automatically */ })
        }
        else -> {
            val user = authUser!!
            key(user.uid) {
                val repository = remember(user.uid) { FunDramaRepository(context.applicationContext) }
                val viewModel: FunDramaViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            FunDramaViewModel(
                                repository = repository,
                                prefsRepository = prefsRepository,
                                currentUserId = user.uid,
                                currentUserEmail = user.email ?: "",
                                currentUserName = user.displayName ?: "",
                                currentUserPhoto = user.photoUrl?.toString(),
                                currentUserPhone = user.phoneNumber
                            )
                        }
                    }
                )
                MainAuthenticatedApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MainAuthenticatedApp(viewModel: FunDramaViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val userProfile = (userProfileState as? UiState.Success)?.data
    val dramas by viewModel.dramas.collectAsStateWithLifecycle()
    val filteredDramas by viewModel.filteredDramas.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val userTransactions by viewModel.userTransactions.collectAsStateWithLifecycle()
    val globalSettings by viewModel.globalSettings.collectAsStateWithLifecycle()
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isSeededCatalog by viewModel.isUsingSeededFirestoreCatalog.collectAsStateWithLifecycle()
    val selectedEpisodes by viewModel.selectedDramaEpisodes.collectAsStateWithLifecycle()
    val playerStreamState by viewModel.playerStreamState.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val minRating by viewModel.minRating.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()

    val isAdminEligible by viewModel.isAdminEligible.collectAsStateWithLifecycle()
    val adminSessionActive by viewModel.adminSessionActive.collectAsStateWithLifecycle()
    val adminAuthError by viewModel.adminAuthError.collectAsStateWithLifecycle()
    val adminAuthLoading by viewModel.adminAuthLoading.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminTransactions by viewModel.adminTransactions.collectAsStateWithLifecycle()
    val adminApiProvider by viewModel.adminApiProvider.collectAsStateWithLifecycle()
    val adminAuditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var pendingTransaction by remember { mutableStateOf<VipTransaction?>(null) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val mainTabRoutes = remember { MainNavTab.entries.map { it.route }.toSet() }
    val showBottomBar = currentRoute in mainTabRoutes

    val unreadCount = remember(notifications) { notifications.count { !it.readFlag } }

    val categoryFilteredDramas = remember(dramas, selectedCategory, sortMode) {
        val catFiltered = if (selectedCategory == "Semua") dramas
        else dramas.filter { d ->
            d.categoryPrimary.equals(selectedCategory, ignoreCase = true) ||
                d.genres.any { it.equals(selectedCategory, ignoreCase = true) }
        }
        when (sortMode) {
            CatalogSortMode.POPULAR -> catFiltered.sortedByDescending { it.viewCount }
            CatalogSortMode.NEWEST -> catFiltered.sortedByDescending { it.releaseYear * 100 - it.sortOrder }
            CatalogSortMode.HIGHEST_RATING -> catFiltered.sortedByDescending { it.rating }
        }
    }

    fun navigateToDramaDetail(drama: Drama) {
        viewModel.selectDrama(drama.id)
        navController.navigate("detail/${drama.id}")
    }

    fun startWatchingDrama(drama: Drama) {
        viewModel.selectDrama(drama.id)
        val hist = watchHistory.firstOrNull { it.dramaId == drama.id }
        val targetEpNum = hist?.episodeNumber ?: 1
        val fallbackEps = DemoCatalogSeeder.buildDemoEpisodes(drama)
        val ep = fallbackEps.firstOrNull { it.episodeNumber == targetEpNum }
            ?: Episode(
                id = hist?.episodeId ?: "ep_$targetEpNum",
                dramaId = drama.id,
                episodeNumber = targetEpNum,
                title = hist?.episodeTitle ?: "Episode $targetEpNum",
                thumbnailKey = drama.bannerKey,
                vipOnly = drama.vipRequired && targetEpNum > 2,
                hasVideoSource = true
            )
        viewModel.loadEpisodeForPlayback(drama, ep)
        navController.navigate("player/${drama.id}")
    }

    fun navigateToTab(tab: MainNavTab) {
        navController.navigate(tab.route) {
            popUpTo(MainNavTab.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                FunDramaBottomBar(
                    currentRoute = currentRoute,
                    onNavigateTab = { navigateToTab(it) },
                    onAdminEntryClick = {
                        if (adminSessionActive && isAdminEligible) {
                            navController.navigate("admin_dashboard")
                        } else {
                            navController.navigate("admin_auth")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainNavTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(MainNavTab.HOME.route) {
                HomeScreen(
                    userProfile = userProfile,
                    dramas = dramas,
                    favorites = favorites,
                    watchHistory = watchHistory,
                    unreadNotificationsCount = unreadCount,
                    globalSettings = globalSettings,
                    isUsingSeededFirestoreCatalog = isSeededCatalog,
                    onSearchClick = { navController.navigate("search") },
                    onNotificationsClick = { navController.navigate("notifications") },
                    onVipClick = { navController.navigate("vip") },
                    onProfileClick = { navigateToTab(MainNavTab.PROFILE) },
                    onDramaClick = { navigateToDramaDetail(it) },
                    onWatchNowClick = { startWatchingDrama(it) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSeeAllCategory = { key ->
                        when (key) {
                            "Terpopuler", "Trending" -> {
                                viewModel.setSelectedCategory("Semua")
                                viewModel.setSortMode(CatalogSortMode.POPULAR)
                            }
                            "Terbaru" -> {
                                viewModel.setSelectedCategory("Semua")
                                viewModel.setSortMode(CatalogSortMode.NEWEST)
                            }
                            else -> {
                                viewModel.setSelectedCategory(key)
                            }
                        }
                        navigateToTab(MainNavTab.CATEGORIES)
                    }
                )
            }

            composable(MainNavTab.CATEGORIES.route) {
                CategoryExploreScreen(
                    dramas = categoryFilteredDramas,
                    selectedCategory = selectedCategory,
                    sortMode = sortMode,
                    onSelectCategory = { viewModel.setSelectedCategory(it) },
                    onSelectSortMode = { viewModel.setSortMode(it) },
                    onOpenSearch = { navController.navigate("search") },
                    onDramaClick = { navigateToDramaDetail(it) }
                )
            }

            composable(MainNavTab.RANKING.route) {
                RankingScreen(
                    dramas = dramas,
                    onDramaClick = { navigateToDramaDetail(it) }
                )
            }

            composable(MainNavTab.FAVORITES.route) {
                FavoritesScreen(
                    favorites = favorites,
                    dramas = dramas,
                    onDramaClick = { navigateToDramaDetail(it) },
                    onOpenHistory = { navController.navigate("history") },
                    onExploreCatalog = { navigateToTab(MainNavTab.CATEGORIES) }
                )
            }

            composable(MainNavTab.PROFILE.route) {
                ProfileScreen(
                    userProfile = userProfile,
                    preferences = appPreferences,
                    favoritesCount = favorites.size,
                    historyCount = watchHistory.size,
                    unreadNotifCount = unreadCount,
                    onUpgradeVip = { navController.navigate("vip") },
                    onOpenWatchHistory = { navController.navigate("history") },
                    onOpenFavorites = { navigateToTab(MainNavTab.FAVORITES) },
                    onOpenNotifications = { navController.navigate("notifications") },
                    onOpenHelp = { navController.navigate("help") },
                    onUpdateName = { viewModel.updateProfileName(it) },
                    onToggleAutoNext = { viewModel.setAutoNext(it) },
                    onToggleNotifyDramas = { viewModel.setNotifyDramas(it) },
                    onLogout = {
                        viewModel.logoutAdminSession()
                        signOutUser(credentialManager, scope)
                    }
                )
            }

            composable("search") {
                SearchScreen(
                    query = searchQuery,
                    selectedYear = selectedYear,
                    minRating = minRating,
                    sortMode = sortMode,
                    results = filteredDramas,
                    onQueryChange = { viewModel.setSearchQuery(it) },
                    onYearChange = { viewModel.setSelectedYear(it) },
                    onMinRatingChange = { viewModel.setMinRating(it) },
                    onSortModeChange = { viewModel.setSortMode(it) },
                    onBack = { navController.popBackStack() },
                    onDramaClick = { navigateToDramaDetail(it) }
                )
            }

            composable(
                route = "detail/{dramaId}",
                arguments = listOf(navArgument("dramaId") { type = NavType.StringType })
            ) { backStackEntry ->
                val dramaId = backStackEntry.arguments?.getString("dramaId") ?: ""
                LaunchedEffect(dramaId) { viewModel.selectDrama(dramaId) }
                val drama = dramas.firstOrNull { it.id == dramaId } ?: dramas.firstOrNull()
                if (drama != null) {
                    val similar = remember(dramas, drama) {
                        dramas.filter {
                            it.id != drama.id &&
                                (it.categoryPrimary == drama.categoryPrimary || it.genres.any { g -> g in drama.genres })
                        }.take(8)
                    }
                    val isFav = favorites.any { it.dramaId == drama.id }
                    val isUserVip = userProfile?.vipActive == true || adminSessionActive
                    val progress = watchHistory.firstOrNull { it.dramaId == drama.id }
                    DramaDetailScreen(
                        drama = drama,
                        episodes = selectedEpisodes,
                        similarDramas = similar,
                        isFavorite = isFav,
                        isUserVip = isUserVip,
                        watchProgress = progress,
                        onBack = { navController.popBackStack() },
                        onPlayEpisode = { ep ->
                            viewModel.loadEpisodeForPlayback(drama, ep)
                            navController.navigate("player/${drama.id}")
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(drama) },
                        onUpgradeVipClick = { navController.navigate("vip") },
                        onSimilarDramaClick = { sim -> navigateToDramaDetail(sim) },
                        onDownloadClick = { ep ->
                            viewModel.showToast("Mengunduh Episode ${ep.episodeNumber} (${ep.title}) untuk tontonan offline berlisensi.")
                        }
                    )
                }
            }

            composable(
                route = "player/{dramaId}",
                arguments = listOf(navArgument("dramaId") { type = NavType.StringType })
            ) { backStackEntry ->
                val dramaId = backStackEntry.arguments?.getString("dramaId") ?: ""
                LaunchedEffect(dramaId) { viewModel.selectDrama(dramaId) }
                val drama = dramas.firstOrNull { it.id == dramaId }
                val currentEpId = (playerStreamState as? PlayerStreamState.Ready)?.episode?.id
                    ?: (playerStreamState as? PlayerStreamState.VipLocked)?.episode?.id
                    ?: (playerStreamState as? PlayerStreamState.SourceUnavailable)?.episode?.id
                val resumeMs = remember(watchHistory, dramaId, currentEpId) {
                    watchHistory.firstOrNull { it.dramaId == dramaId && it.episodeId == currentEpId }?.positionMs ?: 0L
                }
                VideoPlayerScreen(
                    streamState = playerStreamState,
                    episodes = selectedEpisodes,
                    initialResumePositionMs = resumeMs,
                    autoNextEnabled = appPreferences.autoNextEpisode,
                    preferredQuality = appPreferences.preferredQuality,
                    preferredSubtitle = appPreferences.preferredSubtitle,
                    initialSpeed = appPreferences.defaultPlaybackSpeed,
                    onBack = { navController.popBackStack() },
                    onRetry = {
                        val d = (playerStreamState as? PlayerStreamState.Ready)?.drama
                            ?: (playerStreamState as? PlayerStreamState.SourceUnavailable)?.drama
                            ?: drama
                        val ep = (playerStreamState as? PlayerStreamState.Ready)?.episode
                            ?: (playerStreamState as? PlayerStreamState.SourceUnavailable)?.episode
                            ?: selectedEpisodes.firstOrNull()
                        if (d != null && ep != null) {
                            viewModel.loadEpisodeForPlayback(d, ep)
                        }
                    },
                    onSelectEpisode = { ep ->
                        if (drama != null) {
                            viewModel.loadEpisodeForPlayback(drama, ep)
                        }
                    },
                    onSaveProgress = { d, ep, pos, dur ->
                        viewModel.saveWatchProgress(d, ep, pos, dur)
                    },
                    onUpgradeVip = { navController.navigate("vip") },
                    onQualityChanged = { viewModel.setPreferredQuality(it) },
                    onSubtitleChanged = { viewModel.setPreferredSubtitle(it) },
                    onSpeedChanged = { viewModel.setPlaybackSpeed(it) }
                )
            }

            composable("history") {
                WatchHistoryScreen(
                    history = watchHistory,
                    dramas = dramas,
                    onBack = { navController.popBackStack() },
                    onContinueDrama = { startWatchingDrama(it) },
                    onDeleteHistory = { viewModel.removeWatchHistory(it) }
                )
            }

            composable("vip") {
                VipPackagesScreen(
                    userProfile = userProfile,
                    transactions = userTransactions,
                    onBack = { navController.popBackStack() },
                    onCreateTransaction = { plan -> viewModel.createVipTransaction(plan) },
                    onOpenTransaction = { tx ->
                        pendingTransaction = tx
                        navController.navigate("payment/${tx.id}")
                    }
                )
            }

            composable(
                route = "payment/{txId}",
                arguments = listOf(navArgument("txId") { type = NavType.StringType })
            ) { backStackEntry ->
                val txId = backStackEntry.arguments?.getString("txId") ?: ""
                val tx = userTransactions.firstOrNull { it.id == txId } ?: pendingTransaction
                if (tx != null) {
                    PaymentDetailScreen(
                        transaction = tx,
                        whatsappNumber = globalSettings.whatsappNumber,
                        onBack = { navController.popBackStack() },
                        onSubmitConfirmation = { id, waSent, note, b64 ->
                            viewModel.submitPaymentConfirmation(id, waSent, note, b64)
                        }
                    )
                }
            }

            composable("notifications") {
                NotificationsScreen(
                    notifications = notifications,
                    onBack = { navController.popBackStack() },
                    onMarkRead = { viewModel.markNotificationRead(it.id) }
                )
            }

            composable("help") {
                HelpScreen(onBack = { navController.popBackStack() })
            }

            composable("admin_auth") {
                AdminAuthScreen(
                    isAdminEligible = isAdminEligible,
                    isLoading = adminAuthLoading,
                    errorMessage = adminAuthError,
                    onVerifyPasscode = { passcode ->
                        viewModel.authenticateAdmin(passcode) {
                            navController.navigate("admin_dashboard") {
                                popUpTo("admin_auth") { inclusive = true }
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("admin_dashboard") {
                if (!adminSessionActive || !isAdminEligible) {
                    AdminAuthScreen(
                        isAdminEligible = isAdminEligible,
                        isLoading = adminAuthLoading,
                        errorMessage = adminAuthError,
                        onVerifyPasscode = { passcode ->
                            viewModel.authenticateAdmin(passcode) {}
                        },
                        onBack = { navController.popBackStack() }
                    )
                } else {
                    AdminDashboardScreen(
                        dramas = dramas,
                        selectedEpisodes = selectedEpisodes,
                        users = adminUsers,
                        transactions = adminTransactions,
                        apiProvider = adminApiProvider,
                        globalSettings = globalSettings,
                        auditLogs = adminAuditLogs,
                        onSelectDramaForEpisodes = { viewModel.selectDrama(it) },
                        onSaveDrama = { d, isNew -> viewModel.saveDramaAdmin(d, isNew) },
                        onDeleteDrama = { viewModel.deleteDramaAdmin(it) },
                        onSaveEpisode = { dramaId, ep, hls, mp4, subId, subEn ->
                            viewModel.saveEpisodeAdmin(dramaId, ep, hls, mp4, subId, subEn)
                        },
                        onSeedDemoCatalog = { viewModel.seedDemoCatalogAdmin() },
                        onApproveTx = { viewModel.approveTransaction(it) },
                        onRejectTx = { tx, reason -> viewModel.rejectTransaction(tx, reason) },
                        onUpdateUserVip = { user, tier, days, status ->
                            viewModel.updateUserVipManual(user, tier, days, status)
                        },
                        onSaveAndTestApi = { name, url, key, enabled, ttl, testFirst ->
                            viewModel.saveAndTestApiProvider(name, url, key, enabled, ttl, testFirst)
                        },
                        onSyncApiCatalog = { url, key ->
                            viewModel.syncApiCatalog(url, key)
                        },
                        onSaveGlobalSettings = { ann, maint, wa ->
                            viewModel.saveGlobalSettings(ann, maint, wa)
                        },
                        onRotateAdminPasscode = { viewModel.rotateAdminPasscode(it) },
                        onLogoutAdmin = {
                            viewModel.logoutAdminSession()
                            navController.popBackStack()
                        },
                        onBackToApp = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
