package com.example.businessmanagement2.ui.main

import android.app.KeyguardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.ui.analytics.AnalyticsScreen
import com.example.businessmanagement2.ui.auth.AuthNavGraph
import com.example.businessmanagement2.ui.auth.AuthState
import com.example.businessmanagement2.ui.auth.AuthViewModel
import com.example.businessmanagement2.ui.auth.OfflineUnlockScreen
import com.example.businessmanagement2.ui.business.BusinessOnboardingScreen
import com.example.businessmanagement2.ui.business.BusinessProfileSwitcherScreen
import com.example.businessmanagement2.ui.business.BusinessViewModel
import com.example.businessmanagement2.ui.business.BusinessWorkspaceState
import com.example.businessmanagement2.ui.business.MpesaSetupScreen
import com.example.businessmanagement2.ui.common.RuvoAnimatedIntro
import com.example.businessmanagement2.ui.dashboard.DashboardScreen
import com.example.businessmanagement2.ui.employee.AcceptInvitationScreen
import com.example.businessmanagement2.ui.employee.TeamManagementScreen
import com.example.businessmanagement2.ui.inventory.InventoryScreen
import com.example.businessmanagement2.ui.more.MoreScreen
import com.example.businessmanagement2.ui.more.TransactionsScreen
import com.example.businessmanagement2.ui.navigation.BottomNavScreen
import com.example.businessmanagement2.ui.pos.PosScreen
import com.example.businessmanagement2.ui.pos.PosViewModel
import com.example.businessmanagement2.ui.scanner.BarcodeScannerScreen
import com.example.businessmanagement2.ui.subscription.SubscriptionScreen
import kotlinx.coroutines.*

