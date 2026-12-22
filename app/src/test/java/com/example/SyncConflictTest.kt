package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncQueueEntity
import com.example.data.sync.ConflictResolution
import com.example.data.sync.HybridSyncProcessor
import com.example.data.sync.MysqlSyncManager
import com.example.data.sync.SyncConflictHelper
import com.example.ui.components.SyncConflictResolutionDialog
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class SyncConflictTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var syncManager: MysqlSyncManager
    private lateinit var processor: HybridSyncProcessor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        syncManager = MysqlSyncManager(context, db)
        syncManager.setApiUrl("") // Keep offline / no real HTTP calls during unit tests
        processor = HybridSyncProcessor(db) { _, _ -> false }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleCustomer(
        id: Long = 101L,
        phone: String = "08111111111",
        address: String = "Jl. Mawar No. 1",
        updatedAt: Long = 1000L
    ) = CustomerEntity(
        id = id,
        customerCode = "PLG-101",
        name = "Budi Santoso",
        phone = phone,
        address = address,
        odpLocation = "ODP-01",
        packageId = 1L,
        packageName = "Home 20 Mbps",
        monthlyFee = 200_000L,
        dueDay = 10,
        ipOrPppoe = "budi@net",
        status = "ACTIVE",
        createdAt = 500L,
        updatedAt = updatedAt
    )

    private fun customerDeltaJson(serverCustomer: CustomerEntity, serverUpdatedAt: Long): JSONObject {
        val obj = SyncConflictHelper.customerToJson(serverCustomer).apply {
            put("syncUpdatedAt", serverUpdatedAt)
        }
        return JSONObject().apply {
            put("status", "success")
            put("server_time", serverUpdatedAt)
            put("data", JSONObject().apply {
                put("customers", JSONArray().put(obj))
            })
        }
    }

    @Test
    fun deltaSyncDetectsConcurrentCustomerEditWithoutOverwritingLocal() = runBlocking {
        val local = sampleCustomer(phone = "081200000001", address = "Alamat HP Ini", updatedAt = 1500L)
        db.customerDao().insertCustomer(local)
        db.syncQueueDao().insertSyncItem(
            SyncQueueEntity(
                entityType = "CUSTOMER",
                entityId = local.id,
                action = "UPSERT",
                baseUpdatedAt = 1000L,
                createdAt = 1500L
            )
        )

        val server = sampleCustomer(phone = "081399999999", address = "Alamat Server", updatedAt = 2000L)
        val outcome = processor.applyDeltaPayload(customerDeltaJson(server, serverUpdatedAt = 2000L))

        assertEquals(1, outcome.conflictCount)
        val conflicts = db.syncConflictDao().getAllConflictsSync()
        assertEquals(1, conflicts.size)
        assertEquals("CUSTOMER", conflicts.first().entityType)
        assertEquals(local.id, conflicts.first().entityId)

        // Local record must NOT be silently overwritten
        val localAfter = db.customerDao().getCustomerById(local.id)
        assertNotNull(localAfter)
        assertEquals("081200000001", localAfter?.phone)
        assertEquals("Alamat HP Ini", localAfter?.address)
    }

    @Test
    fun deltaSyncDoesNotFlagIdenticalConcurrentEditsAsConflict() = runBlocking {
        val local = sampleCustomer(phone = "081234567890", address = "Alamat Sama", updatedAt = 1500L)
        db.customerDao().insertCustomer(local)
        db.syncQueueDao().insertSyncItem(
            SyncQueueEntity(
                entityType = "CUSTOMER",
                entityId = local.id,
                action = "UPSERT",
                baseUpdatedAt = 1000L,
                createdAt = 1500L
            )
        )

        val server = sampleCustomer(phone = "081234567890", address = "Alamat Sama", updatedAt = 2000L)
        val outcome = processor.applyDeltaPayload(customerDeltaJson(server, serverUpdatedAt = 2000L))

        assertEquals(0, outcome.conflictCount)
        assertTrue(db.syncConflictDao().getAllConflictsSync().isEmpty())
    }

    @Test
    fun enqueuePendingPreservesEarliestBaseUpdatedAt() = runBlocking {
        syncManager.enqueuePending("CUSTOMER", 101L, "UPSERT", baseUpdatedAt = 1000L)
        syncManager.enqueuePending("CUSTOMER", 101L, "UPSERT", baseUpdatedAt = 1800L)

        val queued = db.syncQueueDao().getByEntity("CUSTOMER", 101L)
        assertNotNull(queued)
        assertEquals(1000L, queued?.baseUpdatedAt)
    }

    @Test
    fun processSyncQueueSkipsConflictingItems() = runBlocking {
        val local = sampleCustomer(phone = "081200000001", updatedAt = 1500L)
        val server = sampleCustomer(phone = "081399999999", updatedAt = 2000L)
        db.customerDao().insertCustomer(local)
        db.syncQueueDao().insertSyncItem(
            SyncQueueEntity(
                entityType = "CUSTOMER",
                entityId = local.id,
                action = "UPSERT",
                baseUpdatedAt = 1000L,
                createdAt = 1500L
            )
        )
        db.syncConflictDao().upsertConflict(
            SyncConflictEntity(
                entityType = "CUSTOMER",
                entityId = local.id,
                displayTitle = local.name,
                localUpdatedAt = 1500L,
                serverUpdatedAt = 2000L,
                baseUpdatedAt = 1000L,
                localJson = SyncConflictHelper.customerToJson(local).toString(),
                serverJson = SyncConflictHelper.customerToJson(server).toString(),
                detectedAt = 2100L
            )
        )

        val flushResult = syncManager.processSyncQueue()
        assertTrue(flushResult.isSuccess)
        assertEquals(0, flushResult.getOrNull())
        // Queue item stays blocked until user resolves conflict
        assertNotNull(db.syncQueueDao().getByEntity("CUSTOMER", local.id))
    }

    @Test
    fun resolveConflictKeepServerUpdatesLocalAndClearsQueue() = runBlocking {
        val local = sampleCustomer(phone = "081200000001", address = "Alamat Lama", updatedAt = 1500L)
        val server = sampleCustomer(phone = "081399999999", address = "Alamat Server", updatedAt = 2000L)
        db.customerDao().insertCustomer(local)
        db.syncQueueDao().insertSyncItem(
            SyncQueueEntity(
                entityType = "CUSTOMER",
                entityId = local.id,
                action = "UPSERT",
                baseUpdatedAt = 1000L,
                createdAt = 1500L
            )
        )
        val conflict = SyncConflictEntity(
            entityType = "CUSTOMER",
            entityId = local.id,
            displayTitle = local.name,
            localUpdatedAt = 1500L,
            serverUpdatedAt = 2000L,
            baseUpdatedAt = 1000L,
            localJson = SyncConflictHelper.customerToJson(local).toString(),
            serverJson = SyncConflictHelper.customerToJson(server).toString(),
            detectedAt = 2100L
        )
        db.syncConflictDao().upsertConflict(conflict)

        val res = syncManager.resolveConflict(conflict, ConflictResolution.KEEP_SERVER)
        assertTrue(res.isSuccess)

        val updated = db.customerDao().getCustomerById(local.id)
        assertEquals("081399999999", updated?.phone)
        assertEquals("Alamat Server", updated?.address)
        assertEquals(2000L, updated?.updatedAt)
        assertNull(db.syncQueueDao().getByEntity("CUSTOMER", local.id))
        assertTrue(db.syncConflictDao().getAllConflictsSync().isEmpty())
    }

    @Test
    fun resolveConflictKeepLocalBumpsTimestampAndClearsConflict() = runBlocking {
        val local = sampleCustomer(phone = "081200000001", address = "Alamat Pilihan Saya", updatedAt = 1500L)
        val futureServerTime = System.currentTimeMillis() + 60_000L
        val server = sampleCustomer(phone = "081399999999", address = "Alamat Server", updatedAt = futureServerTime)
        db.customerDao().insertCustomer(local)
        val conflict = SyncConflictEntity(
            entityType = "CUSTOMER",
            entityId = local.id,
            displayTitle = local.name,
            localUpdatedAt = 1500L,
            serverUpdatedAt = futureServerTime,
            baseUpdatedAt = 1000L,
            localJson = SyncConflictHelper.customerToJson(local).toString(),
            serverJson = SyncConflictHelper.customerToJson(server).toString(),
            detectedAt = futureServerTime + 10L
        )
        db.syncConflictDao().upsertConflict(conflict)

        val res = syncManager.resolveConflict(conflict, ConflictResolution.KEEP_LOCAL)
        assertTrue(res.isSuccess)

        val updated = db.customerDao().getCustomerById(local.id)
        assertEquals("081200000001", updated?.phone)
        assertEquals("Alamat Pilihan Saya", updated?.address)
        assertTrue((updated?.updatedAt ?: 0L) > futureServerTime)
        assertTrue(db.syncConflictDao().getAllConflictsSync().isEmpty())
        val queued = db.syncQueueDao().getByEntity("CUSTOMER", local.id)
        assertNotNull(queued)
        assertEquals(futureServerTime, queued?.baseUpdatedAt)
    }

    @Test
    fun conflictDialogRendersDiffsAndInvokesResolutionCallbacks() {
        val local = sampleCustomer(phone = "081200000001", address = "Jl. Lokal")
        val server = sampleCustomer(phone = "081399999999", address = "Jl. Server")
        val conflict = SyncConflictEntity(
            id = 1L,
            entityType = "CUSTOMER",
            entityId = local.id,
            displayTitle = local.name,
            localUpdatedAt = 1500L,
            serverUpdatedAt = 2000L,
            baseUpdatedAt = 1000L,
            localJson = SyncConflictHelper.customerToJson(local).toString(),
            serverJson = SyncConflictHelper.customerToJson(server).toString(),
            detectedAt = 2100L
        )
        val chosen = mutableListOf<ConflictResolution>()

        composeTestRule.setContent {
            MyApplicationTheme {
                SyncConflictResolutionDialog(
                    conflicts = listOf(conflict),
                    onResolve = { _, resolution -> chosen.add(resolution) },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("dialog_sync_conflict").assertIsDisplayed()
        composeTestRule.onNodeWithText("No. HP / WA").assertIsDisplayed()
        composeTestRule.onNodeWithText("081200000001").assertIsDisplayed()
        composeTestRule.onNodeWithText("081399999999").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_conflict_keep_server").performClick()
        composeTestRule.onNodeWithTag("btn_conflict_keep_local").performClick()

        assertEquals(listOf(ConflictResolution.KEEP_SERVER, ConflictResolution.KEEP_LOCAL), chosen)
    }
}
