package com.example

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.qris.QrisManager
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.cashier.CashierUiState
import com.example.ui.cashier.CashierViewModel
import com.example.util.PeriodUtils
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CashierGroupedModeTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var qrisManager: QrisManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
        printerManager = BluetoothPrinterManager(context)
        qrisManager = QrisManager(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun awaitCashierState(
        viewModel: CashierViewModel,
        timeoutMs: Long = 5_000L,
        predicate: (CashierUiState) -> Boolean
    ): CashierUiState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val current = viewModel.uiState.value
            if (predicate(current)) return current
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        val finalState = viewModel.uiState.value
        assertTrue("Timed out waiting for CashierUiState: $finalState", predicate(finalState))
        return finalState
    }

    @Test
    fun `groups multiple unpaid months per customer with total fee and collector priority`(): Unit = runBlocking {
        val twoMonthsAgo = Calendar.getInstance().apply {
            add(Calendar.MONTH, -2)
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        val currentMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-01",
                name = "Budi Arrears",
                phone = "0811111111",
                address = "Jl. Merdeka 1",
                odpLocation = "ODP-A",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 10,
                status = "ACTIVE",
                createdAt = twoMonthsAgo
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-02",
                name = "Andi Current",
                phone = "0822222222",
                address = "Jl. Merdeka 2",
                odpLocation = "ODP-A",
                packageId = 1L,
                packageName = "30 Mbps",
                monthlyFee = 200_000L,
                dueDay = 5,
                status = "ACTIVE",
                createdAt = currentMonth
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-03",
                name = "Siti Isolir",
                phone = "0833333333",
                address = "Jl. Merdeka 3",
                odpLocation = "ODP-B",
                packageId = 1L,
                packageName = "15 Mbps",
                monthlyFee = 120_000L,
                dueDay = 20,
                status = "ISOLATED",
                createdAt = currentMonth
            )
        )

        val viewModel = CashierViewModel(repository, printerManager, qrisManager)
        val loaded = awaitCashierState(viewModel) { !it.isLoading && it.allBillCards.size == 5 }

        assertEquals(3, loaded.groupedCustomerBills.size)

        // Priority: ISOLATED first -> Past arrears next -> Current month only last
        assertEquals(
            listOf("Siti Isolir", "Budi Arrears", "Andi Current"),
            loaded.groupedCustomerBills.map { it.customer.name }
        )

        val budiGroup = loaded.groupedCustomerBills[1]
        assertEquals(3, budiGroup.bills.size)
        assertEquals(450_000L, budiGroup.totalFee)
        assertEquals(2, budiGroup.pastArrearsCount)
        assertEquals(1, budiGroup.currentMonthCount)
        assertEquals(
            PeriodUtils.formatMultiplePeriods(budiGroup.bills.map { it.periodMonth }),
            budiGroup.periodSummary
        )
    }

    @Test
    fun `grouped list respects filters and supports both oldest-month pay and pay-all checkout`(): Unit = runBlocking {
        val twoMonthsAgo = Calendar.getInstance().apply {
            add(Calendar.MONTH, -2)
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        val currentMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-10",
                name = "Rina Multi",
                phone = "0812345678",
                address = "Jl. Melati 10",
                odpLocation = "ODP-Timur",
                packageId = 1L,
                packageName = "25 Mbps",
                monthlyFee = 175_000L,
                dueDay = 12,
                status = "ACTIVE",
                createdAt = twoMonthsAgo
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-11",
                name = "Dedi Single",
                phone = "0812345679",
                address = "Jl. Melati 11",
                odpLocation = "ODP-Barat",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 15,
                status = "ACTIVE",
                createdAt = currentMonth
            )
        )

        val viewModel = CashierViewModel(repository, printerManager, qrisManager)
        awaitCashierState(viewModel) { !it.isLoading && it.allBillCards.size == 4 }

        viewModel.setDueFilter("ARREARS")
        val arrearsState = awaitCashierState(viewModel) { it.dueFilter == "ARREARS" }
        assertEquals(1, arrearsState.groupedCustomerBills.size)
        val rinaArrearsOnly = arrearsState.groupedCustomerBills.first()
        assertEquals("Rina Multi", rinaArrearsOnly.customer.name)
        assertEquals(2, rinaArrearsOnly.bills.size)
        assertEquals(350_000L, rinaArrearsOnly.totalFee)

        viewModel.resetAllFilters()
        val resetState = awaitCashierState(viewModel) {
            it.dueFilter == "ALL" && it.groupedCustomerBills.size == 2
        }

        val rinaFullGroup = resetState.groupedCustomerBills.first { it.customer.name == "Rina Multi" }
        assertEquals(3, rinaFullGroup.bills.size)

        // 1. Primary "Bayar" / Card click selects oldest month first (with all 3 available in modal)
        viewModel.openCheckoutModal(rinaFullGroup.oldestBill, selectAllCustomerBills = false)
        val oldestModalState = awaitCashierState(viewModel) { it.isCheckoutModalOpen }
        assertEquals("Rina Multi", oldestModalState.selectedCustomer?.name)
        assertEquals(1, oldestModalState.selectedBillCards.size)
        assertEquals(rinaFullGroup.oldestBill.periodMonth, oldestModalState.selectedBillCards.first().periodMonth)
        assertEquals(3, oldestModalState.availableCustomerBillCards.size)
        assertEquals(175_000L, viewModel.calculateTotal())

        viewModel.closeCheckoutModal()
        awaitCashierState(viewModel) { !it.isCheckoutModalOpen }

        // 2. "Bayar Sekaligus" banner selects all 3 unpaid months
        viewModel.openGroupedCheckoutModal(rinaFullGroup)
        val payAllModalState = awaitCashierState(viewModel) { it.isCheckoutModalOpen }
        assertEquals("Rina Multi", payAllModalState.selectedCustomer?.name)
        assertEquals(3, payAllModalState.selectedBillCards.size)
        assertEquals(3, payAllModalState.availableCustomerBillCards.size)
        assertEquals(525_000L, viewModel.calculateTotal())
    }
}
