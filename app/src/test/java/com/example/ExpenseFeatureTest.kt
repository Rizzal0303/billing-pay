package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.reports.PeriodFilterState
import com.example.ui.settings.reports.ReportCalculator
import com.example.ui.settings.reports.ReportExportHelper
import com.example.ui.settings.reports.ReportPeriodType
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpenseFeatureTest {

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
    fun `report calculator computes net profit and margin percent accurately`() {
        val now = System.currentTimeMillis()
        val transactions = listOf(
            TransactionEntity(
                id = 1L,
                invoiceNumber = "INV-1",
                customerId = 1L,
                customerName = "Budi",
                customerCode = "NET-001",
                packageName = "Home 20 Mbps",
                monthlyFee = 200_000L,
                totalAmount = 200_000L,
                periodMonth = "Desember 2026",
                paymentMethod = "TUNAI",
                paidAt = now
            )
        )
        val expenses = listOf(
            ExpenseEntity(
                id = 10L,
                title = "Bayar Upstream",
                categoryId = 1L,
                categoryName = "Bandwidth / Upstream",
                categoryColorHex = "#0EA5E9",
                amount = 50_000L,
                paymentMethod = "TRANSFER",
                expenseDate = now,
                createdAt = now,
                updatedAt = now
            )
        )

        val report = ReportCalculator.calculate(
            allTransactions = transactions,
            unpaidBills = emptyList(),
            filter = PeriodFilterState(ReportPeriodType.MONTHLY, 0),
            nowMillis = now,
            allExpenses = expenses
        )

        assertEquals(200_000L, report.totalRevenue)
        assertEquals(50_000L, report.totalExpenses)
        assertEquals(1, report.expenseCount)
        assertEquals(150_000L, report.netProfit)
        assertEquals(75, report.profitMarginPercent)

        val waText = ReportExportHelper.generateWhatsAppText(
            businessName = "Netplus",
            periodTitle = "Desember 2026",
            periodType = ReportPeriodType.MONTHLY,
            reportData = report
        )
        assertTrue(waText.contains("TOTAL PENGELUARAN"))
        assertTrue(waText.contains("LABA BERSIH"))
        assertTrue(waText.contains("Margin 75%"))
    }

    @Test
    fun `repository seeds default ISP categories and protects defaults from deletion`() = runBlocking {
        repository.ensureDefaultExpenseCategoriesExist()
        val defaults = repository.getAllExpenseCategoriesSync()
        assertEquals(7, defaults.size)
        assertTrue(defaults.all { it.isDefault })

        val defaultCat = defaults.first()
        var threwForDefault = false
        try {
            repository.deleteExpenseCategory(defaultCat)
        } catch (_: IllegalArgumentException) {
            threwForDefault = true
        }
        assertTrue("Default ISP category must not be deletable", threwForDefault)

        val customId = repository.insertExpenseCategory(
            ExpenseCategoryEntity(
                name = "Servis Genset",
                iconKey = "EQUIPMENT",
                colorHex = "#F97316",
                isDefault = false
            )
        )
        val afterAdd = repository.getAllExpenseCategoriesSync()
        assertEquals(8, afterAdd.size)

        val customCat = afterAdd.first { it.id == customId }
        repository.deleteExpenseCategory(customCat)
        assertEquals(7, repository.getAllExpenseCategoriesSync().size)
    }

    @Test
    fun `repository supports expense insert update and delete`() = runBlocking {
        repository.ensureDefaultExpenseCategoriesExist()
        val now = System.currentTimeMillis()
        val id = repository.insertExpense(
            ExpenseEntity(
                title = "Listrik POP",
                categoryId = 2L,
                categoryName = "Listrik & Utilitas",
                categoryColorHex = "#F59E0B",
                amount = 175_000L,
                paymentMethod = "TUNAI",
                expenseDate = now
            )
        )
        assertTrue(id > 0L)
        val inserted = repository.getAllExpensesSync().first()
        assertEquals("Listrik POP", inserted.title)
        assertEquals(175_000L, inserted.amount)

        repository.updateExpense(inserted.copy(amount = 200_000L, notes = "KWH Meter Utama"))
        val updated = repository.getAllExpensesSync().first()
        assertEquals(200_000L, updated.amount)
        assertEquals("KWH Meter Utama", updated.notes)

        repository.deleteExpense(updated)
        assertTrue(repository.getAllExpensesSync().isEmpty())
    }

    @Test
    fun `settings screen shows Catatan Pengeluaran menu only for admin`() {
        val vmAdmin = SettingsViewModel(repository, printerManager)
        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(viewModel = vmAdmin, isAdmin = true)
            }
        }
        composeTestRule.onNodeWithTag("settings_menu_expenses")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `settings screen hides Catatan Pengeluaran menu for non admin`() {
        val vmStaff = SettingsViewModel(repository, printerManager)
        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(viewModel = vmStaff, isAdmin = false)
            }
        }
        val exists = runCatching {
            composeTestRule.onNodeWithTag("settings_menu_expenses").assertIsDisplayed()
        }.isSuccess
        assertFalse("Non-admin must not see Catatan Pengeluaran menu", exists)
    }
}
