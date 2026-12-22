package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.StaffEntity
import com.example.data.qris.QrisManager
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.tabs.PrinterSettingsTab
import com.example.ui.settings.tabs.ProfileSettingsTab
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileAndPrinterSettingsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository
    private lateinit var printerManager: BluetoothPrinterManager
    private lateinit var qrisManager: QrisManager
    private lateinit var viewModel: SettingsViewModel
    private lateinit var viewModelStore: ViewModelStore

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
        viewModelStore = ViewModelStore().apply {
            @Suppress("UNCHECKED_CAST")
            put("settings_vm", viewModel)
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        Thread.sleep(150)
        db.close()
    }

    @Test
    fun `profile tab renders hero card, compact toggleable PIN section, and unsaved indicator`() {
        val adminStaff = StaffEntity(
            id = 1L,
            name = "Rizzal Admin",
            username = "rizzal",
            pin = "hashed_pin_value_exceeding_8_chars",
            role = "ADMIN",
            phone = "081234567890",
            isActive = true
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileSettingsTab(
                    staff = adminStaff,
                    viewModel = viewModel,
                    onProfileSaved = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("card_profile_hero").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Rizzal Admin").onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithText("Administrator").assertIsDisplayed()

        // PIN inputs start collapsed when PIN is hashed
        composeTestRule.onNodeWithTag("btn_toggle_profile_pin_section").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_edit_admin_pin").assertDoesNotExist()

        // Expand PIN section
        composeTestRule.onNodeWithTag("btn_toggle_profile_pin_section").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("input_edit_admin_pin").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_edit_admin_confirm_pin").performScrollTo().assertIsDisplayed()

        // Collapse again
        composeTestRule.onNodeWithTag("btn_toggle_profile_pin_section").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("input_edit_admin_pin").assertDoesNotExist()

        // Editing name triggers unsaved indicator in hero card
        composeTestRule.onNodeWithTag("input_edit_admin_name").performScrollTo().performTextReplacement("Rizzal Updated")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("card_profile_hero").performScrollTo()
        composeTestRule.onNodeWithText("Belum disimpan").assertIsDisplayed()
    }

    @Test
    fun `printer tab splits into Printer and Desain Struk with 58mm preview card and actions`() {
        val feedback = mutableListOf<String>()

        composeTestRule.setContent {
            MyApplicationTheme {
                PrinterSettingsTab(
                    viewModel = viewModel,
                    uiState = viewModel.uiState.value,
                    onShowFeedback = { feedback.add(it) }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default sub-tab is Printer hardware
        composeTestRule.onNodeWithTag("tab_printer_hardware").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_printer_receipt").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_printer_hero_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_hero_test_print").assertIsDisplayed()
        composeTestRule.onNodeWithTag("card_receipt_58mm_preview").assertDoesNotExist()

        // Switch to Desain Struk sub-tab
        composeTestRule.onNodeWithTag("tab_printer_receipt").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("receipt_template_row")
            .performScrollTo()
            .performScrollToNode(hasTestTag("template_option_invoice"))
        composeTestRule.onNodeWithTag("template_option_invoice").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("card_receipt_58mm_preview").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("INVOICE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_preview_test_print").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_preview_save_config").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        Thread.sleep(200)

        assertEquals(listOf("Pengaturan printer & profil struk disimpan"), feedback)
    }
}
