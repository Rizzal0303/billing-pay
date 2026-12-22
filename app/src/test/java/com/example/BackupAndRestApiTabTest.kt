package com.example

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.qris.QrisManager
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.settings.ENDPOINT_DOWNLOAD_URL
import com.example.ui.settings.MysqlSettingsTab
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupAndRestApiTabTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var qrisManager: QrisManager
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
        printerManager = BluetoothPrinterManager(context)
        qrisManager = QrisManager(context)
        viewModel = SettingsViewModel(
            repository = repository,
            printerManager = printerManager,
            qrisManager = qrisManager
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `backup sub-tab opens first and endpoint guide card sits above cloud sync when unconfigured`() {
        val feedbackMessages = mutableListOf<String>()

        composeTestRule.setContent {
            MyApplicationTheme {
                MysqlSettingsTab(
                    viewModel = viewModel,
                    uiState = viewModel.uiState.value,
                    isAdmin = true,
                    onShowFeedback = { feedbackMessages.add(it) }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default first tab is Cadangan (Backup)
        composeTestRule.onNodeWithTag("tab_settings_backup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_settings_rest_api").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_local_backup_restore").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_endpoint_download_guide").assertDoesNotExist()

        // Switch to REST API tab
        composeTestRule.onNodeWithTag("tab_settings_rest_api").performClick()
        composeTestRule.waitForIdle()

        // Endpoint download guide card is positioned below Hero Status card and above Cloud Sync card
        val guideCardNode = composeTestRule.onNodeWithTag("card_endpoint_download_guide")
        guideCardNode.assertIsDisplayed()
        val statusBounds = composeTestRule.onNodeWithTag("card_mysql_status").getUnclippedBoundsInRoot()
        val guideBounds = guideCardNode.getUnclippedBoundsInRoot()
        val syncButtonBounds = composeTestRule.onNodeWithTag("btn_auto_sync_full").getUnclippedBoundsInRoot()

        assertTrue(
            "Expected endpoint guide card (${guideBounds.top}) below hero status card (${statusBounds.bottom})",
            guideBounds.top >= statusBounds.bottom
        )
        assertTrue(
            "Expected endpoint guide card (${guideBounds.bottom}) above Cloud Sync actions (${syncButtonBounds.top})",
            guideBounds.bottom <= syncButtonBounds.top
        )

        composeTestRule.onNodeWithText(ENDPOINT_DOWNLOAD_URL).assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_download_endpoint_webhook").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_copy_endpoint_url").performScrollTo().assertIsDisplayed()

        // Clicking copy stores URL in clipboard and emits feedback
        composeTestRule.onNodeWithTag("btn_copy_endpoint_url").performClick()
        composeTestRule.waitForIdle()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals(
            ENDPOINT_DOWNLOAD_URL,
            clipboard.primaryClip?.getItemAt(0)?.text?.toString()
        )
        assertEquals(listOf("Tautan endpoint disalin"), feedbackMessages)

        // Clicking download opens external browser intent for https://gonetplus.web.id/api-download
        composeTestRule.onNodeWithTag("btn_download_endpoint_webhook").performClick()
        composeTestRule.waitForIdle()
        val launchedIntent = shadowOf(context as Application).nextStartedActivity
        assertNotNull("Expected ACTION_VIEW browser intent", launchedIntent)
        assertEquals(Intent.ACTION_VIEW, launchedIntent.action)
        assertEquals(Uri.parse(ENDPOINT_DOWNLOAD_URL), launchedIntent.data)
    }

    @Test
    fun `endpoint download card is hidden when REST API URL is already configured`() {
        val configuredState = viewModel.uiState.value.copy(
            mysqlApiUrl = "https://gonetplus.web.id/api.php"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                MysqlSettingsTab(
                    viewModel = viewModel,
                    uiState = configuredState,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to REST API tab
        composeTestRule.onNodeWithTag("tab_settings_rest_api").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("card_mysql_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_endpoint_download_guide").assertDoesNotExist()
    }

    @Test
    fun `settings screen shows updated Cadangan & REST API title in sub-screen header`() {
        viewModel.setTab(4)

        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    isAdmin = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Cadangan & REST API").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_local_backup_restore").assertIsDisplayed()
    }
}
