package com.example.ui.settings.tabs

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.TransactionEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.CrispCard
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.GlassBannerType
import com.example.ui.components.LocalGlassNotifier
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.settings.FinancialReportData
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.reports.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FinancialReportsTab(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState,
    onPreviewReceipt: (EscPosHelper.ReceiptData) -> Unit
) {
    val context = LocalContext.current
    val glassNotifier = LocalGlassNotifier.current
    val report = uiState.reportData
    val periodFilter = uiState.periodFilter

    var searchQuery by remember { mutableStateOf("") }
    var isSearchOpen by remember { mutableStateOf(false) }
    var selectedMethodFilter by remember { mutableStateOf("ALL") }
    var isPrintingReport by remember { mutableStateOf(false) }
    var showAllTransactions by remember { mutableStateOf(false) }
    var isRevenueMasked by remember { mutableStateOf(true) }

    val displayTransactions = remember(report.transactions, searchQuery, selectedMethodFilter) {
        report.transactions.filter { trx ->
            val matchesSearch = searchQuery.isBlank() ||
                trx.customerName.contains(searchQuery, ignoreCase = true) ||
                trx.invoiceNumber.contains(searchQuery, ignoreCase = true) ||
                trx.customerCode.contains(searchQuery, ignoreCase = true) ||
                trx.cashierName.contains(searchQuery, ignoreCase = true)

            val matchesMethod = when (selectedMethodFilter) {
                "ALL" -> true
                else -> trx.paymentMethod.equals(selectedMethodFilter, ignoreCase = true)
            }

            matchesSearch && matchesMethod
        }
    }

    val visibleTransactions = remember(displayTransactions, showAllTransactions) {
        if (showAllTransactions || displayTransactions.size <= 15) {
            displayTransactions
        } else {
            displayTransactions.take(15)
        }
    }

    val bottomPadding = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    val onPrintReportClick: () -> Unit = {
        isPrintingReport = true
        viewModel.printCurrentPeriodReport(printedBy = "Admin") { success, msg ->
            isPrintingReport = false
            if (glassNotifier != null) {
                glassNotifier.show(
                    title = if (success) "Rekap Dicetak" else "Gagal Cetak Rekap",
                    message = msg,
                    type = if (success) GlassBannerType.SUCCESS else GlassBannerType.ERROR
                )
            } else {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val onShareWhatsAppClick: () -> Unit = {
        val shareText = ReportExportHelper.generateWhatsAppText(
            businessName = uiState.businessName,
            periodTitle = periodFilter.getDisplayRangeTitle(),
            periodType = periodFilter.type,
            reportData = report,
            undepositedCash = report.undepositedCashTotal
        )
        ReportExportHelper.shareReportViaWhatsApp(context, shareText)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isTwoPane = maxWidth >= 720.dp

        if (isTwoPane) {
            // Canonical Adaptive 2-Pane Layout for Tablets / Foldables / Landscape
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1120.dp)
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
                ) {
                    item {
                        PeriodSelectorCard(
                            filter = periodFilter,
                            onSelectType = { viewModel.setPeriodFilterType(it) },
                            onPrev = { viewModel.navigatePeriodOffset(-1) },
                            onNext = { viewModel.navigatePeriodOffset(1) },
                            onResetToCurrent = { viewModel.resetPeriodToCurrent() }
                        )
                    }
                    item {
                        HeroFinancialCard(
                            report = report,
                            periodType = periodFilter.type,
                            onJumpToToday = {
                                viewModel.setPeriodFilterType(ReportPeriodType.DAILY)
                            },
                            isRevenueMasked = isRevenueMasked,
                            onToggleRevenueMask = { isRevenueMasked = !isRevenueMasked }
                        )
                    }
                    item {
                        ReportActionButtonsRow(
                            isPrintingReport = isPrintingReport,
                            onPrintClick = onPrintReportClick,
                            onShareWhatsAppClick = onShareWhatsAppClick
                        )
                    }
                    item {
                        PaymentMethodDonutChart(
                            cashAmount = report.cashTotal,
                            transferAmount = report.transferTotal,
                            qrisAmount = report.qrisTotal,
                            totalAmount = report.totalRevenue
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
                ) {
                    item {
                        Modern3DBarChart(
                            points = report.chartPoints,
                            periodType = periodFilter.type,
                            selectedPoint = uiState.selectedChartPoint,
                            dailyAverageOverride = if (periodFilter.type == ReportPeriodType.WEEKLY || periodFilter.type == ReportPeriodType.MONTHLY) {
                                report.dailyAverageRevenue
                            } else null,
                            onSelectPoint = { viewModel.setSelectedChartPoint(it) },
                            onInspectDay = { ts -> viewModel.inspectDay(ts) }
                        )
                    }
                    item {
                        DetailedBreakdownCard(
                            report = report,
                            periodType = periodFilter.type,
                            onInspectDay = { ts -> viewModel.inspectDay(ts) }
                        )
                    }
                    stickyHeader(key = "report_trx_filter_sticky_wide") {
                        StickyReportFilterBar(
                            displayCount = displayTransactions.size,
                            totalCount = report.transactionCount,
                            searchQuery = searchQuery,
                            isSearchOpen = isSearchOpen,
                            selectedMethodFilter = selectedMethodFilter,
                            onOpenSearch = { isSearchOpen = true },
                            onSearchChange = { searchQuery = it },
                            onMethodSelect = { selectedMethodFilter = it },
                            onResetFilters = {
                                selectedMethodFilter = "ALL"
                                searchQuery = ""
                            }
                        )
                    }
                    if (visibleTransactions.isEmpty()) {
                        item {
                            EmptyReportTransactionsCard(
                                hasActiveFilter = selectedMethodFilter != "ALL" || searchQuery.isNotBlank(),
                                onResetFilters = {
                                    selectedMethodFilter = "ALL"
                                    searchQuery = ""
                                }
                            )
                        }
                    } else {
                        items(visibleTransactions, key = { it.id }) { trx ->
                            ModernTransactionReportCard(
                                trx = trx,
                                uiState = uiState,
                                onPreviewReceipt = onPreviewReceipt
                            )
                        }
                        if (displayTransactions.size > 15) {
                            item {
                                ExpandTransactionsToggleButton(
                                    showAll = showAllTransactions,
                                    totalCount = displayTransactions.size,
                                    onToggle = { showAllTransactions = !showAllTransactions }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Concise Single-Column Layout for Phones (maxWidth capped cleanly for Medium screens)
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding)
            ) {
                // 1. Period Selector (Harian / Mingguan / Bulanan / Tahunan / Semua)
                item {
                    PeriodSelectorCard(
                        filter = periodFilter,
                        onSelectType = { viewModel.setPeriodFilterType(it) },
                        onPrev = { viewModel.navigatePeriodOffset(-1) },
                        onNext = { viewModel.navigatePeriodOffset(1) },
                        onResetToCurrent = { viewModel.resetPeriodToCurrent() }
                    )
                }

                // 2. Hero Financial Summary + Daily KPIs + Collapsible Accounting Detail
                item {
                    HeroFinancialCard(
                        report = report,
                        periodType = periodFilter.type,
                        onJumpToToday = {
                            viewModel.setPeriodFilterType(ReportPeriodType.DAILY)
                        },
                        isRevenueMasked = isRevenueMasked,
                        onToggleRevenueMask = { isRevenueMasked = !isRevenueMasked }
                    )
                }

                // 3. Action Buttons (Cetak Rekap & WhatsApp)
                item {
                    ReportActionButtonsRow(
                        isPrintingReport = isPrintingReport,
                        onPrintClick = onPrintReportClick,
                        onShareWhatsAppClick = onShareWhatsAppClick
                    )
                }

                // 4. Bar Chart (Hourly for Harian, Daily for Mingguan/Bulanan, Monthly for Tahunan)
                item {
                    Modern3DBarChart(
                        points = report.chartPoints,
                        periodType = periodFilter.type,
                        selectedPoint = uiState.selectedChartPoint,
                        dailyAverageOverride = if (periodFilter.type == ReportPeriodType.WEEKLY || periodFilter.type == ReportPeriodType.MONTHLY) {
                            report.dailyAverageRevenue
                        } else null,
                        onSelectPoint = { viewModel.setSelectedChartPoint(it) },
                        onInspectDay = { ts -> viewModel.inspectDay(ts) }
                    )
                }

                // 5. Concise Tabbed Breakdown Card (Harian | Petugas | Paket WiFi)
                item {
                    DetailedBreakdownCard(
                        report = report,
                        periodType = periodFilter.type,
                        onInspectDay = { ts -> viewModel.inspectDay(ts) }
                    )
                }

                // 6. Payment Method Donut Chart
                item {
                    PaymentMethodDonutChart(
                        cashAmount = report.cashTotal,
                        transferAmount = report.transferTotal,
                        qrisAmount = report.qrisTotal,
                        totalAmount = report.totalRevenue
                    )
                }

                // 7. Sticky Transactions Filter Bar
                stickyHeader(key = "report_trx_filter_sticky_phone") {
                    StickyReportFilterBar(
                        displayCount = displayTransactions.size,
                        totalCount = report.transactionCount,
                        searchQuery = searchQuery,
                        isSearchOpen = isSearchOpen,
                        selectedMethodFilter = selectedMethodFilter,
                        onOpenSearch = { isSearchOpen = true },
                        onSearchChange = { searchQuery = it },
                        onMethodSelect = { selectedMethodFilter = it },
                        onResetFilters = {
                            selectedMethodFilter = "ALL"
                            searchQuery = ""
                        }
                    )
                }

                // 8. Transactions List
                if (visibleTransactions.isEmpty()) {
                    item {
                        EmptyReportTransactionsCard(
                            hasActiveFilter = selectedMethodFilter != "ALL" || searchQuery.isNotBlank(),
                            onResetFilters = {
                                selectedMethodFilter = "ALL"
                                searchQuery = ""
                            }
                        )
                    }
                } else {
                    items(visibleTransactions, key = { it.id }) { trx ->
                        ModernTransactionReportCard(
                            trx = trx,
                            uiState = uiState,
                            onPreviewReceipt = onPreviewReceipt
                        )
                    }
                    if (displayTransactions.size > 15) {
                        item {
                            ExpandTransactionsToggleButton(
                                showAll = showAllTransactions,
                                totalCount = displayTransactions.size,
                                onToggle = { showAllTransactions = !showAllTransactions }
                            )
                        }
                    }
                }
            }
        }

        FloatingKeyboardSearchOverlay(
            visible = isSearchOpen,
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Cari pelanggan, invoice, atau staf...",
            inputTestTag = "report_search_trx_input",
            onDismiss = { isSearchOpen = false }
        )
    }
}

@Composable
private fun ReportActionButtonsRow(
    isPrintingReport: Boolean,
    onPrintClick: () -> Unit,
    onShareWhatsAppClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onPrintClick,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_print_thermal_report"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            enabled = !isPrintingReport
        ) {
            if (isPrintingReport) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Print,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cetak Rekap",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1
                )
            }
        }

        Button(
            onClick = onShareWhatsAppClick,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("btn_share_wa_report"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "WhatsApp",
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StickyReportFilterBar(
    displayCount: Int,
    totalCount: Int,
    searchQuery: String,
    isSearchOpen: Boolean,
    selectedMethodFilter: String,
    onOpenSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onMethodSelect: (String) -> Unit,
    onResetFilters: () -> Unit
) {
    var methodMenuExpanded by remember { mutableStateOf(false) }
    val methods = remember {
        listOf(
            "ALL" to "Semua Metode",
            "TUNAI" to "Tunai",
            "TRANSFER" to "Transfer",
            "QRIS" to "QRIS"
        )
    }
    val activeMethodLabel = methods.firstOrNull { it.first == selectedMethodFilter }?.second ?: "Semua Metode"
    val hasActiveFilter = selectedMethodFilter != "ALL" || searchQuery.isNotBlank()

    // Solid themed surface backdrop so scrolled transaction cards never bleed behind the sticky bar
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 4.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CrispCard(
            cornerRadius = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("report_sticky_filter_bar")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Transaksi ($displayCount)",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.95f)
                    )

                    // Single-line method dropdown trigger
                    Box(modifier = Modifier.weight(1.15f)) {
                        val isMethodActive = selectedMethodFilter != "ALL"
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (isMethodActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isMethodActive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            onClick = { methodMenuExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("report_method_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = null,
                                    tint = if (isMethodActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeMethodLabel,
                                    fontFamily = themeLabelFontFamily(LocalThemeStyle.current),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMethodActive) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Pilih metode pembayaran",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = methodMenuExpanded,
                            onDismissRequest = { methodMenuExpanded = false }
                        ) {
                            methods.forEach { (key, label) ->
                                val selected = selectedMethodFilter == key
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onMethodSelect(key)
                                        methodMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("report_method_filter_$key")
                                )
                            }
                        }
                    }

                    TopBarSearchIconButton(
                        hasActiveQuery = searchQuery.isNotBlank(),
                        onClick = onOpenSearch,
                        contentDescription = "Cari transaksi laporan",
                        modifier = Modifier.testTag("btn_open_search_report")
                    )
                }

                ActiveSearchQueryChip(
                    query = searchQuery,
                    isSearchOpen = isSearchOpen,
                    onEditClick = onOpenSearch,
                    onClearClick = { onSearchChange("") }
                )

                AnimatedVisibility(visible = hasActiveFilter) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Menampilkan $displayCount dari $totalCount transaksi",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("report_filter_result_count")
                        )
                        TextButton(
                            onClick = onResetFilters,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_report_filter_reset")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyReportTransactionsCard(
    hasActiveFilter: Boolean = false,
    onResetFilters: () -> Unit = {}
) {
    CrispCard(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Tidak Ada Transaksi",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp
            )
            Text(
                text = if (hasActiveFilter) {
                    "Tidak ditemukan transaksi yang cocok dengan filter aktif."
                } else {
                    "Tidak ditemukan transaksi pada periode ini."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center
            )
            if (hasActiveFilter) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_report_empty_reset_filter")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Filter", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ExpandTransactionsToggleButton(
    showAll: Boolean,
    totalCount: Int,
    onToggle: () -> Unit
) {
    CrispCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth(), onClick = onToggle) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (showAll) "Tampilkan Lebih Ringkas" else "Lihat Semua $totalCount Transaksi",
                color = IosBlue,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
        }
    }
}

@Composable
private fun ModernTransactionReportCard(
    trx: TransactionEntity,
    uiState: SettingsUiState,
    onPreviewReceipt: (EscPosHelper.ReceiptData) -> Unit
) {
    val sdf = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID"))
    val dateFormatted = sdf.format(Date(trx.paidAt))

    val methodColor = when (trx.paymentMethod.uppercase()) {
        "TUNAI" -> IosEmerald
        "TRANSFER" -> IosBlue
        else -> IosIndigo
    }

    ThemeAccentCard(
        accentColor = methodColor,
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            onPreviewReceipt(
                EscPosHelper.ReceiptData(
                    businessName = uiState.businessName,
                    businessAddress = uiState.businessAddress,
                    businessPhone = uiState.businessPhone,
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
                    date = trx.paidAt,
                    template = uiState.receiptTemplate,
                    footerMessage = uiState.footerMessage
                )
            )
        }
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trx.customerName,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ThemeStatusPill(
                        text = trx.paymentMethod,
                        color = methodColor
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${trx.invoiceNumber} • ${trx.periodMonth}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateFormatted • ${trx.cashierName}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = EscPosHelper.formatRupiah(trx.totalAmount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IosBlue.copy(alpha = 0.13f),
                    border = BorderStroke(0.6.dp, IosBlue.copy(alpha = 0.24f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Receipt, contentDescription = null, tint = IosBlue, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Struk", color = IosBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
