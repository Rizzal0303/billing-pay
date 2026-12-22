package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AppThemeStyle
import com.example.data.local.AppDatabase
import com.example.data.local.entity.TransactionEntity
import com.example.data.qris.QrisConfig
import com.example.data.qris.QrisManager
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.printer.EscPosHelper
import com.example.ui.customers.CustomerListScreen
import com.example.ui.customers.CustomerViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.history.HistoryScreen
import com.example.ui.history.HistoryViewModel
import com.example.ui.settings.FinancialReportData
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.reports.HeroFinancialCard
import com.example.ui.settings.reports.ReportPeriodType
import com.example.ui.settings.tabs.PackagesSettingsTab
import com.example.ui.settings.tabs.QrisSettingsTab
import com.example.ui.settings.tabs.StaffSettingsTab
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiUxEnhancementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var qrisManager: QrisManager
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
        printerManager = BluetoothPrinterManager(context)
        qrisManager = QrisManager(context)
        viewModelStore = ViewModelStore()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Thread.sleep(200)
        db.close()
    }

    private fun sampleTransaction(
        id: Long,
        invoiceNumber: String,
        customerName: String,
        amount: Long,
        paymentMethod: String,
        paidAt: Long
    ) = TransactionEntity(
        id = id,
        invoiceNumber = invoiceNumber,
        customerId = id,
        customerName = customerName,
        customerCode = "NET-00$id",
        packageName = "Home 20 Mbps",
        monthlyFee = amount,
        totalAmount = amount,
        periodMonth = "Oktober 2026",
        paymentMethod = paymentMethod,
        paidAt = paidAt
    )

    @Test
    fun `history viewmodel date filters and resetFilters filter transactions accurately`() {
        val now = System.currentTimeMillis()
        val threeDaysAgo = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -3)
        }.timeInMillis
        val tenDaysAgo = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -10)
        }.timeInMillis
        val startOfMonthPlusOneHour = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fortyDaysAgo = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -40)
        }.timeInMillis

        runBlocking {
            db.transactionDao().insertTransaction(
                sampleTransaction(1L, "INV-001", "Budi Hari Ini", 150000L, "TUNAI", now)
            )
            db.transactionDao().insertTransaction(
                sampleTransaction(2L, "INV-002", "Ani Tiga Hari", 200000L, "TRANSFER", threeDaysAgo)
            )
            db.transactionDao().insertTransaction(
                sampleTransaction(3L, "INV-003", "Cici Sepuluh Hari", 250000L, "QRIS", tenDaysAgo)
            )
            db.transactionDao().insertTransaction(
                sampleTransaction(4L, "INV-004", "Dedi Awal Bulan", 175000L, "TUNAI", startOfMonthPlusOneHour)
            )
            db.transactionDao().insertTransaction(
                sampleTransaction(5L, "INV-005", "Eka Bulan Lalu", 300000L, "TUNAI", fortyDaysAgo)
            )
        }

        val historyViewModel = HistoryViewModel(repository, printerManager)
        viewModelStore.put("history_vm_unit", historyViewModel)
        val deadline = System.currentTimeMillis() + 5_000L
        while (
            (historyViewModel.uiState.value.isLoading ||
                historyViewModel.uiState.value.filteredTransactions.size < 5) &&
            System.currentTimeMillis() < deadline
        ) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }

        assertEquals(5, historyViewModel.uiState.value.filteredTransactions.size)

        historyViewModel.onDateFilterSelected("TODAY")
        assertEquals("TODAY", historyViewModel.uiState.value.dateFilter)
        assertTrue(historyViewModel.uiState.value.filteredTransactions.any { it.invoiceNumber == "INV-001" })
        assertTrue(historyViewModel.uiState.value.filteredTransactions.none { it.invoiceNumber == "INV-002" })
        assertTrue(historyViewModel.uiState.value.filteredTransactions.none { it.invoiceNumber == "INV-005" })

        historyViewModel.onDateFilterSelected("WEEK")
        assertTrue(historyViewModel.uiState.value.filteredTransactions.any { it.invoiceNumber == "INV-001" })
        assertTrue(historyViewModel.uiState.value.filteredTransactions.any { it.invoiceNumber == "INV-002" })
        assertTrue(historyViewModel.uiState.value.filteredTransactions.none { it.invoiceNumber == "INV-003" })

        historyViewModel.onDateFilterSelected("MONTH")
        assertTrue(historyViewModel.uiState.value.filteredTransactions.any { it.invoiceNumber == "INV-004" })
        assertTrue(historyViewModel.uiState.value.filteredTransactions.none { it.invoiceNumber == "INV-005" })

        historyViewModel.onMethodFilterSelected("QRIS")
        historyViewModel.onDateFilterSelected("TODAY")
        assertEquals(0, historyViewModel.uiState.value.filteredTransactions.size)

        historyViewModel.resetFilters()
        assertEquals("ALL", historyViewModel.uiState.value.dateFilter)
        assertEquals("ALL", historyViewModel.uiState.value.methodFilter)
        assertEquals("", historyViewModel.uiState.value.searchQuery)
        assertEquals(5, historyViewModel.uiState.value.filteredTransactions.size)
    }

    @Test
    fun `history screen masks total by default, toggles eye, and resets empty filters`() {
        val now = System.currentTimeMillis()
        runBlocking {
            db.transactionDao().insertTransaction(
                sampleTransaction(11L, "INV-101", "Siti Rahma", 150000L, "TUNAI", now)
            )
        }

        val historyViewModel = HistoryViewModel(repository, printerManager)
        viewModelStore.put("history_vm_ui", historyViewModel)

        composeTestRule.setContent {
            MyApplicationTheme {
                HistoryScreen(
                    viewModel = historyViewModel,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            !historyViewModel.uiState.value.isLoading && historyViewModel.uiState.value.filteredTransactions.size == 1
        }
        composeTestRule.waitForIdle()

        // Top bar total is masked by default
        composeTestRule.onNodeWithTag("history_toggle_total_eye").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rp ••••••••").assertIsDisplayed()

        // Tap eye toggle to reveal actual sum
        composeTestRule.onNodeWithTag("history_toggle_total_eye").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasTestTag("history_toggle_total_eye") and hasText(EscPosHelper.formatRupiah(150000L))
        ).assertIsDisplayed()

        // Active filter summary & reset button are hidden by default
        composeTestRule.onNodeWithTag("history_method_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_date_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_filter_result_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_history_filter_reset").assertDoesNotExist()

        // Open method dropdown and filter to non-matching payment method -> shows summary & reset CTAs
        composeTestRule.onNodeWithTag("history_method_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_method_filter_QRIS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_filter_result_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_history_filter_reset").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_history_empty_reset_filter").assertIsDisplayed()

        // Tap reset filter CTA restores transaction list & trend card and hides summary row
        composeTestRule.onNodeWithTag("btn_history_empty_reset_filter").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_history_empty_reset_filter").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_filter_result_count").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_history_filter_reset").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_trend_card").assertIsDisplayed()
        composeTestRule.onNode(
            hasTestTag("history_toggle_total_eye") and hasText(EscPosHelper.formatRupiah(150000L))
        ).assertIsDisplayed()
    }

    @Test
    fun `financial hero card masks revenue by default and reveals when eye toggled`() {
        val revenue = 450000L
        composeTestRule.setContent {
            MyApplicationTheme {
                HeroFinancialCard(
                    report = FinancialReportData(
                        totalRevenue = revenue,
                        transactionCount = 3,
                        cashTotal = 300000L,
                        transferTotal = 150000L
                    ),
                    periodType = ReportPeriodType.MONTHLY,
                    onJumpToToday = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("report_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_hero_total_revenue_text").assertTextEquals("Rp •••••••••")
        composeTestRule.onNodeWithTag("report_toggle_revenue_eye").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("report_hero_total_revenue_text")
            .assertTextEquals(EscPosHelper.formatRupiah(revenue))
    }

    @Test
    fun `settings packages, staff, and qris tabs render hero cards, empty CTAs, and segmented tabs`() {
        val settingsViewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
        viewModelStore.put("settings_vm_ui", settingsViewModel)
        Thread.sleep(200)

        composeTestRule.setContent {
            MyApplicationTheme {
                PackagesSettingsTab(
                    viewModel = settingsViewModel,
                    uiState = settingsViewModel.uiState.value,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("packages_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_add_package_empty").assertIsDisplayed()
    }

    @Test
    fun `staff tab displays hero card and empty add CTA`() {
        val settingsViewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
        viewModelStore.put("settings_vm_staff", settingsViewModel)

        composeTestRule.setContent {
            MyApplicationTheme {
                StaffSettingsTab(
                    viewModel = settingsViewModel,
                    uiState = settingsViewModel.uiState.value,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("staff_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_add_staff_empty").assertIsDisplayed()
    }

    @Test
    fun `qris tab switches between QRIS Merchant and Template WA segments`() {
        val settingsViewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
        viewModelStore.put("settings_vm_qris", settingsViewModel)

        composeTestRule.setContent {
            MyApplicationTheme {
                QrisSettingsTab(
                    viewModel = settingsViewModel,
                    qrisConfig = QrisConfig(),
                    onShowFeedback = {},
                    uiState = settingsViewModel.uiState.value
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_segment_qris_merchant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_segment_wa_template").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("segment_wa_due_template").assertIsDisplayed()
    }

    @Test
    fun `dashboard omits quick action buttons and keeps KPI, reports pill, and customer access`() {
        val dashboardViewModel = DashboardViewModel(repository)
        viewModelStore.put("dashboard_vm_ui", dashboardViewModel)
        Thread.sleep(200)

        var customersClicked = false
        var reportsClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = AppThemeStyle.EDITORIAL_EMERALD) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onNavigateToCashier = {},
                    onNavigateToCustomers = { customersClicked = true },
                    onNavigateToPrinterSettings = {},
                    onNavigateToMysqlSettings = {},
                    onNavigateToReports = { reportsClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_action_cashier").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_customers").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_printer").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_reports").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_settlement").assertDoesNotExist()
        composeTestRule.onNodeWithTag("quick_action_backup").assertDoesNotExist()

        composeTestRule.onNodeWithTag("stat_active_customers").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("stat_unpaid_customers").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_hero_reports_pill").assertIsDisplayed().performClick()

        assertTrue(customersClicked)
        assertTrue(reportsClicked)
    }

    @Test
    fun `settings does not expose duplicate settlement menu item`() {
        val settingsViewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
        viewModelStore.put("settings_vm_settlement", settingsViewModel)
        Thread.sleep(150)

        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = AppThemeStyle.CARBON_VERMILION) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    isAdmin = false
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(
            composeTestRule.onAllNodesWithTag("settings_menu_settlement")
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }

    @Test
    fun `settings opens Data Pelanggan as internal submenu and returns to hub`() {
        val settingsViewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
        val customerViewModel = CustomerViewModel(repository, isTechnicianMode = false)
        viewModelStore.put("settings_vm_customers_sub", settingsViewModel)
        viewModelStore.put("customers_vm_sub", customerViewModel)
        Thread.sleep(150)

        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = AppThemeStyle.EDITORIAL_EMERALD) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    isAdmin = true,
                    customerViewModel = customerViewModel
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("settings_menu_customers"))
        composeTestRule.onNodeWithTag("settings_menu_customers")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(8, settingsViewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("btn_customer_back")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(-1, settingsViewModel.uiState.value.currentTab)
    }

    @Test
    fun `dashboard shows expenses shortcut pill only for admin`() {
        val dashboardViewModel = DashboardViewModel(repository)
        viewModelStore.put("dashboard_vm_expenses_pill", dashboardViewModel)
        Thread.sleep(150)

        val adminStaff = com.example.data.local.entity.StaffEntity(
            id = 1L,
            name = "Owner",
            username = "admin",
            pin = "1234",
            role = "ADMIN"
        )
        var reportsClicked = false
        var expensesClicked = false
        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = AppThemeStyle.EDITORIAL_EMERALD) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    currentStaff = adminStaff,
                    onNavigateToCashier = {},
                    onNavigateToCustomers = {},
                    onNavigateToPrinterSettings = {},
                    onNavigateToReports = { reportsClicked = true },
                    onNavigateToExpenses = { expensesClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tapping the outer card background must NOT navigate to Reports
        composeTestRule.onNodeWithTag("dashboard_revenue_banner").performClick()
        assertTrue("Card tap should not navigate to Reports", !reportsClicked)

        // Tapping explicit buttons MUST navigate
        composeTestRule.onNodeWithTag("dashboard_hero_reports_pill").assertIsDisplayed().performClick()
        assertTrue(reportsClicked)
        composeTestRule.onNodeWithTag("dashboard_hero_expenses_pill")
            .assertIsDisplayed()
            .performClick()
        assertTrue(expensesClicked)
    }

    @Test
    fun `dashboard hides expenses shortcut pill for non admin staff`() {
        val dashboardViewModel = DashboardViewModel(repository)
        viewModelStore.put("dashboard_vm_expenses_pill_staff", dashboardViewModel)
        Thread.sleep(150)

        val staffUser = com.example.data.local.entity.StaffEntity(
            id = 2L,
            name = "Kasir",
            username = "kasir",
            pin = "1234",
            role = "KASIR"
        )
        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = AppThemeStyle.EDITORIAL_EMERALD) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    currentStaff = staffUser,
                    onNavigateToCashier = {},
                    onNavigateToCustomers = {},
                    onNavigateToPrinterSettings = {},
                    onNavigateToReports = {},
                    onNavigateToExpenses = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_hero_reports_pill").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithTag("dashboard_hero_expenses_pill")
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }

    @Test
    fun `dashboard renders cleanly across all five theme styles`() {
        val dashboardViewModel = DashboardViewModel(repository)
        viewModelStore.put("dashboard_vm_themes", dashboardViewModel)
        Thread.sleep(200)

        val activeThemeState = androidx.compose.runtime.mutableStateOf(AppThemeStyle.EDITORIAL_EMERALD)
        composeTestRule.setContent {
            MyApplicationTheme(themeStyle = activeThemeState.value) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onNavigateToCashier = {},
                    onNavigateToCustomers = {},
                    onNavigateToPrinterSettings = {},
                    onNavigateToReports = {}
                )
            }
        }

        AppThemeStyle.entries.forEach { style ->
            activeThemeState.value = style
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("dashboard_revenue_banner").assertIsDisplayed()
            composeTestRule.onNodeWithTag("stat_active_customers").assertIsDisplayed()
            composeTestRule.onNodeWithTag("stat_unpaid_customers").assertIsDisplayed()
        }
    }

    @Test
    fun `customer list screen shows count filter pills and empty add CTA`() {
        val customerViewModel = CustomerViewModel(repository)
        viewModelStore.put("customer_vm_ui", customerViewModel)
        Thread.sleep(250)

        composeTestRule.setContent {
            MyApplicationTheme {
                CustomerListScreen(
                    viewModel = customerViewModel,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("customer_filter_pill_ALL").assertIsDisplayed()
        composeTestRule.onNodeWithText("Semua (0)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_customer_empty_add").assertIsDisplayed()
    }
}
