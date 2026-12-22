package com.example.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.ui.components.AdminPinPromptDialog
import com.example.ui.components.FintechTransitions
import com.example.ui.components.GlassBannerType
import com.example.ui.components.LocalGlassNotifier
import com.example.ui.settings.dialogs.*
import com.example.ui.theme.IosBlue
import com.example.ui.theme.IosCyanDark
import com.example.util.BackupFileEntry
import com.example.util.BackupPayload
import com.example.util.BackupRestoreHelper

const val ENDPOINT_DOWNLOAD_URL = "https://gonetplus.web.id/api-download"

internal fun openExternalUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun MysqlSettingsTab(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState,
    isAdmin: Boolean = true,
    onShowFeedback: (String) -> Unit = {},
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val glassNotifier = LocalGlassNotifier.current
    val haptic = LocalHapticFeedback.current

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Cadangan, 1 = REST API

    var apiUrl by rememberSaveable(uiState.mysqlApiUrl, uiState.mysqlPublicUrl) {
        mutableStateOf(uiState.mysqlApiUrl.ifBlank { uiState.mysqlPublicUrl })
    }
    var apiKey by rememberSaveable(uiState.mysqlApiKey) { mutableStateOf(uiState.mysqlApiKey) }
    var autoSync by rememberSaveable(uiState.mysqlAutoSync) { mutableStateOf(uiState.mysqlAutoSync) }

    var isConfigUnlocked by remember(isAdmin) { mutableStateOf(isAdmin) }
    var showAdminPinDialog by remember { mutableStateOf(false) }
    var pendingAdminAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var isApiKeyVisible by remember { mutableStateOf(false) }

    var testDialogMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showDownloadConfirmDialog by remember { mutableStateOf(false) }
    var showUploadConfirmDialog by remember { mutableStateOf(false) }

    var showExportSuccessEntry by remember { mutableStateOf<BackupFileEntry?>(null) }
    var pendingDeleteEntry by remember { mutableStateOf<BackupFileEntry?>(null) }
    var pendingExportAfterFolderPick by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var pendingRestorePayload by remember { mutableStateOf<BackupPayload?>(null) }
    var restoreModeCleanReplace by remember { mutableStateOf(false) }
    var showAdminPinDialogForRestore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadBackupFolderAndFiles(context)
    }

    fun notifyUser(title: String, msg: String, type: GlassBannerType = GlassBannerType.INFO) {
        if (glassNotifier != null) {
            glassNotifier.show(title, msg.removePrefix("✓").trim(), type)
        } else {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val shouldExportNow = pendingExportAfterFolderPick
            pendingExportAfterFolderPick = false
            viewModel.onBackupFolderSelected(context, treeUri) { ok, info ->
                if (ok) {
                    if (shouldExportNow) {
                        viewModel.exportBackupToSelectedFolder(context) { success, msg, entry ->
                            if (success && entry != null) {
                                showExportSuccessEntry = entry
                                onShowFeedback(msg)
                            } else {
                                notifyUser("Ekspor Gagal", msg, GlassBannerType.ERROR)
                            }
                        }
                    } else {
                        notifyUser(
                            "Folder Cadangan Dipilih",
                            "File ekspor .json akan disimpan di folder $info.",
                            GlassBannerType.SUCCESS
                        )
                    }
                } else {
                    notifyUser("Izin Folder Diperlukan", info, GlassBannerType.ERROR)
                }
            }
        } else {
            pendingExportAfterFolderPick = false
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val jsonString = inputStream.bufferedReader().use { it.readText() }
                    val parseResult = BackupRestoreHelper.parseBackupJson(jsonString)
                    parseResult.fold(
                        onSuccess = { payload ->
                            pendingRestorePayload = payload
                            restoreModeCleanReplace = false
                            showRestoreDialog = true
                        },
                        onFailure = { err ->
                            notifyUser(
                                "File Tidak Valid",
                                err.localizedMessage ?: err.message ?: "Format JSON cadangan tidak dikenali.",
                                GlassBannerType.ERROR
                            )
                        }
                    )
                }
            } catch (e: Exception) {
                notifyUser(
                    "Gagal Membaca File",
                    e.localizedMessage ?: "Terjadi kesalahan membaca file cadangan.",
                    GlassBannerType.ERROR
                )
            }
        }
    }

    fun runWithAdminPin(action: () -> Unit) {
        if (isAdmin || isConfigUnlocked || onVerifyAdminPin == null) {
            action()
        } else {
            pendingAdminAction = action
            showAdminPinDialog = true
        }
    }

    val isConfigured = uiState.mysqlApiUrl.isNotBlank() || uiState.mysqlPublicUrl.isNotBlank()
    val bottomPadding = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    val handleSaveClick: () -> Unit = save@{
        val trimmedUrl = apiUrl.trim()
        if (trimmedUrl.isBlank()) {
            notifyUser("URL Belum Diisi", "Masukkan URL REST API terlebih dahulu.", GlassBannerType.INFO)
            return@save
        }
        runWithAdminPin {
            viewModel.saveMysqlSettings(trimmedUrl, apiKey.trim(), autoSync)
            if (!isAdmin) {
                isConfigUnlocked = false
            }
            onShowFeedback("Pengaturan REST API disimpan")
            notifyUser("Pengaturan Disimpan", "Konfigurasi REST API aktif dan siap digunakan.", GlassBannerType.SUCCESS)
        }
    }

    val handleTestClick: () -> Unit = test@{
        if (apiUrl.isBlank()) {
            notifyUser("URL Belum Diisi", "Masukkan URL REST API terlebih dahulu.", GlassBannerType.INFO)
            return@test
        }
        viewModel.testMysqlConnection(apiUrl, apiKey) { success, msg ->
            testDialogMessage = Pair(success, msg)
        }
    }

    val handleFullSyncClick: () -> Unit = {
        if (uiState.mysqlApiUrl.isBlank()) {
            notifyUser("Server Belum Siap", "Simpan URL REST API terlebih dahulu.", GlassBannerType.INFO)
        } else {
            viewModel.triggerFullAutoSync { success, msg ->
                onShowFeedback(msg)
                notifyUser(
                    if (success) "Sinkronisasi Selesai" else "Sinkronisasi Gagal",
                    msg,
                    if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                )
            }
        }
    }

    val handleChooseFolderClick: () -> Unit = {
        pendingExportAfterFolderPick = false
        try {
            folderPickerLauncher.launch(null)
        } catch (e: Exception) {
            notifyUser(
                "Gagal Membuka Pemilih Folder",
                e.localizedMessage ?: "Pengelola folder tidak tersedia.",
                GlassBannerType.ERROR
            )
        }
    }

    val handleExportClick: () -> Unit = {
        if (uiState.backupFolderUri.isNullOrBlank()) {
            pendingExportAfterFolderPick = true
            try {
                folderPickerLauncher.launch(null)
            } catch (e: Exception) {
                pendingExportAfterFolderPick = false
                notifyUser(
                    "Gagal Membuka Pemilih Folder",
                    e.localizedMessage ?: "Pengelola folder tidak tersedia.",
                    GlassBannerType.ERROR
                )
            }
        } else {
            viewModel.exportBackupToSelectedFolder(context) { success, msg, entry ->
                if (success && entry != null) {
                    showExportSuccessEntry = entry
                    onShowFeedback(msg)
                } else {
                    notifyUser("Ekspor Gagal", msg, GlassBannerType.ERROR)
                }
            }
        }
    }

    val handleShareLatestClick: () -> Unit = {
        val hasExistingEntry = uiState.lastExportedBackupEntry != null || uiState.exportedBackups.isNotEmpty()
        if (hasExistingEntry || !uiState.backupFolderUri.isNullOrBlank()) {
            viewModel.shareLastBackup(context)
        } else {
            handleExportClick()
        }
    }

    val handleSelectBackupEntry: (BackupFileEntry) -> Unit = { entry ->
        viewModel.readBackupEntryForRestore(context, entry) { parseResult ->
            parseResult.fold(
                onSuccess = { payload ->
                    pendingRestorePayload = payload
                    restoreModeCleanReplace = false
                    showRestoreDialog = true
                },
                onFailure = { err ->
                    notifyUser(
                        "File Tidak Valid",
                        err.localizedMessage ?: err.message ?: "Format JSON cadangan tidak dikenali.",
                        GlassBannerType.ERROR
                    )
                }
            )
        }
    }

    val handleRestorePickerClick: () -> Unit = {
        try {
            filePickerLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
        } catch (e: Exception) {
            notifyUser(
                "Gagal Membuka File",
                e.localizedMessage ?: "Pengelola file tidak tersedia.",
                GlassBannerType.ERROR
            )
        }
    }

    val handleDownloadEndpointClick: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!openExternalUrl(context, ENDPOINT_DOWNLOAD_URL)) {
            notifyUser(
                "Browser Tidak Tersedia",
                "Tidak dapat membuka browser. Salin tautan $ENDPOINT_DOWNLOAD_URL secara manual.",
                GlassBannerType.ERROR
            )
        }
    }

    val handleCopyEndpointUrlClick: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        clipboardManager.setText(AnnotatedString(ENDPOINT_DOWNLOAD_URL))
        onShowFeedback("Tautan endpoint disalin")
        notifyUser(
            "Tautan Disalin",
            "$ENDPOINT_DOWNLOAD_URL siap ditempel.",
            GlassBannerType.SUCCESS
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 760.dp

        if (isWideScreen) {
            // Canonical 2-Pane Layout on Tablets / Wide Screens (Cadangan first, REST API second)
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
                        .padding(top = 8.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BackupHeroSummaryCard(uiState = uiState)
                    BackupExportCard(
                        isExporting = uiState.isExportingBackup,
                        backupFolderUri = uiState.backupFolderUri,
                        backupFolderLabel = uiState.backupFolderLabel,
                        isFolderPermissionLost = uiState.isBackupFolderPermissionLost,
                        onChooseFolderClick = handleChooseFolderClick,
                        onExportClick = handleExportClick,
                        onShareClick = handleShareLatestClick
                    )
                    BackupRestoreCard(
                        isRestoring = uiState.isRestoringBackup,
                        backupFolderUri = uiState.backupFolderUri,
                        backupFolderLabel = uiState.backupFolderLabel,
                        isFolderPermissionLost = uiState.isBackupFolderPermissionLost,
                        isLoadingFiles = uiState.isLoadingBackupFiles,
                        backupFiles = uiState.exportedBackups,
                        onRestoreClick = handleRestorePickerClick,
                        onSelectBackupFile = handleSelectBackupEntry,
                        onShareBackupFile = { entry -> viewModel.shareBackupEntry(context, entry) },
                        onDeleteBackupFile = { entry -> pendingDeleteEntry = entry }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    RestApiHeroStatusCard(uiState = uiState, isConfigured = isConfigured)
                    AnimatedVisibility(
                        visible = !isConfigured,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        EndpointDownloadGuideCard(
                            onDownloadEndpointClick = handleDownloadEndpointClick,
                            onCopyEndpointUrlClick = handleCopyEndpointUrlClick
                        )
                    }
                    CloudSyncActionsCard(
                        isSyncing = uiState.isMysqlSyncing,
                        lastSyncStatus = uiState.mysqlLastSyncStatus,
                        onFullSync = handleFullSyncClick,
                        onUploadClick = {
                            if (uiState.mysqlApiUrl.isBlank()) {
                                notifyUser("Server Belum Siap", "Simpan URL REST API terlebih dahulu.", GlassBannerType.INFO)
                            } else {
                                showUploadConfirmDialog = true
                            }
                        },
                        onDownloadClick = {
                            if (uiState.mysqlApiUrl.isBlank()) {
                                notifyUser("Server Belum Siap", "Simpan URL REST API terlebih dahulu.", GlassBannerType.INFO)
                            } else {
                                showDownloadConfirmDialog = true
                            }
                        }
                    )
                    RestApiConfigCard(
                        apiUrl = apiUrl,
                        apiKey = apiKey,
                        autoSync = autoSync,
                        isAdmin = isAdmin,
                        isConfigUnlocked = isConfigUnlocked,
                        isApiKeyVisible = isApiKeyVisible,
                        isTesting = uiState.isMysqlTesting,
                        onApiUrlChanged = { apiUrl = it },
                        onApiKeyChanged = { apiKey = it },
                        onToggleApiKeyVisibility = { isApiKeyVisible = !isApiKeyVisible },
                        onAutoSyncChanged = { autoSync = it },
                        onUnlockClick = {
                            pendingAdminAction = { isConfigUnlocked = true }
                            showAdminPinDialog = true
                        },
                        onRelockClick = { isConfigUnlocked = false },
                        onResetClick = { runWithAdminPin { showResetConfirmDialog = true } },
                        onTestClick = handleTestClick,
                        onSaveClick = handleSaveClick
                    )
                }
            }
        } else {
            // Compact/Medium Screen: Clean Segmented Pill Tabs + Centered Column
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RestApiBackupSegmentedTabs(
                    selectedTab = activeSubTab,
                    isApiConfigured = isConfigured,
                    hasLastBackup = uiState.lastBackupFileName.isNotBlank() || uiState.exportedBackups.isNotEmpty(),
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
                    label = "MysqlBackupSubTabAnim",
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
                            .padding(top = 6.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (tab == 0) {
                            BackupHeroSummaryCard(uiState = uiState)
                            BackupExportCard(
                                isExporting = uiState.isExportingBackup,
                                backupFolderUri = uiState.backupFolderUri,
                                backupFolderLabel = uiState.backupFolderLabel,
                                isFolderPermissionLost = uiState.isBackupFolderPermissionLost,
                                onChooseFolderClick = handleChooseFolderClick,
                                onExportClick = handleExportClick,
                                onShareClick = handleShareLatestClick
                            )
                            BackupRestoreCard(
                                isRestoring = uiState.isRestoringBackup,
                                backupFolderUri = uiState.backupFolderUri,
                                backupFolderLabel = uiState.backupFolderLabel,
                                isFolderPermissionLost = uiState.isBackupFolderPermissionLost,
                                isLoadingFiles = uiState.isLoadingBackupFiles,
                                backupFiles = uiState.exportedBackups,
                                onRestoreClick = handleRestorePickerClick,
                                onSelectBackupFile = handleSelectBackupEntry,
                                onShareBackupFile = { entry -> viewModel.shareBackupEntry(context, entry) },
                                onDeleteBackupFile = { entry -> pendingDeleteEntry = entry }
                            )
                        } else {
                            RestApiHeroStatusCard(uiState = uiState, isConfigured = isConfigured)
                            AnimatedVisibility(
                                visible = !isConfigured,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                EndpointDownloadGuideCard(
                                    onDownloadEndpointClick = handleDownloadEndpointClick,
                                    onCopyEndpointUrlClick = handleCopyEndpointUrlClick
                                )
                            }
                            CloudSyncActionsCard(
                                isSyncing = uiState.isMysqlSyncing,
                                lastSyncStatus = uiState.mysqlLastSyncStatus,
                                onFullSync = handleFullSyncClick,
                                onUploadClick = {
                                    if (uiState.mysqlApiUrl.isBlank()) {
                                        notifyUser("Server Belum Siap", "Simpan URL REST API terlebih dahulu.", GlassBannerType.INFO)
                                    } else {
                                        showUploadConfirmDialog = true
                                    }
                                },
                                onDownloadClick = {
                                    if (uiState.mysqlApiUrl.isBlank()) {
                                        notifyUser("Server Belum Siap", "Simpan URL REST API terlebih dahulu.", GlassBannerType.INFO)
                                    } else {
                                        showDownloadConfirmDialog = true
                                    }
                                }
                            )
                            RestApiConfigCard(
                                apiUrl = apiUrl,
                                apiKey = apiKey,
                                autoSync = autoSync,
                                isAdmin = isAdmin,
                                isConfigUnlocked = isConfigUnlocked,
                                isApiKeyVisible = isApiKeyVisible,
                                isTesting = uiState.isMysqlTesting,
                                onApiUrlChanged = { apiUrl = it },
                                onApiKeyChanged = { apiKey = it },
                                onToggleApiKeyVisibility = { isApiKeyVisible = !isApiKeyVisible },
                                onAutoSyncChanged = { autoSync = it },
                                onUnlockClick = {
                                    pendingAdminAction = { isConfigUnlocked = true }
                                    showAdminPinDialog = true
                                },
                                onRelockClick = { isConfigUnlocked = false },
                                onResetClick = { runWithAdminPin { showResetConfirmDialog = true } },
                                onTestClick = handleTestClick,
                                onSaveClick = handleSaveClick
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    showExportSuccessEntry?.let { entry ->
        ExportBackupSuccessDialog(
            fileName = entry.name,
            sizeBytes = entry.sizeBytes,
            folderLabel = uiState.backupFolderLabel,
            onDismiss = { showExportSuccessEntry = null },
            onShare = {
                showExportSuccessEntry = null
                viewModel.shareBackupEntry(context, entry)
            }
        )
    }

    pendingDeleteEntry?.let { entry ->
        DeleteBackupFileConfirmDialog(
            entry = entry,
            onDismiss = { pendingDeleteEntry = null },
            onConfirm = {
                val target = entry
                pendingDeleteEntry = null
                viewModel.deleteBackupEntry(context, target) { success, msg ->
                    notifyUser(
                        if (success) "File Dihapus" else "Gagal Menghapus",
                        msg,
                        if (success) GlassBannerType.INFO else GlassBannerType.ERROR
                    )
                }
            }
        )
    }

    if (showRestoreDialog && pendingRestorePayload != null) {
        val payload = pendingRestorePayload!!
        RestoreBackupConfirmDialog(
            payload = payload,
            cleanReplace = restoreModeCleanReplace,
            onModeChanged = { restoreModeCleanReplace = it },
            onDismiss = {
                showRestoreDialog = false
                pendingRestorePayload = null
            },
            onConfirm = {
                showRestoreDialog = false
                if (!isAdmin && onVerifyAdminPin != null) {
                    showAdminPinDialogForRestore = true
                } else {
                    viewModel.restoreLocalBackup(payload, restoreModeCleanReplace) { success, msg ->
                        onShowFeedback(msg)
                        notifyUser(
                            if (success) "Pemulihan Berhasil" else "Pemulihan Gagal",
                            msg,
                            if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                        )
                        pendingRestorePayload = null
                    }
                }
            }
        )
    }

    if (showAdminPinDialogForRestore) {
        AdminPinPromptDialog(
            actionTitle = "Otorisasi Pemulihan",
            actionDescription = "Masukkan PIN Admin untuk memulihkan database lokal:",
            onDismiss = {
                showAdminPinDialogForRestore = false
                pendingRestorePayload = null
            },
            onVerify = { pin -> onVerifyAdminPin?.invoke(pin) ?: false },
            onSuccess = {
                showAdminPinDialogForRestore = false
                val payload = pendingRestorePayload
                if (payload != null) {
                    viewModel.restoreLocalBackup(payload, restoreModeCleanReplace) { success, msg ->
                        onShowFeedback(msg)
                        notifyUser(
                            if (success) "Pemulihan Berhasil" else "Pemulihan Gagal",
                            msg,
                            if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                        )
                        pendingRestorePayload = null
                    }
                }
            }
        )
    }

    testDialogMessage?.let { (isSuccess, message) ->
        ConnectionTestResultDialog(
            isSuccess = isSuccess,
            message = message,
            onDismiss = { testDialogMessage = null }
        )
    }

    if (showUploadConfirmDialog) {
        CloudSyncConfirmDialog(
            title = "Upload ke Server?",
            message = "Kirim seluruh data lokal saat ini ke server MySQL Anda?",
            confirmLabel = "Upload",
            confirmColor = IosBlue,
            onDismiss = { showUploadConfirmDialog = false },
            onConfirm = {
                showUploadConfirmDialog = false
                viewModel.uploadAllToMysql { success, msg ->
                    onShowFeedback(msg)
                    notifyUser(
                        if (success) "Upload Selesai" else "Upload Gagal",
                        msg,
                        if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                    )
                }
            }
        )
    }

    if (showDownloadConfirmDialog) {
        CloudSyncConfirmDialog(
            title = "Download dari Server?",
            message = "Unduh dan gabungkan data dari server MySQL ke perangkat ini?",
            confirmLabel = "Download",
            confirmColor = IosCyanDark,
            onDismiss = { showDownloadConfirmDialog = false },
            onConfirm = {
                showDownloadConfirmDialog = false
                viewModel.downloadAllFromMysql { success, msg ->
                    onShowFeedback(msg)
                    notifyUser(
                        if (success) "Download Selesai" else "Download Gagal",
                        msg,
                        if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                    )
                }
            }
        )
    }

    if (showAdminPinDialog) {
        AdminPinPromptDialog(
            actionTitle = "Otorisasi PIN Admin",
            actionDescription = "Masukkan PIN Admin untuk mengubah pengaturan REST API:",
            onDismiss = {
                showAdminPinDialog = false
                pendingAdminAction = null
            },
            onVerify = { pin -> onVerifyAdminPin?.invoke(pin) ?: false },
            onSuccess = {
                showAdminPinDialog = false
                isConfigUnlocked = true
                val act = pendingAdminAction
                pendingAdminAction = null
                act?.invoke()
            }
        )
    }

    if (showResetConfirmDialog) {
        ResetMysqlConfigDialog(
            onDismiss = { showResetConfirmDialog = false },
            onConfirm = {
                showResetConfirmDialog = false
                viewModel.resetMysqlToEmbeddedDefaults {
                    apiUrl = ""
                    apiKey = ""
                    onShowFeedback("Konfigurasi REST API dikosongkan")
                    notifyUser("Konfigurasi Direset", "URL & Key REST API dikosongkan.", GlassBannerType.INFO)
                }
            }
        )
    }
}
