package com.example.ui.settlement

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.SettlementBatchEntity
import com.example.data.local.entity.TransactionEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassFilterPill
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeIconBadge
import com.example.ui.components.ThemeStatusPill
import com.example.ui.theme.*
import com.example.util.DateFormatter

@Composable
fun PeriodNavigatorHeader(
    periodMonth: String,
    isCurrentMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onResetMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    CrispCard(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassCircleIconButton(
                    onClick = onPreviousMonth,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Bulan Sebelumnya",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("btn_prev_month")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (isDark) IosBlue80 else IosBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = periodMonth,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (isCurrentMonth) {
                            "Bulan Ini • Termasuk Tunggakan Sebelumnya"
                        } else {
                            "Periode Terpilih"
                        },
                        color = if (isCurrentMonth) {
                            if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                GlassCircleIconButton(
                    onClick = onNextMonth,
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Bulan Selanjutnya",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("btn_next_month")
                )
            }

            if (!isCurrentMonth) {
                Surface(
                    onClick = onResetMonth,
                    shape = RoundedCornerShape(12.dp),
                    color = IosBlue.copy(alpha = if (isDark) 0.20f else 0.11f),
                    border = BorderStroke(0.9.dp, IosBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_current_month_mode")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Today,
                            contentDescription = null,
                            tint = if (isDark) IosBlue80 else IosBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kembali ke Bulan Ini",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) IosBlue80 else IosBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettlementSummaryCard(
    uiState: SettlementUiState,
    isAmountMasked: Boolean,
    onToggleAmountMask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val haptic = LocalHapticFeedback.current
    val percentDeposited = if (uiState.totalRevenueInMonth > 0) {
        ((uiState.depositedTotal.toDouble() / uiState.totalRevenueInMonth.toDouble()) * 100)
            .toInt()
            .coerceIn(0, 100)
    } else 0
    val animatedProgress by animateFloatAsState(
        targetValue = percentDeposited / 100f,
        animationSpec = tween(durationMillis = 450),
        label = "settlementHeroProgress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FintechHeroCard(
            modifier = Modifier.fillMaxWidth()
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
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color(0xFF5EEAD4),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PEMBAYARAN ${uiState.periodMonth.uppercase()}",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF14B8A6).copy(alpha = 0.20f),
                        border = BorderStroke(0.8.dp, Color(0xFF2DD4BF).copy(alpha = 0.40f))
                    ) {
                        Text(
                            text = "${uiState.totalPaidCustomersCount} Lunas",
                            color = Color(0xFF99F6E4),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleAmountMask()
                            }
                            .testTag("settlement_toggle_summary_eye"),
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
                                    imageVector = if (isAmountMasked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isAmountMasked) "Tampilkan nominal setoran" else "Sembunyikan nominal setoran",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AnimatedContent(
                targetState = isAmountMasked,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "settlementHeroAmountMask"
            ) { masked ->
                Text(
                    text = if (masked) "Rp •••••••••" else EscPosHelper.formatRupiah(uiState.totalRevenueInMonth),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$percentDeposited% Sudah Disetor",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "${100 - percentDeposited}% di Kasir",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = FintechEmerald80,
                trackColor = Color.White.copy(alpha = 0.16f)
            )
        }

        // Clean 2-Tile Crisp KPI Split Strip (accent hairline + clean surface)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CrispCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(IosAmber)
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(IosAmber)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "BELUM SETOR",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.5.sp
                        )
                    }

                    AnimatedContent(
                        targetState = isAmountMasked,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "settlementUndepositedMask"
                    ) { masked ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(uiState.undepositedTotal),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.5.sp,
                                color = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = "${uiState.undepositedCount} trx • Tunai ${if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(uiState.undepositedCashTotal)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            CrispCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(IosEmerald)
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(IosEmerald)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SUDAH DISETOR",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.5.sp
                        )
                    }

                    AnimatedContent(
                        targetState = isAmountMasked,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "settlementDepositedMask"
                    ) { masked ->
                        Text(
                            text = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(uiState.depositedTotal),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = if (isDark) FintechEmerald80 else IosEmeraldDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "${uiState.depositedCount} trx terkunci",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class DenomSpec(
    val value: Int,
    val label: String,
    val color: Color,
    val count: Int
)

@Composable
fun CashDrawerReconciliationCard(
    uiState: SettlementUiState,
    onToggleExpanded: () -> Unit,
    onCashInputChanged: (String) -> Unit,
    onDenominationChange: (Int, Int) -> Unit,
    onAutoMatch: () -> Unit,
    onResetDenominations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val diff = uiState.cashReconciliationDifference
    val isMatch = diff == 0L
    val isSurplus = diff > 0L
    val hasPhysicalInput = uiState.totalPhysicalCashCalculated > 0L

    val chevronRotation by animateFloatAsState(
        targetValue = if (uiState.isReconciliationExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "reconcileChevron"
    )

    CrispCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleExpanded() }
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val drawerTint = if (isDark) IosCyan else Color(0xFF0284C7)
                    ThemeIconBadge(
                        icon = Icons.Default.PointOfSale,
                        tint = drawerTint,
                        size = 38.dp,
                        iconSize = 20.dp,
                        gradientColors = listOf(IosCyan, Color(0xFF0284C7))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cocokkan Laci Kas Fisik",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val collapsedHint = when {
                            !hasPhysicalInput && uiState.undepositedCashTotal == 0L ->
                                "Tidak ada tunai belum setor"
                            !hasPhysicalInput ->
                                "Tunai sistem: ${EscPosHelper.formatRupiah(uiState.undepositedCashTotal)} • Ketuk untuk hitung"
                            isMatch ->
                                "Cocok & seimbang (${EscPosHelper.formatRupiah(uiState.totalPhysicalCashCalculated)})"
                            isSurplus ->
                                "Lebih fisik +${EscPosHelper.formatRupiah(diff)}"
                            else ->
                                "Kurang fisik -${EscPosHelper.formatRupiah(-diff)}"
                        }
                        val hintColor = when {
                            !hasPhysicalInput -> MaterialTheme.colorScheme.onSurfaceVariant
                            isMatch -> if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark
                            isSurplus -> if (isDark) IosBlue80 else IosBlue
                            else -> if (isDark) Color(0xFFFCA5A5) else IosRoseDark
                        }
                        Text(
                            text = collapsedHint,
                            fontSize = 11.sp,
                            fontWeight = if (hasPhysicalInput) FontWeight.SemiBold else FontWeight.Normal,
                            color = hintColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (uiState.isReconciliationExpanded) "Tutup Laci Kas" else "Buka Laci Kas",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.isReconciliationExpanded,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Reconciliation Status Banner
                    val statusTint = when {
                        isMatch -> if (isDark) IosEmerald.copy(alpha = 0.16f) else Color(0xFFF0FDF4)
                        isSurplus -> if (isDark) IosBlue.copy(alpha = 0.16f) else Color(0xFFEFF6FF)
                        else -> if (isDark) IosRose.copy(alpha = 0.16f) else Color(0xFFFEF2F2)
                    }
                    val statusBorder = when {
                        isMatch -> IosEmerald.copy(alpha = 0.35f)
                        isSurplus -> IosBlue.copy(alpha = 0.35f)
                        else -> IosRose.copy(alpha = 0.35f)
                    }
                    val statusColor = when {
                        isMatch -> if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark
                        isSurplus -> if (isDark) IosBlue80 else IosBlueDark
                        else -> if (isDark) Color(0xFFFCA5A5) else IosRoseDark
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = statusTint,
                        border = BorderStroke(0.9.dp, statusBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when {
                                            isMatch -> Icons.Default.CheckCircle
                                            isSurplus -> Icons.Default.Info
                                            else -> Icons.Default.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            isMatch -> "UANG FISIK COCOK"
                                            isSurplus -> "LEBIH (+${EscPosHelper.formatRupiah(diff)})"
                                            else -> "KURANG (-${EscPosHelper.formatRupiah(-diff)})"
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.5.sp,
                                        color = statusColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Tunai sistem: ${EscPosHelper.formatRupiah(uiState.undepositedCashTotal)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Fisik Dihitung",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = EscPosHelper.formatRupiah(uiState.totalPhysicalCashCalculated),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = uiState.physicalCashInput,
                        onValueChange = onCashInputChanged,
                        label = { Text("Input Nominal Fisik Manual (Rp)", fontSize = 11.5.sp) },
                        placeholder = { Text("0", fontSize = 13.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onAutoMatch,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Samakan Sistem", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onResetDenominations,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Reset", fontSize = 11.5.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Hitung Cepat Pecahan Uang",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val denoms = listOf(
                        DenomSpec(100000, "Rp 100rb", Color(0xFFE11D48), uiState.denomination100k),
                        DenomSpec(50000, "Rp 50rb", Color(0xFF2563EB), uiState.denomination50k),
                        DenomSpec(20000, "Rp 20rb", Color(0xFF16A34A), uiState.denomination20k),
                        DenomSpec(10000, "Rp 10rb", Color(0xFF9333EA), uiState.denomination10k),
                        DenomSpec(5000, "Rp 5rb", Color(0xFFD97706), uiState.denomination5k),
                        DenomSpec(2000, "Rp 2rb", Color(0xFF64748B), uiState.denomination2k),
                        DenomSpec(1000, "Rp 1rb", Color(0xFF0D9488), uiState.denomination1k)
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth >= 520.dp) 3 else 2
                        val rows = denoms.chunked(columns)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { spec ->
                                        ModernDenominationStepper(
                                            spec = spec,
                                            onAdd = { onDenominationChange(spec.value, 1) },
                                            onSub = { onDenominationChange(spec.value, -1) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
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
private fun ModernDenominationStepper(
    spec: DenomSpec,
    onAdd: () -> Unit,
    onSub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val isActive = spec.count > 0
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            spec.color.copy(alpha = if (isDark) 0.16f else 0.09f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = if (isActive) 1.dp else 0.8.dp,
            color = if (isActive) spec.color.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(spec.color)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = spec.label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isActive) {
                            if (isDark) Color.White else spec.color
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                    Text(
                        text = "${spec.count}x",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        color = if (isActive) spec.color else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = onSub,
                    enabled = isActive,
                    shape = CircleShape,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Kurangi ${spec.label}",
                            tint = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Surface(
                    onClick = onAdd,
                    shape = CircleShape,
                    color = spec.color.copy(alpha = if (isDark) 0.28f else 0.16f),
                    border = BorderStroke(0.7.dp, spec.color.copy(alpha = 0.40f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah ${spec.label}",
                            tint = if (isDark) Color.White else spec.color,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettlementFilterSection(
    uiState: SettlementUiState,
    onSearchQueryChanged: (String) -> Unit,
    onStatusFilterSelected: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
    isSearchOpen: Boolean = false,
    onOpenSearch: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ActiveSearchQueryChip(
            query = uiState.searchQuery,
            isSearchOpen = isSearchOpen,
            onEditClick = onOpenSearch,
            onClearClick = { onSearchQueryChanged("") }
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                GlassFilterPill(
                    label = "Semua (${uiState.allTransactionsInMonth.size})",
                    selected = uiState.statusFilter == "ALL",
                    onClick = { onStatusFilterSelected("ALL") }
                )
            }
            item {
                GlassFilterPill(
                    label = "Belum Setor (${uiState.undepositedCount})",
                    selected = uiState.statusFilter == "UNDEPOSITED",
                    onClick = { onStatusFilterSelected("UNDEPOSITED") },
                    isAlert = true,
                    hasAlertCount = uiState.undepositedCount > 0
                )
            }
            item {
                GlassFilterPill(
                    label = "Sudah Setor (${uiState.depositedCount})",
                    selected = uiState.statusFilter == "DEPOSITED",
                    onClick = { onStatusFilterSelected("DEPOSITED") }
                )
            }
            item {
                GlassFilterPill(
                    label = "Tunai",
                    selected = uiState.statusFilter == "CASH_ONLY",
                    onClick = { onStatusFilterSelected("CASH_ONLY") }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Daftar Transaksi (${uiState.filteredTransactions.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.undepositedCount > 0) {
                val allSelected = uiState.selectedTransactionIds.size == uiState.undepositedCount
                Surface(
                    onClick = onToggleSelectAll,
                    shape = RoundedCornerShape(50),
                    color = if (allSelected) {
                        IosRose.copy(alpha = 0.13f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (allSelected) IosRose.copy(alpha = 0.35f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                    )
                ) {
                    Text(
                        text = if (allSelected) "Batal Pilih" else "Pilih Semua (${uiState.undepositedCount})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allSelected) DangerRed else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SettlementTransactionCard(
    transaction: TransactionEntity,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDeposited = transaction.isDeposited
    val paidDateStr = remember(transaction.paidAt) {
        DateFormatter.formatShortDateTime(transaction.paidAt)
    }
    val isDark = isAppDarkTheme()
    val methodUpper = transaction.paymentMethod.uppercase()
    val cardAccent = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isDeposited -> IosEmerald
        else -> IosAmber
    }

    ThemeAccentCard(
        accentColor = cardAccent,
        cornerRadius = 16.dp,
        tintColor = when {
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.08f)
            isDeposited -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else -> null
        },
        borderColor = if (isSelected) MaterialTheme.colorScheme.primary else null,
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isDeposited) { onToggle() }
            .testTag("setoran_item_${transaction.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDeposited) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(IosEmerald.copy(alpha = if (isDark) 0.18f else 0.14f))
                        .border(0.8.dp, IosEmerald.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Sudah disetorkan (Terkunci)",
                        tint = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("checkbox_item_${transaction.id}")
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = transaction.customerName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isDeposited) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${transaction.customerCode} • ${transaction.packageName}",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = EscPosHelper.formatRupiah(transaction.totalAmount),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            color = if (isDeposited) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val methodText = when (methodUpper) {
                            "TUNAI" -> if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark
                            "QRIS" -> if (isDark) IosIndigo80 else IosIndigo
                            else -> if (isDark) IosBlue80 else IosBlueDark
                        }
                        ThemeStatusPill(
                            text = methodUpper,
                            color = methodText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val isPastBill = remember(transaction.periodMonth) {
                    com.example.util.PeriodUtils.isPastPeriod(transaction.periodMonth)
                }
                val isFutureBill = remember(transaction.periodMonth) {
                    com.example.util.PeriodUtils.isFuturePeriod(transaction.periodMonth)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                isPastBill -> IosAmber.copy(alpha = if (isDark) 0.18f else 0.14f)
                                isFutureBill -> IosCyan.copy(alpha = if (isDark) 0.18f else 0.12f)
                                else -> IosBlue.copy(alpha = if (isDark) 0.16f else 0.10f)
                            }
                        ) {
                            Text(
                                text = when {
                                    isPastBill -> "Tunggakan • ${transaction.periodMonth}"
                                    isFutureBill -> "Di Muka • ${transaction.periodMonth}"
                                    else -> transaction.periodMonth
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isPastBill -> if (isDark) Color(0xFFFCD34D) else IosAmberDark
                                    isFutureBill -> if (isDark) IosCyan else IosCyanDark
                                    else -> if (isDark) IosBlue80 else IosBlue
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Text(
                            text = paidDateStr,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (isDeposited) {
                        ThemeStatusPill(
                            text = transaction.settlementBatchNumber ?: "Disetor",
                            color = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                            icon = Icons.Default.Check
                        )
                    } else {
                        ThemeStatusPill(
                            text = "Siap Disetor",
                            color = if (isDark) Color(0xFFFCD34D) else IosAmberDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettlementHistorySummaryCard(
    batches: List<SettlementBatchEntity>,
    modifier: Modifier = Modifier
) {
    val totalDeposited = remember(batches) { batches.sumOf { it.totalAmount } }
    val totalCash = remember(batches) { batches.sumOf { it.totalCashAmount } }
    val totalNonCash = remember(batches) { batches.sumOf { it.totalNonCashAmount } }

    FintechHeroCard(
        cornerRadius = 18.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOTAL ARSIP SETORAN",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF14B8A6).copy(alpha = 0.20f),
                border = BorderStroke(0.8.dp, Color(0xFF2DD4BF).copy(alpha = 0.40f))
            ) {
                Text(
                    text = "${batches.size} Batch",
                    color = Color(0xFF99F6E4),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = EscPosHelper.formatRupiah(totalDeposited),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.ExtraBold,
            fontSize = 24.sp,
            color = Color.White
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            thickness = 0.8.dp,
            color = Color.White.copy(alpha = 0.14f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tunai",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Text(
                    text = EscPosHelper.formatRupiah(totalCash),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "Non-Tunai",
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.68f)
                )
                Text(
                    text = EscPosHelper.formatRupiah(totalNonCash),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SettlementBatchCard(
    batch: SettlementBatchEntity,
    onViewDetails: () -> Unit,
    onShareWA: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateStr = remember(batch.createdAt) {
        DateFormatter.formatFullDateTime(batch.createdAt)
    }
    val isDark = isAppDarkTheme()

    ThemeAccentCard(
        accentColor = IosEmerald,
        cornerRadius = 16.dp,
        onClick = onViewDetails,
        modifier = modifier
            .fillMaxWidth()
            .testTag("batch_card_${batch.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        shape = RoundedCornerShape(8.dp),
                        color = IosBlue.copy(alpha = if (isDark) 0.20f else 0.11f),
                        border = BorderStroke(0.8.dp, IosBlue.copy(alpha = 0.30f))
                    ) {
                        Text(
                            text = batch.batchNumber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = if (isDark) IosBlue80 else IosBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = batch.periodMonth,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                ThemeStatusPill(
                    text = "Disetorkan",
                    color = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                    icon = Icons.Default.Verified
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nominal Disetorkan",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = EscPosHelper.formatRupiah(batch.totalAmount),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Tunai ${EscPosHelper.formatRupiah(batch.totalCashAmount)} • Non-Tunai ${EscPosHelper.formatRupiah(batch.totalNonCashAmount)}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${batch.customerCount} Pelanggan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = dateStr,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${batch.cashierName} → ${batch.recipientName}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedIconButton(
                        onClick = onShareWA,
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Bagikan Rekap WA",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = onViewDetails,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Rincian & Cetak", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptySettlementView(
    periodMonth: String,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    CrispCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(IosBlue.copy(alpha = if (isDark) 0.18f else 0.10f))
                    .border(0.8.dp, IosBlue.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = if (isDark) IosBlue80 else IosBlue,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Belum Ada Transaksi di $periodMonth",
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pembayaran untuk $periodMonth maupun tunggakan bulan sebelumnya yang dibayar atau belum disetor akan tampil di daftar ini.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun EmptySettlementHistoryView(modifier: Modifier = Modifier) {
    val isDark = isAppDarkTheme()
    CrispCard(
        cornerRadius = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(IosEmerald.copy(alpha = if (isDark) 0.18f else 0.11f))
                    .border(0.8.dp, IosEmerald.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Belum Ada Riwayat Setoran",
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Setiap batch setoran yang dikunci dan diserahkan ke owner atau bendahara akan diarsipkan di sini.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
