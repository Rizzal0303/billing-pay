package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.TransactionEntity
import com.example.printer.EscPosHelper
import com.example.ui.theme.*
import com.example.util.PeriodUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class MonthlyTrendPoint(
    val periodFull: String,
    val shortLabel: String,
    val revenue: Long,
    val transactionCount: Int,
    val isCurrentMonth: Boolean
)

data class DailyTrendPoint(
    val dayKey: String,
    val dayLabel: String,
    val revenue: Long,
    val transactionCount: Int,
    val isToday: Boolean
)

data class PaymentBreakdownSegment(
    val method: String,
    val label: String,
    val count: Int,
    val amount: Long,
    val color: Color
)

object TrendAnalytics {

    private val localeId = Locale("id", "ID")

    fun buildMonthlyTrend(
        transactions: List<TransactionEntity>,
        monthsCount: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyTrendPoint> {
        val periodFormat = PeriodUtils.getPeriodFormat()
        val shortMonthFormat = SimpleDateFormat("MMM", localeId)

        // Kelompokkan transaksi berdasarkan periodMonth (case-insensitive)
        val grouped = transactions.groupBy { trx ->
            val rawPeriod = trx.periodMonth.trim()
            if (rawPeriod.isNotEmpty()) {
                rawPeriod.lowercase(localeId)
            } else {
                periodFormat.format(Date(trx.paidAt)).lowercase(localeId)
            }
        }

        val currentCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val currentPeriodKey = periodFormat.format(currentCal.time).lowercase(localeId)

        val result = mutableListOf<MonthlyTrendPoint>()
        for (offset in -(monthsCount - 1)..0) {
            val cal = (currentCal.clone() as Calendar).apply {
                add(Calendar.MONTH, offset)
            }
            val periodFull = periodFormat.format(cal.time)
            val key = periodFull.lowercase(localeId)
            val shortLabel = shortMonthFormat.format(cal.time)
                .replace(".", "")
                .take(3)
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeId) else it.toString() }

            val monthTrx = grouped[key].orEmpty()
            result.add(
                MonthlyTrendPoint(
                    periodFull = periodFull,
                    shortLabel = shortLabel,
                    revenue = monthTrx.sumOf { it.totalAmount },
                    transactionCount = monthTrx.size,
                    isCurrentMonth = key == currentPeriodKey
                )
            )
        }
        return result
    }

    fun calculateMonthOverMonthPercent(points: List<MonthlyTrendPoint>, useCountWhenZeroRevenue: Boolean = false): Int? {
        if (points.size < 2) return null
        val prev = points[points.size - 2]
        val curr = points[points.size - 1]
        val prevVal = if (useCountWhenZeroRevenue) prev.transactionCount.toDouble() else prev.revenue.toDouble()
        val currVal = if (useCountWhenZeroRevenue) curr.transactionCount.toDouble() else curr.revenue.toDouble()
        if (prevVal <= 0.0) return null
        return (((currVal - prevVal) / prevVal) * 100.0).roundToInt()
    }

    fun buildDailyTrend(
        transactions: List<TransactionEntity>,
        daysCount: Int = 7,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DailyTrendPoint> {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", localeId)
        val dayShortFormat = SimpleDateFormat("EEE", localeId)

        val grouped = transactions.groupBy { trx ->
            keyFormat.format(Date(trx.paidAt))
        }

        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = keyFormat.format(todayCal.time)

        val result = mutableListOf<DailyTrendPoint>()
        for (offset in -(daysCount - 1)..0) {
            val cal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayKey = keyFormat.format(cal.time)
            val rawLabel = dayShortFormat.format(cal.time).replace(".", "")
            val dayLabel = rawLabel.take(3).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(localeId) else it.toString()
            }
            val dayTrx = grouped[dayKey].orEmpty()
            result.add(
                DailyTrendPoint(
                    dayKey = dayKey,
                    dayLabel = if (dayKey == todayKey) "Hari Ini" else dayLabel,
                    revenue = dayTrx.sumOf { it.totalAmount },
                    transactionCount = dayTrx.size,
                    isToday = dayKey == todayKey
                )
            )
        }
        return result
    }

    fun buildPaymentBreakdown(transactions: List<TransactionEntity>): List<PaymentBreakdownSegment> {
        val tunai = transactions.filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }
        val transfer = transactions.filter { it.paymentMethod.equals("TRANSFER", ignoreCase = true) }
        val qris = transactions.filter { it.paymentMethod.equals("QRIS", ignoreCase = true) }

        return listOf(
            PaymentBreakdownSegment(
                method = "TUNAI",
                label = "Tunai",
                count = tunai.size,
                amount = tunai.sumOf { it.totalAmount },
                color = FintechEmerald
            ),
            PaymentBreakdownSegment(
                method = "TRANSFER",
                label = "Transfer",
                count = transfer.size,
                amount = transfer.sumOf { it.totalAmount },
                color = FintechBlue
            ),
            PaymentBreakdownSegment(
                method = "QRIS",
                label = "QRIS",
                count = qris.size,
                amount = qris.sumOf { it.totalAmount },
                color = FintechTeal
            )
        )
    }

    fun formatCompactRupiah(amount: Long): String {
        return when {
            amount >= 1_000_000_000L -> String.format(localeId, "Rp %.1fM", amount / 1_000_000_000.0)
            amount >= 1_000_000L -> String.format(localeId, "Rp %.1fjt", amount / 1_000_000.0)
            amount >= 1_000L -> "Rp ${amount / 1_000L}rb"
            else -> "Rp $amount"
        }
    }
}

