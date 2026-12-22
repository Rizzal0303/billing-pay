package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.cashier.CashierViewModel
import com.example.util.PeriodUtils
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiMonthCheckoutTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
        printerManager = BluetoothPrinterManager(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun awaitUiState(
        viewModel: CashierViewModel,
        timeoutMs: Long = 5_000L,
        predicate: (com.example.ui.cashier.CashierUiState) -> Boolean
    ): com.example.ui.cashier.CashierUiState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val current = viewModel.uiState.value
            if (predicate(current)) return current
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        val finalState = viewModel.uiState.value
        assertTrue("Timed out waiting for expected CashierUiState: $finalState", predicate(finalState))
        return finalState
    }

    @Test
    fun `combined multi-month checkout selects multiple periods, prevents double fees, and emits combined receipt`() = runBlocking {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, -2)
            set(Calendar.DAY_OF_MONTH, 5)
        }
        val customerId = repository.insertCustomer(
            CustomerEntity(
                customerCode = "WIFI-901",
                name = "Budi Multi Bulan",
                phone = "081299988877",
                address = "Jl. Kenanga No. 9",
                odpLocation = "ODP-09",
                packageId = 1L,
                packageName = "Paket Family 20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 10,
                status = "ISOLATED",
                createdAt = cal.timeInMillis
            )
        )

        val viewModel = CashierViewModel(repository, printerManager)

        // Wait for CashierViewModel to compute unpaid bill cards (month -2, -1, 0 = 3 bills)
        val initialState = awaitUiState(viewModel) { !it.isLoading && it.allBillCards.size >= 3 }
        val customerCards = initialState.allBillCards.filter { it.customer.id == customerId }
        assertEquals(3, customerCards.size)

        // Open checkout with selectAllCustomerBills = true
        viewModel.openCheckoutModal(customerCards.first(), selectAllCustomerBills = true)
        val openedState = awaitUiState(viewModel) { it.isCheckoutModalOpen }
        assertEquals(3, openedState.selectedBillCards.size)
        assertEquals(3, openedState.availableCustomerBillCards.size)
        assertEquals(450_000L, viewModel.calculateSubtotalFee())

        // Uncheck 1 period -> 2 periods remain
        viewModel.toggleCheckoutBillCard(openedState.selectedBillCards.last())
        val twoMonthsState = viewModel.uiState.value
        assertEquals(2, twoMonthsState.selectedBillCards.size)
        assertEquals(300_000L, viewModel.calculateSubtotalFee())
        assertEquals(
            PeriodUtils.formatMultiplePeriods(twoMonthsState.selectedBillCards.map { it.periodMonth }),
            twoMonthsState.selectedPeriodMonth
        )

        // Apply admin fee & discount
        viewModel.setAdminFee(5_000L)
        viewModel.setDiscount(10_000L)
        assertEquals(295_000L, viewModel.calculateTotal())

        // Confirm payment
        viewModel.confirmAndPrintTransaction()
        val confirmedState = awaitUiState(viewModel) { it.isConfirmed }

        val receipt = confirmedState.lastCompletedReceipt
        assertNotNull(receipt)
        assertEquals(300_000L, receipt!!.monthlyFee)
        assertEquals(5_000L, receipt.adminFee)
        assertEquals(10_000L, receipt.discount)
        assertEquals(295_000L, receipt.totalAmount)
        assertTrue(confirmedState.autoRestoredFromIsolated)
        assertEquals("081299988877", confirmedState.lastCompletedCustomerPhone)

        // Verify saved transactions sum to exact grandTotal (295_000) without double-counting adminFee or discount
        val savedTransactions = repository.getTransactionsByCustomerSync(customerId)
        assertEquals(2, savedTransactions.size)
        assertEquals(295_000L, savedTransactions.sumOf { it.totalAmount })
        assertEquals(5_000L, savedTransactions.sumOf { it.adminFee })
        assertEquals(10_000L, savedTransactions.sumOf { it.discount })

        // Customer status should be auto-restored to ACTIVE
        val updatedCustomer = repository.getCustomerById(customerId)
        assertEquals("ACTIVE", updatedCustomer?.status)

        // Only 1 unpaid month should remain in Cashier
        val afterState = awaitUiState(viewModel) { state ->
            state.allBillCards.count { it.customer.id == customerId } == 1
        }
        assertEquals(1, afterState.allBillCards.count { it.customer.id == customerId })
    }
}
