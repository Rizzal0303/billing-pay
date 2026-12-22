package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.auth.AppThemeMode
import com.example.data.auth.AppThemeStyle
import com.example.data.local.entity.StaffEntity
import com.example.printer.EscPosHelper
import com.example.printer.PrinterStatus
import com.example.ui.components.AdaptiveCenteredBox
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.AdminPinPromptDialog
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechTransitions
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.adaptiveFloatingOverlayBottomOffset
import com.example.ui.customers.CustomerListScreen
import com.example.ui.customers.CustomerViewModel
import com.example.ui.settings.tabs.*
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    isAdmin: Boolean = true,
    currentStaff: StaffEntity? = null,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    themeStyle: AppThemeStyle = AppThemeStyle.EDITORIAL_EMERALD,
    onThemeModeChanged: ((AppThemeMode) -> Unit)? = null,
    onThemeStyleChanged: ((AppThemeStyle) -> Unit)? = null,
    onLogout: (() -> Unit)? = null,
    onPinUpdated: ((String) -> Unit)? = null,
    onStaffProfileUpdated: ((StaffEntity) -> Unit)? = null,
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null,
    customerViewModel: CustomerViewModel? = null,
    onNavigateToCashier: ((Long) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var previewReceiptData by remember { mutableStateOf<EscPosHelper.ReceiptData?>(null) }
    var saveFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var staffForPinChange by remember { mutableStateOf<StaffEntity?>(null) }
    var isElevatedByPin by remember { mutableStateOf(false) }
    var showAdminPinDialogForTab by remember { mutableStateOf<Int?>(null) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    val appName = stringResource(R.string.app_name)

    val liveStaff = remember(uiState.staffList, currentStaff) {
        uiState.staffList.firstOrNull { it.id == currentStaff?.id }
            ?: uiState.staffList.firstOrNull { it.username.equals(currentStaff?.username, ignoreCase = true) }
            ?: currentStaff
    }
    val displayStaffName = liveStaff?.name?.trim()?.ifBlank { null }
        ?: currentStaff?.name?.trim()?.ifBlank { null }
        ?: if (isAdmin) "Admin" else "Petugas"

    val context = LocalContext.current
    val waTemplateConfig by com.example.util.WhatsAppTemplateManager.observeConfig(context).collectAsState()

    val tabTitles = listOf(
        "Printer & Struk",
        "Paket Layanan",
        "Staf & Kasir",
        "Laporan Keuangan",
        "Cadangan & REST API",
        "QRIS & Template WA",
        "Profil Akun",
        "Catatan Pengeluaran",
        "Data Pelanggan"
    )

    if (showAdminPinDialogForTab != null) {
        val tabIdx = showAdminPinDialogForTab ?: 1
        AdminPinPromptDialog(
            actionTitle = "Otorisasi ${tabTitles.getOrElse(tabIdx) { "Menu" }}",
            actionDescription = "Masukkan PIN Admin untuk membuka menu ini:",
            onDismiss = { showAdminPinDialogForTab = null },
            onVerify = { pin -> onVerifyAdminPin?.invoke(pin) ?: false },
            onSuccess = {
                val targetTab = showAdminPinDialogForTab
                isElevatedByPin = true
                showAdminPinDialogForTab = null
                if (targetTab != null) {
                    viewModel.setTab(targetTab)
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(IosRose.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = IosRose, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Keluar Akun?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp)
                }
            },
            text = {
                Text(
                    text = "Keluar dari akun $displayStaffName? Anda perlu masuk kembali dengan PIN.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IosRose,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Keluar", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            themeStyle = themeStyle,
            themeMode = themeMode,
            onThemeStyleChanged = onThemeStyleChanged,
            onThemeModeChanged = onThemeModeChanged,
            onDismiss = { explicitConfirm, changed, appliedLabel ->
                showThemeDialog = false
                if (changed) {
                    saveFeedbackMessage = "Tema diterapkan: $appliedLabel"
                } else if (explicitConfirm) {
                    saveFeedbackMessage = "Tema aktif: $appliedLabel"
                }
            }
        )
    }

    val hasAdminAccess = isAdmin || isElevatedByPin

    var lastActiveTab by remember { mutableIntStateOf(0) }
    if (uiState.currentTab in tabTitles.indices) {
        lastActiveTab = uiState.currentTab
    }
    val inSubScreen = uiState.currentTab in 0..8

    AnimatedContent(
        targetState = inSubScreen,
        transitionSpec = {
            FintechTransitions.detailTransform(forward = targetState)
        },
        label = "SettingsMainSubTransition"
    ) { showingSubScreen ->
        if (showingSubScreen) {
            val activeTab = if (uiState.currentTab in tabTitles.indices) uiState.currentTab else lastActiveTab

            if (activeTab == 8 && customerViewModel != null) {
                CustomerListScreen(
                    viewModel = customerViewModel,
                    isAdmin = isAdmin,
                    isTechnician = false,
                    currentStaff = liveStaff,
                    onVerifyAdminPin = onVerifyAdminPin,
                    onNavigateToCashier = onNavigateToCashier,
                    onBackClick = { viewModel.setTab(-1) }
                )
            } else {
            BackHandler(enabled = true) {
                viewModel.setTab(-1)
            }

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    AdaptiveThemeTopBar(
                        navigationIcon = {
                            GlassCircleIconButton(
                                onClick = { viewModel.setTab(-1) },
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali ke Pengaturan",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .testTag("settings_subscreen_back_btn")
                            )
                        },
                        title = {
                            Column {
                                Text(
                                    text = tabTitles.getOrElse(activeTab) { "Pengaturan" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = displayStaffName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    )
                },
                containerColor = Color.Transparent
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            FintechTransitions.tabTransform(forward = targetState > initialState)
                        },
                        label = "SettingsTabTransition",
                        modifier = Modifier.fillMaxSize()
                    ) { currentTab ->
                        when (currentTab) {
                            0 -> PrinterSettingsTab(
                                viewModel = viewModel,
                                uiState = uiState,
                                onShowFeedback = { saveFeedbackMessage = it }
                            )
                            1 -> PackagesSettingsTab(
                                viewModel = viewModel,
                                uiState = uiState,
                                isAdmin = isAdmin
                            )
                            2 -> if (hasAdminAccess) {
                                StaffSettingsTab(
                                    viewModel = viewModel,
                                    uiState = uiState,
                                    isAdmin = isAdmin,
                                    onOpenChangePin = { staff -> staffForPinChange = staff },
                                    onShowFeedback = { saveFeedbackMessage = it }
                                )
                            } else {
                                AdminOnlyAccessView(
                                    tabName = "Staf & Kasir",
                                    onUnlockWithPin = { showAdminPinDialogForTab = 2 }
                                )
                            }
                            3 -> FinancialReportsTab(
                                viewModel = viewModel,
                                uiState = uiState,
                                onPreviewReceipt = { previewReceiptData = it }
                            )
                            4 -> if (hasAdminAccess) {
                                MysqlSettingsTab(
                                    viewModel = viewModel,
                                    uiState = uiState,
                                    isAdmin = hasAdminAccess,
                                    onShowFeedback = { saveFeedbackMessage = it },
                                    onVerifyAdminPin = onVerifyAdminPin
                                )
                            } else {
                                AdminOnlyAccessView(
                                    tabName = "Cadangan & REST API",
                                    onUnlockWithPin = { showAdminPinDialogForTab = 4 }
                                )
                            }
                            5 -> QrisSettingsTab(
                                viewModel = viewModel,
                                qrisConfig = uiState.qrisConfig,
                                onShowFeedback = { saveFeedbackMessage = it },
                                uiState = uiState
                            )
                            6 -> ProfileSettingsTab(
                                staff = liveStaff,
                                viewModel = viewModel,
                                onProfileSaved = { updatedStaff ->
                                    if (currentStaff?.id == updatedStaff.id) {
                                        onStaffProfileUpdated?.invoke(updatedStaff)
                                    }
                                },
                                onShowFeedback = { saveFeedbackMessage = it }
                            )
                            7 -> if (hasAdminAccess) {
                                ExpensesSettingsTab(
                                    viewModel = viewModel,
                                    uiState = uiState,
                                    currentStaffName = displayStaffName,
                                    onShowFeedback = { saveFeedbackMessage = it }
                                )
                            } else {
                                AdminOnlyAccessView(
                                    tabName = "Catatan Pengeluaran",
                                    onUnlockWithPin = { showAdminPinDialogForTab = 7 }
                                )
                            }
                        }
                    }
                }
            }
            }
        } else {
            if (onBackClick != null) {
                BackHandler(enabled = true) {
                    onBackClick.invoke()
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    AdaptiveThemeTopBar(
                        hasOverlapHeaderBelow = true,
                        title = {
                            Text(
                                text = "Pengaturan",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    )
                },
                containerColor = Color.Transparent
            ) { innerPadding ->
                val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)
                val maxContentWidth = 840.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = bottomClearance)
                    ) {
                    // Profile Summary Card (Full-bleed Argon overlap)
                    item {
                        val isStaffAdmin = liveStaff?.role.equals("ADMIN", ignoreCase = true)
                        val roleAccent = when {
                            isStaffAdmin -> IosIndigo
                            liveStaff?.role.equals("TEKNISI", ignoreCase = true) -> IosEmerald
                            else -> IosBlue
                        }
                        ArgonOverlapHeaderBackdrop(
                            maxContentWidth = maxContentWidth,
                            horizontalPadding = 16.dp,
                            topPadding = 8.dp,
                            backdropHeight = 52.dp
                        ) {
                        CrispCard(
                            onClick = { viewModel.setTab(6) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_profile_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(roleAccent, IosCyanDark))
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = displayStaffName.take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayStaffName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = buildString {
                                                append("@${liveStaff?.username ?: "admin"}")
                                                val phoneText = liveStaff?.phone?.trim().orEmpty()
                                                if (phoneText.isNotEmpty()) {
                                                    append(" • ")
                                                    append(phoneText)
                                                }
                                            },
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = roleAccent.copy(alpha = 0.14f),
                                            modifier = Modifier.testTag("settings_header_role_badge")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .background(roleAccent, CircleShape)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = if (isAdmin) "ADMIN" else (liveStaff?.role ?: "KASIR"),
                                                    color = roleAccent,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "Edit Profil",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FintechCrispTheme.colors.accentContent
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Buka Profil Akun",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        }
                    }

                    // SECTION 1: MANAJEMEN STAF (khusus Admin)
                    if (isAdmin) {
                        item {
                            AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            Column {
                                SettingsSectionHeader("MANAJEMEN STAF")
                                SettingsGroupCard {
                                    SettingsMenuItem(
                                        icon = Icons.Default.Badge,
                                        iconTint = IosBlue,
                                        iconBackground = IosBlueLight,
                                        title = "Staf & Kasir",
                                        subtitle = "${uiState.staffList.count { !it.role.equals("ADMIN", ignoreCase = true) }} petugas operasional",
                                        testTag = "settings_menu_staff",
                                        onClick = { viewModel.setTab(2) }
                                    )
                                }
                            }
                            }
                        }
                    }

                    // SECTION 2: OPERASIONAL & LAPORAN
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column {
                            SettingsSectionHeader("OPERASIONAL & LAPORAN")
                            SettingsGroupCard {
                                SettingsMenuItem(
                                    icon = Icons.Default.Print,
                                    iconTint = IosCyanDark,
                                    iconBackground = IosCyanLight,
                                    title = "Printer & Struk",
                                    subtitle = if (uiState.printerStatus is PrinterStatus.Connected) "Thermal terhubung" else "Bluetooth & profil struk",
                                    trailingBadge = {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (uiState.printerStatus is PrinterStatus.Connected) IosEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (uiState.printerStatus is PrinterStatus.Connected) "Aktif" else "Bluetooth",
                                                color = if (uiState.printerStatus is PrinterStatus.Connected) IosEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    },
                                    testTag = "settings_menu_printer",
                                    onClick = { viewModel.setTab(0) }
                                )

                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                    modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                                )

                                SettingsMenuItem(
                                    icon = Icons.Default.QrCodeScanner,
                                    iconTint = IosCyanDark,
                                    iconBackground = IosCyanLight,
                                    title = "QRIS & Template WA",
                                    subtitle = buildString {
                                        append(if (uiState.qrisConfig.isCustomUploaded) uiState.qrisConfig.merchantName else "QRIS dinamis")
                                        append(" • ")
                                        append(if (waTemplateConfig.hasAnyCustomTemplate) "WA Kustom" else "WA Bawaan")
                                    },
                                    trailingBadge = {
                                        val hasCustom = uiState.qrisConfig.isCustomUploaded || waTemplateConfig.hasAnyCustomTemplate
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (hasCustom) IosEmerald.copy(alpha = 0.14f) else IosCyan.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = if (hasCustom) "Kustom" else "QRIS + WA",
                                                color = if (hasCustom) IosEmerald else IosCyanDark,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    },
                                    testTag = "settings_menu_qris",
                                    onClick = { viewModel.setTab(5) }
                                )

                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                    modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                                )

                                SettingsMenuItem(
                                    icon = Icons.Default.Assessment,
                                    iconTint = IosEmerald,
                                    iconBackground = IosEmeraldLight,
                                    title = "Laporan Keuangan",
                                    subtitle = "Hari ini ${EscPosHelper.formatRupiah(uiState.reportData.todayRevenue)} • ${uiState.reportData.transactionCount} trx",
                                    trailingBadge = {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = IosEmerald.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Harian & Rekap",
                                                color = IosEmerald,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    },
                                    testTag = "settings_menu_reports",
                                    onClick = { viewModel.setTab(3) }
                                )

                                if (isAdmin) {
                                    val monthlyExpenseSummary = remember(uiState.expenses) {
                                        val (mStart, mEnd) = com.example.ui.settings.reports.ReportCalculator.getPeriodBounds(
                                            type = com.example.ui.settings.reports.ReportPeriodType.MONTHLY,
                                            offset = 0,
                                            nowMillis = System.currentTimeMillis()
                                        )
                                        val monthList = uiState.expenses.filter { it.expenseDate in mStart..mEnd }
                                        monthList.sumOf { it.amount } to monthList.size
                                    }
                                    HorizontalDivider(
                                        thickness = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                        modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                                    )

                                    SettingsMenuItem(
                                        icon = Icons.Default.ReceiptLong,
                                        iconTint = DangerRed,
                                        iconBackground = DangerRed.copy(alpha = 0.14f),
                                        title = "Catatan Pengeluaran",
                                        subtitle = "Bulan ini ${EscPosHelper.formatRupiah(monthlyExpenseSummary.first)} • ${monthlyExpenseSummary.second} catatan",
                                        trailingBadge = {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = DangerRed.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = "Khusus Admin",
                                                    color = DangerRed,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                                )
                                            }
                                        },
                                        testTag = "settings_menu_expenses",
                                        onClick = { viewModel.setTab(7) }
                                    )
                                }
                            }
                        }
                        }
                    }

                    // SECTION 3: DATA MASTER
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column {
                            SettingsSectionHeader("DATA MASTER")
                            SettingsGroupCard {
                                SettingsMenuItem(
                                    icon = Icons.Default.People,
                                    iconTint = IosBlue,
                                    iconBackground = IosBlueLight,
                                    title = "Data Pelanggan",
                                    subtitle = "${uiState.customerCount} pelanggan terdaftar",
                                    testTag = "settings_menu_customers",
                                    onClick = { viewModel.setTab(8) }
                                )

                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                    modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                                )

                                SettingsMenuItem(
                                    icon = Icons.Default.Speed,
                                    iconTint = IosIndigo,
                                    iconBackground = Color(0xFFF3E8FF),
                                    title = "Paket WiFi & Layanan",
                                    subtitle = "${uiState.packages.size} paket aktif",
                                    testTag = "settings_menu_packages",
                                    onClick = { viewModel.setTab(1) }
                                )
                            }
                        }
                        }
                    }

                    // SECTION 4: DATABASE & TAMPILAN
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column {
                            SettingsSectionHeader("SISTEM & TAMPILAN")
                            SettingsGroupCard {
                                val isApiConfigured = uiState.mysqlApiUrl.isNotBlank() || uiState.mysqlPublicUrl.isNotBlank()
                                SettingsMenuItem(
                                    icon = Icons.Default.CloudSync,
                                    iconTint = IosEmerald,
                                    iconBackground = IosEmeraldLight,
                                    title = "Cadangan & REST API",
                                    subtitle = if (uiState.lastBackupFileName.isNotBlank()) {
                                        "Cadangan: ${uiState.lastBackupFileName}"
                                    } else {
                                        "Ekspor JSON lokal & sinkronisasi MySQL"
                                    },
                                    trailingBadge = {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isApiConfigured) IosEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (isApiConfigured) "Terhubung" else "Lokal",
                                                color = if (isApiConfigured) IosEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    },
                                    testTag = "settings_menu_mysql",
                                    onClick = {
                                        if (hasAdminAccess) {
                                            viewModel.setTab(4)
                                        } else {
                                            showAdminPinDialogForTab = 4
                                        }
                                    }
                                )

                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f),
                                    modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                                )

                                val modeShortLabel = when (themeMode) {
                                    AppThemeMode.SYSTEM -> "Otomatis"
                                    AppThemeMode.LIGHT -> "Terang"
                                    AppThemeMode.DARK -> "Gelap"
                                }
                                val activeSwatch = themeStylePreviewColors(themeStyle)
                                SettingsMenuItem(
                                    icon = Icons.Default.Palette,
                                    iconTint = MaterialTheme.colorScheme.primary,
                                    iconBackground = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    title = "Tema Tampilan",
                                    subtitle = "${themeStyle.title} • $modeShortLabel",
                                    trailingBadge = {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                                            modifier = Modifier.testTag("settings_active_theme_badge")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.linearGradient(
                                                                listOf(activeSwatch.first, activeSwatch.second)
                                                            )
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = themeStyle.title,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    },
                                    testTag = "settings_menu_theme_mode",
                                    onClick = { showThemeDialog = true }
                                )
                            }
                        }
                        }
                    }

                    // SECTION 5: AKUN & KELUAR
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        SettingsGroupCard {
                            SettingsMenuItem(
                                icon = Icons.Default.Logout,
                                iconTint = IosRose,
                                iconBackground = IosRoseLight,
                                title = "Keluar dari Akun",
                                titleColor = IosRose,
                                subtitle = "Akhiri sesi petugas saat ini",
                                testTag = "settings_menu_logout",
                                onClick = { showLogoutDialog = true }
                            )
                        }
                        }
                    }

                    // Footer Branding
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 12.dp)
                                .testTag("settings_about_footer"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "$appName • Versi ${BuildConfig.VERSION_NAME}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Copyright © M Rizzal Pratama",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                            )
                        }
                        }
                    }
                }
                }
            }
        }
    }

    staffForPinChange?.let { targetStaff ->
        ChangePinDialog(
            staff = targetStaff,
            onDismiss = { staffForPinChange = null },
            onSave = { newPin ->
                viewModel.updateStaffPin(targetStaff.id, newPin) {
                    saveFeedbackMessage = "PIN ${targetStaff.name} diperbarui"
                    if (targetStaff.id == currentStaff?.id) {
                        onPinUpdated?.invoke(newPin)
                    }
                }
                staffForPinChange = null
            }
        )
    }

    previewReceiptData?.let { data ->
        ReceiptPreviewDialog(
            receiptData = data,
            onDismiss = { previewReceiptData = null },
            onPrintAgain = {
                viewModel.printTestReceipt()
            }
        )
    }

    saveFeedbackMessage?.let { msg ->
        LaunchedEffect(msg) {
            kotlinx.coroutines.delay(2500)
            saveFeedbackMessage = null
        }
        val crispColors = FintechCrispTheme.colors
        val toastBottomOffset = adaptiveFloatingOverlayBottomOffset(baseDockedBottom = 20.dp)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = toastBottomOffset, start = 20.dp, end = 20.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            CrispCard(
                cornerRadius = 12.dp,
                tintColor = if (crispColors.isGlassStyle) crispColors.elevatedFill else MaterialTheme.colorScheme.surface,
                modifier = Modifier.testTag("settings_feedback_toast")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = IosEmerald, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = msg, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

