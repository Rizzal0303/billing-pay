package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.auth.AppThemeMode
import com.example.data.auth.AppThemeStyle
import com.example.data.auth.SessionManager
import com.example.data.local.AppDatabase
import com.example.data.local.entity.StaffEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.ui.cashier.CashierScreen
import com.example.ui.cashier.CashierViewModel
import com.example.ui.cashier.CashierViewModelFactory
import com.example.ui.customers.CustomerListScreen
import com.example.ui.customers.CustomerViewModel
import com.example.ui.customers.CustomerViewModelFactory
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.dashboard.DashboardViewModelFactory
import com.example.ui.history.HistoryScreen
import com.example.ui.history.HistoryViewModel
import com.example.ui.history.HistoryViewModelFactory
import com.example.ui.login.LoginScreen
import com.example.ui.login.LoginViewModel
import com.example.ui.login.LoginViewModelFactory
import com.example.ui.navigation.Screen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.SettingsViewModelFactory
import com.example.ui.settlement.SettlementScreen
import com.example.ui.settlement.SettlementViewModel
import com.example.ui.settlement.SettlementViewModelFactory
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val sessionManager = remember { SessionManager(context) }
            val themeMode by sessionManager.themeMode.collectAsState()
            val themeStyle by sessionManager.themeStyle.collectAsState()

            val currentStaff by sessionManager.currentUser.collectAsState()
            MyApplicationTheme(themeMode = themeMode, themeStyle = themeStyle) {
                val isDark = isAppDarkTheme()
                val hasDarkTopHeader = currentStaff != null && themeStyle == AppThemeStyle.ARGON
                val useDarkSystemBarStyle = isDark || hasDarkTopHeader
                LaunchedEffect(useDarkSystemBarStyle, isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = if (useDarkSystemBarStyle) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        },
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.TRANSPARENT
                            )
                        }
                    )
                }
                BillingkuApp(sessionManager = sessionManager)
            }
        }
    }
}