/**
 * Kartu Visualisasi Tren 6 Bulan + Komposisi Metode Bayar gaya iOS Liquid Glass untuk Dashboard.
 */
@Composable
fun MonthlyTrendGlassCard(
    monthlyPoints: List<MonthlyTrendPoint>,
    paymentBreakdown: List<PaymentBreakdownSegment>,
    isAdmin: Boolean,
    maskAmounts: Boolean,
    animateIntro: Boolean = true,
    isReady: Boolean = true,
    onAnimationStarted: () -> Unit = {},
    onOpenReports: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (monthlyPoints.isEmpty()) return

    val isDark = isAppDarkTheme()
    var selectedIndex by remember(monthlyPoints.size) {
        mutableIntStateOf((monthlyPoints.size - 1).coerceAtLeast(0))
    }
    val safeIndex = selectedIndex.coerceIn(0, monthlyPoints.lastIndex)
    val selectedPoint = monthlyPoints[safeIndex]

    // Animasi reveal garis hanya saat aplikasi pertama kali dibuka
    val revealProgress = remember { Animatable(if (animateIntro) 0f else 1f) }
    var introFinished by remember { mutableStateOf(!animateIntro) }

    LaunchedEffect(animateIntro, isReady) {
        if (!isReady) return@LaunchedEffect
        if (!animateIntro || introFinished) {
            revealProgress.snapTo(1f)
        } else {
            onAnimationStarted()
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
            introFinished = true
        }
    }

    val deltaPercent = remember(monthlyPoints, isAdmin) {
        TrendAnalytics.calculateMonthOverMonthPercent(
            points = monthlyPoints,
            useCountWhenZeroRevenue = !isAdmin
        )
    }

    val values = remember(monthlyPoints, isAdmin) {
        monthlyPoints.map { if (isAdmin) it.revenue.toFloat() else it.transactionCount.toFloat() }
    }
    val hasAnyData = remember(values) { values.any { it > 0f } }
    val crispColors = FintechCrispTheme.colors
    val linePrimaryColor = crispColors.accentContent
    val lineSecondaryColor = crispColors.secondaryAccent

    CrispCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_trend_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (onOpenReports != null) {
                            Modifier.clickable(onClick = onOpenReports)
                        } else Modifier
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    ThemeIconBadge(
                        icon = Icons.Default.ShowChart,
                        tint = linePrimaryColor,
                        size = 34.dp,
                        iconSize = 18.dp,
                        gradientColors = listOf(linePrimaryColor, lineSecondaryColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isAdmin) "Tren Pendapatan 6 Bulan" else "Tren Transaksi 6 Bulan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ketuk bulan untuk melihat detail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.5.sp
                        )
                    }
                }

                // Growth Delta Pill
                if (deltaPercent != null && (!isAdmin || !maskAmounts)) {
                    val isPositive = deltaPercent >= 0
                    val badgeColor = if (isPositive) SuccessGreen else WarningAmber
                    val badgeTextColor = if (isDark) {
                        if (isPositive) Color(0xFF6EE7B7) else Color(0xFFFCD34D)
                    } else {
                        if (isPositive) SuccessGreenDark else WarningAmberDark
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.30f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                contentDescription = null,
                                tint = badgeTextColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${if (isPositive) "+" else ""}$deltaPercent%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = badgeTextColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Active Month Readout Pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedPoint.periodFull,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAdmin) {
                            Text(
                                text = if (maskAmounts) "Rp ••••••" else EscPosHelper.formatRupiah(selectedPoint.revenue),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = linePrimaryColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp
                            )
                            Text(
                                text = " • ",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "${selectedPoint.transactionCount} trx",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Smooth Gradient Area + Line Sparkline Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val gridLineColor = if (isDark) {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f)
                }
                val dotHaloColor = linePrimaryColor.copy(alpha = 0.25f)
                val dotBorderColor = if (isDark) Color(0xFF0F172A) else Color.White

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f || values.isEmpty()) return@Canvas

                    // Subtle horizontal guide lines
                    val guideEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    listOf(0.25f, 0.65f, 0.98f).forEach { yRatio ->
                        drawLine(
                            color = gridLineColor,
                            start = Offset(0f, h * yRatio),
                            end = Offset(w, h * yRatio),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = guideEffect
                        )
                    }

                    val maxVal = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
                    val topPadding = 8.dp.toPx()
                    val bottomPadding = 6.dp.toPx()
                    val usableHeight = (h - topPadding - bottomPadding).coerceAtLeast(10f)
                    val stepX = if (values.size > 1) w / (values.size - 1) else 0f

                    val coords = values.mapIndexed { idx, v ->
                        val x = if (values.size == 1) w / 2f else idx * stepX
                        val normalized = if (hasAnyData) (v / maxVal).coerceIn(0f, 1f) else 0f
                        val animatedNorm = normalized * revealProgress.value
                        val y = topPadding + usableHeight * (1f - animatedNorm)
                        Offset(x, y)
                    }

                    // Build smooth cubic Bezier path
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val midX = (p0.x + p1.x) / 2f
                            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                linePrimaryColor.copy(alpha = 0.28f),
                                lineSecondaryColor.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = h
                        )
                    )

                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(listOf(linePrimaryColor, lineSecondaryColor)),
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Vertical guide & glowing marker for selected month
                    val sel = coords[safeIndex]
                    drawLine(
                        color = linePrimaryColor.copy(alpha = 0.35f),
                        start = Offset(sel.x, sel.y),
                        end = Offset(sel.x, h),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = guideEffect
                    )

                    coords.forEachIndexed { idx, pt ->
                        if (idx == safeIndex) {
                            drawCircle(
                                color = dotHaloColor,
                                radius = 9.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = dotBorderColor,
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = linePrimaryColor,
                                radius = 3.2.dp.toPx(),
                                center = pt
                            )
                        } else {
                            drawCircle(
                                color = linePrimaryColor.copy(alpha = 0.65f),
                                radius = 2.6.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                // Transparent equal-width touch columns for easy tapping (48dp+ height)
                Row(modifier = Modifier.fillMaxSize()) {
                    monthlyPoints.forEachIndexed { idx, point ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { selectedIndex = idx }
                                .testTag("trend_month_slot_${point.shortLabel}")
                        )
                    }
                }
            }

            // Month Labels Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                monthlyPoints.forEachIndexed { idx, pt ->
                    val isSelected = idx == safeIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedIndex = idx }
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pt.shortLabel,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) linePrimaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            // Payment Method Composition Strip (Current Period)
            val totalSegmentCount = remember(paymentBreakdown) { paymentBreakdown.sumOf { it.count } }
            if (totalSegmentCount > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Metode Bayar Bulan Ini",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$totalSegmentCount lunas",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Segmented Proportional Pill Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    paymentBreakdown.filter { it.count > 0 }.forEach { seg ->
                        val weightVal = (seg.count.toFloat() / totalSegmentCount.toFloat()).coerceAtLeast(0.05f)
                        Box(
                            modifier = Modifier
                                .weight(weightVal)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(seg.color)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    paymentBreakdown.forEach { seg ->
                        val pct = ((seg.count.toFloat() / totalSegmentCount.toFloat()) * 100f).roundToInt()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(seg.color)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${seg.label} $pct%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (onOpenReports != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
                )
                Surface(
                    onClick = onOpenReports,
                    shape = RoundedCornerShape(12.dp),
                    color = linePrimaryColor.copy(alpha = if (isDark) 0.14f else 0.08f),
                    border = BorderStroke(0.8.dp, linePrimaryColor.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_trend_open_reports_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = null,
                                tint = linePrimaryColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Buka Laporan Keuangan",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = linePrimaryColor
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Buka Laporan Keuangan",
                            tint = linePrimaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mini Sparkline Bar 7 Hari + Ringkasan Metode Bayar untuk Riwayat Transaksi.
 */
@Composable
fun HistoryMiniTrendCard(
    dailyPoints: List<DailyTrendPoint>,
    paymentBreakdown: List<PaymentBreakdownSegment>,
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
    maskAmounts: Boolean = false
) {
    if (dailyPoints.isEmpty()) return

    val isDark = isAppDarkTheme()
    var selectedDayIndex by remember(dailyPoints.size) {
        mutableIntStateOf((dailyPoints.size - 1).coerceAtLeast(0))
    }
    val safeIndex = selectedDayIndex.coerceIn(0, dailyPoints.lastIndex)
    val selectedDay = dailyPoints[safeIndex]

    val crispColors = FintechCrispTheme.colors
    val accentColor = crispColors.accentContent
    val secondaryColor = crispColors.secondaryAccent
    val values = remember(dailyPoints, isAdmin) {
        dailyPoints.map { if (isAdmin) it.revenue.toFloat() else it.transactionCount.toFloat() }
    }
    val maxVal = remember(values) { (values.maxOrNull() ?: 0f).coerceAtLeast(1f) }
    val hasAny = remember(values) { values.any { it > 0f } }
    val totalMethods = remember(paymentBreakdown) { paymentBreakdown.sumOf { it.count } }

    CrispCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_trend_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThemeIconBadge(
                        icon = Icons.Default.BarChart,
                        tint = accentColor,
                        size = 32.dp,
                        iconSize = 17.dp,
                        gradientColors = listOf(accentColor, secondaryColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Aktivitas 7 Hari Terakhir",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = selectedDay.dayLabel,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.12f)
                ) {
                    val valueText = when {
                        isAdmin && maskAmounts -> "Rp ••••• (${selectedDay.transactionCount})"
                        isAdmin -> "${TrendAnalytics.formatCompactRupiah(selectedDay.revenue)} (${selectedDay.transactionCount})"
                        else -> "${selectedDay.transactionCount} transaksi"
                    }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mini Rounded Bar Chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                dailyPoints.forEachIndexed { idx, pt ->
                    val v = values[idx]
                    val isSelected = idx == safeIndex
                    val barFraction = if (hasAny && v > 0f) (v / maxVal).coerceIn(0.14f, 1f) else 0.08f
                    val barBrush = if (isSelected) {
                        Brush.verticalGradient(listOf(accentColor, secondaryColor))
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.34f),
                                accentColor.copy(alpha = 0.16f)
                            )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedDayIndex = idx }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.54f)
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(barFraction)
                            ) {
                                val radius = 6.dp.toPx()
                                drawRoundRect(
                                    brush = barBrush,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, size.height),
                                    cornerRadius = CornerRadius(radius, radius)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (pt.isToday) "Kini" else pt.dayLabel,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (totalMethods > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    paymentBreakdown.filter { it.count > 0 }.forEach { seg ->
                        val pct = ((seg.count.toFloat() / totalMethods.toFloat()) * 100f).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = seg.color.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, seg.color.copy(alpha = 0.25f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(seg.color)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${seg.label} $pct%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
