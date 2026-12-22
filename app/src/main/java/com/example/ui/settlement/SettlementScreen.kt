package com.example.ui.settlement

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.StaffEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechTransitions
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LocalGlassNotifier
import com.example.ui.components.LocalTopBarOnColoredHeader
import com.example.ui.components.PullRefreshWrapper
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.components.adaptiveBottomClearance
import com.example.ui.components.adaptiveFloatingOverlayBottomOffset
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettlementScreen(
    viewModel: SettlementViewModel,
    currentStaff: StaffEntity?,
    isAdmin: Boolean = true,
    onBackClick: (() -> Unit)? = null
) {
    if (!isAdmin) {
        RestrictedSettlementScreen(onBackClick = onBackClick)
        return
    }

    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val glassNotifier = LocalGlassNotifier.current
    val haptic = LocalHapticFeedback.current
    var isSearchOpen by remember { mutableStateOf(false) }
    var isSummaryMasked by remember { mutableStateOf(true) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AdaptiveThemeTopBar(
                hasOverlapHeaderBelow = true,
                title = {
                    Column {
                        Text(
                            text = "Setoran Kas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "Petugas: ${currentStaff?.name ?: "Kasir"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    }
                },
                actions = {
                    val onColoredHeader = LocalTopBarOnColoredHeader.current
                    TopBarSearchIconButton(
                        hasActiveQuery = uiState.searchQuery.isNotBlank(),
                        onClick = {
                            if (uiState.currentTab != 0) {
                                viewModel.setTab(0)
                            }
                            isSearchOpen = true
                        },
                        contentDescription = "Cari transaksi setoran",
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("btn_open_search_settlement")
                    )
                    GlassCircleIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetToCurrentMonth()
                        },
                        icon = Icons.Default.Today,
                        contentDescription = "Bulan Ini",
                        tint = if (onColoredHeader) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("btn_reset_current_month")
                    )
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
                modifier = Modifier.fillMaxSize()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 760.dp

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header Segmented Tabs (full-bleed Argon overlap backdrop)
                    ArgonOverlapHeaderBackdrop(
                        maxContentWidth = if (isWideScreen) 960.dp else 620.dp,
                        horizontalPadding = 16.dp,
                        topPadding = 6.dp,
                        backdropHeight = 38.dp
                    ) {
                        SettlementSegmentedTabs(
                            currentTab = uiState.currentTab,
                            undepositedCount = uiState.undepositedCount,
                            batchCount = uiState.settlementBatches.size,
                            onSelectTab = { index ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setTab(index)
                            }
                        )
                    }

                    // Tab Body
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = uiState.currentTab,
                            transitionSpec = {
                                FintechTransitions.tabTransform(forward = targetState > initialState)
                            },
                            label = "SettlementTabAnimation",
                            modifier = Modifier.fillMaxSize()
                        ) { currentTab ->
                            when (currentTab) {
                                0 -> ReconcileAndDepositTabContent(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    isWideScreen = isWideScreen,
                                    isSearchOpen = isSearchOpen,
                                    isSummaryMasked = isSummaryMasked,
                                    onToggleSummaryMask = { isSummaryMasked = !isSummaryMasked },
                                    onOpenSearch = { isSearchOpen = true }
                                )
                                else -> SettlementHistoryTabContent(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    isWideScreen = isWideScreen,
                                    onShareWhatsApp = { text ->
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, text)
                                            type = "text/plain"
                                        }
                                        context.startActivity(
                                            Intent.createChooser(sendIntent, "Kirim Bukti Setoran ke WhatsApp")
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }

            FloatingKeyboardSearchOverlay(
                visible = isSearchOpen,
                query = uiState.searchQuery,
                onQueryChange = { viewModel.onSearchQueryChanged(it) },
                placeholder = "Cari nama, ID, invoice, atau paket...",
                inputTestTag = "setoran_search_input",
                onDismiss = { isSearchOpen = false }
            )
        }
    }

    if (uiState.isDepositDialogOpen) {
        DepositConfirmationDialog(
            uiState = uiState,
            currentStaff = currentStaff,
            onDismiss = { viewModel.closeDepositDialog() },
            onConfirm = {
                viewModel.processSettlement(cashierName = currentStaff?.name ?: "Kasir")
            },
            onRecipientChanged = { viewModel.setDepositRecipientName(it) },
            onNotesChanged = { viewModel.setDepositNotes(it) }
        )
    }

    uiState.lastCompletedBatch?.let { batch ->
        DepositSuccessDialog(
            batch = batch,
            items = uiState.lastCompletedBatchItems,
            onDismiss = { viewModel.dismissSuccessDialog() },
            onPrint = { viewModel.printSettlementReceipt(batch, uiState.lastCompletedBatchItems) },
            onShareWhatsApp = {
                val text = viewModel.getWhatsAppShareText(batch, uiState.lastCompletedBatchItems)
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, text)
                    type = "text/plain"
                }
                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Bukti Setoran"))
            }
        )
    }

    uiState.selectedBatchForDetail?.let { batch ->
        BatchDetailDialog(
            batch = batch,
            items = uiState.selectedBatchItems,
            isLoading = uiState.isLoadingBatchDetails,
            onDismiss = { viewModel.closeBatchDetails() },
            onPrint = { viewModel.printSettlementReceipt(batch, uiState.selectedBatchItems) },
            onShareWhatsApp = {
                val text = viewModel.getWhatsAppShareText(batch, uiState.selectedBatchItems)
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, text)
                    type = "text/plain"
                }
                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Bukti Setoran"))
            }
        )
    }

    uiState.errorMessage?.let { error ->
        SettlementErrorDialog(
            message = error,
            onDismiss = { viewModel.dismissError() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RestrictedSettlementScreen(onBackClick: (() -> Unit)?) {
    BackHandler {
        onBackClick?.invoke()
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Akses Dibatasi",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            CrispCard(
                cornerRadius = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = DangerRedLight,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = DangerRed,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Akses Khusus Admin / Owner",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Menu Setoran Kas dan Rekonsiliasi hanya dapat diakses oleh akun Administrator atau Owner.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { onBackClick?.invoke() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Kembali ke Dashboard", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettlementSegmentedTabs(
    currentTab: Int,
    undepositedCount: Int,
    batchCount: Int,
    onSelectTab: (Int) -> Unit
) {
    val isDark = isAppDarkTheme()
    val crispColors = FintechCrispTheme.colors
    val themeStyle = LocalThemeStyle.current
    val isCarbon = themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION
    val outerShape = when {
        isCarbon -> RoundedCornerShape(50)
        crispColors.isGlassStyle -> RoundedCornerShape(22.dp)
        themeStyle == com.example.data.auth.AppThemeStyle.ARGON -> RoundedCornerShape(18.dp)
        else -> RoundedCornerShape(14.dp)
    }
    val innerShape = when {
        isCarbon -> RoundedCornerShape(50)
        crispColors.isGlassStyle -> RoundedCornerShape(18.dp)
        themeStyle == com.example.data.auth.AppThemeStyle.ARGON -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(10.dp)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(if (crispColors.isGlassStyle || isCarbon) crispColors.containerFill else crispColors.cardFill)
            .border(
                width = 1.dp,
                color = if (crispColors.isGlassStyle) crispColors.specularBorderMid else crispColors.borderColor,
                shape = outerShape
            )
            .padding(4.dp)
    ) {
        val segmentWidth = (maxWidth - 4.dp) / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (currentTab == 0) 0.dp else segmentWidth + 4.dp,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "settlementTabOffset"
        )

        Surface(
            shape = innerShape,
            color = when {
                isCarbon -> if (isDark) MaterialTheme.colorScheme.primary else Color(0xFF121215)
                crispColors.isGlassStyle -> crispColors.elevatedFill
                themeStyle == com.example.data.auth.AppThemeStyle.ARGON -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (isCarbon) null else BorderStroke(
                1.dp,
                if (crispColors.isGlassStyle) crispColors.specularBorderTop else if (themeStyle == com.example.data.auth.AppThemeStyle.ARGON) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .height(40.dp)
        ) {}

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val isTab0 = currentTab == 0
            val isTab1 = currentTab == 1
            val activeTabColor = when {
                isCarbon -> if (isDark) Color(0xFF1F0700) else Color.White
                else -> MaterialTheme.colorScheme.primary
            }
            val tab0Tint by animateColorAsState(
                targetValue = if (isTab0) activeTabColor else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(200),
                label = "tab0Tint"
            )
            val tab1Tint by animateColorAsState(
                targetValue = if (isTab1) activeTabColor else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(200),
                label = "tab1Tint"
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(0) }
                    .testTag("tab_settlement_reconcile"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PriceCheck,
                    contentDescription = null,
                    tint = tab0Tint,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Setoran",
                    fontWeight = if (isTab0) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = tab0Tint,
                    maxLines = 1
                )
                if (undepositedCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = DangerRed
                    ) {
                        Text(
                            text = "$undepositedCount",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(1) }
                    .testTag("tab_settlement_history"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.HistoryEdu,
                    contentDescription = null,
                    tint = tab1Tint,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Riwayat",
                    fontWeight = if (isTab1) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = tab1Tint,
                    maxLines = 1
                )
                if (batchCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (isTab1) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = "$batchCount",
                            color = if (isTab1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconcileAndDepositTabContent(
    uiState: SettlementUiState,
    viewModel: SettlementViewModel,
    isWideScreen: Boolean,
    isSearchOpen: Boolean,
    isSummaryMasked: Boolean,
    onToggleSummaryMask: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val extraSelectionClearance = if (uiState.selectedTransactionIds.isNotEmpty()) 96.dp else 0.dp
    val bottomContentPadding = adaptiveBottomClearance(phoneExtra = 20.dp) + extraSelectionClearance

    val toggleSelectAll: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (uiState.selectedTransactionIds.size == uiState.undepositedCount) {
            viewModel.clearSelection()
        } else {
            viewModel.selectAllUndeposited()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isWideScreen) {
            // Canonical 2-Pane Responsive Layout on Tablet / Expanded Screens
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 1000.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PeriodNavigatorHeader(
                        periodMonth = uiState.periodMonth,
                        isCurrentMonth = uiState.calendarMonthOffset == 0,
                        onPreviousMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.previousMonth()
                        },
                        onNextMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.nextMonth()
                        },
                        onResetMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetToCurrentMonth()
                        }
                    )
                    SettlementSummaryCard(
                        uiState = uiState,
                        isAmountMasked = isSummaryMasked,
                        onToggleAmountMask = onToggleSummaryMask
                    )
                    CashDrawerReconciliationCard(
                        uiState = uiState,
                        onToggleExpanded = { viewModel.toggleReconciliationExpanded() },
                        onCashInputChanged = { viewModel.onPhysicalCashInputChanged(it) },
                        onDenominationChange = { denom, delta ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.updateDenomination(denom, delta)
                        },
                        onAutoMatch = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.autoFillPhysicalCashMatching()
                        },
                        onResetDenominations = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetDenominations()
                        }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SettlementFilterSection(
                            uiState = uiState,
                            onSearchQueryChanged = { viewModel.onSearchQueryChanged(it) },
                            onStatusFilterSelected = { viewModel.setStatusFilter(it) },
                            onToggleSelectAll = toggleSelectAll,
                            isSearchOpen = isSearchOpen,
                            onOpenSearch = onOpenSearch
                        )
                    }

                    val showTrxSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.filteredTransactions.isEmpty())
                    if (showTrxSkeleton) {
                        items(
                            count = 3,
                            key = { "settlement_wide_skeleton_$it" },
                            contentType = { "skeleton" }
                        ) {
                            GlassSkeletonCard(showFooter = false, modifier = Modifier.animateItem())
                        }
                    } else if (uiState.filteredTransactions.isEmpty()) {
                        item {
                            EmptySettlementView(periodMonth = uiState.periodMonth)
                        }
                    } else {
                        items(
                            items = uiState.filteredTransactions,
                            key = { it.id },
                            contentType = { "settlement_trx" }
                        ) { trx ->
                            SettlementTransactionCard(
                                transaction = trx,
                                isSelected = uiState.selectedTransactionIds.contains(trx.id),
                                onToggle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleTransactionSelection(trx)
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        } else {
            // Single-Column Centered Fluid Layout for Compact/Medium Screens
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    PeriodNavigatorHeader(
                        periodMonth = uiState.periodMonth,
                        isCurrentMonth = uiState.calendarMonthOffset == 0,
                        onPreviousMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.previousMonth()
                        },
                        onNextMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.nextMonth()
                        },
                        onResetMonth = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetToCurrentMonth()
                        }
                    )
                }

                item {
                    SettlementSummaryCard(
                        uiState = uiState,
                        isAmountMasked = isSummaryMasked,
                        onToggleAmountMask = onToggleSummaryMask
                    )
                }

                item {
                    CashDrawerReconciliationCard(
                        uiState = uiState,
                        onToggleExpanded = { viewModel.toggleReconciliationExpanded() },
                        onCashInputChanged = { viewModel.onPhysicalCashInputChanged(it) },
                        onDenominationChange = { denom, delta ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.updateDenomination(denom, delta)
                        },
                        onAutoMatch = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.autoFillPhysicalCashMatching()
                        },
                        onResetDenominations = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetDenominations()
                        }
                    )
                }

                item {
                    SettlementFilterSection(
                        uiState = uiState,
                        onSearchQueryChanged = { viewModel.onSearchQueryChanged(it) },
                        onStatusFilterSelected = { viewModel.setStatusFilter(it) },
                        onToggleSelectAll = toggleSelectAll,
                        isSearchOpen = isSearchOpen,
                        onOpenSearch = onOpenSearch
                    )
                }

                val showTrxSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.filteredTransactions.isEmpty())
                if (showTrxSkeleton) {
                    items(
                        count = 3,
                        key = { "settlement_skeleton_$it" },
                        contentType = { "skeleton" }
                    ) {
                        GlassSkeletonCard(showFooter = false, modifier = Modifier.animateItem())
                    }
                } else if (uiState.filteredTransactions.isEmpty()) {
                    item {
                        EmptySettlementView(periodMonth = uiState.periodMonth)
                    }
                } else {
                    items(
                        items = uiState.filteredTransactions,
                        key = { it.id },
                        contentType = { "settlement_trx" }
                    ) { trx ->
                        SettlementTransactionCard(
                            transaction = trx,
                            isSelected = uiState.selectedTransactionIds.contains(trx.id),
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleTransactionSelection(trx)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        // Animated Floating Selection Bar above the navigation bar (docked or floating)
        val selectionBarBottomOffset = adaptiveFloatingOverlayBottomOffset(baseDockedBottom = 14.dp)
        AnimatedVisibility(
            visible = uiState.selectedTransactionIds.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(180)),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .padding(start = 14.dp, end = 14.dp, bottom = selectionBarBottomOffset, top = 8.dp)
        ) {
            FloatingSelectionActionBar(
                selectedCount = uiState.selectedTransactionIds.size,
                totalAmount = uiState.selectedTotalAmount,
                cashAmount = uiState.selectedCashAmount,
                nonCashAmount = uiState.selectedNonCashAmount,
                onProcessDeposit = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.openDepositDialog()
                }
            )
        }
    }
}

@Composable
private fun FloatingSelectionActionBar(
    selectedCount: Int,
    totalAmount: Long,
    cashAmount: Long,
    nonCashAmount: Long,
    onProcessDeposit: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val crispColors = FintechCrispTheme.colors
    CrispCard(
        tintColor = if (crispColors.isGlassStyle) crispColors.elevatedFill else MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f)
                    ) {
                        Text(
                            text = "$selectedCount",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Transaksi Terpilih",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = EscPosHelper.formatRupiah(totalAmount),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tunai ${EscPosHelper.formatRupiah(cashAmount)} • Non-Tunai ${EscPosHelper.formatRupiah(nonCashAmount)}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onProcessDeposit,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_process_deposit_now")
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(17.dp), tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Setor", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
            }
        }
    }
}

