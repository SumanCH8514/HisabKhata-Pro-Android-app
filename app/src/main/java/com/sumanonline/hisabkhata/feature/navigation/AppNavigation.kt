package com.sumanonline.hisabkhata.feature.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.sumanonline.hisabkhata.core.designsystem.components.BottomTab
import com.sumanonline.hisabkhata.feature.about.AboutProjectScreen
import com.sumanonline.hisabkhata.feature.auth.AuthViewModel
import com.sumanonline.hisabkhata.feature.auth.ForgotPasswordScreen
import com.sumanonline.hisabkhata.feature.auth.LoginScreen
import com.sumanonline.hisabkhata.feature.auth.RegisterScreen
import com.sumanonline.hisabkhata.feature.autoreminder.AutoReminderScreen
import com.sumanonline.hisabkhata.feature.autoreminder.AutoReminderViewModel
import com.sumanonline.hisabkhata.feature.customer.CustomerLedgerScreen
import com.sumanonline.hisabkhata.feature.customer.CustomerListScreen
import com.sumanonline.hisabkhata.feature.customer.CustomerViewModel
import com.sumanonline.hisabkhata.feature.customer.PublicShareStatementScreen
import com.sumanonline.hisabkhata.feature.payments.PaymentsScreen
import com.sumanonline.hisabkhata.feature.payments.PaymentsViewModel
import com.sumanonline.hisabkhata.feature.profile.AccountProfileSettingsScreen
import com.sumanonline.hisabkhata.feature.profile.ApplicationSettingsScreen
import com.sumanonline.hisabkhata.feature.profile.PreferencesSettingsScreen
import com.sumanonline.hisabkhata.feature.profile.ProfileScreen
import com.sumanonline.hisabkhata.feature.profile.ProfileViewModel
import com.sumanonline.hisabkhata.feature.reminders.RemindersScreen
import com.sumanonline.hisabkhata.feature.reminders.RemindersViewModel
import com.sumanonline.hisabkhata.feature.reports.CustomerReportScreen
import com.sumanonline.hisabkhata.feature.reports.ReportsScreen
import com.sumanonline.hisabkhata.feature.reports.ReportsViewModel
import com.sumanonline.hisabkhata.feature.splash.SplashScreen
import kotlinx.coroutines.flow.StateFlow

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel = hiltViewModel(),
    isBiometricAuthenticated: Boolean = true,
    deepLinkFlow: StateFlow<Uri?>? = null,
    onConsumeDeepLink: () -> Unit = {},
    onExitApp: () -> Unit = {}
) {
    val pendingDeepLinkUri by deepLinkFlow?.collectAsState() ?: remember { mutableStateOf<Uri?>(null) }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    LaunchedEffect(pendingDeepLinkUri, isBiometricAuthenticated, currentRoute) {
        val uri = pendingDeepLinkUri ?: return@LaunchedEffect
        if (!isBiometricAuthenticated) return@LaunchedEffect
        if (currentRoute == null || currentRoute == Screen.Splash.route) return@LaunchedEffect

        val target = DeepLinkParser.resolveTarget(uri)
        if (target == null) {
            onConsumeDeepLink()
            return@LaunchedEffect
        }

        if (authViewModel.isUserLoggedIn()) {
            val route = DeepLinkParser.toAuthenticatedRoute(target)
            navController.navigate(route) {
                popUpTo(Screen.Customers.route) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = false
            }
            onConsumeDeepLink()
        } else if (target is DeepLinkTarget.CustomerShare) {
            navController.navigate(Screen.PublicShareStatement.createRoute(target.customerId)) {
                launchSingleTop = true
            }
            onConsumeDeepLink()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                isBiometricAuthenticated = isBiometricAuthenticated,
                onSplashFinished = {
                    val target = deepLinkFlow?.value?.let { DeepLinkParser.resolveTarget(it) }
                    if (authViewModel.isUserLoggedIn()) {
                        if (target != null && target !is DeepLinkTarget.CustomersList) {
                            val targetRoute = DeepLinkParser.toAuthenticatedRoute(target)
                            navController.navigate(Screen.Customers.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                            navController.navigate(targetRoute) {
                                launchSingleTop = true
                            }
                            onConsumeDeepLink()
                        } else {
                            if (target != null) {
                                onConsumeDeepLink()
                            }
                            navController.navigate(Screen.Customers.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }
                    } else if (target is DeepLinkTarget.CustomerShare) {
                        val shareRoute = Screen.PublicShareStatement.createRoute(target.customerId)
                        onConsumeDeepLink()
                        navController.navigate(shareRoute) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    } else {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = authViewModel,
                onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                onNavigateToForgotPassword = { navController.navigate(Screen.ForgotPassword.route) },
                onLoginSuccess = {
                    val target = deepLinkFlow?.value?.let { DeepLinkParser.resolveTarget(it) }
                    navController.navigate(Screen.Customers.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                    if (target != null && target !is DeepLinkTarget.CustomersList) {
                        val targetRoute = DeepLinkParser.toAuthenticatedRoute(target)
                        navController.navigate(targetRoute) {
                            launchSingleTop = true
                        }
                    }
                    if (target != null) {
                        onConsumeDeepLink()
                    }
                }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = authViewModel,
                onNavigateToLogin = { navController.popBackStack() },
                onRegisterSuccess = {
                    val target = deepLinkFlow?.value?.let { DeepLinkParser.resolveTarget(it) }
                    navController.navigate(Screen.Customers.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                    if (target != null && target !is DeepLinkTarget.CustomersList) {
                        val targetRoute = DeepLinkParser.toAuthenticatedRoute(target)
                        navController.navigate(targetRoute) {
                            launchSingleTop = true
                        }
                    }
                    if (target != null) {
                        onConsumeDeepLink()
                    }
                }
            )
        }

        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Customers.route) {
            val customerViewModel: CustomerViewModel = hiltViewModel()
            CustomerListScreen(
                viewModel = customerViewModel,
                onCustomerClick = { customerId ->
                    navController.navigate(Screen.CustomerLedger.createRoute(customerId))
                },
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                },
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.CustomerLedger.route,
            arguments = listOf(
                navArgument("customerId") { type = NavType.StringType },
                navArgument("isShare") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            ),
            deepLinks = listOf(
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/customer/share/{customerId}" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/customer/{customerId}" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/ledger/{customerId}" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/transaction/{customerId}" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/entry/{customerId}" },
                navDeepLink { uriPattern = "hisabkhata://customer/share/{customerId}" },
                navDeepLink { uriPattern = "hisabkhata://customer/{customerId}" },
                navDeepLink { uriPattern = "hisabkhata://ledger/{customerId}" },
                navDeepLink { uriPattern = "hisabkhata://transaction/{customerId}" },
                navDeepLink { uriPattern = "hisabkhata://entry/{customerId}" }
            )
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId") ?: return@composable
            val isShare = backStackEntry.arguments?.getBoolean("isShare") ?: false
            val customerViewModel: CustomerViewModel = hiltViewModel()
            CustomerLedgerScreen(
                customerId = customerId,
                viewModel = customerViewModel,
                isShareDeepLink = isShare,
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        onExitApp()
                    }
                },
                onNavigateToReport = { id ->
                    navController.navigate(Screen.CustomerReport.createRoute(id))
                }
            )
        }

        composable(
            route = Screen.PublicShareStatement.route,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId") ?: return@composable
            PublicShareStatementScreen(
                customerId = customerId,
                showSignInAction = !authViewModel.isUserLoggedIn(),
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        onExitApp()
                    }
                },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.PublicShareStatement.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Reports.route) {
            val reportsViewModel: ReportsViewModel = hiltViewModel()
            ReportsScreen(
                viewModel = reportsViewModel,
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                }
            )
        }

        composable(
            route = Screen.CustomerReport.route,
            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId") ?: return@composable
            val customerViewModel: CustomerViewModel = hiltViewModel()
            CustomerReportScreen(
                customerId = customerId,
                customerViewModel = customerViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.Payments.route,
            deepLinks = listOf(
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/payments.*" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/verify-payment.*" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/payment.*" },
                navDeepLink { uriPattern = "https://hisabkhata.sumanonline.com/verify.*" },
                navDeepLink { uriPattern = "https://backend.hisabkhata.sumanonline.com/payments.*" },
                navDeepLink { uriPattern = "hisabkhata://payments.*" },
                navDeepLink { uriPattern = "hisabkhata://payment.*" },
                navDeepLink { uriPattern = "hisabkhata://verify.*" },
                navDeepLink { uriPattern = "hisabkhata://verify-payment.*" }
            )
        ) {
            val paymentsViewModel: PaymentsViewModel = hiltViewModel()
            PaymentsScreen(
                viewModel = paymentsViewModel,
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.Profile.route)
                },
                onNavigateToLedger = { customerId ->
                    navController.navigate(Screen.CustomerLedger.createRoute(customerId))
                }
            )
        }

        composable(Screen.Reminders.route) {
            val remindersViewModel: RemindersViewModel = hiltViewModel()
            RemindersScreen(
                viewModel = remindersViewModel,
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                },
                onCustomerClick = { customerId ->
                    navController.navigate(Screen.CustomerLedger.createRoute(customerId))
                }
            )
        }

        composable(Screen.Profile.route) {
            val profileViewModel: ProfileViewModel = hiltViewModel()
            ProfileScreen(
                viewModel = profileViewModel,
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                },
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToAboutProject = {
                    navController.navigate(Screen.AboutProject.route)
                },
                onNavigateToAccountSettings = {
                    navController.navigate(Screen.AccountSettings.route)
                },
                onNavigateToApplicationSettings = {
                    navController.navigate(Screen.ApplicationSettings.route)
                },
                onNavigateToPreferencesSettings = {
                    navController.navigate(Screen.PreferencesSettings.route)
                },
                onNavigateToAutoReminder = {
                    navController.navigate(Screen.AutoReminder.route)
                }
            )
        }

        composable(Screen.AutoReminder.route) {
            val autoReminderViewModel: AutoReminderViewModel = hiltViewModel()
            AutoReminderScreen(
                viewModel = autoReminderViewModel,
                onTabSelected = { tab ->
                    handleBottomNavigation(navController, tab)
                },
                onNavigateBack = { navController.popBackStack() },
                onNavigateToLedger = { customerId ->
                    navController.navigate(Screen.CustomerLedger.createRoute(customerId))
                }
            )
        }

        composable(Screen.AccountSettings.route) {
            val profileViewModel: ProfileViewModel = hiltViewModel()
            AccountProfileSettingsScreen(
                viewModel = profileViewModel,
                onNavigateBack = { navController.popBackStack() },
                onLogoutSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.ApplicationSettings.route) {
            val profileViewModel: ProfileViewModel = hiltViewModel()
            ApplicationSettingsScreen(
                profileViewModel = profileViewModel,
                preferencesManager = profileViewModel.preferencesManager,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PreferencesSettings.route) {
            val profileViewModel: ProfileViewModel = hiltViewModel()
            PreferencesSettingsScreen(
                preferencesManager = profileViewModel.preferencesManager,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.AboutProject.route) {
            AboutProjectScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

private fun handleBottomNavigation(navController: NavHostController, tab: BottomTab) {
    val targetRoute = when (tab) {
        BottomTab.CUSTOMERS -> Screen.Customers.route
        BottomTab.REPORTS -> Screen.Reports.route
        BottomTab.PAYMENTS -> Screen.Payments.route
        BottomTab.REMINDERS -> Screen.Reminders.route
        BottomTab.MORE -> Screen.Profile.route
    }

    if (navController.currentDestination?.route != targetRoute) {
        navController.navigate(targetRoute) {
            popUpTo(Screen.Customers.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}
