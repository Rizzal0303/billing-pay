package com.example.ui.settings.tabs

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.printer.PrinterStatus
import com.example.ui.components.FintechTransitions
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel

@Composable
fun PrinterSettingsTab(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Printer, 1 = Desain Struk
    var businessName by remember(uiState.businessName) { mutableStateOf(uiState.businessName) }
    var businessAddress by remember(uiState.businessAddress) { mutableStateOf(uiState.businessAddress) }
    var businessPhone by remember(uiState.businessPhone) { mutableStateOf(uiState.businessPhone) }
    var footerMessage by remember(uiState.footerMessage) { mutableStateOf(uiState.footerMessage) }
    var template by remember(uiState.receiptTemplate) { mutableStateOf(uiState.receiptTemplate) }

    fun checkBtGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var hasBluetoothPermission by remember { mutableStateOf(checkBtGranted()) }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasBluetoothPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (results[Manifest.permission.BLUETOOTH_CONNECT] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
        } else {
            true
        }
        viewModel.refreshPairedPrinters()
    }

    fun requestBluetoothAndRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !checkBtGranted()) {
            bluetoothPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            hasBluetoothPermission = true
            viewModel.refreshPairedPrinters()
        }
    }

    val handleSavePrinterConfig: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.savePrinterConfig(
            businessName,
            businessAddress,
            businessPhone,
            footerMessage,
            template
        )
        onShowFeedback("Pengaturan printer & profil struk disimpan")
    }

    val handleTestPrint: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.printTestReceipt()
    }

    val isConnected = uiState.printerStatus is PrinterStatus.Connected || uiState.printerStatus is PrinterStatus.Success
    val showPermissionBanner = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 760.dp

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PrinterHeroStatusCard(
                        uiState = uiState,
                        onRefreshClick = { requestBluetoothAndRefresh() },
                        onTestPrintClick = handleTestPrint
                    )
                    PrinterDevicesCard(
                        uiState = uiState,
                        hasBluetoothPermission = hasBluetoothPermission,
                        showPermissionBanner = showPermissionBanner,
                        onRequestPermissionAndRefresh = { requestBluetoothAndRefresh() },
                        onSelectPrinter = { printer -> viewModel.selectPrinter(printer) }
                    )
                    PaperFeedAndCutCard(
                        feedLines = uiState.feedLines,
                        isAutoCutEnabled = uiState.isAutoCutEnabled,
                        onFeedLinesChanged = { viewModel.setFeedLines(it) },
                        onAutoCutChanged = { viewModel.setAutoCut(it) }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ReceiptTemplateSelectorCard(
                        selectedTemplate = template,
                        onSelectTemplate = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            template = it
                        }
                    )
                    BusinessReceiptProfileCard(
                        businessName = businessName,
                        businessAddress = businessAddress,
                        businessPhone = businessPhone,
                        footerMessage = footerMessage,
                        onBusinessNameChanged = { businessName = it },
                        onBusinessAddressChanged = { businessAddress = it },
                        onBusinessPhoneChanged = { businessPhone = it },
                        onFooterMessageChanged = { footerMessage = it },
                        onSaveClick = handleSavePrinterConfig
                    )
                    ThermalReceiptPreviewCard(
                        businessName = businessName,
                        businessAddress = businessAddress,
                        businessPhone = businessPhone,
                        footerMessage = footerMessage,
                        template = template,
                        currentPeriod = uiState.currentPeriod,
                        feedLines = uiState.feedLines,
                        isAutoCutEnabled = uiState.isAutoCutEnabled,
                        onTestPrintClick = handleTestPrint,
                        onSaveClick = handleSavePrinterConfig
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PrinterSettingsSegmentedTabs(
                    selectedTab = activeSubTab,
                    isConnected = isConnected,
                    template = template,
                    onSelectTab = { index ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        activeSubTab = index
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                AnimatedContent(
                    targetState = activeSubTab,
                    transitionSpec = {
                        FintechTransitions.tabTransform(forward = targetState > initialState)
                    },
                    label = "PrinterReceiptSubTabAnim",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { tab ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(top = 6.dp, bottom = bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (tab == 0) {
                            PrinterHeroStatusCard(
                                uiState = uiState,
                                onRefreshClick = { requestBluetoothAndRefresh() },
                                onTestPrintClick = handleTestPrint
                            )
                            PrinterDevicesCard(
                                uiState = uiState,
                                hasBluetoothPermission = hasBluetoothPermission,
                                showPermissionBanner = showPermissionBanner,
                                onRequestPermissionAndRefresh = { requestBluetoothAndRefresh() },
                                onSelectPrinter = { printer -> viewModel.selectPrinter(printer) }
                            )
                            PaperFeedAndCutCard(
                                feedLines = uiState.feedLines,
                                isAutoCutEnabled = uiState.isAutoCutEnabled,
                                onFeedLinesChanged = { viewModel.setFeedLines(it) },
                                onAutoCutChanged = { viewModel.setAutoCut(it) }
                            )
                        } else {
                            ReceiptTemplateSelectorCard(
                                selectedTemplate = template,
                                onSelectTemplate = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    template = it
                                }
                            )
                            BusinessReceiptProfileCard(
                                businessName = businessName,
                                businessAddress = businessAddress,
                                businessPhone = businessPhone,
                                footerMessage = footerMessage,
                                onBusinessNameChanged = { businessName = it },
                                onBusinessAddressChanged = { businessAddress = it },
                                onBusinessPhoneChanged = { businessPhone = it },
                                onFooterMessageChanged = { footerMessage = it },
                                onSaveClick = handleSavePrinterConfig
                            )
                            ThermalReceiptPreviewCard(
                                businessName = businessName,
                                businessAddress = businessAddress,
                                businessPhone = businessPhone,
                                footerMessage = footerMessage,
                                template = template,
                                currentPeriod = uiState.currentPeriod,
                                feedLines = uiState.feedLines,
                                isAutoCutEnabled = uiState.isAutoCutEnabled,
                                onTestPrintClick = handleTestPrint,
                                onSaveClick = handleSavePrinterConfig
                            )
                        }
                    }
                }
            }
        }
    }
}
