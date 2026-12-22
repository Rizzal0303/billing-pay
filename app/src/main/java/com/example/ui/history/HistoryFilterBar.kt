package com.example.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.AppThemeStyle
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDark
import com.example.ui.theme.FintechCrispTheme
import com.example.ui.theme.FintechRose80
import com.example.ui.theme.LocalThemeStyle
import com.example.ui.theme.isAppDarkTheme
import com.example.ui.theme.themeBodyFontFamily
import com.example.ui.theme.themeLabelFontFamily

private data class HistoryFilterOption(
    val key: String,
    val triggerLabel: String,
    val menuLabel: String,
    val icon: ImageVector
)

private val HistoryMethodOptions = listOf(
    HistoryFilterOption(
        key = "ALL",
        triggerLabel = "Semua Metode",
        menuLabel = "Semua Metode",
        icon = Icons.Default.Payments
    ),
    HistoryFilterOption(
        key = "TUNAI",
        triggerLabel = "Tunai",
        menuLabel = "Tunai",
        icon = Icons.Default.LocalAtm
    ),
    HistoryFilterOption(
        key = "TRANSFER",
        triggerLabel = "Transfer",
        menuLabel = "Transfer",
        icon = Icons.Default.AccountBalance
    ),
    HistoryFilterOption(
        key = "QRIS",
        triggerLabel = "QRIS",
        menuLabel = "QRIS",
        icon = Icons.Default.QrCode2
    )
)

private val HistoryDateOptions = listOf(
    HistoryFilterOption(
        key = "ALL",
        triggerLabel = "Semua Waktu",
        menuLabel = "Semua Waktu",
        icon = Icons.Default.DateRange
    ),
    HistoryFilterOption(
        key = "TODAY",
        triggerLabel = "Hari Ini",
        menuLabel = "Hari Ini",
        icon = Icons.Default.Today
    ),
    HistoryFilterOption(
        key = "WEEK",
        triggerLabel = "7 Hari",
        menuLabel = "7 Hari Terakhir",
        icon = Icons.Default.CalendarViewWeek
    ),
    HistoryFilterOption(
        key = "MONTH",
        triggerLabel = "Bulan Ini",
        menuLabel = "Bulan Ini",
        icon = Icons.Default.CalendarMonth
    )
)

/**
 * Panel filter sticky untuk menu Riwayat Transaksi.
 * Menampilkan dua dropdown sejajar (Metode & Periode) dengan lebar 50:50,
 * serta baris ringkasan jumlah hasil dan tombol Reset yang muncul otomatis saat filter aktif.
 */
