package com.example.businessmanagement2.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.businessmanagement2.ui.analytics.AnalyticsScreen
import com.example.businessmanagement2.ui.auth.AuthNavGraph
import com.example.businessmanagement2.ui.auth.AuthState
import com.example.businessmanagement2.ui.auth.AuthViewModel
import com.example.businessmanagement2.ui.business.BusinessOnboardingScreen
import com.example.businessmanagement2.ui.business.BusinessProfileSwitcherScreen
import com.example.businessmanagement2.ui.business.BusinessViewModel
import com.example.businessmanagement2.ui.business.BusinessWorkspaceState
import com.example.businessmanagement2.ui.common.RuvoAnimatedIntro
import com.example.businessmanagement2.ui.dashboard.DashboardScreen
import com.example.businessmanagement2.ui.employee.AcceptInvitationScreen
import com.example.businessmanagement2.ui.employee.TeamManagementScreen
import com.example.businessmanagement2.ui.inventory.InventoryScreen
import com.example.businessmanagement2.ui.more.MoreScreen
import com.example.businessmanagement2.ui.navigation.BottomNavScreen
import com.example.businessmanagement2.ui.pos.PosScreen
import com.example.businessmanagement2.ui.scanner.BarcodeScannerScreen
import com.example.businessmanagement2.ui.subscription.SubscriptionScreen

@Composable
fun MainScreen(
    authViewModel: AuthViewModel = hiltViewModel(),
    businessViewModel: BusinessViewModel = hiltViewModel()
) {
    val authState by authViewModel.authState.collectAsState()

    when (authState) {
        is AuthState.Loading -> {
            RuvoAnimatedIntro()
        }
        is AuthState.Unauthenticated -> {
            AuthNavGraph(viewModel = authViewModel)
        }
        is AuthState.Authenticated -> {
            AuthenticatedFlow(authViewModel = authViewModel, businessViewModel = businessViewModel)
        }
    }
}

@Composable
fun AuthenticatedFlow(
    authViewModel: AuthViewModel,
    businessViewModel: BusinessViewModel = hiltViewModel()
) {
    val workspaceState by businessViewModel.workspaceState.collectAsState()

    LaunchedEffect(Unit) {
        businessViewModel.loadBusinesses()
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
                        selected = currentRoute == screen.route,
                        onClick = {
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
                    onNavigateToInventory = { action -> navController.navigate(BottomNavScreen.Inventory.route) },
                    onNavigateToAnalytics = { navController.navigate(BottomNavScreen.Analytics.route) },
                    onNavigateToScanner = { navController.navigate("barcode_scanner") }
                )
            }
            composable(BottomNavScreen.Inventory.route) { InventoryScreen() }
            composable(BottomNavScreen.Pos.route) {
                PosScreen(
                    onNavigateToScanner = { navController.navigate("barcode_scanner") }
                )
            }
            composable(BottomNavScreen.Analytics.route) {
                AnalyticsScreen(
                    onNavigateToReceiveStock = { productId -> navController.navigate(BottomNavScreen.Inventory.route) }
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
                    onNavigateToSubscription = { navController.navigate("subscription") }
                )
            }
            composable("business_profile") {
                BusinessProfileSwitcherScreen(
                    businessViewModel = businessViewModel,
                    onNavigateToOnboarding = { navController.navigate("business_onboarding") },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("business_onboarding") {
                BusinessOnboardingScreen(
                    viewModel = businessViewModel,
                    onNavigateToAcceptInvitation = { navController.navigate("accept_invitation") }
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
            composable("barcode_scanner") {
                BarcodeScannerScreen(
                    scannerMode = "POS_LOOKUP",
                    onProductFoundForPos = { product ->
                        navController.navigate(BottomNavScreen.Pos.route)
                    },
                    onProductNotFoundForPos = { barcode ->
                        navController.navigate(BottomNavScreen.Pos.route)
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
