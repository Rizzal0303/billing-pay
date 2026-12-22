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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class CashierCheckoutStateResetTest {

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

    private fun awaitUiState(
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
        assertTrue("Timed out waiting for expected CashierUiState: $finalState", predicate(finalState))
        return finalState
    }

    @Test
    fun `paying with transfer and notes resets defaults for next customer`(): Unit = runBlocking {
        val now = Calendar.getInstance().timeInMillis
        val custAId = repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-101",
                name = "Pelanggan Transfer",
                phone = "081111111111",
                address = "Jl. Satu",
                packageId = 1L,
                packageName = "Paket 20 Mbps",
                monthlyFee = 150_000L,
                createdAt = now
            )
        )
        val custBId = repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-102",
                name = "Pelanggan Berikutnya",
                phone = "082222222222",
                address = "Jl. Dua",
                packageId = 1L,
                packageName = "Paket 20 Mbps",
                monthlyFee = 150_000L,
                createdAt = now
            )
        )

        val viewModel = CashierViewModel(repository, printerManager, qrisManager)
        val initial = awaitUiState(viewModel) { !it.isLoading && it.allBillCards.size >= 2 }

        val cardA = initial.allBillCards.first { it.customer.id == custAId }
        val cardB = initial.allBillCards.first { it.customer.id == custBId }

        viewModel.openCheckoutModal(cardA)
        val openedA = awaitUiState(viewModel) { it.isCheckoutModalOpen && it.selectedCustomer?.id == custAId }
        val sessionA = openedA.checkoutSessionId

        viewModel.setPaymentMethod("TRANSFER")
        viewModel.setNotes("Transfer BCA a.n. Pelanggan A")
        viewModel.setAdminFee(2_500L)
        viewModel.confirmAndPrintTransaction()

        val confirmedA = awaitUiState(viewModel) { it.isConfirmed }
        assertEquals("TRANSFER", confirmedA.lastCompletedReceipt?.paymentMethod)

        val savedTrxA = repository.getTransactionsByCustomerSync(custAId)
        assertEquals(1, savedTrxA.size)
        assertEquals("TRANSFER", savedTrxA.first().paymentMethod)
        assertEquals("Transfer BCA a.n. Pelanggan A", savedTrxA.first().notes)

        // Simulate LaunchedEffect closing modal while keeping receipt preview available
        viewModel.closeCheckoutModal()
        val closedState = viewModel.uiState.value
        assertFalse(closedState.isCheckoutModalOpen)
        assertEquals("TUNAI", closedState.paymentMethod)
        assertEquals("", closedState.notes)
        assertEquals(0L, closedState.adminFee)
        assertEquals(0L, closedState.discount)
        assertNotNull(closedState.lastCompletedReceipt)

        // Open next customer checkout -> must default cleanly to TUNAI and empty notes
        viewModel.openCheckoutModal(cardB)
        val openedB = awaitUiState(viewModel) { it.isCheckoutModalOpen && it.selectedCustomer?.id == custBId }
        assertEquals("TUNAI", openedB.paymentMethod)
        assertEquals("", openedB.notes)
        assertEquals(0L, openedB.adminFee)
        assertEquals(0L, openedB.discount)
        assertFalse(openedB.showQrisModal)
        assertNull(openedB.qrisDynamicResult)
        assertTrue(openedB.checkoutSessionId > sessionA)
    }

    @Test
    fun `canceling checkout after selecting QRIS and entering notes resets all fields`(): Unit = runBlocking {
        val now = Calendar.getInstance().timeInMillis
        val custAId = repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-201",
                name = "Pelanggan QRIS Batal",
                phone = "083333333333",
                address = "Jl. Tiga",
                packageId = 1L,
                packageName = "Paket 30 Mbps",
                monthlyFee = 200_000L,
                createdAt = now
            )
        )

        val viewModel = CashierViewModel(repository, printerManager, qrisManager)
        val initial = awaitUiState(viewModel) { !it.isLoading && it.allBillCards.isNotEmpty() }
        val cardA = initial.allBillCards.first { it.customer.id == custAId }

        viewModel.openCheckoutModal(cardA)
        val firstOpen = awaitUiState(viewModel) { it.isCheckoutModalOpen }
        val firstSessionId = firstOpen.checkoutSessionId

        viewModel.setPaymentMethod("QRIS")
        val qrisShown = awaitUiState(viewModel) { it.showQrisModal && it.qrisDynamicResult != null }
        assertEquals("QRIS", qrisShown.paymentMethod)

        viewModel.closeQrisPaymentDialog()
        viewModel.setNotes("Scan QRIS pending")
        viewModel.setDiscount(10_000L)

        // Close checkout without paying (cancel)
        viewModel.closeCheckoutModal()
        val afterCancel = viewModel.uiState.value
        assertFalse(afterCancel.isCheckoutModalOpen)
        assertEquals("TUNAI", afterCancel.paymentMethod)
        assertEquals("", afterCancel.notes)
        assertEquals(0L, afterCancel.discount)
        assertEquals(0L, afterCancel.adminFee)
        assertFalse(afterCancel.showQrisModal)
        assertNull(afterCancel.qrisDynamicResult)

        // Reopen the very same customer bill -> must start completely clean
        viewModel.openCheckoutModal(cardA)
        val reopened = awaitUiState(viewModel) {
            it.isCheckoutModalOpen && it.checkoutSessionId > firstSessionId
        }
        assertEquals("TUNAI", reopened.paymentMethod)
        assertEquals("", reopened.notes)
        assertEquals(0L, reopened.discount)
        assertEquals(0L, reopened.adminFee)
        assertFalse(reopened.showQrisModal)
        assertNull(reopened.qrisDynamicResult)
    }
}
