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
import com.example.ui.components.AreaDueFilterHelper
import com.example.ui.components.ODP_FILTER_NONE_KEY
import com.example.ui.customers.CustomerUiState
import com.example.ui.customers.CustomerViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class AreaDueFilterTest {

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

    private fun awaitCustomerState(
        viewModel: CustomerViewModel,
        timeoutMs: Long = 5_000L,
        predicate: (CustomerUiState) -> Boolean
    ): CustomerUiState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val current = viewModel.uiState.value
            if (predicate(current)) return current
            Thread.sleep(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
        val finalState = viewModel.uiState.value
        assertTrue("Timed out waiting for CustomerUiState: $finalState", predicate(finalState))
        return finalState
    }

    @Test
    fun `helper builds sorted odp options and resolves labels`() {
        val options = AreaDueFilterHelper.buildOdpOptions(
            listOf("ODP-Timur", "odp-timur", "ODP-Barat", "  ", "")
        )
        assertEquals(3, options.size)
        assertEquals("odp-barat", options[0].key)
        assertEquals(1, options[0].count)
        assertEquals("odp-timur", options[1].key)
        assertEquals(2, options[1].count)
        assertEquals(ODP_FILTER_NONE_KEY, options[2].key)
        assertEquals("Tanpa ODP", options[2].label)
        assertEquals(2, options[2].count)

        assertEquals("ODP-Timur", AreaDueFilterHelper.resolveOdpLabel("odp-timur", options))
        assertEquals("Tanpa ODP", AreaDueFilterHelper.resolveOdpLabel(ODP_FILTER_NONE_KEY, options))
        assertNull(AreaDueFilterHelper.resolveOdpLabel(null, options))
    }

    @Test
    fun `cashier viewmodel filters bills by odp, status, and search together`(): Unit = runBlocking {
        val now = Calendar.getInstance().timeInMillis
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-01",
                name = "Budi Timur",
                phone = "0811111111",
                address = "Jl. Timur 1",
                odpLocation = "ODP-Timur",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 5,
                status = "ACTIVE",
                createdAt = now
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-02",
                name = "Siti Timur Isolir",
                phone = "0822222222",
                address = "Jl. Timur 2",
                odpLocation = "odp-timur",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 15,
                status = "ISOLATED",
                createdAt = now
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-03",
                name = "Andi Barat",
                phone = "0833333333",
                address = "Jl. Barat 3",
                odpLocation = "ODP-Barat",
                packageId = 1L,
                packageName = "30 Mbps",
                monthlyFee = 200_000L,
                dueDay = 8,
                status = "ACTIVE",
                createdAt = now
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-04",
                name = "Dewi Tanpa ODP",
                phone = "0844444444",
                address = "Jl. Tengah 4",
                odpLocation = "",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 25,
                status = "ACTIVE",
                createdAt = now
            )
        )

        val viewModel = CashierViewModel(repository, printerManager, qrisManager)
        val loaded = awaitCashierState(viewModel) { !it.isLoading && it.allBillCards.size == 4 }
        assertEquals(3, loaded.odpOptions.size)

        // Filter ODP-Timur -> Budi & Siti
        viewModel.setOdpFilter("odp-timur")
        val odpFiltered = awaitCashierState(viewModel) { it.selectedOdpKey == "odp-timur" }
        assertEquals(2, odpFiltered.filteredBillCards.size)

        // Combine with status ISOLATED -> Siti only
        viewModel.setDueFilter("ISOLATED")
        val combined = awaitCashierState(viewModel) { it.dueFilter == "ISOLATED" }
        assertEquals(listOf("Siti Timur Isolir"), combined.filteredBillCards.map { it.customer.name })

        // Reset all filters -> all 4 back
        viewModel.resetAllFilters()
        val resetState = awaitCashierState(viewModel) {
            it.dueFilter == "ALL" && it.selectedOdpKey == null
        }
        assertEquals(4, resetState.filteredBillCards.size)

        // Filter Tanpa ODP -> Dewi only
        viewModel.setOdpFilter(ODP_FILTER_NONE_KEY)
        val noOdpState = awaitCashierState(viewModel) { it.selectedOdpKey == ODP_FILTER_NONE_KEY }
        assertEquals(listOf("Dewi Tanpa ODP"), noOdpState.filteredBillCards.map { it.customer.name })
    }

    @Test
    fun `customer viewmodel filters customers by odp, status, and clearing odp restores all`(): Unit = runBlocking {
        val now = Calendar.getInstance().timeInMillis
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-11",
                name = "Rina Blok A",
                phone = "0811111111",
                address = "Blok A1",
                odpLocation = "ODP-Blok-A",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 12,
                status = "ACTIVE",
                createdAt = now
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-12",
                name = "Tono Blok A",
                phone = "0822222222",
                address = "Blok A2",
                odpLocation = "ODP-Blok-A",
                packageId = 1L,
                packageName = "20 Mbps",
                monthlyFee = 150_000L,
                dueDay = 22,
                status = "INACTIVE",
                createdAt = now
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-13",
                name = "Joko Blok B",
                phone = "0833333333",
                address = "Blok B1",
                odpLocation = "ODP-Blok-B",
                packageId = 1L,
                packageName = "30 Mbps",
                monthlyFee = 200_000L,
                dueDay = 14,
                status = "ACTIVE",
                createdAt = now
            )
        )

        val viewModel = CustomerViewModel(repository)
        val loaded = awaitCustomerState(viewModel) { !it.isLoading && it.customers.size == 3 }
        assertEquals(2, loaded.odpOptions.size)

        viewModel.setOdpFilter("odp-blok-a")
        viewModel.onFilterSelected("ACTIVE")
        val filtered = awaitCustomerState(viewModel) {
            it.selectedOdpKey == "odp-blok-a" && it.selectedFilter == "ACTIVE"
        }
        assertEquals(listOf("Rina Blok A"), filtered.filteredCustomers.map { it.name })

        viewModel.setOdpFilter(null)
        val afterClearOdp = awaitCustomerState(viewModel) { it.selectedOdpKey == null }
        assertNull(afterClearOdp.selectedOdpKey)
        assertEquals(2, afterClearOdp.filteredCustomers.size)
    }
}
