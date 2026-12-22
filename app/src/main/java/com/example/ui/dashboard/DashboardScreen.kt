package com.example.ui.dashboard

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.sync.MysqlSyncManager
import com.example.data.sync.NetworkMonitor
import com.example.printer.EscPosHelper
import com.example.ui.components.AdaptiveCenteredBox
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.AnimatedRollingCurrency
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.components.CrispListGroup
import com.example.ui.components.EditorialLedgerKpiPanel
import com.example.ui.components.FintechHeroCard
import com.example.ui.components.GlassSectionHeader
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LocalTopBarOnColoredHeader
import com.example.ui.components.MonthlyTrendGlassCard
import com.example.ui.components.PullRefreshWrapper
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.StatCard
import com.example.ui.components.SyncStatusBottomSheet
import com.example.ui.components.SyncStatusChip
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeIconBadge
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.UserProfileBottomSheet
import com.example.ui.components.bouncyClick
import com.example.ui.theme.*
import com.example.util.MapsHelper
import com.example.util.WhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    currentStaff: StaffEntity? = null,
    onNavigateToCashier: (Long?) -> Unit,
    onNavigateToCustomers: () -> Unit,
    onNavigateToPrinterSettings: () -> Unit,
    onNavigateToMysqlSettings: () -> Unit = onNavigateToPrinterSettings,
    onNavigateToReports: () -> Unit,
    onNavigateToExpenses: (() -> Unit)? = null,
    onNavigateToSettlement: (() -> Unit)? = null,
    onNavigateToProfileSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    networkMonitor: NetworkMonitor? = null,
    mysqlSyncManager: MysqlSyncManager? = null,
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val glassNotifier = com.example.ui.components.LocalGlassNotifier.current
    var previewReceiptData by remember { mutableStateOf<EscPosHelper.ReceiptData?>(null) }
    var isRevenueMasked by remember { mutableStateOf(true) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSyncStatusSheet by remember { mutableStateOf(false) }
    val isAdmin = currentStaff?.role?.equals("ADMIN", ignoreCase = true) == true

    // Animasi pendapatan, progres & grafik tren hanya dijalankan saat aplikasi pertama kali dibuka saja
    val shouldPlayRevenueIntro = remember { !DashboardViewModel.hasPlayedRevenueIntroThisLaunch }
    val shouldPlayProgressIntro = remember { !DashboardViewModel.hasPlayedProgressIntroThisLaunch }
    val shouldPlayTrendIntro = remember { !DashboardViewModel.hasPlayedTrendIntroThisLaunch }

    val isDark = isAppDarkTheme()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AdaptiveThemeTopBar(
                hasOverlapHeaderBelow = true,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(11.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.netplus_icon_custom),
                                contentDescription = "Logo Netplus",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Netplus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 17.sp,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = if (uiState.currentPeriod.isNotBlank()) "Periode ${uiState.currentPeriod}" else "Manajemen Tagihan WiFi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    val onColoredHeader = LocalTopBarOnColoredHeader.current
                    if (networkMonitor != null && mysqlSyncManager != null) {
                        SyncStatusChip(
                            networkMonitor = networkMonitor,
                            mysqlSyncManager = mysqlSyncManager,
                            onClick = { showSyncStatusSheet = true },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }

                    val crispColors = FintechCrispTheme.colors
                    val themeStyle = LocalThemeStyle.current
                    val isGlassChip = crispColors.isGlassStyle && !onColoredHeader
                    val isCarbonPill = themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION && !onColoredHeader
                    val staffName = currentStaff?.name?.trim()?.split(" ")?.firstOrNull()?.ifBlank { null }
                        ?: if (isAdmin) "Admin" else "Kasir"
                    val chipTint = if (onColoredHeader) {
                        if (isAdmin) Color(0xFF93C5FD) else Color(0xFF6EE7B7)
                    } else if (isCarbonPill) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        if (isAdmin) FintechIndigo else SuccessGreen
                    }
                    val profileChipShape = if (isGlassChip || isCarbonPill) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
                    Surface(
                        onClick = { showProfileSheet = true },
                        shape = profileChipShape,
                        color = when {
                            onColoredHeader -> Color.White.copy(alpha = 0.16f)
                            isGlassChip -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
                            isCarbonPill -> crispColors.cardFill
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = when {
                            onColoredHeader -> BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                            isGlassChip -> BorderStroke(
                                1.dp,
                                Brush.verticalGradient(listOf(crispColors.specularBorderTop, crispColors.specularBorderBottom))
                            )
                            isCarbonPill -> BorderStroke(1.dp, crispColors.borderColor)
                            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        },
                        shadowElevation = if (isCarbonPill && !isDark) 2.dp else 0.dp,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("dashboard_user_profile_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(chipTint)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = if (isAdmin) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                                contentDescription = null,
                                tint = chipTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = staffName,
                                color = if (onColoredHeader) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Menu profil akun",
                                tint = if (onColoredHeader) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        PullRefreshWrapper(
            isRefreshing = uiState.isRefreshing,
            onRefresh = {
                viewModel.refreshFromMysql { success, msg ->
                    if (msg.isNotBlank()) {
                        if (glassNotifier != null) {
                            glassNotifier.showRefreshResult(success, msg)
                        } else {
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            modifier = Modifier.padding(innerPadding)
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWide = maxWidth >= 720.dp
                val maxContentWidth = if (isWide) 1040.dp else 640.dp
                val bottomClearance = com.example.ui.components.adaptiveBottomClearance()
                val themeStyle = LocalThemeStyle.current
                val crispColors = FintechCrispTheme.colors

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(crispColors.sectionSpacing),
                    contentPadding = PaddingValues(bottom = bottomClearance)
                ) {
                // 1. Editorial Revenue Ledger Header (Full-bleed Argon overlap backdrop + Hero Card)
                item {
                    ArgonOverlapHeaderBackdrop(
                        maxContentWidth = maxContentWidth,
                        horizontalPadding = 16.dp,
                        topPadding = 8.dp,
                        backdropHeight = 100.dp
                    ) {
                        FintechHeroCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_revenue_banner"),
                            contentPadding = PaddingValues(
                                start = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) 16.dp else 14.dp,
                                end = 14.dp,
                                top = 8.dp,
                                bottom = 12.dp
                            )
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val heroCrisp = FintechCrispTheme.colors
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(heroCrisp.heroDotColor)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "PENDAPATAN BULAN INI",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.currentPeriod.isNotBlank()) {
                                    val periodShape = when (themeStyle) {
                                        com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(4.dp)
                                        com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(6.dp)
                                        else -> RoundedCornerShape(50)
                                    }
                                    Surface(
                                        shape = periodShape,
                                        color = Color.White.copy(alpha = 0.10f),
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f))
                                    ) {
                                        Text(
                                            text = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) {
                                                uiState.currentPeriod.uppercase()
                                            } else {
                                                uiState.currentPeriod
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) MonoFontFamily else PlusJakartaFontFamily
                                            ),
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isRevenueMasked = !isRevenueMasked
                                        }
                                        .testTag("dashboard_toggle_revenue_eye"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isRevenueMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (isRevenueMasked) "Tampilkan pendapatan" else "Sembunyikan pendapatan",
                                                tint = Color.White.copy(alpha = 0.92f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        val heroPillCrisp = FintechCrispTheme.colors
                        val reportsPillShape = when (themeStyle) {
                            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(6.dp)
                            com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(7.dp)
                            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(10.dp)
                            else -> RoundedCornerShape(50)
                        }
                        val showExpensesShortcut = isAdmin && onNavigateToExpenses != null

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                AnimatedContent(
                                    targetState = isRevenueMasked,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                    label = "dashboardRevenueMask"
                                ) { masked ->
                                    if (!masked) {
                                        AnimatedRollingCurrency(
                                            targetAmount = uiState.totalRevenueMonth.toDouble(),
                                            fontSize = 26.sp,
                                            color = Color.White,
                                            animateIntro = shouldPlayRevenueIntro,
                                            isReady = !uiState.isLoading,
                                            onAnimationStarted = { viewModel.markRevenueIntroPlayed() }
                                        )
                                    } else {
                                        Text(
                                            text = "Rp •••••••••",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = MonoFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            if (!showExpensesShortcut) {
                                Surface(
                                    onClick = onNavigateToReports,
                                    shape = reportsPillShape,
                                    color = heroPillCrisp.heroPillBg,
                                    border = BorderStroke(0.8.dp, heroPillCrisp.heroPillText.copy(alpha = 0.36f)),
                                    modifier = Modifier.testTag("dashboard_hero_reports_pill")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) "LAPORAN" else "Laporan",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) MonoFontFamily else PlusJakartaFontFamily
                                            ),
                                            color = heroPillCrisp.heroPillText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Buka Laporan Keuangan",
                                            tint = heroPillCrisp.heroPillText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (showExpensesShortcut) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = onNavigateToReports,
                                    shape = reportsPillShape,
                                    color = heroPillCrisp.heroPillBg,
                                    border = BorderStroke(0.8.dp, heroPillCrisp.heroPillText.copy(alpha = 0.36f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_hero_reports_pill")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BarChart,
                                            contentDescription = null,
                                            tint = heroPillCrisp.heroPillText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) "LAPORAN" else "Laporan",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) MonoFontFamily else PlusJakartaFontFamily
                                            ),
                                            color = heroPillCrisp.heroPillText,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Buka Laporan Keuangan",
                                            tint = heroPillCrisp.heroPillText,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { onNavigateToExpenses?.invoke() },
                                    shape = reportsPillShape,
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.30f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_hero_expenses_pill")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ReceiptLong,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) "PENGELUARAN" else "Pengeluaran",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = if (themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) MonoFontFamily else PlusJakartaFontFamily
                                            ),
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Buka Catatan Pengeluaran",
                                            tint = Color.White.copy(alpha = 0.90f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val totalCustomers = uiState.activeCustomerCount
                        val paidCustomers = uiState.paidCustomerCount
                        val rawProgress = if (totalCustomers > 0) {
                            (paidCustomers.toFloat() / totalCustomers.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        val progressAnim = remember {
                            Animatable(if (shouldPlayProgressIntro) 0f else rawProgress)
                        }
                        var progressIntroFinished by remember { mutableStateOf(!shouldPlayProgressIntro) }

                        LaunchedEffect(rawProgress, uiState.isLoading) {
                            if (uiState.isLoading) return@LaunchedEffect
                            if (!shouldPlayProgressIntro || progressIntroFinished) {
                                progressAnim.snapTo(rawProgress)
                            } else {
                                viewModel.markProgressIntroPlayed()
                                progressAnim.animateTo(
                                    targetValue = rawProgress,
                                    animationSpec = tween(900, easing = FastOutSlowInEasing)
                                )
                                progressIntroFinished = true
                            }
                        }

                        val isCarbonHero = themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION
                        val isSunsetHero = themeStyle == com.example.data.auth.AppThemeStyle.SUNSET_AMBER
                        val heroProgressTint = when (themeStyle) {
                            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> Color(0xFFFF5A26)
                            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> Color(0xFFF59E0B)
                            com.example.data.auth.AppThemeStyle.ARGON -> Color(0xFF22D3EE)
                            else -> Color(0xFF10B981)
                        }
                        val heroPercentTint = when (themeStyle) {
                            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> Color(0xFFFF8F66)
                            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> Color(0xFFFDE68A)
                            com.example.data.auth.AppThemeStyle.ARGON -> Color(0xFFCFFAFE)
                            else -> Color(0xFF34D399)
                        }
                        val progressBarShape = if (isCarbonHero) RoundedCornerShape(2.dp) else RoundedCornerShape(4.dp)

                        if (isSunsetHero) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.24f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Penagihan • $paidCustomers dari $totalCustomers Lunas",
                                            color = Color.White.copy(alpha = 0.88f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "${(rawProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = heroPercentTint,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    LinearProgressIndicator(
                                        progress = { progressAnim.value },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(progressBarShape),
                                        color = heroProgressTint,
                                        trackColor = Color.White.copy(alpha = 0.15f)
                                    )
                                }
                            }
                        } else {
                            HorizontalDivider(
                                thickness = 0.8.dp,
                                color = Color.White.copy(alpha = 0.12f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Penagihan • $paidCustomers dari $totalCustomers Lunas",
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "${(rawProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = heroPercentTint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { progressAnim.value },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isCarbonHero) 5.dp else 6.dp)
                                    .clip(progressBarShape),
                                color = heroProgressTint,
                                trackColor = Color.White.copy(alpha = 0.15f)
                            )
                        }
                        }
                    }
                }

                // 2. Analytics KPI (Split-Ledger panel pada Editorial Emerald, 2-Column Adaptive Cards pada tema lain) & Total Piutang Alert
                item {
                    AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (themeStyle == com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD) {
                            EditorialLedgerKpiPanel(
                                leftTitle = "Pelanggan Aktif",
                                leftValue = "${uiState.activeCustomerCount}",
                                leftSubtitle = "${uiState.totalCustomerCount} terdaftar • ${uiState.isolatedCustomerCount} isolir",
                                leftIcon = Icons.Default.People,
                                leftTint = BluePrimary,
                                leftTag = "stat_active_customers",
                                onLeftClick = onNavigateToCustomers,
                                rightTitle = "Belum Lunas",
                                rightValue = "${uiState.unpaidCustomerCount}",
                                rightSubtitle = "${uiState.totalUnpaidBillsCount} nota tagihan",
                                rightIcon = Icons.Default.PendingActions,
                                rightTint = DangerRed,
                                rightTag = "stat_unpaid_customers",
                                onRightClick = { onNavigateToCashier(null) }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StatCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigateToCustomers() },
                                    title = "Pelanggan Aktif",
                                    value = "${uiState.activeCustomerCount}",
                                    subtitle = "${uiState.totalCustomerCount} terdaftar • ${uiState.isolatedCustomerCount} isolir",
                                    icon = Icons.Default.People,
                                    iconTint = BluePrimary,
                                    tag = "stat_active_customers"
                                )
                                StatCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigateToCashier(null) },
                                    title = "Belum Lunas",
                                    value = "${uiState.unpaidCustomerCount}",
                                    subtitle = "${uiState.totalUnpaidBillsCount} nota tagihan",
                                    icon = Icons.Default.PendingActions,
                                    iconTint = DangerRed,
                                    tag = "stat_unpaid_customers"
                                )
                            }
                        }

                        // Banner Total Piutang (Theme-adaptive Alert Card)
                        if (uiState.totalArrearsAmount > 0) {
                            ThemeAccentCard(
                                accentColor = DangerRed,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyClick { onNavigateToCashier(null) }
                                    .testTag("dashboard_arrears_banner"),
                                tintColor = if (isDark) DangerRed.copy(alpha = 0.14f) else DangerRedLight,
                                borderColor = DangerRed.copy(alpha = if (isDark) 0.40f else 0.28f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        ThemeIconBadge(
                                            icon = Icons.Default.WarningAmber,
                                            tint = if (isDark) FintechRose80 else DangerRed,
                                            size = 38.dp,
                                            iconSize = 20.dp,
                                            gradientColors = listOf(DangerRed, Color(0xFFB91C1C))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "Piutang • ${uiState.totalUnpaidBillsCount} Nota",
                                                color = if (isDark) FintechRose80 else DangerRedDark,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = EscPosHelper.formatRupiah(uiState.totalArrearsAmount),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (isDark) Color(0xFFF87171) else DangerRedDark,
                                                fontSize = 17.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = DangerRed
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "Tagih",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                // 3b. Mini Visualisasi Tren 6 Bulan & Metode Bayar
                if (uiState.monthlyTrend.isNotEmpty()) {
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            MonthlyTrendGlassCard(
                                monthlyPoints = uiState.monthlyTrend,
                                paymentBreakdown = uiState.paymentBreakdown,
                                isAdmin = isAdmin,
                                maskAmounts = isRevenueMasked,
                                animateIntro = shouldPlayTrendIntro,
                                isReady = !uiState.isLoading,
                                onAnimationStarted = { viewModel.markTrendIntroPlayed() },
                                onOpenReports = onNavigateToReports
                            )
                        }
                    }
                }

                // 4. Jatuh Tempo & Tunggakan Section
                item {
                    AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        GlassSectionHeader(
                            title = "Tagihan Jatuh Tempo (${uiState.dueCustomers.size})",
                            actionText = "Pelanggan",
                            onActionClick = onNavigateToCustomers
                        )
                    }
                }

                val showDueSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.dueCustomers.isEmpty())
                if (showDueSkeleton) {
                    if (isWide) {
                        item(key = "due_skeleton_row", contentType = "skeleton") {
                            AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { GlassSkeletonCard() }
                                    Box(modifier = Modifier.weight(1f)) { GlassSkeletonCard() }
                                }
                            }
                        }
                    } else {
                        items(
                            count = 2,
                            key = { "due_skeleton_$it" },
                            contentType = { "skeleton" }
                        ) {
                            AdaptiveCenteredBox(
                                maxContentWidth = maxContentWidth,
                                modifier = Modifier.animateItem()
                            ) {
                                GlassSkeletonCard()
                            }
                        }
                    }
                } else if (uiState.dueCustomers.isEmpty()) {
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            CrispCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                tintColor = if (isDark) SuccessGreen.copy(alpha = 0.14f) else SuccessGreenLight,
                                borderColor = SuccessGreen.copy(alpha = 0.30f)
                            ) {
                            Row(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Semua Tagihan Lunas",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFF6EE7B7) else SuccessGreenDark,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "Tidak ada tagihan tertunda periode ini.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        }
                    }
                } else {
                    val dueList = uiState.dueCustomers.take(4)
                    val useSeparatedCards = !isWide && (
                        themeStyle == com.example.data.auth.AppThemeStyle.ARGON ||
                        themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION
                    )
                    if (isWide) {
                        items(
                            items = dueList.chunked(2),
                            key = { pair -> "due_row_${pair.joinToString("_") { it.id.toString() }}" },
                            contentType = { "due_customer_row" }
                        ) { rowItems ->
                            AdaptiveCenteredBox(
                                maxContentWidth = maxContentWidth,
                                modifier = Modifier.animateItem()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { customer ->
                                        val unpaidPeriods = uiState.customerArrearsMap[customer.id] ?: listOf(uiState.currentPeriod)
                                        val totalDue = uiState.customerDueAmountMap[customer.id] ?: customer.monthlyFee
                                        val isItemUrgent = customer.status.equals("ISOLATED", ignoreCase = true) || unpaidPeriods.size > 1
                                        ThemeAccentCard(
                                            accentColor = if (isItemUrgent) DangerRed else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            CustomerDueItem(
                                                customer = customer,
                                                unpaidPeriods = unpaidPeriods,
                                                totalDueAmount = totalDue,
                                                onPayClick = { onNavigateToCashier(customer.id) },
                                            onSendWaReminder = {
                                                val periodText = if (unpaidPeriods.size > 1) {
                                                    "${unpaidPeriods.size} bulan (${unpaidPeriods.joinToString(", ")})"
                                                } else {
                                                    "periode *${unpaidPeriods.firstOrNull() ?: uiState.currentPeriod}*"
                                                }
                                                val waTemplate = com.example.util.WhatsAppTemplateManager.getConfig(context).dueReminderTemplate
                                                val businessInfo = com.example.util.WhatsAppTemplateManager.resolveBusinessInfo(context)
                                                val msg = com.example.util.WhatsAppTemplateManager.renderDueReminder(
                                                    template = waTemplate,
                                                    customerName = customer.name,
                                                    customerCode = customer.customerCode,
                                                    periodLabel = periodText,
                                                    totalDueAmount = totalDue,
                                                    packageName = customer.packageName,
                                                    dueDay = customer.dueDay,
                                                    businessName = businessInfo.name,
                                                    isIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
                                                )
                                                WhatsAppHelper.sendWhatsAppMessage(context, customer.phone, msg)
                                            }
                                        )
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            }
                        }
                    } else if (useSeparatedCards) {
                        items(
                            items = dueList,
                            key = { "due_card_${it.id}" },
                            contentType = { "due_customer_card" }
                        ) { customer ->
                            val unpaidPeriods = uiState.customerArrearsMap[customer.id] ?: listOf(uiState.currentPeriod)
                            val totalDue = uiState.customerDueAmountMap[customer.id] ?: customer.monthlyFee
                            val isItemUrgent = customer.status.equals("ISOLATED", ignoreCase = true) || unpaidPeriods.size > 1
                            AdaptiveCenteredBox(
                                maxContentWidth = maxContentWidth,
                                modifier = Modifier.animateItem()
                            ) {
                                ThemeAccentCard(
                                    accentColor = if (isItemUrgent) DangerRed else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CustomerDueItem(
                                        customer = customer,
                                        unpaidPeriods = unpaidPeriods,
                                        totalDueAmount = totalDue,
                                        onPayClick = { onNavigateToCashier(customer.id) },
                                        onSendWaReminder = {
                                            val periodText = if (unpaidPeriods.size > 1) {
                                                "${unpaidPeriods.size} bulan (${unpaidPeriods.joinToString(", ")})"
                                            } else {
                                                "periode *${unpaidPeriods.firstOrNull() ?: uiState.currentPeriod}*"
                                            }
                                            val waTemplate = com.example.util.WhatsAppTemplateManager.getConfig(context).dueReminderTemplate
                                            val businessInfo = com.example.util.WhatsAppTemplateManager.resolveBusinessInfo(context)
                                            val msg = com.example.util.WhatsAppTemplateManager.renderDueReminder(
                                                template = waTemplate,
                                                customerName = customer.name,
                                                customerCode = customer.customerCode,
                                                periodLabel = periodText,
                                                totalDueAmount = totalDue,
                                                packageName = customer.packageName,
                                                dueDay = customer.dueDay,
                                                businessName = businessInfo.name,
                                                isIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
                                            )
                                            WhatsAppHelper.sendWhatsAppMessage(context, customer.phone, msg)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "due_grouped_list", contentType = "due_customer_group") {
                            AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                                CrispListGroup {
                                    dueList.forEachIndexed { index, customer ->
                                        val unpaidPeriods = uiState.customerArrearsMap[customer.id] ?: listOf(uiState.currentPeriod)
                                        val totalDue = uiState.customerDueAmountMap[customer.id] ?: customer.monthlyFee
                                        CustomerDueItem(
                                            customer = customer,
                                            unpaidPeriods = unpaidPeriods,
                                            totalDueAmount = totalDue,
                                            onPayClick = { onNavigateToCashier(customer.id) },
                                            onSendWaReminder = {
                                                val periodText = if (unpaidPeriods.size > 1) {
                                                    "${unpaidPeriods.size} bulan (${unpaidPeriods.joinToString(", ")})"
                                                } else {
                                                    "periode *${unpaidPeriods.firstOrNull() ?: uiState.currentPeriod}*"
                                                }
                                                val waTemplate = com.example.util.WhatsAppTemplateManager.getConfig(context).dueReminderTemplate
                                                val businessInfo = com.example.util.WhatsAppTemplateManager.resolveBusinessInfo(context)
                                                val msg = com.example.util.WhatsAppTemplateManager.renderDueReminder(
                                                    template = waTemplate,
                                                    customerName = customer.name,
                                                    customerCode = customer.customerCode,
                                                    periodLabel = periodText,
                                                    totalDueAmount = totalDue,
                                                    packageName = customer.packageName,
                                                    dueDay = customer.dueDay,
                                                    businessName = businessInfo.name,
                                                    isIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
                                                )
                                                WhatsAppHelper.sendWhatsAppMessage(context, customer.phone, msg)
                                            }
                                        )
                                        if (index < dueList.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 1.dp,
                                                color = if (themeStyle == com.example.data.auth.AppThemeStyle.SUNSET_AMBER) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Transaksi Terbaru Section
                item {
                    AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        GlassSectionHeader(
                            title = "Transaksi Terbaru",
                            actionText = "Riwayat",
                            onActionClick = onNavigateToReports
                        )
                    }
                }

                val showRecentSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.recentTransactions.isEmpty())
                if (showRecentSkeleton) {
                    if (isWide) {
                        item(key = "recent_skeleton_row", contentType = "skeleton") {
                            AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { GlassSkeletonCard(showFooter = false) }
                                    Box(modifier = Modifier.weight(1f)) { GlassSkeletonCard(showFooter = false) }
                                }
                            }
                        }
                    } else {
                        items(
                            count = 2,
                            key = { "recent_skeleton_$it" },
                            contentType = { "skeleton" }
                        ) {
                            AdaptiveCenteredBox(
                                maxContentWidth = maxContentWidth,
                                modifier = Modifier.animateItem()
                            ) {
                                GlassSkeletonCard(showFooter = false)
                            }
                        }
                    }
                } else if (uiState.recentTransactions.isEmpty()) {
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            CrispCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Receipt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Belum Ada Transaksi",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Transaksi kasir yang lunas tampil di sini.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        }
                    }
                } else if (isWide) {
                    items(
                        items = uiState.recentTransactions.chunked(2),
                        key = { pair -> "trx_row_${pair.joinToString("_") { it.id.toString() }}" },
                        contentType = { "recent_transaction_row" }
                    ) { rowItems ->
                        AdaptiveCenteredBox(
                            maxContentWidth = maxContentWidth,
                            modifier = Modifier.animateItem()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { trx ->
                                    val trxAccent = when (trx.paymentMethod.uppercase()) {
                                        "QRIS" -> SuccessGreen
                                        "TRANSFER" -> BluePrimary
                                        else -> ElectricIndigo
                                    }
                                    ThemeAccentCard(
                                        accentColor = trxAccent,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        TransactionItem(
                                            transaction = trx,
                                            onClick = {
                                                previewReceiptData = EscPosHelper.ReceiptData(
                                                    invoiceNo = trx.invoiceNumber,
                                                    customerName = trx.customerName,
                                                    customerCode = trx.customerCode,
                                                    packageName = trx.packageName,
                                                    period = trx.periodMonth,
                                                    monthlyFee = trx.monthlyFee,
                                                    adminFee = trx.adminFee,
                                                    discount = trx.discount,
                                                    totalAmount = trx.totalAmount,
                                                    paymentMethod = trx.paymentMethod,
                                                    cashierName = trx.cashierName,
                                                    date = trx.paidAt
                                                )
                                            }
                                        )
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else if (themeStyle == com.example.data.auth.AppThemeStyle.ARGON || themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) {
                    items(
                        items = uiState.recentTransactions,
                        key = { "trx_card_${it.id}" },
                        contentType = { "recent_transaction_card" }
                    ) { trx ->
                        val trxAccent = when (trx.paymentMethod.uppercase()) {
                            "QRIS" -> SuccessGreen
                            "TRANSFER" -> BluePrimary
                            else -> ElectricIndigo
                        }
                        AdaptiveCenteredBox(
                            maxContentWidth = maxContentWidth,
                            modifier = Modifier.animateItem()
                        ) {
                            ThemeAccentCard(
                                accentColor = trxAccent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TransactionItem(
                                    transaction = trx,
                                    onClick = {
                                        previewReceiptData = EscPosHelper.ReceiptData(
                                            invoiceNo = trx.invoiceNumber,
                                            customerName = trx.customerName,
                                            customerCode = trx.customerCode,
                                            packageName = trx.packageName,
                                            period = trx.periodMonth,
                                            monthlyFee = trx.monthlyFee,
                                            adminFee = trx.adminFee,
                                            discount = trx.discount,
                                            totalAmount = trx.totalAmount,
                                            paymentMethod = trx.paymentMethod,
                                            cashierName = trx.cashierName,
                                            date = trx.paidAt
                                        )
                                    }
                                )
                            }
                        }
                    }
                } else {
                    item(key = "recent_trx_grouped_list", contentType = "recent_transaction_group") {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            CrispListGroup {
                                uiState.recentTransactions.forEachIndexed { index, trx ->
                                    TransactionItem(
                                        transaction = trx,
                                        onClick = {
                                            previewReceiptData = EscPosHelper.ReceiptData(
                                                invoiceNo = trx.invoiceNumber,
                                                customerName = trx.customerName,
                                                customerCode = trx.customerCode,
                                                packageName = trx.packageName,
                                                period = trx.periodMonth,
                                                monthlyFee = trx.monthlyFee,
                                                adminFee = trx.adminFee,
                                                discount = trx.discount,
                                                totalAmount = trx.totalAmount,
                                                paymentMethod = trx.paymentMethod,
                                                cashierName = trx.cashierName,
                                                date = trx.paidAt
                                            )
                                        }
                                    )
                                    if (index < uiState.recentTransactions.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = if (themeStyle == com.example.data.auth.AppThemeStyle.SUNSET_AMBER) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
            }
        }
    }

    previewReceiptData?.let { data ->
        ReceiptPreviewDialog(
            receiptData = data,
            onDismiss = { previewReceiptData = null },
            onPrintAgain = {
                previewReceiptData = null
                onNavigateToPrinterSettings()
            }
        )
    }

    if (showProfileSheet) {
        UserProfileBottomSheet(
            currentStaff = currentStaff,
            isAdmin = isAdmin,
            onDismiss = { showProfileSheet = false },
            onEditProfile = onNavigateToProfileSettings,
            onLogout = onLogout
        )
    }

    if (showSyncStatusSheet && networkMonitor != null && mysqlSyncManager != null) {
        SyncStatusBottomSheet(
            networkMonitor = networkMonitor,
            mysqlSyncManager = mysqlSyncManager,
            onDismiss = { showSyncStatusSheet = false },
            onOpenServerSettings = onNavigateToMysqlSettings
        )
    }
}

@Composable
fun CustomerDueItem(
    customer: CustomerEntity,
    unpaidPeriods: List<String> = emptyList(),
    totalDueAmount: Long = customer.monthlyFee,
    onPayClick: () -> Unit,
    onSendWaReminder: () -> Unit
) {
    val isMultiMonth = unpaidPeriods.size > 1
    val isIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
    val isDark = isAppDarkTheme()
    val context = LocalContext.current
    val currentDay = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH) }
    val isOverdue = customer.dueDay < currentDay || isMultiMonth
    val isToday = customer.dueDay == currentDay && !isMultiMonth

    // Dynamic Modern Avatar Gradient (Matching CashierScreen)
    val avatarColors = remember(customer.name) {
        val palettes = listOf(
            listOf(Color(0xFF2563EB), Color(0xFF1D4ED8)), // Blue
            listOf(Color(0xFF4F46E5), Color(0xFF3730A3)), // Indigo
            listOf(Color(0xFF0D9488), Color(0xFF0F766E)), // Teal
            listOf(Color(0xFFD97706), Color(0xFFB45309)), // Amber
            listOf(Color(0xFF7C3AED), Color(0xFF6D28D9)), // Violet
            listOf(Color(0xFF0284C7), Color(0xFF0369A1))  // Sky
        )
        val idx = (customer.name.hashCode() and 0x7FFFFFFF) % palettes.size
        palettes[idx]
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPayClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp)
            .testTag("customer_due_item_${customer.id}")
    ) {
        // 1. Header: Avatar + Nama + ID + Info Paket + Status Badges (Top-Right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val themeStyle = LocalThemeStyle.current
                val avatarShape = when (themeStyle) {
                    com.example.data.auth.AppThemeStyle.ARGON,
                    com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> CircleShape
                    com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(13.dp)
                    com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(12.dp)
                    com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(10.dp)
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(avatarShape)
                        .background(Brush.linearGradient(avatarColors))
                        .then(
                            if (themeStyle == com.example.data.auth.AppThemeStyle.LIQUID_GLASS) {
                                Modifier.border(0.9.dp, Color.White.copy(alpha = 0.55f), avatarShape)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = customer.name.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = customer.name,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = customer.customerCode,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                softWrap = false,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = customer.packageName,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val locText = if (MapsHelper.isMapsUrl(customer.address)) {
                            val clean = MapsHelper.cleanAddressText(customer.address)
                            if (clean.isNotBlank()) clean else "Maps"
                        } else {
                            customer.address
                        }
                        val loc = customer.odpLocation.ifEmpty { locText }
                        if (loc.isNotBlank()) {
                            Text(
                                text = " • $loc",
                                color = Slate400,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isIsolated) {
                    ThemeStatusPill(
                        text = "ISOLIR",
                        color = DangerRed
                    )
                }

                val statusText = when {
                    isMultiMonth -> "Nunggak ${unpaidPeriods.size} Bln"
                    isOverdue -> "Lewat Tgl ${customer.dueDay}"
                    isToday -> "Hari Ini!"
                    else -> "Tgl ${customer.dueDay}"
                }
                val statusColor = when {
                    isMultiMonth || isOverdue -> if (isDark) FintechRose80 else DangerRedDark
                    isToday -> if (isDark) FintechAmber80 else WarningAmberDark
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                ThemeStatusPill(
                    text = statusText,
                    color = statusColor
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Bottom Action Strip: Nominal + Tombol WA + Tombol Bayar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            ) {
                Text(
                    text = if (isMultiMonth) {
                        "${unpaidPeriods.size} Periode: ${unpaidPeriods.joinToString(", ")}"
                    } else {
                        "Tagihan Bulan Ini"
                    },
                    color = if (isMultiMonth) (if (isDark) Color(0xFFFCA5A5) else DangerRedDark) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = if (isMultiMonth) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = EscPosHelper.formatRupiah(totalDueAmount),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isMultiMonth || isIsolated) DangerRed else MaterialTheme.colorScheme.primary,
                    fontSize = 16.5.sp,
                    maxLines = 1
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDark) Color(0xFF14532D).copy(alpha = 0.35f) else Color(0xFFDCFCE7),
                    border = BorderStroke(1.dp, if (isDark) Color(0xFF16A34A).copy(alpha = 0.4f) else Color(0xFFBBF7D0)),
                    modifier = Modifier
                        .size(38.dp)
                        .clickable { onSendWaReminder() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = "Kirim WA",
                            tint = if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (MapsHelper.isMapsUrl(customer.address)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) Color(0xFF0369A1).copy(alpha = 0.35f) else Color(0xFFE0F2FE),
                        border = BorderStroke(1.dp, if (isDark) Color(0xFF38BDF8).copy(alpha = 0.4f) else Color(0xFFBAE6FD)),
                        modifier = Modifier
                            .size(38.dp)
                            .clickable { MapsHelper.openMaps(context, customer.address) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Buka Maps",
                                tint = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onPayClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMultiMonth || isIsolated) DangerRed else MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PointOfSale,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Bayar",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionItem(
    transaction: TransactionEntity,
    onClick: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val dateStr = remember(transaction.paidAt) {
        com.example.util.DateFormatter.formatShortDateTime(transaction.paidAt)
    }

    val (methodIcon, methodColor, methodBg) = when (transaction.paymentMethod.uppercase()) {
        "QRIS" -> Triple(
            Icons.Default.QrCodeScanner,
            SuccessGreen,
            if (isDark) SuccessGreen.copy(alpha = 0.22f) else SuccessGreenLight
        )
        "TRANSFER" -> Triple(
            Icons.Default.AccountBalance,
            BluePrimary,
            if (isDark) BluePrimary.copy(alpha = 0.22f) else BluePrimaryLight
        )
        else -> Triple(
            Icons.Default.Payments,
            ElectricIndigo,
            if (isDark) ElectricIndigo.copy(alpha = 0.22f) else ElectricIndigoLight
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("trx_item_${transaction.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            ThemeIconBadge(
                icon = methodIcon,
                tint = methodColor,
                size = 40.dp,
                iconSize = 20.dp,
                gradientColors = listOf(methodColor, methodColor.copy(alpha = 0.78f)),
                contentDescription = transaction.paymentMethod
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.customerName,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (transaction.customerCode.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = transaction.customerCode,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${transaction.invoiceNumber} • $dateStr",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThemeStatusPill(
                        text = transaction.paymentMethod.uppercase(),
                        color = methodColor
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Kasir: ${transaction.cashierName}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = EscPosHelper.formatRupiah(transaction.totalAmount),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Black,
                color = if (isDark) Color(0xFF34D399) else SuccessGreenDark,
                fontSize = 14.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (transaction.isPrinted) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    if (isDark) WarningAmber.copy(alpha = 0.2f) else WarningAmberLight
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        tint = if (transaction.isPrinted) MaterialTheme.colorScheme.onSurfaceVariant else (if (isDark) Color(0xFFFDE68A) else WarningAmberDark),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (transaction.isPrinted) "Tercetak" else "Lihat",
                        color = if (transaction.isPrinted) MaterialTheme.colorScheme.onSurfaceVariant else (if (isDark) Color(0xFFFDE68A) else WarningAmberDark),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
