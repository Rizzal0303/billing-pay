package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.settings.FinancialReportData
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.reports.PeriodFilterState
import com.example.ui.settings.reports.PeriodSelectorCard
import com.example.ui.settings.reports.ReportPeriodType
import com.example.ui.settings.tabs.ExpensesSettingsTab
import com.example.ui.settings.tabs.FinancialReportsTab
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ReportAndExpenseFilterUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
        printerManager = BluetoothPrinterManager(context)
        viewModelStore = ViewModelStore()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Thread.sleep(150)
        db.close()
    }

    @Test
    fun `period selector dropdown switches period type cleanly`() {
        var selectedType = ReportPeriodType.MONTHLY
        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.width(400.dp)) {
                    PeriodSelectorCard(
                        filter = PeriodFilterState(selectedType, 0),
                        onSelectType = { selectedType = it },
                        onPrev = {},
                        onNext = {},
                        onResetToCurrent = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("report_period_dropdown").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("report_period_weekly").assertIsDisplayed().performClick()
        assertEquals(ReportPeriodType.WEEKLY, selectedType)
    }

    @Test
    fun `financial reports sticky filter dropdown filters and resets transactions`() {
        val now = System.currentTimeMillis()
        val viewModel = SettingsViewModel(repository, printerManager)
        val trxList = listOf(
            TransactionEntity(
                id = 1L,
                invoiceNumber = "INV-101",
                customerId = 1L,
                customerName = "Andi Wijaya",
                customerCode = "NET-101",
                packageName = "Home 20 Mbps",
                monthlyFee = 200_000L,
                totalAmount = 200_000L,
                periodMonth = "Desember 2026",
                paymentMethod = "TUNAI",
                paidAt = now
            ),
            TransactionEntity(
                id = 2L,
                invoiceNumber = "INV-102",
                customerId = 2L,
                customerName = "Siti Aminah",
                customerCode = "NET-102",
                packageName = "Home 30 Mbps",
                monthlyFee = 250_000L,
                totalAmount = 250_000L,
                periodMonth = "Desember 2026",
                paymentMethod = "QRIS",
                paidAt = now
            )
        )
        val state = SettingsUiState(
            reportData = FinancialReportData(
                totalRevenue = 450_000L,
                transactionCount = trxList.size,
                cashTotal = 200_000L,
                qrisTotal = 250_000L,
                transactions = trxList
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                    FinancialReportsTab(
                        viewModel = viewModel,
                        uiState = state,
                        onPreviewReceipt = {}
                    )
                }
            }
        }

        composeTestRule.onNode(hasScrollToKeyAction())
            .performScrollToKey("report_trx_filter_sticky_phone")
        composeTestRule.onNodeWithTag("report_method_dropdown")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("report_method_filter_QRIS")
            .assertIsDisplayed()
            .performClick()

        composeTestRule.onNodeWithTag("report_filter_result_count").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_report_filter_reset")
            .assertIsDisplayed()
            .performClick()

        composeTestRule.onNodeWithTag("btn_open_search_report").assertIsDisplayed()
    }

    @Test
    fun `expenses tab collapses category distribution on phone and keeps search in sticky bar`() {
        val now = System.currentTimeMillis()
        val viewModel = SettingsViewModel(repository, printerManager)
        val categories = listOf(
            ExpenseCategoryEntity(id = 1L, name = "Bandwidth", iconKey = "BANDWIDTH", colorHex = "#0EA5E9", isDefault = true),
            ExpenseCategoryEntity(id = 2L, name = "Listrik", iconKey = "POWER", colorHex = "#F59E0B", isDefault = true)
        )
        val expenses = listOf(
            ExpenseEntity(
                id = 1L,
                title = "Upstream Metro",
                categoryId = 1L,
                categoryName = "Bandwidth",
                categoryColorHex = "#0EA5E9",
                amount = 600_000L,
                paymentMethod = "TRANSFER",
                expenseDate = now,
                createdAt = now,
                updatedAt = now
            ),
            ExpenseEntity(
                id = 2L,
                title = "PLN Server",
                categoryId = 2L,
                categoryName = "Listrik",
                categoryColorHex = "#F59E0B",
                amount = 400_000L,
                paymentMethod = "TUNAI",
                expenseDate = now,
                createdAt = now,
                updatedAt = now
            )
        )
        val state = SettingsUiState(
            expenseCategories = categories,
            expenses = expenses,
            expensePeriodFilter = PeriodFilterState(ReportPeriodType.MONTHLY, 0)
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.width(412.dp).height(900.dp)) {
                    ExpensesSettingsTab(
                        viewModel = viewModel,
                        uiState = state,
                        currentStaffName = "Admin",
                        onShowFeedback = {}
                    )
                }
            }
        }

        // Accordion starts collapsed on phone; detailed breakdown line should not exist yet
        composeTestRule.onNodeWithTag("btn_toggle_expense_distribution")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Bandwidth (1)").fetchSemanticsNodes().isEmpty())

        // Expand accordion -> detailed row appears
        composeTestRule.onNodeWithTag("btn_toggle_expense_distribution").performClick()
        composeTestRule.onNodeWithText("Bandwidth (1)").assertIsDisplayed()

        // Inline sticky filter bar exposes both dropdowns and search icon button
        composeTestRule.onNode(hasScrollToKeyAction())
            .performScrollToKey("expense_filter_sticky_phone")
        composeTestRule.onNodeWithTag("expense_sticky_filter_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expense_category_filter_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expense_method_filter_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_expense_search").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("expense_search_input").assertIsDisplayed()
    }
}
