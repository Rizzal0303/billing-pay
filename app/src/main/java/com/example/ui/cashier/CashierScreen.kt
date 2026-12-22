package com.example.ui.cashier

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.printer.EscPosHelper
import com.example.ui.components.ActiveOdpFilterChip
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.AdaptiveCenteredBox
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.GlassFilterPill
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.OdpFilterBottomSheet
import com.example.ui.components.PullRefreshWrapper
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.SwipeToConfirmButton
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.TopBarOdpFilterIconButton
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.components.bouncyClick
import com.example.ui.theme.*
import com.example.util.WhatsAppHelper
import com.example.util.MapsHelper
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashierScreen(
    viewModel: CashierViewModel,
    preselectedCustomerId: Long? = null,
    isAdmin: Boolean = true,
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val density = LocalDensity.current
    val glassNotifier = com.example.ui.components.LocalGlassNotifier.current
    val haptic = LocalHapticFeedback.current
    var showReceiptModal by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var isOdpFilterOpen by remember { mutableStateOf(false) }
    var isPiutangMasked by remember { mutableStateOf(true) }

    val filterPrefs = remember(context) {
        context.getSharedPreferences("cashier_ui_prefs", Context.MODE_PRIVATE)
    }
    var persistedFilterOrder by remember {
        mutableStateOf(
            CashierFilterOrderHelper.parseSavedOrder(filterPrefs.getString("filter_order", null))
        )
    }

    val currentDay = remember { Calendar.getInstance().get(Calendar.DAY_OF_MONTH) }
    val filteredBillCards = uiState.filteredBillCards
    val groupedCustomerBills = uiState.groupedCustomerBills
    val customerUnpaidMap = remember(uiState.allBillCards) {
        uiState.allBillCards.groupBy { it.customer.id }
    }

    LaunchedEffect(preselectedCustomerId) {
        preselectedCustomerId?.let { viewModel.selectCustomerById(it) }
    }

    LaunchedEffect(uiState.lastCompletedReceipt, uiState.isConfirmed) {
        if (uiState.lastCompletedReceipt != null && uiState.isConfirmed) {
            viewModel.closeCheckoutModal()
            showReceiptModal = true
        }
    }

    if (uiState.errorMessage != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearErrorMessage() },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = DangerRed,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Peringatan Pembayaran",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = uiState.errorMessage ?: "",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearErrorMessage() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BluePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Tutup", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    val isDark = isAppDarkTheme()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AdaptiveThemeTopBar(
                hasOverlapHeaderBelow = true,
                title = {
                    Column {
                        Text(
                            text = "Kasir & Tagihan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Bulan Ini: ${uiState.currentPeriod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                },
                actions = {
                    TopBarOdpFilterIconButton(
                        hasActiveOdpFilter = uiState.selectedOdpKey != null,
                        onClick = { isOdpFilterOpen = true },
                        contentDescription = "Filter area atau ODP",
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("btn_open_odp_filter_cashier")
                    )
                    TopBarSearchIconButton(
                        hasActiveQuery = uiState.searchQuery.isNotBlank(),
                        onClick = { isSearchOpen = true },
                        contentDescription = "Cari tagihan atau pelanggan",
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("btn_open_search_cashier")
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
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val columns = if (maxWidth >= 720.dp) 2 else 1
                val maxContentWidth = 1120.dp
                val bottomClearance = com.example.ui.components.adaptiveBottomClearance()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = bottomClearance)
                ) {
                    // =============================================================
                    // 1. COMPACT EDITORIAL PIUTANG SUMMARY STRIP (FULL-BLEED ARGON OVERLAP)
                    // =============================================================
                    item {
                        val totalArrearsAmount = uiState.allBillCards.sumOf { it.fee }
                        val totalCustomerCount = remember(uiState.allBillCards) {
                            uiState.allBillCards.map { it.customer.id }.distinct().size
                        }
                        val totalBillCount = uiState.allBillCards.size
                        val pastArrearsCount = uiState.allBillCards.count { it.isPastArrears }
                        val isolatedCount = uiState.allBillCards.map { it.customer }.distinctBy { it.id }
                            .count { it.status.equals("ISOLATED", ignoreCase = true) }
                        val themeStyle = LocalThemeStyle.current
                        val badgeShape = when (themeStyle) {
                            com.example.data.auth.AppThemeStyle.ARGON -> RoundedCornerShape(10.dp)
                            else -> RoundedCornerShape(50)
                        }

                        ArgonOverlapHeaderBackdrop(
                            maxContentWidth = maxContentWidth,
                            horizontalPadding = 16.dp,
                            topPadding = 8.dp,
                            backdropHeight = if (themeStyle == com.example.data.auth.AppThemeStyle.ARGON) 56.dp else 76.dp
                        ) {
                            if (themeStyle == com.example.data.auth.AppThemeStyle.ARGON) {
                                CrispCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cashier_due_summary_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "PIUTANG • $totalCustomerCount PELANGGAN ($totalBillCount NOTA)",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        isPiutangMasked = !isPiutangMasked
                                                    }
                                                    .testTag("cashier_toggle_amount_eye"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = if (isPiutangMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (isPiutangMasked) "Tampilkan total piutang" else "Sembunyikan total piutang",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnimatedContent(
                                                targetState = isPiutangMasked,
                                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                                label = "cashierPiutangMaskArgon",
                                                modifier = Modifier.weight(1f)
                                            ) { masked ->
                                                Text(
                                                    text = if (masked) "Rp •••••••••" else EscPosHelper.formatRupiah(totalArrearsAmount),
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = MonoFontFamily,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = if (totalArrearsAmount > 0 && !masked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 21.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = (-0.4).sp
                                                )
                                            }

                                            if (pastArrearsCount > 0 || isolatedCount > 0) {
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (pastArrearsCount > 0) {
                                                        ThemeStatusPill(
                                                            text = "$pastArrearsCount Tunggakan",
                                                            color = DangerRed
                                                        )
                                                    }
                                                    if (isolatedCount > 0) {
                                                        ThemeStatusPill(
                                                            text = "$isolatedCount Isolir",
                                                            color = Color(0xFFB91C1C)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                FintechHeroCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cashier_due_summary_card")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "PIUTANG • $totalCustomerCount PELANGGAN ($totalBillCount NOTA)",
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        isPiutangMasked = !isPiutangMasked
                                                    }
                                                    .testTag("cashier_toggle_amount_eye"),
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
                                                            imageVector = if (isPiutangMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                            contentDescription = if (isPiutangMasked) "Tampilkan total piutang" else "Sembunyikan total piutang",
                                                            tint = Color.White.copy(alpha = 0.92f),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnimatedContent(
                                                targetState = isPiutangMasked,
                                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                                label = "cashierPiutangMaskHero",
                                                modifier = Modifier.weight(1f)
                                            ) { masked ->
                                                Text(
                                                    text = if (masked) "Rp •••••••••" else EscPosHelper.formatRupiah(totalArrearsAmount),
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = MonoFontFamily,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = Color.White,
                                                    fontSize = 21.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = (-0.4).sp
                                                )
                                            }

                                            if (pastArrearsCount > 0 || isolatedCount > 0) {
                                                Column(
                                                    horizontalAlignment = Alignment.End,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (pastArrearsCount > 0) {
                                                        Surface(
                                                            shape = badgeShape,
                                                            color = DangerRed
                                                        ) {
                                                            Text(
                                                                text = "$pastArrearsCount Tunggakan",
                                                                color = Color.White,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                                            )
                                                        }
                                                    }
                                                    if (isolatedCount > 0) {
                                                        Surface(
                                                            shape = badgeShape,
                                                            color = Color(0xFF7F1D1D)
                                                        ) {
                                                            Text(
                                                                text = "$isolatedCount Isolir",
                                                                color = Color.White,
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // =============================================================
                    // 2. REORDERABLE FILTER CHIPS & ACTIVE SEARCH CHIP
                    // =============================================================
                    item {
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActiveSearchQueryChip(
                                query = uiState.searchQuery,
                                isSearchOpen = isSearchOpen,
                                onEditClick = { isSearchOpen = true },
                                onClearClick = { viewModel.onSearchQueryChanged("") }
                            )

                            val filteredTotalAmount = remember(filteredBillCards) {
                                filteredBillCards.sumOf { it.fee }
                            }
                            ActiveOdpFilterChip(
                                selectedOdpKey = uiState.selectedOdpKey,
                                odpOptions = uiState.odpOptions,
                                summaryText = "${groupedCustomerBills.size} pelanggan (${filteredBillCards.size} nota) • ${if (isPiutangMasked) "Rp ••••••" else EscPosHelper.formatRupiah(filteredTotalAmount)}",
                                onEditClick = { isOdpFilterOpen = true },
                                onClearClick = { viewModel.setOdpFilter(null) }
                            )

                            val allCustomerCount = remember(uiState.allBillCards) {
                                uiState.allBillCards.map { it.customer.id }.distinct().size
                            }
                            val pastArrearsCount = remember(uiState.allBillCards) {
                                uiState.allBillCards.filter { it.isPastArrears }.map { it.customer.id }.distinct().size
                            }
                            val currentMonthCount = remember(uiState.allBillCards) {
                                uiState.allBillCards.filter { it.isCurrentMonth }.map { it.customer.id }.distinct().size
                            }
                            val overdueCount = remember(uiState.allBillCards, currentDay) {
                                uiState.allBillCards.filter {
                                    (it.customer.dueDay <= currentDay && it.isCurrentMonth) || it.isPastArrears
                                }.map { it.customer.id }.distinct().size
                            }
                            val isolatedCount = remember(uiState.allBillCards) {
                                uiState.allBillCards.map { it.customer }.distinctBy { it.id }
                                    .count { it.status.equals("ISOLATED", ignoreCase = true) }
                            }

                            val filterLabels = remember(
                                allCustomerCount,
                                pastArrearsCount,
                                currentMonthCount,
                                overdueCount,
                                isolatedCount
                            ) {
                                buildMap {
                                    put("ALL", "Semua ($allCustomerCount)")
                                    put("ARREARS", "Bulan Lalu ($pastArrearsCount)")
                                    put("CURRENT_MONTH", "Bulan Ini ($currentMonthCount)")
                                    put("TODAY_OVERDUE", "Jatuh Tempo ($overdueCount)")
                                    if (isolatedCount > 0) {
                                        put("ISOLATED", "Terisolir ($isolatedCount)")
                                    }
                                }
                            }

                            val orderedVisibleFilters = remember(persistedFilterOrder, filterLabels) {
                                persistedFilterOrder.mapNotNull { key ->
                                    filterLabels[key]?.let { label -> key to label }
                                }
                            }

                            val filterScrollState = rememberScrollState()
                            val chipBounds = remember { mutableStateMapOf<String, FilterChipBounds>() }
                            var draggingKey by remember { mutableStateOf<String?>(null) }
                            var dragOffsetX by remember { mutableFloatStateOf(0f) }
                            val spacingPx = with(density) { 8.dp.toPx() }
                            val currentVisibleKeys by rememberUpdatedState(orderedVisibleFilters.map { it.first })
                            val currentPersistedOrder by rememberUpdatedState(persistedFilterOrder)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(filterScrollState)
                                    .padding(horizontal = 1.dp, vertical = 2.dp)
                                    .testTag("cashier_reorderable_filter_row"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                orderedVisibleFilters.forEach { (filterKey, label) ->
                                    key(filterKey) {
                                        val isSelected = uiState.dueFilter == filterKey
                                        val isAlertFilter = filterKey == "ARREARS" ||
                                            filterKey == "ISOLATED" ||
                                            filterKey == "TODAY_OVERDUE"
                                        val hasAlertCount = (filterKey == "ARREARS" && pastArrearsCount > 0) ||
                                            (filterKey == "ISOLATED" && isolatedCount > 0) ||
                                            (filterKey == "TODAY_OVERDUE" && overdueCount > 0)
                                        val isDragging = draggingKey == filterKey
                                        val dragScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.06f else 1f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                                            label = "filterDragScale"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .zIndex(if (isDragging) 2f else 0f)
                                                .graphicsLayer {
                                                    translationX = if (isDragging) dragOffsetX else 0f
                                                    scaleX = dragScale
                                                    scaleY = dragScale
                                                }
                                                .onGloballyPositioned { coords ->
                                                    val left = coords.positionInParent().x
                                                    val width = coords.size.width.toFloat()
                                                    chipBounds[filterKey] = FilterChipBounds(
                                                        left = left,
                                                        width = width,
                                                        centerX = left + width / 2f
                                                    )
                                                }
                                                .pointerInput(filterKey) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            draggingKey = filterKey
                                                            dragOffsetX = 0f
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetX += dragAmount.x
                                                            val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                                                            val keysNow = currentVisibleKeys
                                                            val currentIndex = keysNow.indexOf(activeKey)
                                                            if (currentIndex == -1) return@detectDragGesturesAfterLongPress
                                                            val activeBounds = chipBounds[activeKey] ?: return@detectDragGesturesAfterLongPress
                                                            val draggedCenter = activeBounds.centerX + dragOffsetX

                                                            if (currentIndex < keysNow.lastIndex) {
                                                                val rightKey = keysNow[currentIndex + 1]
                                                                val rightBounds = chipBounds[rightKey]
                                                                if (rightBounds != null && draggedCenter > rightBounds.centerX) {
                                                                    val fullFrom = currentPersistedOrder.indexOf(activeKey)
                                                                    val fullTo = currentPersistedOrder.indexOf(rightKey)
                                                                    if (fullFrom != -1 && fullTo != -1) {
                                                                        val newOrder = CashierFilterOrderHelper.moveItem(
                                                                            currentPersistedOrder,
                                                                            fullFrom,
                                                                            fullTo
                                                                        )
                                                                        persistedFilterOrder = newOrder
                                                                        filterPrefs.edit()
                                                                            .putString(
                                                                                "filter_order",
                                                                                CashierFilterOrderHelper.serializeOrder(newOrder)
                                                                            )
                                                                            .apply()
                                                                        dragOffsetX -= (rightBounds.width + spacingPx)
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    }
                                                                    return@detectDragGesturesAfterLongPress
                                                                }
                                                            }

                                                            if (currentIndex > 0) {
                                                                val leftKey = keysNow[currentIndex - 1]
                                                                val leftBounds = chipBounds[leftKey]
                                                                if (leftBounds != null && draggedCenter < leftBounds.centerX) {
                                                                    val fullFrom = currentPersistedOrder.indexOf(activeKey)
                                                                    val fullTo = currentPersistedOrder.indexOf(leftKey)
                                                                    if (fullFrom != -1 && fullTo != -1) {
                                                                        val newOrder = CashierFilterOrderHelper.moveItem(
                                                                            currentPersistedOrder,
                                                                            fullFrom,
                                                                            fullTo
                                                                        )
                                                                        persistedFilterOrder = newOrder
                                                                        filterPrefs.edit()
                                                                            .putString(
                                                                                "filter_order",
                                                                                CashierFilterOrderHelper.serializeOrder(newOrder)
                                                                            )
                                                                            .apply()
                                                                        dragOffsetX += (leftBounds.width + spacingPx)
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            draggingKey = null
                                                            dragOffsetX = 0f
                                                        },
                                                        onDragCancel = {
                                                            draggingKey = null
                                                            dragOffsetX = 0f
                                                        }
                                                    )
                                                }
                                        ) {
                                            GlassFilterPill(
                                                label = label,
                                                selected = isSelected,
                                                isAlert = isAlertFilter,
                                                hasAlertCount = hasAlertCount,
                                                onClick = { viewModel.setDueFilter(filterKey) },
                                                modifier = Modifier
                                                    .then(
                                                        if (isDragging) {
                                                            Modifier.shadow(8.dp, RoundedCornerShape(50))
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                                    .testTag("filter_chip_$filterKey")
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = draggingKey != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(start = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DragIndicator,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Geser ke kiri atau kanan untuk mengubah urutan",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        }
                    }

                val showSkeleton = uiState.isLoading || (uiState.isRefreshing && filteredBillCards.isEmpty())
                if (showSkeleton) {
                    if (columns > 1) {
                        items(
                            items = (0 until 4).chunked(columns),
                            key = { "cashier_skel_row_${it.first()}" },
                            contentType = { "skeleton" }
                        ) { rowIndices ->
                            AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowIndices.forEach { _ ->
                                        Box(modifier = Modifier.weight(1f)) { GlassSkeletonCard() }
                                    }
                                }
                            }
                        }
                    } else {
                        items(
                            count = 3,
                            key = { "cashier_skeleton_$it" },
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
                } else if (filteredBillCards.isEmpty()) {
                    item {
                        val hasSourceBills = uiState.allBillCards.isNotEmpty()
                        AdaptiveCenteredBox(maxContentWidth = maxContentWidth) {
                            CrispCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                tintColor = if (hasSourceBills) {
                                    MaterialTheme.colorScheme.surface
                                } else if (isDark) {
                                    SuccessGreen.copy(alpha = 0.14f)
                                } else {
                                    SuccessGreenLight
                                },
                                borderColor = if (hasSourceBills) {
                                    MaterialTheme.colorScheme.outlineVariant
                                } else {
                                    SuccessGreen.copy(alpha = 0.30f)
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .padding(24.dp)
                                        .fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (hasSourceBills) Icons.Default.FilterAltOff else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (hasSourceBills) MaterialTheme.colorScheme.onSurfaceVariant else SuccessGreen,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = if (hasSourceBills) "Tidak Ada Tagihan Cocok" else "Semua Tagihan Lunas",
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasSourceBills) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else if (isDark) {
                                            Color(0xFF6EE7B7)
                                        } else {
                                            SuccessGreenDark
                                        },
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (hasSourceBills) {
                                            "Tidak ada tagihan yang cocok dengan filter status, area/ODP, atau pencarian."
                                        } else {
                                            "Tidak ada tagihan tertunda saat ini."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp
                                    )
                                    if (hasSourceBills) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        OutlinedButton(
                                            onClick = { viewModel.resetAllFilters() },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("btn_cashier_empty_reset_filter")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reset Semua Filter", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val businessName = viewModel.printerManager.getBusinessName()
                    items(
                        items = groupedCustomerBills.chunked(columns),
                        key = { row -> row.joinToString("_") { "grouped_${it.customer.id}" } },
                        contentType = { "grouped_bill_card_row" }
                    ) { rowGroups ->
                        AdaptiveCenteredBox(
                            maxContentWidth = maxContentWidth,
                            modifier = Modifier.animateItem()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowGroups.forEach { groupedItem ->
                                    val totalUnpaidForCustomer = customerUnpaidMap[groupedItem.customer.id]?.size
                                        ?: groupedItem.bills.size
                                    CustomerGroupedBillCard(
                                        groupedItem = groupedItem,
                                        totalCustomerUnpaidCount = totalUnpaidForCustomer,
                                        currentDay = currentDay,
                                        businessName = businessName,
                                        context = context,
                                        onPayOldestClick = { item ->
                                            viewModel.openCheckoutModal(
                                                billCard = item.oldestBill,
                                                selectAllCustomerBills = false
                                            )
                                        },
                                        onPayAllClick = { item ->
                                            if (item.bills.size > 1) {
                                                viewModel.openGroupedCheckoutModal(item)
                                            } else {
                                                viewModel.openCheckoutModal(
                                                    billCard = item.oldestBill,
                                                    selectAllCustomerBills = true
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowGroups.size < columns) {
                                    repeat(columns - rowGroups.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
            }
        }

        FloatingKeyboardSearchOverlay(
            visible = isSearchOpen,
            query = uiState.searchQuery,
            onQueryChange = { viewModel.onSearchQueryChanged(it) },
            placeholder = "Cari nama, ID, WA, ODP, atau bulan...",
            inputTestTag = "cashier_search_input",
            onDismiss = { isSearchOpen = false }
        )
    }
    }

    // =========================================================================
    // MODAL CHECKOUT SINGLE / MULTI-PERIODE
    // =========================================================================
    if (uiState.isCheckoutModalOpen && uiState.selectedCustomer != null && uiState.selectedBillCard != null) {
        val customer = uiState.selectedCustomer!!
        val billCard = uiState.selectedBillCard!!
        val selectedCards = uiState.selectedBillCards.ifEmpty { listOf(billCard) }
        val availableCards = uiState.availableCustomerBillCards.ifEmpty { selectedCards }
        val isMultiSelected = selectedCards.size > 1
        val isCustomerIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
        val isPast = selectedCards.any { it.isPastArrears }
        val isLast = !isMultiSelected && billCard.isLastMonth
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var showFeeAdjustments by remember(uiState.checkoutSessionId, billCard.id) {
            mutableStateOf(uiState.discount > 0L || uiState.adminFee > 0L)
        }
        var discountInputText by remember(uiState.checkoutSessionId, billCard.id) {
            mutableStateOf(if (uiState.discount > 0) uiState.discount.toString() else "")
        }
        LaunchedEffect(uiState.discount) {
            val typed = discountInputText.toLongOrNull() ?: 0L
            if (typed > uiState.discount) {
                discountInputText = if (uiState.discount > 0L) uiState.discount.toString() else ""
            }
        }

        ModalBottomSheet(
            onDismissRequest = { viewModel.closeCheckoutModal() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.testTag("modal_checkout_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMultiSelected) "Konfirmasi Bayar Gabungan" else "Konfirmasi Pembayaran",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isMultiSelected) {
                                uiState.selectedPeriodMonth
                            } else {
                                "${billCard.periodMonth} • ${if (isLast) "Bulan Lalu" else if (isPast) "Tunggakan" else "Bulan Ini"}"
                            },
                            color = if (isPast) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = if (isPast) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { viewModel.closeCheckoutModal() }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Customer & Period Summary (single flat glass layer)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isPast || isCustomerIsolated) {
                                DangerRed.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            }
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = customer.name,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isCustomerIsolated) {
                                Surface(shape = RoundedCornerShape(6.dp), color = DangerRed) {
                                    Text(
                                        text = "ISOLIR",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = customer.customerCode,
                                    color = if (isPast) DangerRed else MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${customer.packageName} • ${customer.phone}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }

                if (availableCards.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val allSelected = availableCards.all { cand -> selectedCards.any { it.id == cand.id } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pilih Periode (${selectedCards.size}/${availableCards.size} Bln)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            onClick = { viewModel.toggleSelectAllCustomerBillCards() },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("checkout_toggle_all_periods_btn")
                        ) {
                            Text(
                                text = if (allSelected) "Pilih 1 Bulan" else "Pilih Semua (${availableCards.size} Bln)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableCards.forEach { cardOption ->
                            val isChecked = selectedCards.any { it.id == cardOption.id }
                            val optionPast = cardOption.isPastArrears
                            val accentColor = when {
                                isChecked && optionPast -> DangerRed
                                isChecked -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            Surface(
                                onClick = { viewModel.toggleCheckoutBillCard(cardOption) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChecked) {
                                    (if (optionPast) DangerRed else MaterialTheme.colorScheme.primary).copy(alpha = 0.10f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(if (isChecked) 1.2.dp else 0.8.dp, accentColor.copy(alpha = if (isChecked) 0.55f else 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checkout_period_option_${cardOption.periodMonth}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                            contentDescription = if (isChecked) "Dipilih" else "Tidak dipilih",
                                            tint = if (isChecked) (if (optionPast) DangerRed else MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = cardOption.periodMonth,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = when {
                                                    cardOption.isLastMonth -> "Tunggakan Bulan Lalu"
                                                    cardOption.isPastArrears -> "Tunggakan Lampau"
                                                    else -> "Tagihan Bulan Ini"
                                                },
                                                fontSize = 10.5.sp,
                                                color = if (optionPast) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = EscPosHelper.formatRupiah(cardOption.fee),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Metode Pembayaran",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val methods = listOf(
                        Triple("TUNAI", "Tunai", Icons.Default.Payments),
                        Triple("TRANSFER", "Transfer", Icons.Default.AccountBalance),
                        Triple("QRIS", "QRIS", Icons.Default.QrCodeScanner)
                    )
                    methods.forEach { (key, label, icon) ->
                        val isSelected = uiState.paymentMethod == key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.setPaymentMethod(key) }
                                .testTag("payment_method_$key")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                if (uiState.paymentMethod == "QRIS") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = IosCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, IosCyan.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openQrisPaymentDialog() }
                            .testTag("btn_reopen_qris_sheet")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = IosCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "QRIS Dinamis Siap Scan",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ketuk untuk tampilkan QR • ${EscPosHelper.formatRupiah(viewModel.calculateTotal())}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = IosCyan
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Toggle opsional untuk Diskon / Biaya Admin agar kasir tidak perlu scroll panjang
                Surface(
                    onClick = { showFeeAdjustments = !showFeeAdjustments },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_toggle_adjustments_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.discount > 0L || uiState.adminFee > 0L) {
                                    "Diskon / Biaya Admin Aktif"
                                } else {
                                    "Tambah Diskon / Biaya Admin"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (showFeeAdjustments) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showFeeAdjustments) "Sembunyikan penyesuaian" else "Tampilkan penyesuaian",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showFeeAdjustments) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = discountInputText,
                                onValueChange = { input ->
                                    discountInputText = input.filter { it.isDigit() }
                                    val discLong = discountInputText.toLongOrNull() ?: 0L
                                    viewModel.setDiscount(discLong)
                                },
                                label = { Text("Diskon (Rp)", fontSize = 11.sp) },
                                placeholder = { Text("0", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )

                            OutlinedTextField(
                                value = if (uiState.adminFee > 0) uiState.adminFee.toString() else "",
                                onValueChange = { input ->
                                    val feeLong = input.filter { it.isDigit() }.toLongOrNull() ?: 0L
                                    viewModel.setAdminFee(feeLong)
                                },
                                label = { Text("Biaya Admin (Rp)", fontSize = 11.sp) },
                                placeholder = { Text("0", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Catatan Transaksi
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = { viewModel.setNotes(it) },
                    label = { Text("Catatan Kasir (Opsional)", fontSize = 11.sp) },
                    placeholder = { Text("Cth: Titip tetangga, transfer BCA, dll...", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Rincian Pembayaran
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        val subtotalFee = viewModel.calculateSubtotalFee()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (selectedCards.size > 1) {
                                    "Iuran Internet (${selectedCards.size} Bulan)"
                                } else {
                                    "Iuran Internet (${billCard.periodMonth})"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(EscPosHelper.formatRupiah(subtotalFee), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        if (selectedCards.size > 1) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = selectedCards.joinToString(", ") { it.periodMonth },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }

                        if (uiState.adminFee > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Biaya Admin", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                Text("+ ${EscPosHelper.formatRupiah(uiState.adminFee)}", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                            }
                        }

                        if (uiState.discount > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Potongan Diskon", color = DangerRed, fontSize = 13.sp)
                                Text("- ${EscPosHelper.formatRupiah(uiState.discount)}", color = DangerRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TOTAL DIBAYAR:", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
                            Text(
                                text = EscPosHelper.formatRupiah(viewModel.calculateTotal()),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 20.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // LIVE PRINTER & BLUETOOTH STATUS CHIP
                val printerManager = viewModel.printerManager
                val isBtEnabled = printerManager.isBluetoothEnabled()
                val printerName = printerManager.getSelectedPrinterName()
                val hasPrinter = !printerManager.getSelectedPrinterAddress().isNullOrBlank()

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        !isBtEnabled -> if (isDark) WarningAmber.copy(alpha = 0.18f) else Color(0xFFFEF3C7)
                        !hasPrinter -> MaterialTheme.colorScheme.surfaceVariant
                        else -> if (isDark) SuccessGreen.copy(alpha = 0.18f) else Color(0xFFDCFCE7)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            !isBtEnabled -> WarningAmber.copy(alpha = 0.4f)
                            !hasPrinter -> MaterialTheme.colorScheme.outlineVariant
                            else -> SuccessGreen.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            !isBtEnabled -> WarningAmber
                                            !hasPrinter -> Slate400
                                            else -> SuccessGreen
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = when {
                                    !isBtEnabled -> "Bluetooth HP Nonaktif (Nyalakan)"
                                    !hasPrinter -> "Belum ada printer dipilih di Pengaturan"
                                    else -> "Printer Siap: $printerName"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    !isBtEnabled -> if (isDark) Color(0xFFFDE68A) else WarningAmberDark
                                    !hasPrinter -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> if (isDark) Color(0xFF6EE7B7) else SuccessGreenDark
                                }
                            )
                        }
                        Text(
                            text = "Thermal 58mm",
                            fontSize = 10.sp,
                            color = Slate400,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // SWIPE TO CONFIRM & PRINT BUTTON
                SwipeToConfirmButton(
                    onConfirmed = { viewModel.confirmAndPrintTransaction() },
                    text = "Geser untuk Bayar & Cetak »",
                    isProcessing = uiState.isProcessing,
                    isConfirmed = uiState.isConfirmed,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Modal Struk Selesai
    if (showReceiptModal && uiState.lastCompletedReceipt != null) {
        ReceiptPreviewDialog(
            receiptData = uiState.lastCompletedReceipt!!,
            isNewlyPaid = true,
            customerPhone = uiState.lastCompletedCustomerPhone ?: uiState.selectedCustomer?.phone,
            onDismiss = { showReceiptModal = false },
            onPrintAgain = { viewModel.reprintLastReceipt() },
            onDone = { showReceiptModal = false }
        )
    }

    // Modal Pembayaran QRIS Dinamis (GoPay Merchant)
    if (uiState.showQrisModal && uiState.qrisDynamicResult != null && uiState.selectedCustomer != null) {
        QrisPaymentDialog(
            dynamicResult = uiState.qrisDynamicResult!!,
            customer = uiState.selectedCustomer!!,
            periodMonth = uiState.selectedPeriodMonth,
            isProcessing = uiState.isProcessing,
            onConfirmPayment = {
                viewModel.confirmQrisPayment()
            },
            onDismiss = {
                viewModel.closeQrisPaymentDialog()
            }
        )
    }

    if (isOdpFilterOpen) {
        OdpFilterBottomSheet(
            odpOptions = uiState.odpOptions,
            selectedOdpKey = uiState.selectedOdpKey,
            itemUnitLabel = "nota",
            onSelectOdp = { key ->
                viewModel.setOdpFilter(key)
                isOdpFilterOpen = false
            },
            onDismiss = { isOdpFilterOpen = false }
        )
    }
}

private data class FilterChipBounds(
    val left: Float,
    val width: Float,
    val centerX: Float
)

