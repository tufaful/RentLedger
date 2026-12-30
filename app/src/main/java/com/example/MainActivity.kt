package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.common.DateUtil
import com.example.core.datastore.AppLanguage
import com.example.core.datastore.UserSettings
import androidx.compose.ui.graphics.Color
import com.example.core.designsystem.LocalDatePattern
import com.example.core.designsystem.LocalLedgerStyle
import com.example.core.designsystem.RentLedgerShellTopBar
import com.example.core.designsystem.RentLedgerTheme
import com.example.core.designsystem.TransactionVoucherModal
import com.example.core.designsystem.glossyNavBarBackground
import com.example.core.designsystem.ledgerBackdrop
import com.example.di.RentLedgerContainer
import com.example.di.RentLedgerViewModelFactory
import com.example.core.notifications.ReminderWorker
import com.example.domain.model.TransactionVoucher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.example.feature.backup.BackupRestoreScreen
import com.example.feature.backup.BackupViewModel
import com.example.feature.billing.BillingViewModel
import com.example.feature.billing.MonthlyBillingScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.DashboardViewModel
import com.example.feature.deposits.DepositsViewModel
import com.example.feature.deposits.SecurityDepositScreen
import com.example.feature.expenses.ExpensesScreen
import com.example.feature.expenses.ExpensesViewModel
import com.example.feature.ledger.LedgerScreen
import com.example.feature.ledger.LedgerViewModel
import com.example.feature.more.MoreScreen
import com.example.feature.navigation.BackupRestoreRoute
import com.example.feature.navigation.ExpensesRoute
import com.example.feature.navigation.HomeRoute
import com.example.feature.navigation.LedgerRoute
import com.example.feature.navigation.MonthlyBillingRoute
import com.example.feature.navigation.MoreRoute
import com.example.feature.navigation.PropertiesRoute
import com.example.feature.navigation.PropertyDetailRoute
import com.example.feature.navigation.ReceivePaymentRoute
import com.example.feature.navigation.RemindersRoute
import com.example.feature.navigation.ReportsRoute
import com.example.feature.navigation.SecurityDepositRoute
import com.example.feature.navigation.SettingsRoute
import com.example.feature.navigation.TenantDetailRoute
import com.example.feature.navigation.TenantsRoute
import com.example.feature.payments.PaymentsViewModel
import com.example.feature.payments.ReceivePaymentScreen
import com.example.feature.properties.PropertiesScreen
import com.example.feature.properties.PropertiesViewModel
import com.example.feature.properties.PropertyDetailScreen
import com.example.feature.reminders.RemindersScreen
import com.example.feature.reminders.RemindersViewModel
import com.example.feature.reports.ReportsScreen
import com.example.feature.reports.ReportsViewModel
import com.example.feature.security.AppLockScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsViewModel
import com.example.feature.tenants.TenantDetailScreen
import com.example.feature.tenants.TenantsScreen
import com.example.feature.tenants.TenantsViewModel
import java.util.Locale

class MainActivity : FragmentActivity() {
    private val pendingOpenRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingOpenRoute.value = intent?.getStringExtra(ReminderWorker.EXTRA_OPEN_ROUTE)
        val container = (application as RentLedgerApplication).container
        container.reminderScheduler.scheduleDailyReminders()
        lifecycleScope.launch(Dispatchers.IO) {
            container.systemRepository.pruneAuditLogs()
            val currentSettings = container.settingsDataStore.settingsFlow.first()
            container.systemRepository.refreshAutomatedReminders(
                todayIso = DateUtil.todayIso(),
                isBengali = currentSettings.language == AppLanguage.BENGALI,
                bengaliNumerals = currentSettings.bengaliNumerals
            )
        }
        setContent {
            val nullableSettings by container.settingsDataStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val restoreGeneration by container.restoreGeneration.collectAsStateWithLifecycle()
            val openRoute by pendingOpenRoute

            if (nullableSettings == null) {
                RentLedgerTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {}
                }
                return@setContent
            }
            val settings = nullableSettings!!

            val (localizedContext, localizedConfig) = remember(settings.language.tag, this) {
                val locale = Locale.forLanguageTag(settings.language.tag)
                Locale.setDefault(locale)
                val config = Configuration(resources.configuration).apply {
                    setLocale(locale)
                }
                val localizedRes = createConfigurationContext(config).resources
                LocalizedContextWrapper(this, localizedRes) to config
            }