@Composable
fun BillingkuApp(sessionManager: SessionManager) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val networkMonitor = remember { com.example.data.sync.NetworkMonitor(context) }
    val database = remember { AppDatabase.getDatabase(context) }
    val mysqlSyncManager = remember { com.example.data.sync.MysqlSyncManager(context, database) }
    val autoSyncManager = remember {
        com.example.data.sync.AutoSyncManager(networkMonitor, mysqlSyncManager)
    }
    LaunchedEffect(Unit) {
        val hasApiConfig = mysqlSyncManager.getApiUrl().isNotBlank() && mysqlSyncManager.getApiKey().isNotBlank()
        com.example.data.sync.SyncAlertNotifier.ensureChannel(context)
        com.example.data.sync.SyncWorkScheduler.syncScheduleWithConfig(
            context = context,
            autoSyncEnabled = mysqlSyncManager.isAutoSyncEnabled(),
            hasValidConfig = hasApiConfig
        )
        // Ambil pengaturan Struk & QRIS terbaru dari REST API hanya jika sudah dikonfigurasi pengguna
        launch(Dispatchers.IO) {
            try {
                if (hasApiConfig) {
                    mysqlSyncManager.fetchAppSettingsFromMysql()
                }
            } catch (_: Exception) {}
        }
        delay(1500)
        autoSyncManager.startPeriodicSync()
    }
    val repository = remember {
        BillingRepository(database).apply {
            this.mysqlSyncManager = mysqlSyncManager
        }
    }
    val printerManager = remember { BluetoothPrinterManager(context) }
    val qrisManager = remember { com.example.data.qris.QrisManager.getInstance(context) }

    // CRITICAL: Global real-time observer for AppSettings (Printer, Struk & QRIS)
    // Ensures that whenever settings are loaded from Room, downloaded via MySQL sync,
    // or restored from backup, printerManager and qrisManager are IMMEDIATELY updated
    // across all screens (Kasir, Dashboard, etc.) without needing to visit the Settings tab.
    LaunchedEffect(repository, printerManager, qrisManager) {
        launch(Dispatchers.IO) {
            val initial = repository.getAppSettingsSync()
            printerManager.syncWithSettings(initial)
            qrisManager.syncWithSettings(initial)
        }
        repository.appSettings.collect { settings ->
            if (settings != null) {
                printerManager.syncWithSettings(settings)
                qrisManager.syncWithSettings(settings)
            }
        }
    }

    val themeMode by sessionManager.themeMode.collectAsState()
    val themeStyle by sessionManager.themeStyle.collectAsState()

    val currentStaff by sessionManager.currentUser.collectAsState()
    val glassNotifier = remember { com.example.ui.components.GlassNotificationController() }

    CompositionLocalProvider(com.example.ui.components.LocalGlassNotifier provides glassNotifier) {
        AnimatedContent(
            targetState = currentStaff,
            contentKey = { staff -> if (staff == null) "logged_out" else "logged_in_${staff.id}_${staff.role.uppercase()}" },
            transitionSpec = {
                val iosEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                (fadeIn(tween(300, easing = iosEase)) + scaleIn(initialScale = 0.96f, animationSpec = tween(300, easing = iosEase)))
                    .togetherWith(
                        fadeOut(tween(210, easing = iosEase)) + scaleOut(targetScale = 1.03f, animationSpec = tween(210, easing = iosEase))
                    )
            },
            label = "AuthGateTransition"
        ) { activeStaff ->
            if (activeStaff == null) {
                val loginViewModel: LoginViewModel = viewModel(
                    factory = LoginViewModelFactory(repository, sessionManager)
                )
                LoginScreen(
                    viewModel = loginViewModel,
                    onLoginSuccess = { _ ->
                        // Session saved inside ViewModel/SessionManager
                    }
                )
            } else {
                val liveActiveStaff = currentStaff ?: activeStaff
                AuthenticatedBillingkuApp(
                    activeStaff = liveActiveStaff,
                    sessionManager = sessionManager,
                    repository = repository,
                    printerManager = printerManager,
                    qrisManager = qrisManager,
                    networkMonitor = networkMonitor,
                    mysqlSyncManager = mysqlSyncManager,
                    autoSyncManager = autoSyncManager,
                    themeMode = themeMode,
                    themeStyle = themeStyle,
                    glassNotifier = glassNotifier
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedBillingkuApp(
    activeStaff: StaffEntity,
    sessionManager: SessionManager,
    repository: BillingRepository,
    printerManager: BluetoothPrinterManager,
    qrisManager: com.example.data.qris.QrisManager,
    networkMonitor: com.example.data.sync.NetworkMonitor,
    mysqlSyncManager: com.example.data.sync.MysqlSyncManager,
    autoSyncManager: com.example.data.sync.AutoSyncManager,
    themeMode: AppThemeMode,
    themeStyle: AppThemeStyle,
    glassNotifier: com.example.ui.components.GlassNotificationController
) {
    val coroutineScope = rememberCoroutineScope()
    val isAdmin = activeStaff.role.equals("ADMIN", ignoreCase = true)
    val isTechnician = activeStaff.role.equals("TEKNISI", ignoreCase = true)

    // Only eager-load ViewModels required for start destination (Dashboard & Cashier)
    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModelFactory(repository)
    )
    val cashierViewModel: CashierViewModel = viewModel(
        factory = CashierViewModelFactory(repository, printerManager, qrisManager)
    )
    var pendingSettingsTab by remember { mutableStateOf<Int?>(null) }

    // Keep active cashier in sync with authenticated user and ensure session matches database
    LaunchedEffect(activeStaff) {
        cashierViewModel.setLoggedInUser(activeStaff)
    }
    LaunchedEffect(activeStaff.id) {
        sessionManager.refreshWithDb(repository)
    }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully ignored if declined; app continues working normally */ }

    LaunchedEffect(Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            repository.checkAndGenerateMonthlyBills()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasApiConfig = mysqlSyncManager.getApiUrl().isNotBlank() && mysqlSyncManager.getApiKey().isNotBlank()
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            val alertPrefs = context.getSharedPreferences("sync_alert_prefs", Context.MODE_PRIVATE)
            val alreadyPrompted = alertPrefs.getBoolean("notif_permission_prompted", false)
            if (hasApiConfig && mysqlSyncManager.isAutoSyncEnabled() && !alreadyGranted && !alreadyPrompted) {
                alertPrefs.edit().putBoolean("notif_permission_prompted", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val haptic = LocalHapticFeedback.current
    // Only observe the distinct count of unpaid bills to prevent recomposing MainActivity on every search/filter keystroke
    val unpaidKasirBillsCount by remember(cashierViewModel) {
        cashierViewModel.uiState.map { it.allBillCards.size }.distinctUntilChanged()
    }.collectAsState(initial = 0)

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    autoSyncManager.startPeriodicSync()
                    autoSyncManager.triggerQuickSyncIfConnected()
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    // Pause polling when app is minimized / in background to save battery and memory
                    autoSyncManager.stopPeriodicSync()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            autoSyncManager.stopPeriodicSync()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val navigationItems = remember(isAdmin, isTechnician) {
        when {
            isTechnician -> emptyList()
            isAdmin -> listOf(
                Screen.Dashboard,
                Screen.Cashier,
                Screen.Settlement,
                Screen.History,
                Screen.Settings
            )
            else -> listOf(
                Screen.Dashboard,
                Screen.Cashier,
                Screen.History,
                Screen.Settings
            )
        }
    }

    LaunchedEffect(isTechnician, currentRoute) {
        if (isTechnician && currentRoute != null && currentRoute != Screen.Customers.route) {
            navController.navigate(Screen.Customers.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val isDark = isAppDarkTheme()
    val crispColors = FintechCrispTheme.colors
    val selectedNavIndex = navigationItems.indexOfFirst { screen ->
        currentRoute?.startsWith(screen.route) == true
    }

    com.example.ui.components.CrispBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp
            val density = LocalDensity.current
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
            val isImeVisible = imeBottomPx > navBarBottomPx
            val hasVisibleBottomNavBar = !useNavigationRail && navigationItems.isNotEmpty() && !isImeVisible

            fun navigateToTab(screen: Screen, isSelected: Boolean) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                autoSyncManager.triggerQuickSyncIfConnected()
                if (!isSelected) {
                    if (screen == Screen.Dashboard) {
                        val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    } else {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }

            CompositionLocalProvider(
                com.example.ui.components.LocalUseNavigationRail provides useNavigationRail,
                com.example.ui.components.LocalHasVisibleBottomNavBar provides hasVisibleBottomNavBar
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail && navigationItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("main_navigation_rail")
                        ) {
                            NavigationRail(
                                containerColor = crispColors.dockFill,
                                windowInsets = WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Vertical + WindowInsetsSides.Start
                                ),
                                header = {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 12.dp, bottom = 10.dp)
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.netplus_icon_custom),
                                            contentDescription = "Netplus",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            ) {
                                Spacer(modifier = Modifier.height(6.dp))
                                navigationItems.forEach { screen ->
                                    val isSelected = currentRoute?.startsWith(screen.route) == true
                                    NavigationRailItem(
                                        selected = isSelected,
                                        onClick = { navigateToTab(screen, isSelected) },
                                        icon = {
                                            val iconVector = if (isSelected) screen.icon else screen.unselectedIcon
                                            if (screen == Screen.Cashier && unpaidKasirBillsCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(
                                                            containerColor = DangerRed,
                                                            contentColor = Color.White
                                                        ) {
                                                            Text(
                                                                text = if (unpaidKasirBillsCount > 99) "99+" else "$unpaidKasirBillsCount",
                                                                fontSize = 8.5.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = iconVector,
                                                        contentDescription = screen.title
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = iconVector,
                                                    contentDescription = screen.title
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = screen.title,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = crispColors.pillActiveBg,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_item_${screen.route}")
                                    )
                                }
                            }
                            VerticalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }

                    val renderNavHost: @Composable (Modifier) -> Unit = { navHostModifier ->
                        NavHost(
                            navController = navController,
                            startDestination = if (isTechnician) Screen.Customers.route else Screen.Dashboard.route,
                            modifier = navHostModifier,
                            enterTransition = {
                                val initialRoute = initialState.destination.route
                                val targetRoute = targetState.destination.route
                                val isDetailPush = targetRoute == Screen.Customers.route || initialRoute == Screen.Customers.route
                                if (isDetailPush) {
                                    com.example.ui.components.FintechTransitions.detailPushEnter()
                                } else {
                                    val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }.takeIf { it >= 0 } ?: 0
                                    val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }.takeIf { it >= 0 } ?: 0
                                    com.example.ui.components.FintechTransitions.tabEnterForStyle(themeStyle, forward = targetIndex >= initialIndex)
                                }
                            },
                            exitTransition = {
                                val initialRoute = initialState.destination.route
                                val targetRoute = targetState.destination.route
                                val isDetailPush = targetRoute == Screen.Customers.route || initialRoute == Screen.Customers.route
                                if (isDetailPush) {
                                    com.example.ui.components.FintechTransitions.detailPushExit()
                                } else {
                                    val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }.takeIf { it >= 0 } ?: 0
                                    val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }.takeIf { it >= 0 } ?: 0
                                    com.example.ui.components.FintechTransitions.tabExitForStyle(themeStyle, forward = targetIndex >= initialIndex)
                                }
                            },
                            popEnterTransition = {
                                val initialRoute = initialState.destination.route
                                val targetRoute = targetState.destination.route
                                if (initialRoute == Screen.Customers.route || targetRoute == Screen.Customers.route) {
                                    com.example.ui.components.FintechTransitions.detailPopEnter()
                                } else {
                                    val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }.takeIf { it >= 0 } ?: 0
                                    val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }.takeIf { it >= 0 } ?: 0
                                    com.example.ui.components.FintechTransitions.tabEnterForStyle(themeStyle, forward = targetIndex > initialIndex)
                                }
                            },
                            popExitTransition = {
                                val initialRoute = initialState.destination.route
                                val targetRoute = targetState.destination.route
                                if (initialRoute == Screen.Customers.route || targetRoute == Screen.Customers.route) {
                                    com.example.ui.components.FintechTransitions.detailPopExit()
                                } else {
                                    val initialIndex = navigationItems.indexOfFirst { it.route == initialRoute }.takeIf { it >= 0 } ?: 0
                                    val targetIndex = navigationItems.indexOfFirst { it.route == targetRoute }.takeIf { it >= 0 } ?: 0
                                    com.example.ui.components.FintechTransitions.tabExitForStyle(themeStyle, forward = targetIndex > initialIndex)
                                }
                            }
                        ) {
            composable(Screen.Dashboard.route) {
                if (isTechnician) {
                    Box(modifier = Modifier.fillMaxSize())
                } else {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    currentStaff = activeStaff,
                    networkMonitor = networkMonitor,
                    mysqlSyncManager = mysqlSyncManager,
                    onVerifyAdminPin = { pin -> repository.verifyAdminPin(pin) },
                    onNavigateToCashier = { customerId ->
                        if (customerId != null) {
                            cashierViewModel.selectCustomerById(customerId)
                        }
                        navController.navigate(Screen.Cashier.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToCustomers = {
                        navController.navigate(Screen.Customers.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToPrinterSettings = {
                        pendingSettingsTab = 0
                        navController.navigate(Screen.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToMysqlSettings = {
                        pendingSettingsTab = 4
                        navController.navigate(Screen.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToReports = {
                        pendingSettingsTab = 3
                        navController.navigate(Screen.Settings.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToExpenses = if (isAdmin) {
                        {
                            pendingSettingsTab = 7
                            navController.navigate(Screen.Settings.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    } else null,
                    onNavigateToSettlement = {
                        navController.navigate(Screen.Settlement.route) {
                            launchSingleTop = true
                        }
                    },
                    onNavigateToProfileSettings = {
                        pendingSettingsTab = 6
                        navController.navigate(Screen.Settings.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onLogout = {
                        sessionManager.clearSession()
                    }
                )
                }
            }

            composable(Screen.Cashier.route) {
                if (isTechnician) {
                    Box(modifier = Modifier.fillMaxSize())
                } else {
                CashierScreen(
                    viewModel = cashierViewModel,
                    isAdmin = isAdmin,
                    onVerifyAdminPin = { pin -> repository.verifyAdminPin(pin) },
                    onBackClick = {
                        val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                )
                }
            }

            composable(Screen.Settlement.route) {
                if (isTechnician) {
                    Box(modifier = Modifier.fillMaxSize())
                } else {
                val settlementViewModel: SettlementViewModel = viewModel(
                    factory = SettlementViewModelFactory(repository, printerManager)
                )
                SettlementScreen(
                    viewModel = settlementViewModel,
                    currentStaff = activeStaff,
                    isAdmin = isAdmin,
                    onBackClick = {
                        val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                )
                }
            }

            composable(Screen.History.route) {
                if (isTechnician) {
                    Box(modifier = Modifier.fillMaxSize())
                } else {
                val historyViewModel: HistoryViewModel = viewModel(
                    factory = HistoryViewModelFactory(repository, printerManager)
                )
                HistoryScreen(
                    viewModel = historyViewModel,
                    isAdmin = isAdmin,
                    onVerifyAdminPin = { pin -> repository.verifyAdminPin(pin) },
                    onBackClick = {
                        val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                )
                }
            }

            composable(Screen.Customers.route) {
                val customerViewModel: CustomerViewModel = viewModel(
                    factory = CustomerViewModelFactory(repository, isTechnicianMode = isTechnician)
                )
                CustomerListScreen(
                    viewModel = customerViewModel,
                    isAdmin = isAdmin,
                    isTechnician = isTechnician,
                    currentStaff = activeStaff,
                    onLogout = { sessionManager.clearSession() },
                    onVerifyAdminPin = { pin -> repository.verifyAdminPin(pin) },
                    onNavigateToCashier = if (isTechnician) null else { customerId ->
                        cashierViewModel.selectCustomerById(customerId)
                        navController.navigate(Screen.Cashier.route) {
                            launchSingleTop = true
                        }
                    },
                    onBackClick = if (isTechnician) null else {
                        {
                            val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                            if (!popped) {
                                navController.navigate(Screen.Dashboard.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                )
            }

            composable(Screen.Settings.route) {
                if (isTechnician) {
                    Box(modifier = Modifier.fillMaxSize())
                } else {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModelFactory(repository, printerManager, mysqlSyncManager, qrisManager)
                )
                val settingsCustomerViewModel: CustomerViewModel = viewModel(
                    factory = CustomerViewModelFactory(repository, isTechnicianMode = false)
                )
                LaunchedEffect(pendingSettingsTab) {
                    pendingSettingsTab?.let { tab ->
                        settingsViewModel.setTab(tab)
                        pendingSettingsTab = null
                    }
                }
                SettingsScreen(
                    viewModel = settingsViewModel,
                    isAdmin = isAdmin,
                    currentStaff = activeStaff,
                    themeMode = themeMode,
                    themeStyle = themeStyle,
                    onThemeModeChanged = { mode ->
                        sessionManager.setThemeMode(mode)
                    },
                    onThemeStyleChanged = { style ->
                        sessionManager.setThemeStyle(style)
                    },
                    onLogout = {
                        sessionManager.clearSession()
                    },
                    onPinUpdated = { _ ->
                        coroutineScope.launch {
                            sessionManager.refreshWithDb(repository)
                        }
                    },
                    onStaffProfileUpdated = { updatedStaff ->
                        sessionManager.saveSession(updatedStaff)
                        coroutineScope.launch {
                            sessionManager.refreshWithDb(repository)
                        }
                    },
                    onVerifyAdminPin = { pin -> repository.verifyAdminPin(pin) },
                    customerViewModel = settingsCustomerViewModel,
                    onNavigateToCashier = { customerId ->
                        cashierViewModel.selectCustomerById(customerId)
                        navController.navigate(Screen.Cashier.route) {
                            launchSingleTop = true
                        }
                    },
                    onBackClick = {
                        val popped = navController.popBackStack(Screen.Dashboard.route, inclusive = false)
                        if (!popped) {
                            navController.navigate(Screen.Dashboard.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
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

                    if (crispColors.isFloatingNav) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            renderNavHost(Modifier.fillMaxSize())

                            androidx.compose.animation.AnimatedVisibility(
                                visible = hasVisibleBottomNavBar,
                                enter = slideInVertically(
                                    initialOffsetY = { it / 2 },
                                    animationSpec = tween(240, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                ) + fadeIn(tween(200)),
                                exit = slideOutVertically(
                                    targetOffsetY = { it / 2 },
                                    animationSpec = tween(160, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                ) + fadeOut(tween(120)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    crispColors.bottomFadeEdge.copy(alpha = 0.48f),
                                                    crispColors.bottomFadeEdge.copy(alpha = 0.88f)
                                                )
                                            )
                                        )
                                ) {
                                    com.example.ui.components.AdaptiveThemeBottomNavBar(
                                        items = navigationItems,
                                        currentRoute = currentRoute,
                                        unpaidKasirBillsCount = unpaidKasirBillsCount,
                                        onItemClick = { screen, isSelected ->
                                            navigateToTab(screen, isSelected)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            renderNavHost(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )

                            AnimatedVisibility(
                                visible = hasVisibleBottomNavBar,
                                enter = expandVertically(
                                    expandFrom = Alignment.Top,
                                    animationSpec = tween(220, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                                ) + fadeIn(tween(180)),
                                exit = fadeOut(tween(70))
                            ) {
                                com.example.ui.components.AdaptiveThemeBottomNavBar(
                                    items = navigationItems,
                                    currentRoute = currentRoute,
                                    unpaidKasirBillsCount = unpaidKasirBillsCount,
                                    onItemClick = { screen, isSelected ->
                                        navigateToTab(screen, isSelected)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Crisp Top Notification Banner
            com.example.ui.components.GlassNotificationOverlay(
                controller = glassNotifier,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
