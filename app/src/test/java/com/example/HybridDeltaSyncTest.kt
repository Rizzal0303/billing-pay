package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.sync.BillingkuPhpScript
import com.example.data.sync.HybridSyncProcessor
import com.example.data.sync.MysqlSyncManager
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HybridDeltaSyncTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var syncManager: MysqlSyncManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("mysql_sync_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        syncManager = MysqlSyncManager(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `shouldUseFullSync selects full vs delta accurately`() = runBlocking {
        // 1. Fresh state (cursor == 0) -> Full Sync
        assertTrue(syncManager.shouldUseFullSync())

        // 2. Cursor & recent full sync exist, but DB is empty -> Full Sync
        val now = 1_780_000_000_000L
        syncManager.setDeltaCursor(now - 5_000L)
        syncManager.setLastFullSyncTimestamp(now - 10_000L)
        assertTrue(syncManager.shouldUseFullSync(nowMs = now))

        // 3. Populate at least one customer -> should now use Delta Sync
        db.customerDao().insertCustomer(
            CustomerEntity(
                id = 1L,
                customerCode = "CUS-001",
                name = "Andi",
                phone = "08123",
                address = "Jl. Mawar",
                packageId = 1L,
                packageName = "Home 20M",
                monthlyFee = 150000L,
                updatedAt = now
            )
        )
        assertFalse(syncManager.shouldUseFullSync(forceFullReconcile = false, nowMs = now))

        // 4. Explicit forceFullReconcile overrides to Full Sync
        assertTrue(syncManager.shouldUseFullSync(forceFullReconcile = true, nowMs = now))

        // 5. After 6-hour interval expires -> Full Sync periodic sweep
        val afterSixHours = now + MysqlSyncManager.FULL_SYNC_INTERVAL_MS
        assertTrue(syncManager.shouldUseFullSync(forceFullReconcile = false, nowMs = afterSixHours))

        // 6. Changing API URL resets cursor -> Full Sync
        syncManager.setLastFullSyncTimestamp(now)
        syncManager.setApiUrl("https://server-satu.id/billingku.php")
        assertEquals(0L, syncManager.getDeltaCursor())
        assertTrue(syncManager.shouldUseFullSync(forceFullReconcile = false, nowMs = now))
    }

    @Test
    fun `applyDeltaPayload upserts updated entities marks bill paid and advances cursor`() = runBlocking {
        // Seed customer and unpaid bill
        db.customerDao().insertCustomer(
            CustomerEntity(
                id = 10L,
                customerCode = "CUS-010",
                name = "Budi Lama",
                phone = "081111",
                address = "Jl. Kenanga",
                packageId = 1L,
                packageName = "Basic",
                monthlyFee = 100000L,
                updatedAt = 1_000L
            )
        )
        db.billDao().insertBill(
            BillEntity(
                id = 500L,
                billCode = "BILL-010-202612",
                customerId = 10L,
                customerCode = "CUS-010",
                customerName = "Budi Lama",
                packageName = "Basic",
                periodMonth = "2026-12",
                dueDate = 10L,
                amount = 100000L,
                totalAmount = 100000L,
                status = "UNPAID",
                updatedAt = 1_000L
            )
        )

        val serverTime = 1_780_000_123_456L
        val deltaJson = JSONObject().apply {
            put("status", "success")
            put("mode", "delta")
            put("server_time", serverTime)
            put("data", JSONObject().apply {
                put("customers", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", 10L)
                        put("customerCode", "CUS-010")
                        put("name", "Budi Baru")
                        put("phone", "089999")
                        put("address", "Jl. Kenanga No. 2")
                        put("packageId", 1L)
                        put("packageName", "Basic")
                        put("monthlyFee", 100000L)
                        put("dueDay", 10)
                        put("status", "ACTIVE")
                        put("createdAt", 1_000L)
                        put("syncUpdatedAt", serverTime - 500L)
                    })
                })
                put("packages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", 1L)
                        put("name", "Basic 20M")
                        put("speedMbps", 20)
                        put("price", 100000L)
                        put("isActive", true)
                        put("syncUpdatedAt", serverTime - 400L)
                    })
                })
                put("transactions", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", 200L)
                        put("invoiceNumber", "INV-202612-001")
                        put("customerId", 10L)
                        put("customerName", "Budi Baru")
                        put("customerCode", "CUS-010")
                        put("packageName", "Basic")
                        put("monthlyFee", 100000L)
                        put("totalAmount", 100000L)
                        put("periodMonth", "2026-12")
                        put("paymentMethod", "QRIS")
                        put("cashierName", "Kasir 2")
                        put("cashierRole", "KASIR")
                        put("paidAt", serverTime - 300L)
                        put("syncUpdatedAt", serverTime - 300L)
                    })
                })
            })
        }

        val outcome = syncManager.applyDeltaPayload(deltaJson)

        assertEquals(3, outcome.upsertedCount)
        assertEquals(0, outcome.deletedCount)
        assertEquals(serverTime, syncManager.getDeltaCursor())
        assertEquals(HybridSyncProcessor.SYNC_MODE_DELTA, syncManager.getLastSyncMode())

        val updatedCustomer = db.customerDao().getCustomerById(10L)
        assertNotNull(updatedCustomer)
        assertEquals("Budi Baru", updatedCustomer?.name)
        assertEquals(serverTime - 500L, updatedCustomer?.updatedAt)

        val pkg = db.packagePlanDao().getPlanById(1L)
        assertNotNull(pkg)
        assertEquals("Basic 20M", pkg?.name)

        val bill = db.billDao().getBillByCustomerAndPeriod(10L, "2026-12")
        assertNotNull(bill)
        assertEquals("PAID", bill?.status)
        assertEquals("INV-202612-001", bill?.invoiceNumber)
    }

    @Test
    fun `applyDeltaPayload applies tombstones restores unpaid bill and protects pending queue`() = runBlocking {
        // Seed 2 customers (id=10 pending local edit, id=11 synced) + 1 paid transaction & bill
        db.customerDao().insertCustomers(
            listOf(
                CustomerEntity(
                    id = 10L,
                    customerCode = "CUS-010",
                    name = "Offline Edit",
                    phone = "081111",
                    address = "Alamat Lokal",
                    packageId = 1L,
                    packageName = "Basic",
                    monthlyFee = 100000L,
                    updatedAt = 2_000L
                ),
                CustomerEntity(
                    id = 11L,
                    customerCode = "CUS-011",
                    name = "Akan Dihapus",
                    phone = "082222",
                    address = "Alamat 11",
                    packageId = 1L,
                    packageName = "Basic",
                    monthlyFee = 100000L,
                    updatedAt = 1_000L
                )
            )
        )
        db.packagePlanDao().insertPlan(
            PackagePlanEntity(id = 9L, name = "Paket Lama", speedMbps = 10, price = 90000L)
        )
        db.transactionDao().insertTransaction(
            TransactionEntity(
                id = 300L,
                invoiceNumber = "INV-DEL-001",
                customerId = 10L,
                customerName = "Offline Edit",
                customerCode = "CUS-010",
                packageName = "Basic",
                monthlyFee = 100000L,
                totalAmount = 100000L,
                periodMonth = "2026-12",
                paidAt = 1_500L
            )
        )
        db.billDao().insertBill(
            BillEntity(
                id = 600L,
                billCode = "BILL-DEL-202612",
                customerId = 10L,
                customerCode = "CUS-010",
                customerName = "Offline Edit",
                packageName = "Basic",
                periodMonth = "2026-12",
                dueDate = 10L,
                amount = 100000L,
                totalAmount = 100000L,
                status = "PAID",
                paidAt = 1_500L,
                paymentMethod = "TUNAI",
                cashierName = "Kasir",
                invoiceNumber = "INV-DEL-001"
            )
        )

        // Customer 10 masih dalam pending sync queue -> tidak boleh ditimpa ataupun dihapus server
        syncManager.enqueuePending("CUSTOMER", 10L, "UPSERT")

        val serverTime = 1_780_000_500_000L
        val deltaJson = JSONObject().apply {
            put("status", "success")
            put("mode", "delta")
            put("server_time", serverTime)
            put("data", JSONObject().apply {
                put("customers", JSONArray().apply {
                    put(JSONObject().apply {
                        put("id", 10L)
                        put("customerCode", "CUS-010")
                        put("name", "Server Harus Ditolak")
                        put("phone", "080000")
                        put("address", "Server")
                        put("packageId", 1L)
                        put("packageName", "Basic")
                        put("monthlyFee", 100000L)
                        put("syncUpdatedAt", serverTime - 100L)
                    })
                })
                put("deleted", JSONObject().apply {
                    put("customers", JSONArray().apply {
                        put(10L) // Protected because pending
                        put(11L) // Should be deleted
                    })
                    put("packages", JSONArray().apply { put(9L) })
                    put("transactions", JSONArray().apply { put(300L) })
                })
            })
        }

        val outcome = syncManager.applyDeltaPayload(deltaJson)

        assertEquals(0, outcome.upsertedCount)
        assertEquals(3, outcome.deletedCount) // customer 11 + package 9 + tx 300

        // Pending customer 10 still retains local offline edit
        val c10 = db.customerDao().getCustomerById(10L)
        assertNotNull(c10)
        assertEquals("Offline Edit", c10?.name)

        // Non-pending customer 11 & package 9 & tx 300 deleted
        assertNull(db.customerDao().getCustomerById(11L))
        assertNull(db.packagePlanDao().getPlanById(9L))
        assertNull(db.transactionDao().getTransactionById(300L))

        // Deleted transaction restored matching bill back to UNPAID
        val restoredBill = db.billDao().getBillByCustomerAndPeriod(10L, "2026-12")
        assertNotNull(restoredBill)
        assertEquals("UNPAID", restoredBill?.status)
        assertNull(restoredBill?.invoiceNumber)
        assertNull(restoredBill?.paidAt)
    }

    @Test
    fun `php script includes hybrid delta sync schema and endpoints`() {
        val php = BillingkuPhpScript.PHP_CODE
        assertTrue(php.contains("CREATE TABLE IF NOT EXISTS `sync_tombstones`"))
        assertTrue(php.contains("`syncUpdatedAt` BIGINT NOT NULL DEFAULT 0"))
        assertTrue(php.contains("\$action === 'get_delta'"))
        assertTrue(php.contains("\$deletedMap"))
        assertTrue(php.contains("'server_time' => \$serverTime"))
    }
}