            DateUtil.defaultDisplayPattern = settings.datePattern

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                androidx.compose.ui.platform.LocalConfiguration provides localizedConfig,
                LocalDatePattern provides settings.datePattern
            ) {
                RentLedgerTheme(
                    themeMode = settings.themeMode,
                    appTheme = settings.appTheme
                ) {
                    var unlocked by rememberSaveable { mutableStateOf(false) }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner, settings.pinEnabled) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_STOP && settings.pinEnabled) {
                                unlocked = false
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    // Keep RentLedgerApp mounted so ON_STOP locking (e.g. Photo Picker / Share) never loses open forms or nav state.
                    key(restoreGeneration) {
                        RentLedgerApp(
                            container = container,
                            settings = settings,
                            pendingOpenRoute = openRoute,
                            onConsumeOpenRoute = { pendingOpenRoute.value = null }
                        )
                    }

                    // Render AppLockScreen in a top-most full-screen Dialog window so it always covers open form AlertDialogs.
                    if (settings.pinEnabled && !unlocked) {
                        Dialog(
                            onDismissRequest = {},
                            properties = DialogProperties(
                                usePlatformDefaultWidth = false,
                                decorFitsSystemWindows = false,
                                dismissOnBackPress = false,
                                dismissOnClickOutside = false
                            )
                        ) {
                            AppLockScreen(
                                activity = this,
                                settings = settings,
                                pinSecurityManager = container.pinSecurityManager,
                                onUnlocked = { unlocked = true },
                                onFailedAttempt = { container.settingsDataStore.recordFailedPinAttempt() },
                                onResetLockout = { container.settingsDataStore.resetPinLockout() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOpenRoute.value = intent.getStringExtra(ReminderWorker.EXTRA_OPEN_ROUTE)
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

private data class TopTabItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun RentLedgerApp(
    container: RentLedgerContainer,
    settings: UserSettings,
    pendingOpenRoute: String? = null,
    onConsumeOpenRoute: () -> Unit = {}
) {
    val factory = remember(container) { RentLedgerViewModelFactory(container) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val scope = rememberCoroutineScope()
    var activeVoucher by remember { mutableStateOf<TransactionVoucher?>(null) }
    val restoreBanner by container.restoreBannerMessage.collectAsStateWithLifecycle()
    val isBengali = settings.language == AppLanguage.BENGALI

    LaunchedEffect(pendingOpenRoute) {
        if (pendingOpenRoute == ReminderWorker.ROUTE_REMINDERS) {
            navController.navigate(RemindersRoute) {
                launchSingleTop = true
            }
            onConsumeOpenRoute()
        }
    }

    val inspectTransaction: (String) -> Unit = { journalEntryId ->
        scope.launch {
            activeVoucher = container.voucherResolver.resolveByJournalEntryId(
                journalEntryId = journalEntryId,
                bengaliNumerals = settings.bengaliNumerals,
                isBengali = isBengali
            )
        }
    }

    val reminders by container.systemRepository.observeReminders()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val hasUnreadReminders = reminders.any { !it.isCompleted && !it.isDismissed }

    val topTabs = remember {
        listOf(
            TopTabItem(HomeRoute, R.string.nav_home, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
            TopTabItem(PropertiesRoute, R.string.nav_properties, Icons.Filled.Apartment, Icons.Outlined.Apartment, "nav_properties"),
            TopTabItem(TenantsRoute, R.string.nav_tenants, Icons.Filled.People, Icons.Outlined.People, "nav_tenants"),
            TopTabItem(LedgerRoute, R.string.nav_ledger, Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_ledger"),
            TopTabItem(MoreRoute, R.string.nav_more, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
        )
    }

    val isTopLevel = currentDest == null ||
        currentDest.hasRoute<HomeRoute>() ||
        currentDest.hasRoute<PropertiesRoute>() ||
        currentDest.hasRoute<TenantsRoute>() ||
        currentDest.hasRoute<LedgerRoute>() ||
        currentDest.hasRoute<MoreRoute>()

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val ledgerStyle = LocalLedgerStyle.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize().ledgerBackdrop()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (isTopLevel) {
                    RentLedgerShellTopBar(
                        hasUnreadReminders = hasUnreadReminders,
                        onNotificationsClick = { navController.navigate(RemindersRoute) },
                        onCollectClick = { navController.navigate(ReceivePaymentRoute()) },
                        onExpenseClick = { navController.navigate(ExpensesRoute()) }
                    )
                }
            },
            bottomBar = {
                if (isTopLevel && !useRail) {
                    val navItemColors = if (ledgerStyle.isClassicIos) {
                        NavigationBarItemDefaults.colors(
                            selectedIconColor = ledgerStyle.navBarActive,
                            selectedTextColor = ledgerStyle.navBarActive,
                            unselectedIconColor = ledgerStyle.navBarInactive,
                            unselectedTextColor = ledgerStyle.navBarInactive,
                            indicatorColor = ledgerStyle.navBarActive.copy(alpha = 0.22f)
                        )
                    } else {
                        NavigationBarItemDefaults.colors()
                    }
                    Column(modifier = Modifier.fillMaxWidth().glossyNavBarBackground()) {
                        HorizontalDivider(
                            thickness = ledgerStyle.dividerThickness,
                            color = if (ledgerStyle.isClassicIos) Color.Black.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outlineVariant
                        )
                        NavigationBar(containerColor = Color.Transparent) {
                            topTabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                    PropertiesRoute -> currentDest?.hasRoute<PropertiesRoute>() == true
                                    TenantsRoute -> currentDest?.hasRoute<TenantsRoute>() == true
                                    LedgerRoute -> currentDest?.hasRoute<LedgerRoute>() == true
                                    MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    colors = navItemColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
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
                if (isTopLevel && useRail) {
                    val railItemColors = if (ledgerStyle.isClassicIos) {
                        NavigationRailItemDefaults.colors(
                            selectedIconColor = ledgerStyle.navBarActive,
                            selectedTextColor = ledgerStyle.navBarActive,
                            unselectedIconColor = ledgerStyle.navBarInactive,
                            unselectedTextColor = ledgerStyle.navBarInactive,
                            indicatorColor = ledgerStyle.navBarActive.copy(alpha = 0.22f)
                        )
                    } else {
                        NavigationRailItemDefaults.colors()
                    }
                    NavigationRail(
                        containerColor = Color.Transparent,
                        modifier = Modifier.glossyNavBarBackground()
                    ) {
                        topTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                PropertiesRoute -> currentDest?.hasRoute<PropertiesRoute>() == true
                                TenantsRoute -> currentDest?.hasRoute<TenantsRoute>() == true
                                LedgerRoute -> currentDest?.hasRoute<LedgerRoute>() == true
                                MoreRoute -> currentDest?.hasRoute<MoreRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                colors = railItemColors,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                    VerticalDivider()
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            val vm: DashboardViewModel = viewModel(factory = factory)
                            DashboardScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onNavigateToLedger = { navigateTopTab(LedgerRoute) },
                                onNavigateToProperties = { navigateTopTab(PropertiesRoute) },
                                onNavigateToTenants = { navigateTopTab(TenantsRoute) },
                                onNavigateToCollect = { navController.navigate(ReceivePaymentRoute()) },
                                onNavigateToExpenses = { navController.navigate(ExpensesRoute()) },
                                onNavigateToBilling = { navController.navigate(MonthlyBillingRoute()) },
                                onNavigateToDeposits = { navController.navigate(SecurityDepositRoute) },
                                onNavigateToReports = { navController.navigate(ReportsRoute()) },
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<PropertiesRoute> {
                            val vm: PropertiesViewModel = viewModel(factory = factory)
                            PropertiesScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onOpenPropertyDetail = { propId ->
                                    navController.navigate(PropertyDetailRoute(propId))
                                }
                            )
                        }
                        composable<PropertyDetailRoute> { entry ->
                            val args = entry.toRoute<PropertyDetailRoute>()
                            val vm: PropertiesViewModel = viewModel(factory = factory)
                            PropertyDetailScreen(
                                propertyId = args.propertyId,
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() },
                                onOpenTenant = { tId ->
                                    navController.navigate(TenantDetailRoute(tId))
                                },
                                onOpenReports = {
                                    navController.navigate(ReportsRoute(propertyId = args.propertyId))
                                },
                                onOpenExpenses = { propId ->
                                    navController.navigate(ExpensesRoute(preselectedPropertyId = propId))
                                },
                                onOpenBilling = {
                                    navController.navigate(MonthlyBillingRoute(propertyId = args.propertyId))
                                }
                            )
                        }
                        composable<TenantsRoute> {
                            val vm: TenantsViewModel = viewModel(factory = factory)
                            TenantsScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onOpenTenantDetail = { tId ->
                                    navController.navigate(TenantDetailRoute(tId))
                                },
                                onCollectForTenant = { tId ->
                                    navController.navigate(ReceivePaymentRoute(tId))
                                }
                            )
                        }
                        composable<TenantDetailRoute> { entry ->
                            val args = entry.toRoute<TenantDetailRoute>()
                            val vm: TenantsViewModel = viewModel(factory = factory)
                            TenantDetailScreen(
                                tenantId = args.tenantId,
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() },
                                onCollectPayment = { tId ->
                                    navController.navigate(ReceivePaymentRoute(tId))
                                },
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<LedgerRoute> {
                            val vm: LedgerViewModel = viewModel(factory = factory)
                            LedgerScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onOpenReports = { navController.navigate(ReportsRoute()) },
                                onOpenCollect = { navController.navigate(ReceivePaymentRoute()) },
                                onOpenExpenses = { navController.navigate(ExpensesRoute()) },
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<MoreRoute> {
                            MoreScreen(
                                onOpenBilling = { navController.navigate(MonthlyBillingRoute()) },
                                onOpenDeposits = { navController.navigate(SecurityDepositRoute) },
                                onOpenExpenses = { navController.navigate(ExpensesRoute()) },
                                onOpenReports = { navController.navigate(ReportsRoute()) },
                                onOpenReminders = { navController.navigate(RemindersRoute) },
                                onOpenBackup = { navController.navigate(BackupRestoreRoute) },
                                onOpenSettings = { navController.navigate(SettingsRoute) }
                            )
                        }
                        composable<ReceivePaymentRoute> { entry ->
                            val args = entry.toRoute<ReceivePaymentRoute>()
                            val vm: PaymentsViewModel = viewModel(factory = factory)
                            ReceivePaymentScreen(
                                preselectedTenantId = args.preselectedTenantId,
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() },
                                onInspectTransaction = inspectTransaction,
                                onOpenTenants = { navigateTopTab(TenantsRoute) }
                            )
                        }
                        composable<MonthlyBillingRoute> { entry ->
                            val args = entry.toRoute<MonthlyBillingRoute>()
                            val vm: BillingViewModel = viewModel(factory = factory)
                            MonthlyBillingScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                initialPropertyId = args.propertyId,
                                onBack = { navController.popBackStack() },
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<SecurityDepositRoute> {
                            val vm: DepositsViewModel = viewModel(factory = factory)
                            SecurityDepositScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() },
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<ExpensesRoute> { entry ->
                            val args = entry.toRoute<ExpensesRoute>()
                            val vm: ExpensesViewModel = viewModel(factory = factory)
                            ExpensesScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() },
                                preselectedPropertyId = args.preselectedPropertyId,
                                onInspectTransaction = inspectTransaction
                            )
                        }
                        composable<ReportsRoute> { entry ->
                            val args = entry.toRoute<ReportsRoute>()
                            val vm: ReportsViewModel = viewModel(factory = factory)
                            ReportsScreen(
                                viewModel = vm,
                                initialPropertyId = args.propertyId,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<RemindersRoute> {
                            val vm: RemindersViewModel = viewModel(factory = factory)
                            RemindersScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() },
                                onOpenReceivePayment = { navController.navigate(ReceivePaymentRoute()) },
                                onOpenBilling = { navController.navigate(MonthlyBillingRoute()) },
                                onOpenTenants = { navigateTopTab(TenantsRoute) }
                            )
                        }
                        composable<BackupRestoreRoute> {
                            val vm: BackupViewModel = viewModel(factory = factory)
                            BackupRestoreScreen(
                                viewModel = vm,
                                bengaliNumerals = settings.bengaliNumerals,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable<SettingsRoute> {
                            val vm: SettingsViewModel = viewModel(factory = factory)
                            SettingsScreen(
                                viewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    restoreBanner?.let { msg ->
                        Snackbar(
                            action = {
                                TextButton(onClick = { container.restoreBannerMessage.value = null }) {
                                    Text(stringResource(R.string.ok_label))
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("restore_success_banner")
                        ) {
                            Text(msg)
                        }
                    }
                }
            }
        }
    }

    activeVoucher?.let { voucher ->
        TransactionVoucherModal(
            voucher = voucher,
            exportEngine = container.exportEngine,
            isBengali = isBengali,
            bengaliNumerals = settings.bengaliNumerals,
            onDismiss = { activeVoucher = null }
        )
    }
}
