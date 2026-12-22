package com.example.ui.history

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.util.WhatsAppHelper
import com.example.ui.components.PullRefreshWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.TransactionEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.CrispCard
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.HistoryMiniTrendCard
import com.example.ui.components.LocalTopBarOnColoredHeader
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeIconBadge
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.components.bouncyClick
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import com.example.ui.components.AdminPinPromptDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    isAdmin: Boolean = true,
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null,
    onBackClick: (() -> Unit)? = null
) {
    if (onBackClick != null) {
        BackHandler { onBackClick() }
    }

    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val glassNotifier = com.example.ui.components.LocalGlassNotifier.current
    val coroutineScope = rememberCoroutineScope()
    var transactionPendingAuth by remember { mutableStateOf<TransactionEntity?>(null) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var isTotalMasked by remember { mutableStateOf(true) }

    if (transactionPendingAuth != null) {
        AdminPinPromptDialog(
            actionTitle = "Otorisasi Hapus Faktur",
            actionDescription = "Masukkan PIN Administrator untuk menghapus riwayat transaksi.",
            onDismiss = { transactionPendingAuth = null },
            onVerify = { pin -> onVerifyAdminPin?.invoke(pin) ?: false },
            onSuccess = {
                val target = transactionPendingAuth
                transactionPendingAuth = null
                if (target != null) {
                    viewModel.confirmDeleteTransaction(target)
                }
            }
        )
    }

    val isDark = isAppDarkTheme()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val filteredSum = remember(uiState.filteredTransactions) {
                uiState.filteredTransactions.sumOf { it.totalAmount }
            }
            AdaptiveThemeTopBar(
                hasOverlapHeaderBelow = true,
                title = {
                    Column {
                        Text(
                            text = "Riwayat Transaksi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "${uiState.filteredTransactions.size} transaksi tercatat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                },
                actions = {
                    val onColoredHeader = LocalTopBarOnColoredHeader.current
                    val crispColors = FintechCrispTheme.colors
                    val themeStyle = LocalThemeStyle.current
                    val isGlassPill = crispColors.isGlassStyle && !onColoredHeader
                    val isCarbonPill = themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION && !onColoredHeader
                    if (isAdmin && uiState.filteredTransactions.isNotEmpty()) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isTotalMasked = !isTotalMasked
                            },
                            shape = if (isGlassPill || isCarbonPill) RoundedCornerShape(50) else RoundedCornerShape(10.dp),
                            color = when {
                                onColoredHeader -> Color.White.copy(alpha = 0.18f)
                                isGlassPill -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
                                else -> SuccessGreen.copy(alpha = 0.12f)
                            },
                            border = when {
                                onColoredHeader -> BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                                isGlassPill -> BorderStroke(
                                    1.dp,
                                    Brush.verticalGradient(
                                        listOf(crispColors.specularBorderTop, crispColors.specularBorderBottom)
                                    )
                                )
                                else -> BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.28f))
                            },
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("history_toggle_total_eye")
                        ) {
                            val pillContentColor = if (onColoredHeader) {
                                Color.White
                            } else {
                                if (isDark) FintechEmerald80 else SuccessGreenDark
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                AnimatedContent(
                                    targetState = isTotalMasked,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                    label = "historyTopTotalMask"
                                ) { masked ->
                                    Text(
                                        text = if (masked) "Rp ••••••••" else EscPosHelper.formatRupiah(filteredSum),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = pillContentColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = if (isTotalMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isTotalMasked) "Tampilkan total nominal" else "Sembunyikan total nominal",
                                    tint = pillContentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    TopBarSearchIconButton(
                        hasActiveQuery = uiState.searchQuery.isNotBlank(),
                        onClick = { isSearchOpen = true },
                        contentDescription = "Cari riwayat transaksi",
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("btn_open_search_history")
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
                val listState = rememberLazyGridState()
                val showSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.filteredTransactions.isEmpty())
                val isListScrolled by remember(showSkeleton, uiState.filteredTransactions.isEmpty()) {
                    derivedStateOf {
                        !showSkeleton &&
                            uiState.filteredTransactions.isNotEmpty() &&
                            (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8)
                    }
                }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HistoryFilterBar(
                        methodFilter = uiState.methodFilter,
                        dateFilter = uiState.dateFilter,
                        searchQuery = uiState.searchQuery,
                        isSearchOpen = isSearchOpen,
                        resultCount = uiState.filteredTransactions.size,
                        isScrolled = isListScrolled,
                        onMethodSelected = { viewModel.onMethodFilterSelected(it) },
                        onDateSelected = { viewModel.onDateFilterSelected(it) },
                        onEditSearch = { isSearchOpen = true },
                        onClearSearch = { viewModel.onSearchQueryChanged("") },
                        onResetAll = { viewModel.resetFilters() }
                    )

                    // Transactions List
                    val bottomClearance = com.example.ui.components.adaptiveBottomClearance()
                    if (showSkeleton) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            val columns = if (maxWidth >= 720.dp) 2 else 1
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(top = 6.dp, bottom = bottomClearance)
                            ) {
                                items(
                                    count = 3,
                                    key = { "history_skeleton_$it" },
                                    contentType = { "skeleton" }
                                ) {
                                    GlassSkeletonCard(modifier = Modifier.animateItem())
                                }
                            }
                        }
                    } else if (uiState.filteredTransactions.isEmpty()) {
                        val hasTransactions = uiState.transactions.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = bottomClearance),
                            contentAlignment = Alignment.Center
                        ) {
                            CrispCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (hasTransactions) Icons.Default.FilterAltOff else Icons.Default.Receipt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = if (hasTransactions) "Transaksi Tidak Ditemukan" else "Belum Ada Riwayat",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (hasTransactions) {
                                            "Tidak ada transaksi yang cocok dengan filter metode, tanggal, atau kata kunci pencarian."
                                        } else {
                                            "Transaksi yang lunas di Kasir tampil di sini."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    if (hasTransactions) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        OutlinedButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.resetFilters()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_history_empty_reset_filter")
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
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                    val columns = if (maxWidth >= 720.dp) 2 else 1
                    LazyVerticalGrid(
                        state = listState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(if (columns == 1) 8.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomClearance)
                    ) {
                        if (uiState.dailyTrend.isNotEmpty()) {
                            item(
                                key = "history_mini_trend",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "trend_chart"
                            ) {
                                HistoryMiniTrendCard(
                                    modifier = Modifier.animateItem(),
                                    dailyPoints = uiState.dailyTrend,
                                    paymentBreakdown = uiState.paymentBreakdown,
                                    isAdmin = isAdmin,
                                    maskAmounts = isTotalMasked
                                )
                            }
                        }

                        items(
                            items = uiState.filteredTransactions,
                            key = { it.id },
                            contentType = { "history_card" }
                        ) { trx ->
                            Box(modifier = Modifier.animateItem()) {
                                HistoryItemCard(
                                    transaction = trx,
                                    isAdmin = isAdmin,
                                    onClickCard = { viewModel.openInvoiceDetail(trx) },
                                    onPrintReceipt = { viewModel.printReceipt(trx) },
                                    onDelete = {
                                        if (isAdmin) {
                                            viewModel.confirmDeleteTransaction(trx)
                                        } else {
                                            transactionPendingAuth = trx
                                        }
                                    },
                                onContactWhatsApp = {
                                    coroutineScope.launch {
                                        val phone = viewModel.getCustomerPhone(trx.customerId)
                                        val waTemplate = com.example.util.WhatsAppTemplateManager.getConfig(context).paymentReceiptTemplate
                                        val businessInfo = com.example.util.WhatsAppTemplateManager.resolveBusinessInfo(context)
                                        val msg = com.example.util.WhatsAppTemplateManager.renderPaymentReceipt(
                                            template = waTemplate,
                                            businessName = businessInfo.name,
                                            businessAddress = businessInfo.address,
                                            businessPhone = businessInfo.phone,
                                            invoiceNo = trx.invoiceNumber,
                                            paidAtMillis = trx.paidAt,
                                            customerName = trx.customerName,
                                            customerCode = trx.customerCode,
                                            period = trx.periodMonth,
                                            packageName = trx.packageName,
                                            odpLocation = "",
                                            monthlyFee = trx.monthlyFee,
                                            adminFee = trx.adminFee,
                                            discount = trx.discount,
                                            totalAmount = trx.totalAmount,
                                            paymentMethod = trx.paymentMethod,
                                            cashierName = trx.cashierName,
                                            footerMessage = businessInfo.footer
                                        )

                                        WhatsAppHelper.sendWhatsAppMessage(context, phone, msg)
                                    }
                                }
                                )
                            }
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
            placeholder = "Cari nama, invoice, ID, paket...",
            inputTestTag = "history_search_input",
            onDismiss = { isSearchOpen = false }
        )
    }
    }

    // Modal Konfirmasi Hapus Transaksi
    uiState.transactionToDelete?.let { trx ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteDialog() },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DangerRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = DangerRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Hapus Riwayat Transaksi?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus transaksi ${trx.invoiceNumber} atas nama ${trx.customerName} (${EscPosHelper.formatRupiah(trx.totalAmount)})? Status tagihan pelanggan akan kembali menjadi belum lunas.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.executeDeleteTransaction() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Hapus Transaksi", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDeleteDialog() }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Modal Struk Preview Cetak Ulang (Elegan & Lengkap)
    uiState.selectedTransactionForReceipt?.let { data ->
        var customerPhone by remember(data.invoiceNo) { mutableStateOf<String?>(null) }
        LaunchedEffect(data.invoiceNo) {
            val trx = uiState.transactions.firstOrNull { it.invoiceNumber == data.invoiceNo }
            if (trx != null) {
                customerPhone = viewModel.getCustomerPhone(trx.customerId)
            }
        }

        ReceiptPreviewDialog(
            receiptData = data,
            isNewlyPaid = false,
            customerPhone = customerPhone,
            onDismiss = { viewModel.dismissReceiptDialog() },
            onPrintAgain = {
                coroutineScope.launch {
                    val trx = uiState.transactions.firstOrNull { it.invoiceNumber == data.invoiceNo }
                    trx?.let { viewModel.printReceipt(it) }
                }
            },
            onDone = {
                viewModel.dismissReceiptDialog()
            }
        )
    }
}

@Composable
fun HistoryItemCard(
    transaction: TransactionEntity,
    isAdmin: Boolean = true,
    onClickCard: () -> Unit,
    onPrintReceipt: () -> Unit,
    onDelete: () -> Unit,
    onContactWhatsApp: () -> Unit
) {
    val dateStr = remember(transaction.paidAt) {
        com.example.util.DateFormatter.formatFullDateTime(transaction.paidAt)
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isPrintingThisItem by remember { mutableStateOf(false) }

    val isDark = isAppDarkTheme()
    val methodColor = when (transaction.paymentMethod.uppercase()) {
        "TUNAI" -> SuccessGreen
        "TRANSFER" -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF0284C7)
    }

    ThemeAccentCard(
        accentColor = methodColor,
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClick { onClickCard() }
            .testTag("history_item_${transaction.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                ) {
                    ThemeIconBadge(
                        icon = Icons.Default.Check,
                        tint = SuccessGreen,
                        size = 36.dp,
                        iconSize = 18.dp,
                        gradientColors = listOf(SuccessGreen, Color(0xFF047857))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = transaction.customerName,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = transaction.customerCode,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${transaction.packageName} • ${transaction.periodMonth}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${transaction.invoiceNumber} • $dateStr • ${transaction.cashierName}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = EscPosHelper.formatRupiah(transaction.totalAmount),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFF34D399) else SuccessGreenDark,
                        fontSize = 15.5.sp
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    ThemeStatusPill(
                        text = transaction.paymentMethod,
                        color = methodColor
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
            )

            val cardHaptic = LocalHapticFeedback.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (!isPrintingThisItem) {
                            cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isPrintingThisItem = true
                            Toast.makeText(context, "Mengirim struk ke printer...", Toast.LENGTH_SHORT).show()
                            onPrintReceipt()
                            coroutineScope.launch {
                                kotlinx.coroutines.delay(2500)
                                isPrintingThisItem = false
                            }
                        }
                    },
                    enabled = !isPrintingThisItem,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    if (isPrintingThisItem) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cetak...", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(imageVector = Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cetak", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                FilledTonalButton(
                    onClick = {
                        cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onContactWhatsApp()
                    },
                    modifier = Modifier
                        .weight(1.1f)
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = SuccessGreen.copy(alpha = 0.14f),
                        contentColor = if (isDark) FintechEmerald80 else SuccessGreenDark
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(15.dp), tint = SuccessGreen)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kirim WA", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }

                if (isAdmin) {
                    FilledTonalIconButton(
                        onClick = {
                            cardHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDelete()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = DangerRed.copy(alpha = 0.14f),
                            contentColor = DangerRed
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