@Composable
private fun SettlementHistoryTabContent(
    uiState: SettlementUiState,
    viewModel: SettlementViewModel,
    isWideScreen: Boolean,
    onShareWhatsApp: (String) -> Unit
) {
    val maxContentWidth = if (isWideScreen) 760.dp else 620.dp
    val bottomPadding = adaptiveBottomClearance(phoneExtra = 24.dp)

    val showBatchSkeleton = uiState.isLoadingBatches || (uiState.isRefreshing && uiState.settlementBatches.isEmpty())
    if (showBatchSkeleton) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = maxContentWidth)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    count = 3,
                    key = { "batch_skeleton_$it" },
                    contentType = { "skeleton" }
                ) {
                    GlassSkeletonCard(modifier = Modifier.animateItem())
                }
            }
        }
    } else if (uiState.settlementBatches.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp, bottom = bottomPadding),
            contentAlignment = Alignment.Center
        ) {
            EmptySettlementHistoryView(
                modifier = Modifier.widthIn(max = 460.dp)
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = maxContentWidth)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SettlementHistorySummaryCard(batches = uiState.settlementBatches)
                }

                items(
                    items = uiState.settlementBatches,
                    key = { it.id },
                    contentType = { "batch_card" }
                ) { batch ->
                    SettlementBatchCard(
                        batch = batch,
                        onViewDetails = { viewModel.openBatchDetails(batch) },
                        onShareWA = {
                            val text = viewModel.getWhatsAppShareText(batch, emptyList())
                            onShareWhatsApp(text)
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