@Composable
fun MainScreen(
    authViewModel: AuthViewModel = hiltViewModel(),
    businessViewModel: BusinessViewModel = hiltViewModel()
) {
    val authState by authViewModel.authState.collectAsState()
    val context = LocalContext.current
    val tokenStorage = remember { TokenStorage(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLockedOffline by remember { mutableStateOf(false) }

    // Check inactivity on start/resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
                if (tokenStorage.isInactiveForFiveHours()) {
                    if (isInternetAvailable(context)) {
                        // Online: force login
                        CoroutineScope(Dispatchers.IO).launch {
                            tokenStorage.clearTokens()
                        }
                    } else {
                        // Offline: require offline unlock
                        isLockedOffline = true
                    }
                } else {
                    CoroutineScope(Dispatchers.IO).launch {
                        tokenStorage.updateLastActivityTimestamp()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (isLockedOffline && authState is AuthState.Authenticated) {
        val user = (authState as AuthState.Authenticated).user
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val isDeviceSecure = keyguardManager.isDeviceSecure

        if (!isDeviceSecure) {
            // No screen lock: Allow ONLY POS screen (no profits, history, analytics, or settings)
            PosOnlyRestrictedScreen(authViewModel = authViewModel, businessViewModel = businessViewModel)
        } else {
            OfflineUnlockScreen(
                userEmail = user.email,
                userRole = "OWNER",
                onUnlocked = {
                    isLockedOffline = false
                    CoroutineScope(Dispatchers.IO).launch {
                        tokenStorage.updateLastActivityTimestamp()
                    }
                },
                onEmergencyAccess = {
                    isLockedOffline = false
                }
            )
        }
        return
    }

    when (authState) {
        is AuthState.Loading -> {
            RuvoAnimatedIntro()
        }
        is AuthState.Unauthenticated -> {
            AuthNavGraph(viewModel = authViewModel)
        }
        is AuthState.Authenticated -> {
            AuthenticatedFlow(authViewModel = authViewModel, businessViewModel = businessViewModel, tokenStorage = tokenStorage)
        }
    }
}

@Composable
fun PosOnlyRestrictedScreen(
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel
) {
    val navController = rememberNavController()
    val posViewModel: PosViewModel = hiltViewModel()

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavScreen.Pos.route,
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            composable(BottomNavScreen.Pos.route) {
                PosScreen(
                    viewModel = posViewModel,
                    onNavigateToScanner = { navController.navigate("barcode_scanner?mode=POS_LOOKUP") }
                )
            }
            composable(
                route = "barcode_scanner?mode={mode}",
                arguments = listOf(navArgument("mode") { type = NavType.StringType; defaultValue = "POS_LOOKUP" })
            ) { backStackEntry ->
                val mode = backStackEntry.arguments?.getString("mode") ?: "POS_LOOKUP"
                BarcodeScannerScreen(
                    scannerMode = mode,
                    onProductFoundForPos = { product ->
                        posViewModel.addToCart(product)
                        navController.navigate(BottomNavScreen.Pos.route) {
                            popUpTo("barcode_scanner?mode={mode}") { inclusive = true }
                        }
                    },
                    onProductNotFoundForPos = { barcode ->
                        posViewModel.setScannedNotFoundBarcode(barcode)
                        navController.navigate(BottomNavScreen.Pos.route) {
                            popUpTo("barcode_scanner?mode={mode}") { inclusive = true }
                        }
                    },
                    onBarcodePicked = { barcode ->
                        navController.previousBackStackEntry?.savedStateHandle?.set("scanned_barcode", barcode)
                        navController.popBackStack()
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
fun AuthenticatedFlow(
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel = hiltViewModel(),
    tokenStorage: TokenStorage
) {
    val workspaceState by businessViewModel.workspaceState.collectAsState()

    LaunchedEffect(Unit) {
        businessViewModel.loadBusinesses()
        tokenStorage.updateLastActivityTimestamp()
    }

    when (workspaceState) {
        is BusinessWorkspaceState.Loading -> {
            RuvoAnimatedIntro()
        }
        is BusinessWorkspaceState.NoBusiness -> {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "business_onboarding") {
                composable("business_onboarding") {
                    BusinessOnboardingScreen(
                        viewModel = businessViewModel,
                        onNavigateToAcceptInvitation = { navController.navigate("accept_invitation") }
                    )
                }
                composable("accept_invitation") {
                    AcceptInvitationScreen(
                        onAccepted = { businessViewModel.loadBusinesses() },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }
        is BusinessWorkspaceState.HasBusiness -> {
            AuthenticatedAppScaffold(authViewModel = authViewModel, businessViewModel = businessViewModel)
        }
    }
}

@Composable
fun AuthenticatedAppScaffold(
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel
) {
    val navController = rememberNavController()
    val navItems = BottomNavScreen.items
    val posViewModel: PosViewModel = hiltViewModel()
    val context = LocalContext.current
    val tokenStorage = remember { TokenStorage(context) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                navItems.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentRoute == screen.route || (screen.route == BottomNavScreen.Inventory.route && currentRoute?.startsWith("inventory") == true),
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                tokenStorage.updateLastActivityTimestamp()
                            }
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                    restoreState = false
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavScreen.Dashboard.route,
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            composable(BottomNavScreen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToPos = { navController.navigate(BottomNavScreen.Pos.route) },
                    onNavigateToInventory = { action -> navController.navigate("inventory?action=$action") },
                    onNavigateToAnalytics = { navController.navigate(BottomNavScreen.Analytics.route) },
                    onNavigateToScanner = { navController.navigate("barcode_scanner?mode=POS_LOOKUP") }
                )
            }
            composable(
                route = "inventory?action={action}&productId={productId}",
                arguments = listOf(
                    navArgument("action") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("productId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val scannedBarcode = backStackEntry.savedStateHandle.get<String?>("scanned_barcode")
                val action = backStackEntry.arguments?.getString("action")
                val productId = backStackEntry.arguments?.getString("productId")
                InventoryScreen(
                    scannedBarcode = scannedBarcode,
                    initialAction = action,
                    initialProductId = productId,
                    onNavigateToScanner = { mode -> navController.navigate("barcode_scanner?mode=$mode") },
                    onClearScannedBarcode = { backStackEntry.savedStateHandle.remove<String?>("scanned_barcode") }
                )
            }
            composable(BottomNavScreen.Pos.route) {
                PosScreen(
                    viewModel = posViewModel,
                    onNavigateToScanner = { navController.navigate("barcode_scanner?mode=POS_LOOKUP") }
                )
            }
            composable(BottomNavScreen.Analytics.route) {
                AnalyticsScreen(
                    onNavigateToReceiveStock = { productId -> navController.navigate("inventory?action=receive_stock&productId=$productId") }
                )
            }
            composable(BottomNavScreen.More.route) {
                MoreScreen(
                    authViewModel = authViewModel,
                    businessViewModel = businessViewModel,
                    onNavigateToProfileSwitcher = { navController.navigate("business_profile") },
                    onNavigateToOnboarding = { navController.navigate("business_onboarding") },
                    onNavigateToTeamManagement = { navController.navigate("team_management") },
                    onNavigateToAcceptInvitation = { navController.navigate("accept_invitation") },
                    onNavigateToSubscription = { navController.navigate("subscription") },
                    onNavigateToMpesaSetup = { navController.navigate("mpesa_setup") },
                    onNavigateToTransactions = { navController.navigate("transactions") }
                )
            }
            composable("transactions") {
                TransactionsScreen(
                    viewModel = posViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("business_profile") {
                BusinessProfileSwitcherScreen(
                    businessViewModel = businessViewModel,
                    onNavigateToOnboarding = { navController.navigate("business_onboarding") },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("mpesa_setup") {
                MpesaSetupScreen(
                    viewModel = businessViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("team_management") {
                TeamManagementScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("accept_invitation") {
                AcceptInvitationScreen(
                    onAccepted = { businessViewModel.loadBusinesses() },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("subscription") {
                SubscriptionScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "barcode_scanner?mode={mode}",
                arguments = listOf(navArgument("mode") { type = NavType.StringType; defaultValue = "POS_LOOKUP" })
            ) { backStackEntry ->
                val mode = backStackEntry.arguments?.getString("mode") ?: "POS_LOOKUP"
                BarcodeScannerScreen(
                    scannerMode = mode,
                    onProductFoundForPos = { product ->
                        posViewModel.addToCart(product)
                        navController.navigate(BottomNavScreen.Pos.route) {
                            popUpTo("barcode_scanner?mode={mode}") { inclusive = true }
                        }
                    },
                    onProductNotFoundForPos = { barcode ->
                        posViewModel.setScannedNotFoundBarcode(barcode)
                        navController.navigate(BottomNavScreen.Pos.route) {
                            popUpTo("barcode_scanner?mode={mode}") { inclusive = true }
                        }
                    },
                    onBarcodePicked = { barcode ->
                        navController.previousBackStackEntry?.savedStateHandle?.set("scanned_barcode", barcode)
                        navController.popBackStack()
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun isInternetAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
