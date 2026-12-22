package com.example

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.BillingRepository
import com.example.data.sync.MysqlSyncManager
import com.example.printer.BluetoothPrinterManager
import com.example.ui.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MysqlSettingsPersistenceTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("mysql_sync_prefs", Context.MODE_PRIVATE).edit().clear().commit()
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
        Dispatchers.resetMain()
    }

    @Test
    fun `fresh MysqlSyncManager starts with empty REST API URL and key`() {
        val syncManager = MysqlSyncManager(context, db)
        assertEquals("", syncManager.getApiUrl())
        assertEquals("", syncManager.getPublicApiUrl())
        assertEquals("", syncManager.getApiKey())
    }

    @Test
    fun `user entered REST API URL and Secret Key persist across MysqlSyncManager instances`() {
        val syncManager1 = MysqlSyncManager(context, db)
        syncManager1.setApiUrl("gonetplus.web.id/billingku.php/")
        syncManager1.setApiKey("billingku_secret_203000")
        syncManager1.setAutoSyncEnabled(false)

        val syncManager2 = MysqlSyncManager(context, db)
        assertEquals("http://gonetplus.web.id/billingku.php", syncManager2.getApiUrl())
        assertEquals("http://gonetplus.web.id/billingku.php", syncManager2.getPublicApiUrl())
        assertEquals("billingku_secret_203000", syncManager2.getApiKey())
        assertFalse(syncManager2.isAutoSyncEnabled())
    }

    @Test
    fun `SettingsViewModel saveMysqlSettings persists HTTPS URL and updates uiState`() {
        val syncManager = MysqlSyncManager(context, db)
        val viewModel = SettingsViewModel(repository, printerManager, syncManager)
        viewModelStore.put("mysql_settings_vm", viewModel)

        viewModel.saveMysqlSettings(
            url = "https://server.gobilling.id/api.php",
            key = "secret_key_baru",
            autoSync = true
        )

        val state = viewModel.uiState.value
        assertEquals("https://server.gobilling.id/api.php", state.mysqlApiUrl)
        assertEquals("https://server.gobilling.id/api.php", state.mysqlPublicUrl)
        assertEquals("secret_key_baru", state.mysqlApiKey)
        assertTrue(state.mysqlAutoSync)

        val reloadedSync = MysqlSyncManager(context, db)
        assertEquals("https://server.gobilling.id/api.php", reloadedSync.getApiUrl())
        assertEquals("secret_key_baru", reloadedSync.getApiKey())
    }
}
