package com.example.ui.settings.reports

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.EscPosHelper
import com.example.ui.components.CrispCard
import com.example.ui.theme.*

@Composable
fun Modern3DBarChart(
    modifier: Modifier = Modifier,
    points: List<DailyChartPoint>,
    periodType: ReportPeriodType,
    selectedPoint: DailyChartPoint?,
    dailyAverageOverride: Long? = null,
    onSelectPoint: (DailyChartPoint?) -> Unit,
    onInspectDay: ((Long) -> Unit)? = null
) {
    val isDark = isAppDarkTheme()
    if (points.isEmpty()) {
        CrispCard(cornerRadius = 16.dp, modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada data grafik pada periode ini",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        return
    }

    val maxAmount = remember(points) {
        val maxVal = points.maxOfOrNull { it.amount } ?: 0L
        if (maxVal > 0) maxVal else 100_000L
    }

    val totalAmount = remember(points) { points.sumOf { it.amount } }
    val avgAmount = remember(points, dailyAverageOverride) {
        dailyAverageOverride ?: if (points.isNotEmpty()) totalAmount / points.size else 0L
    }
    val avgLabel = when (periodType) {
        ReportPeriodType.DAILY -> "Rata²/Slot"
        ReportPeriodType.WEEKLY, ReportPeriodType.MONTHLY -> "Rata²/Hari"
        ReportPeriodType.YEARLY -> "Rata²/Bulan"
        ReportPeriodType.ALL_TIME -> "Rata²/Periode"
    }
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val referenceLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)

    CrispCard(
        cornerRadius = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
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
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(IosBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = IosBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Grafik Pemasukan",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (periodType) {
                                ReportPeriodType.DAILY -> "Per 4 Jam (Ketuk batang)"
                                ReportPeriodType.WEEKLY -> "Harian • Sen – Min"
                                ReportPeriodType.MONTHLY -> "Harian per Tanggal"
                                ReportPeriodType.YEARLY -> "Bulanan • Jan – Des"
                                ReportPeriodType.ALL_TIME -> "Ringkasan Periodik"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(avgLabel, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = EscPosHelper.formatRupiah(avgAmount),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedVisibility(visible = selectedPoint != null) {
                selectedPoint?.let { pt ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = IosBlue.copy(alpha = if (isDark) 0.18f else 0.10f),
                        border = BorderStroke(1.dp, IosBlue.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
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
                                    Text(
                                        text = if (pt.subLabel.isNotBlank() && pt.subLabel != pt.label) {
                                            "${pt.label} • ${pt.subLabel}"
                                        } else {
                                            pt.label
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (pt.isPeak && pt.amount > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = RoundedCornerShape(4.dp), color = IosAmber) {
                                            Text(
                                                text = "PUNCAK",
                                                color = Color.Black,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 8.5.sp,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${pt.transactionCount} Transaksi",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = EscPosHelper.formatRupiah(pt.amount),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) IosBlue80 else IosBlue,
                                    fontSize = 14.sp
                                )
                                val canInspectDay = onInspectDay != null &&
                                    pt.timestamp > 0L &&
                                    (periodType == ReportPeriodType.WEEKLY || periodType == ReportPeriodType.MONTHLY)
                                if (canInspectDay) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = IosBlue,
                                        modifier = Modifier.clickable { onInspectDay?.invoke(pt.timestamp) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        ) {
                                            Text(
                                                text = "Lihat Harian",
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 22.dp)
                ) {
                    val canvasWidth = size.width
                    val canvasHeight = size.height
                    val avgY = if (maxAmount > 0) {
                        canvasHeight * (1f - (avgAmount.toFloat() / maxAmount.toFloat()).coerceIn(0.05f, 0.95f))
                    } else {
                        canvasHeight * 0.82f
                    }

                    drawLine(
                        color = referenceLineColor,
                        start = Offset(0f, avgY),
                        end = Offset(canvasWidth, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                }

                val isDense = points.size > 15
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    points.forEachIndexed { idx, point ->
                        val isSelected = selectedPoint?.label == point.label && selectedPoint.timestamp == point.timestamp
                        val isPeak = point.isPeak && point.amount > 0
                        val barHeightFraction = if (maxAmount > 0 && point.amount > 0L) {
                            (point.amount.toFloat() / maxAmount.toFloat()).coerceIn(0.08f, 1.0f)
                        } else {
                            0.05f
                        }

                        // Avoid crowded overlapping labels on 28-31 day monthly view
                        val showAxisLabel = if (!isDense) {
                            true
                        } else {
                            val dayNum = point.label.toIntOrNull()
                            isSelected ||
                                idx == 0 ||
                                idx == points.lastIndex ||
                                (dayNum != null && dayNum % 5 == 0)
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    if (isSelected) onSelectPoint(null) else onSelectPoint(point)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (isPeak) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isDense) 5.5.dp else 7.dp)
                                        .clip(CircleShape)
                                        .background(IosAmber)
                                )
                            } else {
                                Spacer(modifier = Modifier.height(if (isDense) 5.5.dp else 7.dp))
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (isDense) 0.72f else 0.56f)
                                    .fillMaxHeight(barHeightFraction * 0.76f)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(
                                        brush = if (isSelected) {
                                            Brush.verticalGradient(listOf(IosCyan, IosBlueDark))
                                        } else if (isPeak) {
                                            Brush.verticalGradient(listOf(IosCyan, IosBlue))
                                        } else if (point.amount > 0) {
                                            Brush.verticalGradient(listOf(IosBlue80, IosBlue))
                                        } else {
                                            Brush.verticalGradient(listOf(emptyBarColor, emptyBarColor))
                                        }
                                    )
                            )

                            Spacer(modifier = Modifier.height(5.dp))

                            Text(
                                text = if (showAxisLabel) point.label else "",
                                fontSize = if (isDense) 8.5.sp else 10.sp,
                                fontWeight = if (isSelected || isPeak) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> if (isDark) IosBlue80 else IosBlue
                                    isPeak -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentMethodDonutChart(
    modifier: Modifier = Modifier,
    cashAmount: Long,
    transferAmount: Long,
    qrisAmount: Long,
    totalAmount: Long
) {
    val nonZeroTotal = if (totalAmount > 0) totalAmount.toFloat() else 1f
    val cashRatio = if (totalAmount > 0) cashAmount.toFloat() / nonZeroTotal else 0f
    val transferRatio = if (totalAmount > 0) transferAmount.toFloat() / nonZeroTotal else 0f
    val qrisRatio = if (totalAmount > 0) qrisAmount.toFloat() / nonZeroTotal else 0f

    val cashPct = (cashRatio * 100).toInt()
    val transferPct = (transferRatio * 100).toInt()
    val qrisPct = (qrisRatio * 100).toInt()
    val emptyRingColor = MaterialTheme.colorScheme.surfaceVariant

    CrispCard(
        cornerRadius = 16.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            val isVeryCompact = maxWidth < 310.dp
            val ringSize = if (isVeryCompact) 86.dp else 102.dp

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Metode Pembayaran",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.5.sp
                        )
                        Text(
                            text = "Proporsi kas masuk periode ini",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(ringSize)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 19f
                            val sizeMinusStroke = Size(size.width - strokeWidth, size.height - strokeWidth)
                            val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)

                            if (totalAmount <= 0) {
                                drawArc(
                                    color = emptyRingColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = sizeMinusStroke,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            } else {
                                var currentAngle = -90f
                                if (cashRatio > 0) {
                                    val sweep = cashRatio * 360f
                                    drawArc(
                                        color = IosEmerald,
                                        startAngle = currentAngle,
                                        sweepAngle = (sweep - 4f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = sizeMinusStroke,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    currentAngle += sweep
                                }
                                if (transferRatio > 0) {
                                    val sweep = transferRatio * 360f
                                    drawArc(
                                        color = IosBlue,
                                        startAngle = currentAngle,
                                        sweepAngle = (sweep - 4f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = sizeMinusStroke,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    currentAngle += sweep
                                }
                                if (qrisRatio > 0) {
                                    val sweep = qrisRatio * 360f
                                    drawArc(
                                        color = IosIndigo,
                                        startAngle = currentAngle,
                                        sweepAngle = (sweep - 4f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = sizeMinusStroke,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (totalAmount > 0) "100%" else "0%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.5.sp
                            )
                            Text(
                                text = "Total",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 9.5.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(if (isVeryCompact) 10.dp else 16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LegendItem(label = "Tunai", amount = cashAmount, percentage = cashPct, color = IosEmerald)
                        LegendItem(label = "Transfer", amount = transferAmount, percentage = transferPct, color = IosBlue)
                        LegendItem(label = "QRIS", amount = qrisAmount, percentage = qrisPct, color = IosIndigo)
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(
    label: String,
    amount: Long,
    percentage: Int,
    color: Color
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
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(color, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = EscPosHelper.formatRupiah(amount),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = color.copy(alpha = 0.13f),
            border = BorderStroke(0.7.dp, color.copy(alpha = 0.28f))
        ) {
            Text(
                text = "$percentage%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.5.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
