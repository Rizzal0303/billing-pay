package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.repository.BillingRepository
import com.example.util.AppSettingsBackup
import com.example.util.BackupRestoreHelper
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRestoreHelperTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("gobilling_backup_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testGetSavedBackupFolderWhenEmptyReturnsNull() {
        assertNull(BackupRestoreHelper.getSavedBackupFolder(context))
    }

    @Test
    fun testSaveBackupFolderPersistsUriAndDetectsMissingGrantInTestEnv() {
        val treeUri = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADownload%2FGoBillingBackup")
        val saved = BackupRestoreHelper.saveBackupFolderTreeUri(context, treeUri)
        assertEquals(treeUri.toString(), saved.uriString)
        assertTrue(saved.label.isNotBlank())
        assertFalse(saved.isPermissionValid)

        val reloaded = BackupRestoreHelper.getSavedBackupFolder(context)
        assertNotNull(reloaded)
        assertEquals(treeUri.toString(), reloaded?.uriString)
        assertFalse(reloaded?.isPermissionValid ?: true)
    }

    @Test
    fun testExportParseAndRestoreBackupRoundTrip(): Unit = runBlocking {
        val planId = repository.insertPlan(
            PackagePlanEntity(
                name = "Fiber 30 Mbps",
                speedMbps = 30,
                price = 200000L
            )
        )
        repository.insertCustomer(
            CustomerEntity(
                customerCode = "NET-101",
                name = "Budi Santoso",
                phone = "081234567890",
                address = "Jl. Merdeka 10",
                packageId = planId,
                packageName = "Fiber 30 Mbps",
                monthlyFee = 200000L
            )
        )

        val exportRes = BackupRestoreHelper.exportDatabaseToJson(
            context = context,
            repository = repository,
            businessName = "NETPLUS BILLING TEST",
            appSettings = AppSettingsBackup(
                businessName = "NETPLUS BILLING TEST",
                mysqlPublicUrl = "https://example.com/billingku.php",
                mysqlApiKey = "secret-key"
            )
        )
        assertTrue(exportRes.isSuccess)
        val file = exportRes.getOrThrow()
        assertTrue(file.exists())
        assertTrue(file.name.startsWith("netplus_billing_backup_"))
        assertTrue(file.name.endsWith(".json"))

        val parsedRes = BackupRestoreHelper.parseBackupJson(file.readText())
        assertTrue(parsedRes.isSuccess)
        val payload = parsedRes.getOrThrow()
        assertEquals(1, payload.customers.size)
        assertEquals("Budi Santoso", payload.customers.first().name)
        assertEquals(1, payload.packages.size)
        assertEquals("https://example.com/billingku.php", payload.settings?.mysqlPublicUrl)

        val restoreRes = BackupRestoreHelper.restoreDatabase(
            repository = repository,
            payload = payload,
            cleanReplace = true
        )
        assertTrue(restoreRes.isSuccess)
        assertEquals(1, repository.getAllCustomersSync().size)
        file.delete()
    }
}