@Composable
fun HistoryFilterBar(
    methodFilter: String,
    dateFilter: String,
    searchQuery: String,
    isSearchOpen: Boolean,
    resultCount: Int,
    isScrolled: Boolean,
    onMethodSelected: (String) -> Unit,
    onDateSelected: (String) -> Unit,
    onEditSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val crispColors = FintechCrispTheme.colors
    val scheme = MaterialTheme.colorScheme
    val themeStyle = LocalThemeStyle.current
    val isDark = isAppDarkTheme()

    val hasActiveFilter = methodFilter != "ALL" || dateFilter != "ALL" || searchQuery.isNotBlank()
    val stickyDividerAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(200),
        label = "historyStickyDivider"
    )

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        ArgonOverlapHeaderBackdrop(
            maxContentWidth = 1120.dp,
            horizontalPadding = 16.dp,
            topPadding = 8.dp,
            backdropHeight = 44.dp
        ) {
            CrispCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Row 1: Two equal side-by-side dropdown triggers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HistoryFilterDropdown(
                            options = HistoryMethodOptions,
                            selectedKey = methodFilter,
                            triggerTestTag = "history_method_dropdown",
                            itemTestTagPrefix = "history_method_filter_",
                            accessibilityLabel = "Filter metode pembayaran",
                            onSelect = onMethodSelected,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryFilterDropdown(
                            options = HistoryDateOptions,
                            selectedKey = dateFilter,
                            triggerTestTag = "history_date_dropdown",
                            itemTestTagPrefix = "history_date_filter_",
                            accessibilityLabel = "Filter periode waktu",
                            onSelect = onDateSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Optional active search chip when query is applied
                    ActiveSearchQueryChip(
                        query = searchQuery,
                        isSearchOpen = isSearchOpen,
                        onEditClick = onEditSearch,
                        onClearClick = onClearSearch
                    )

                    // Row 2: Active filter summary & quick reset (shown only when filtering)
                    AnimatedVisibility(
                        visible = hasActiveFilter,
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = crispColors.borderSubtle.copy(alpha = 0.9f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (resultCount == 0) DangerRed else scheme.primary
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    val countColor = if (resultCount == 0) {
                                        if (isDark) FintechRose80 else DangerRedDark
                                    } else {
                                        scheme.onSurface
                                    }
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(
                                                SpanStyle(
                                                    fontWeight = FontWeight.Bold,
                                                    color = countColor,
                                                    fontFeatureSettings = "tnum"
                                                )
                                            ) {
                                                append(resultCount.toString())
                                            }
                                            append(
                                                if (resultCount == 0) " hasil cocok"
                                                else " hasil ditemukan"
                                            )
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = themeLabelFontFamily(themeStyle),
                                            fontSize = 11.5.sp
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("history_filter_result_count")
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onResetAll()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 36.dp)
                                        .testTag("btn_history_filter_reset")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = scheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = themeLabelFontFamily(themeStyle),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = scheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle sticky hairline + soft fade separating pinned filter bar from scrolled items
        if (stickyDividerAlpha > 0.01f) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = crispColors.borderColor.copy(alpha = 0.72f * stickyDividerAlpha)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                crispColors.shadowColor.copy(alpha = crispColors.shadowColor.alpha * 0.9f * stickyDividerAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun HistoryFilterDropdown(
    options: List<HistoryFilterOption>,
    selectedKey: String,
    triggerTestTag: String,
    itemTestTagPrefix: String,
    accessibilityLabel: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val crispColors = FintechCrispTheme.colors
    val scheme = MaterialTheme.colorScheme
    val themeStyle = LocalThemeStyle.current
    val isDark = isAppDarkTheme()

    var expanded by remember { mutableStateOf(false) }
    val selectedOption = remember(options, selectedKey) {
        options.firstOrNull { it.key == selectedKey } ?: options.first()
    }
    val isActive = selectedKey != "ALL"

    val fieldShape = when (themeStyle) {
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(10.dp)
        AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(8.dp)
        AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(14.dp)
        AppThemeStyle.ARGON,
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(12.dp)
    }
    val menuShape = when (themeStyle) {
        AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(10.dp)
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(12.dp)
        AppThemeStyle.SUNSET_AMBER,
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(16.dp)
        AppThemeStyle.ARGON -> RoundedCornerShape(14.dp)
    }

    val targetContainer = when {
        expanded -> scheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f)
        isActive -> scheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
        crispColors.isGlassStyle -> Color.White.copy(alpha = if (isDark) 0.08f else 0.56f)
        else -> crispColors.containerFill.copy(alpha = 0.85f)
    }
    val targetBorder = when {
        expanded -> scheme.primary
        isActive -> scheme.primary.copy(alpha = if (isDark) 0.55f else 0.42f)
        else -> crispColors.borderColor.copy(alpha = if (isDark) 0.9f else 0.85f)
    }
    val targetContentTint = when {
        expanded || isActive -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    val targetLabelColor = when {
        expanded || isActive -> scheme.primary
        else -> scheme.onSurface
    }

    val containerColor by animateColorAsState(targetContainer, tween(180), label = "ddBg")
    val borderColor by animateColorAsState(targetBorder, tween(180), label = "ddBorder")
    val iconTint by animateColorAsState(targetContentTint, tween(180), label = "ddIcon")
    val labelColor by animateColorAsState(targetLabelColor, tween(180), label = "ddLabel")
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "ddChevron"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) crispColors.pressScaleDown else 1f,
        animationSpec = spring(
            dampingRatio = crispColors.pressDamping,
            stiffness = crispColors.pressStiffness
        ),
        label = "ddScale"
    )

    Box(modifier = modifier) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                expanded = true
            },
            interactionSource = interactionSource,
            shape = fieldShape,
            color = containerColor,
            border = BorderStroke(
                width = if (expanded || isActive) 1.25.dp else crispColors.cardBorderWidth.coerceAtLeast(0.75.dp),
                color = borderColor
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .scale(scale)
                .semantics {
                    contentDescription = "$accessibilityLabel: ${selectedOption.menuLabel}"
                }
                .testTag(triggerTestTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                ) {
                    Icon(
                        imageVector = selectedOption.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = selectedOption.triggerLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = themeLabelFontFamily(themeStyle),
                            fontSize = 12.5.sp,
                            fontWeight = if (isActive || expanded) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = menuShape,
            containerColor = scheme.surfaceContainerHigh,
            border = BorderStroke(
                width = 1.dp,
                color = crispColors.borderColor.copy(alpha = 0.8f)
            ),
            shadowElevation = 6.dp
        ) {
            options.forEach { option ->
                val isSelected = option.key == selectedKey
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.menuLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = themeBodyFontFamily(themeStyle),
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) scheme.primary else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Terpilih",
                                tint = scheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = false
                        onSelect(option.key)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) scheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f)
                            else Color.Transparent
                        )
                        .testTag("$itemTestTagPrefix${option.key}")
                )
            }
        }
    }
}
