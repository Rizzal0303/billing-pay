package com.example.ui.settings.reports

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.EscPosHelper
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.settings.FinancialReportData
import com.example.ui.theme.*

@Composable
fun PeriodSelectorCard(
    filter: PeriodFilterState,
    onSelectType: (ReportPeriodType) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onResetToCurrent: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val types = listOf(
        ReportPeriodType.DAILY,
        ReportPeriodType.WEEKLY,
        ReportPeriodType.MONTHLY,
        ReportPeriodType.YEARLY,
        ReportPeriodType.ALL_TIME
    )

    var periodMenuExpanded by remember { mutableStateOf(false) }
    val isAllTime = filter.type == ReportPeriodType.ALL_TIME
    val compactTitle = remember(filter) {
        if (isAllTime) "Semua Riwayat" else filter.getDisplayRangeTitle()
    }

    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Compact period-type dropdown (left)
                Box {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.30f)
                        ),
                        onClick = { periodMenuExpanded = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("report_period_dropdown")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = filter.type.label,
                                fontFamily = themeLabelFontFamily(LocalThemeStyle.current),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Pilih periode",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = periodMenuExpanded,
                        onDismissRequest = { periodMenuExpanded = false }
                    ) {
                        types.forEach { type ->
                            val isSelected = filter.type == type
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = type.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                },
                                trailingIcon = if (isSelected) {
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
                                    periodMenuExpanded = false
                                    onSelectType(type)
                                },
                                modifier = Modifier.testTag("report_period_${type.name.lowercase()}")
                            )
                        }
                    }
                }

                // Inline date range navigation (right)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.50f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onPrev,
                            enabled = !isAllTime,
                            modifier = Modifier.testTag("btn_period_prev")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Periode sebelumnya",
                                tint = if (!isAllTime) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        ) {
                            if (!isAllTime && filter.isCurrentPeriod()) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(if (isDark) Color(0xFF6EE7B7) else IosEmerald, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = compactTitle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("period_range_title")
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            enabled = !isAllTime,
                            modifier = Modifier.testTag("btn_period_next")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Periode berikutnya",
                                tint = if (!isAllTime) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            // Conditional return-to-current pill only when viewing a past/future period
            AnimatedVisibility(visible = !filter.isCurrentPeriod() && !isAllTime) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f),
                        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                        onClick = onResetToCurrent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_period_reset_current")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kembali ke ${filter.getCurrentBadgeLabel()}",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroFinancialCard(
    report: FinancialReportData,
    periodType: ReportPeriodType,
    onJumpToToday: () -> Unit,
    isRevenueMasked: Boolean = true,
    onToggleRevenueMask: (() -> Unit)? = null
) {
    var showAccountingDetail by remember { mutableStateOf(false) }
    var internalMasked by remember { mutableStateOf(true) }
    val masked = if (onToggleRevenueMask != null) isRevenueMasked else internalMasked
    val haptic = LocalHapticFeedback.current
    val toggleMask: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (onToggleRevenueMask != null) {
            onToggleRevenueMask()
        } else {
            internalMasked = !internalMasked
        }
    }

    FintechHeroCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_hero_card")
    ) {
        // 1. Top Header: Total Omzet + Eye Toggle + Delta + Trx Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (periodType == ReportPeriodType.DAILY) "OMZET HARIAN BERSIH" else "TOTAL OMZET PERIODE",
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.5.sp,
                        letterSpacing = 0.9.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                AnimatedContent(
                    targetState = masked,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "reportHeroRevenueMask"
                ) { isHidden ->
                    Text(
                        text = if (isHidden) "Rp •••••••••" else EscPosHelper.formatRupiah(report.totalRevenue),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        fontSize = 26.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("report_hero_total_revenue_text")
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = toggleMask)
                            .testTag("report_toggle_revenue_eye"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (masked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (masked) "Tampilkan nominal laporan" else "Sembunyikan nominal laporan",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(13.dp)
                        )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${report.transactionCount} Trx",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                report.periodDeltaPercent?.let { delta ->
                    val isUp = delta >= 0
                    val pillColor = if (isUp) Color(0xFF10B981) else Color(0xFFF59E0B)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillColor.copy(alpha = 0.24f),
                        border = BorderStroke(0.7.dp, pillColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${if (isUp) "+" else ""}$delta% vs lalu",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Concise 2x2 Daily & Performance KPI Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dailyDeltaText = report.dailyDeltaPercent?.let { d ->
                    "${if (d >= 0) "+" else ""}$d% vs kemarin"
                } ?: "${report.todayTransactionCount} trx hari ini"

                HeroKpiTile(
                    label = "Hari Ini",
                    value = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(report.todayRevenue),
                    subLabel = dailyDeltaText,
                    accentColor = Color(0xFF6EE7B7),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onJumpToToday() }
                        .testTag("kpi_today_revenue")
                )

                val avgValue = if (periodType == ReportPeriodType.DAILY) {
                    report.averagePerTransaction
                } else {
                    report.dailyAverageRevenue
                }
                val avgTitle = if (periodType == ReportPeriodType.DAILY) "Rata-rata / Trx" else "Rata-rata / Hari"
                val avgSub = if (periodType == ReportPeriodType.DAILY) {
                    "Dari ${report.transactionCount} transaksi"
                } else {
                    "${report.activeDaysCount} hari aktif / ${report.periodDaysSpan} hr"
                }

                HeroKpiTile(
                    label = avgTitle,
                    value = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(avgValue),
                    subLabel = avgSub,
                    accentColor = Color(0xFF7DD3FC),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_daily_average")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val thirdTitle = if (periodType == ReportPeriodType.DAILY) "Kemarin" else "Hari Tertinggi"
                val thirdVal = if (masked) {
                    "Rp ••••••"
                } else if (periodType == ReportPeriodType.DAILY) {
                    EscPosHelper.formatRupiah(report.yesterdayRevenue)
                } else {
                    EscPosHelper.formatRupiah(report.bestDay?.totalAmount ?: 0L)
                }
                val thirdSub = if (periodType == ReportPeriodType.DAILY) {
                    "Pembanding harian"
                } else {
                    report.bestDay?.let { "${it.shortDate} • ${it.transactionCount} trx" } ?: "Belum ada transaksi"
                }

                HeroKpiTile(
                    label = thirdTitle,
                    value = thirdVal,
                    subLabel = thirdSub,
                    accentColor = Color(0xFFFDE68A),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_best_or_yesterday")
                )

                HeroKpiTile(
                    label = "Piutang Unpaid",
                    value = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(report.unpaidBillTotal),
                    subLabel = "${report.unpaidBillCount} tagihan belum lunas",
                    accentColor = Color(0xFFFCA5A5),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_unpaid_bills")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2b. Net Profit Summary Strip (Omzet - Pengeluaran)
        val isProfit = report.netProfit >= 0L
        val profitAccent = if (isProfit) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
        val profitBg = if (isProfit) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFFEF4444).copy(alpha = 0.20f)
        val profitBorder = if (isProfit) Color(0xFF6EE7B7).copy(alpha = 0.35f) else Color(0xFFFCA5A5).copy(alpha = 0.42f)
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = profitBg,
            border = BorderStroke(0.8.dp, profitBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_net_profit_strip")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(profitAccent, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isProfit) "Laba Bersih" else "Rugi Bersih",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        report.profitMarginPercent?.let { margin ->
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Margin $margin%",
                                    color = profitAccent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (masked) "Pengeluaran: Rp ••••••"
                        else "Pengeluaran: ${EscPosHelper.formatRupiah(report.totalExpenses)} (${report.expenseCount} cat.)",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (masked) "Rp ••••••" else {
                        if (report.netProfit < 0L) "-${EscPosHelper.formatRupiah(-report.netProfit)}"
                        else EscPosHelper.formatRupiah(report.netProfit)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = profitAccent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Payment Methods Trio
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroMethodPill(title = "Tunai", amount = report.cashTotal, masked = masked, dotColor = FintechEmerald80, modifier = Modifier.weight(1f))
            HeroMethodPill(title = "Transfer", amount = report.transferTotal, masked = masked, dotColor = FintechTeal80, modifier = Modifier.weight(1f))
            HeroMethodPill(title = "QRIS", amount = report.qrisTotal, masked = masked, dotColor = Color(0xFFFBBF24), modifier = Modifier.weight(1f))
        }

        if (report.undepositedCashTotal > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = IosAmber.copy(alpha = 0.22f),
                border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Color(0xFFFDE68A), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tunai Belum Disetor",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                    Text(
                        text = EscPosHelper.formatRupiah(report.undepositedCashTotal),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color(0xFFFDE68A),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. Compact Toggleable Accounting & Deposit Detail
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.11f),
            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { showAccountingDetail = !showAccountingDetail }
                .testTag("btn_toggle_accounting_detail")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Rincian Pokok, Admin, Diskon & Setoran",
                            color = Color.White.copy(alpha = 0.90f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = if (showAccountingDetail) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showAccountingDetail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f), thickness = 0.7.dp)
                        Spacer(modifier = Modifier.height(2.dp))
                        HeroDetailLine("Tagihan Pokok Paket", EscPosHelper.formatRupiah(report.basePackageTotal))
                        HeroDetailLine("Biaya Admin", "+${EscPosHelper.formatRupiah(report.adminFeeTotal)}", Color(0xFF7DD3FC))
                        HeroDetailLine("Total Diskon", "-${EscPosHelper.formatRupiah(report.discountTotal)}", Color(0xFFFCA5A5))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.6.dp)
                        HeroDetailLine(
                            "Pengeluaran Operasional (${report.expenseCount})",
                            if (masked) "Rp ••••••" else "-${EscPosHelper.formatRupiah(report.totalExpenses)}",
                            Color(0xFFFCA5A5)
                        )
                        HeroDetailLine(
                            if (report.netProfit >= 0L) "Laba Bersih" else "Rugi Bersih",
                            if (masked) "Rp ••••••" else {
                                if (report.netProfit < 0L) "-${EscPosHelper.formatRupiah(-report.netProfit)}"
                                else EscPosHelper.formatRupiah(report.netProfit)
                            },
                            if (report.netProfit >= 0L) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.6.dp)
                        HeroDetailLine("Tunai Sudah Disetor", EscPosHelper.formatRupiah(report.depositedCashTotal), Color(0xFF6EE7B7))
                        HeroDetailLine("Tunai Belum Disetor", EscPosHelper.formatRupiah(report.undepositedCashTotal), Color(0xFFFDE68A))
                        HeroDetailLine("Total Non-Tunai (TF/QRIS)", EscPosHelper.formatRupiah(report.nonCashTotal))
                        if (periodType != ReportPeriodType.DAILY && report.transactionCount > 0) {
                            HeroDetailLine("Rata-rata Nominal / Trx", EscPosHelper.formatRupiah(report.averagePerTransaction))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroKpiTile(
    label: String,
    value: String,
    subLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.11f))
            .border(0.7.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(accentColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subLabel,
            color = accentColor.copy(alpha = 0.92f),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroMethodPill(
    title: String,
    amount: Long,
    masked: Boolean = false,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(0.7.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(13.dp))
            .padding(horizontal = 9.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(amount),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroDetailLine(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 11.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp
        )
    }
}

/**
 * Kartu Rekap Terpadu yang ringkas dengan 3 switcher:
 * 0 = Harian (hitungan per hari), 1 = Petugas/Kasir, 2 = Paket WiFi.
 */
@Composable
fun DetailedBreakdownCard(
    report: FinancialReportData,
    periodType: ReportPeriodType,
    onInspectDay: (Long) -> Unit
) {
    var activeSegment by remember { mutableIntStateOf(0) }
    var showAllDays by remember { mutableStateOf(false) }

    val segments = listOf("Harian", "Petugas", "Paket WiFi")

    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan Rincian",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.5.sp
                )

                val badgeText = when (activeSegment) {
                    0 -> "${report.dailyBreakdown.size} Hari"
                    1 -> "${report.staffDetails.size} Petugas"
                    else -> "${report.packageDetails.size} Paket"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = badgeText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact 3-pill internal switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                    .border(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                segments.forEachIndexed { idx, label ->
                    val isSelected = activeSegment == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable { activeSegment = idx }
                            .padding(vertical = 8.dp)
                            .testTag("breakdown_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = activeSegment,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "BreakdownSegmentSwitch"
            ) { seg ->
                when (seg) {
                    0 -> {
                        if (report.dailyBreakdown.isEmpty()) {
                            EmptyBreakdownHint("Belum ada pemasukan harian pada periode ini")
                        } else {
                            val maxDaily = report.dailyBreakdown.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1L) ?: 1L
                            val visibleRows = if (showAllDays || report.dailyBreakdown.size <= 5) {
                                report.dailyBreakdown
                            } else {
                                report.dailyBreakdown.take(5)
                            }

                            Column {
                                visibleRows.forEachIndexed { index, row ->
                                    DailyFinancialRowItem(
                                        row = row,
                                        maxDailyAmount = maxDaily,
                                        isPeakDay = report.bestDay?.dateKey == row.dateKey && report.dailyBreakdown.size > 1,
                                        clickableToInspect = periodType != ReportPeriodType.DAILY,
                                        onClick = {
                                            if (periodType != ReportPeriodType.DAILY) {
                                                onInspectDay(row.timestamp)
                                            }
                                        }
                                    )
                                    if (index < visibleRows.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.8.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                }

                                if (report.dailyBreakdown.size > 5) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        onClick = { showAllDays = !showAllDays },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("btn_toggle_all_days")
                                    ) {
                                        Text(
                                            text = if (showAllDays) {
                                                "Tampilkan Ringkas (5 Hari)"
                                            } else {
                                                "Lihat Semua (${report.dailyBreakdown.size} Hari)"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = IosBlue
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (report.staffDetails.isEmpty()) {
                            EmptyBreakdownHint("Belum ada transaksi petugas pada periode ini")
                        } else {
                            Column {
                                report.staffDetails.forEachIndexed { index, item ->
                                    StaffBreakdownRowItem(item = item, totalRevenue = report.totalRevenue)
                                    if (index < report.staffDetails.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.8.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f),
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (report.packageDetails.isEmpty()) {
                            EmptyBreakdownHint("Belum ada data penjualan paket pada periode ini")
                        } else {
                            Column {
                                report.packageDetails.forEachIndexed { index, pkg ->
                                    PackageBreakdownRowItem(item = pkg, totalRevenue = report.totalRevenue)
                                    if (index < report.packageDetails.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 0.8.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f),
                                            modifier = Modifier.padding(vertical = 4.dp)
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

@Composable
private fun DailyFinancialRowItem(
    row: DailyFinancialRow,
    maxDailyAmount: Long,
    isPeakDay: Boolean,
    clickableToInspect: Boolean,
    onClick: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val ratio = (row.totalAmount.toFloat() / maxDailyAmount.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (clickableToInspect) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPeakDay) IosAmber.copy(alpha = 0.16f) else IosBlue.copy(alpha = 0.12f),
                    border = BorderStroke(
                        0.7.dp,
                        if (isPeakDay) IosAmber.copy(alpha = 0.45f) else IosBlue.copy(alpha = 0.25f)
                    )
                ) {
                    Text(
                        text = row.dayName,
                        color = if (isPeakDay) (if (isDark) Color(0xFFFDE68A) else IosAmberDark) else (if (isDark) IosBlue80 else IosBlue),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = row.shortDate,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        if (isPeakDay) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "• Tertinggi",
                                color = if (isDark) Color(0xFFFDE68A) else IosAmberDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                    Text(
                        text = "${row.transactionCount} trx • Tunai ${EscPosHelper.formatRupiah(row.cashAmount)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = EscPosHelper.formatRupiah(row.totalAmount),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) IosBlue80 else IosBlue,
                    fontSize = 12.5.sp
                )
                if (clickableToInspect) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Lihat detail hari",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isPeakDay) IosAmber else IosBlue,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun StaffBreakdownRowItem(
    item: StaffRevenueBreakdown,
    totalRevenue: Long
) {
    val isDark = isAppDarkTheme()
    val percentage = if (totalRevenue > 0) ((item.totalAmount.toDouble() / totalRevenue) * 100).toInt() else 0

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(IosBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.staffName.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = IosBlue,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.staffName,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.transactionCount} trx • $percentage% omzet",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = EscPosHelper.formatRupiah(item.totalAmount),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = if (isDark) IosBlue80 else IosBlue,
                fontSize = 12.5.sp
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (totalRevenue > 0) (item.totalAmount.toFloat() / totalRevenue.toFloat()) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = IosBlue,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun PackageBreakdownRowItem(
    item: PackageRevenueBreakdown,
    totalRevenue: Long
) {
    val isDark = isAppDarkTheme()
    val percentage = if (totalRevenue > 0) ((item.totalAmount.toDouble() / totalRevenue) * 100).toInt() else 0

    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(IosIndigo.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = if (isDark) IosIndigo80 else IosIndigo,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.packageName,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.transactionCount} transaksi • $percentage%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = EscPosHelper.formatRupiah(item.totalAmount),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = if (isDark) IosIndigo80 else IosIndigo,
                fontSize = 12.5.sp
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (totalRevenue > 0) (item.totalAmount.toFloat() / totalRevenue.toFloat()) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = IosIndigo,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun EmptyBreakdownHint(message: String) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}
