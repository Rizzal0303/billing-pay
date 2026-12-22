package com.example.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.AppThemeMode
import com.example.data.auth.AppThemeStyle
import com.example.ui.theme.FintechEmerald
import com.example.ui.theme.IosEmerald
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.resolveColorScheme
import com.example.ui.theme.resolveCrispSurfaceColors
import com.example.ui.theme.themeDisplayFontFamily
import com.example.ui.theme.themeLabelFontFamily

@Composable
fun ThemePickerDialog(
    themeStyle: AppThemeStyle,
    themeMode: AppThemeMode,
    onThemeStyleChanged: ((AppThemeStyle) -> Unit)?,
    onThemeModeChanged: ((AppThemeMode) -> Unit)?,
    onDismiss: (explicitConfirm: Boolean, changed: Boolean, appliedLabel: String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val initialStyle = remember { themeStyle }
    val initialMode = remember { themeMode }
    val hasChanged = themeStyle != initialStyle || themeMode != initialMode
    val modeShortLabel = when (themeMode) {
        AppThemeMode.SYSTEM -> "Otomatis"
        AppThemeMode.LIGHT -> "Terang"
        AppThemeMode.DARK -> "Gelap"
    }
    val appliedLabel = "${themeStyle.title} ($modeShortLabel)"

    val systemDark = isSystemInDarkTheme()
    val previewIsDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val targetScheme = remember(themeStyle, previewIsDark) {
        resolveColorScheme(themeStyle, previewIsDark)
    }
    val targetCrisp = remember(themeStyle, previewIsDark) {
        resolveCrispSurfaceColors(themeStyle, previewIsDark)
    }

    val animBg by animateColorAsState(targetScheme.background, tween(240), label = "previewBg")
    val animSurface by animateColorAsState(targetCrisp.cardFill, tween(240), label = "previewSurface")
    val animPrimary by animateColorAsState(targetScheme.primary, tween(240), label = "previewPrimary")
    val animOnPrimary by animateColorAsState(targetScheme.onPrimary, tween(240), label = "previewOnPrimary")
    val animSecondary by animateColorAsState(targetScheme.secondary, tween(240), label = "previewSecondary")
    val animOnSurface by animateColorAsState(targetScheme.onSurface, tween(240), label = "previewOnSurface")
    val animOnSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, tween(240), label = "previewOnSurfaceVar")
    val animOutlineVariant by animateColorAsState(targetCrisp.borderColor, tween(240), label = "previewOutline")
    val animDockFill by animateColorAsState(targetCrisp.dockFill, tween(240), label = "previewDock")

    AlertDialog(
        onDismissRequest = { onDismiss(false, hasChanged, appliedLabel) },
        icon = {
            Icon(
                imageVector = Icons.Default.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        },
        title = {
            Text(
                text = "Tema & Tampilan Aplikasi",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // LIVE MINI DASHBOARD PREVIEW + ACTIVE STATUS CONFIRMATION
                val previewOuterRadius = when (themeStyle) {
                    AppThemeStyle.EDITORIAL_EMERALD -> 16.dp
                    AppThemeStyle.ARGON -> 18.dp
                    AppThemeStyle.LIQUID_GLASS -> 22.dp
                    AppThemeStyle.CARBON_VERMILION -> 14.dp
                    AppThemeStyle.SUNSET_AMBER -> 20.dp
                }
                val previewCardRadius = when (themeStyle) {
                    AppThemeStyle.EDITORIAL_EMERALD -> 11.dp
                    AppThemeStyle.ARGON -> 14.dp
                    AppThemeStyle.LIQUID_GLASS -> 15.dp
                    AppThemeStyle.CARBON_VERMILION -> 10.dp
                    AppThemeStyle.SUNSET_AMBER -> 14.dp
                }
                val previewCtaRadius = when (themeStyle) {
                    AppThemeStyle.EDITORIAL_EMERALD -> 7.dp
                    AppThemeStyle.CARBON_VERMILION -> 6.dp
                    AppThemeStyle.ARGON,
                    AppThemeStyle.LIQUID_GLASS -> 50.dp
                    AppThemeStyle.SUNSET_AMBER -> 10.dp
                }
                Surface(
                    shape = RoundedCornerShape(previewOuterRadius),
                    color = animBg,
                    border = BorderStroke(
                        0.9.dp,
                        if (themeStyle == AppThemeStyle.LIQUID_GLASS) animPrimary.copy(alpha = 0.45f) else animOutlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_live_preview_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(targetCrisp.backdropBrush)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Mini Top Bar row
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
                                            .size(10.dp)
                                            .clip(if (themeStyle == AppThemeStyle.EDITORIAL_EMERALD) RoundedCornerShape(3.dp) else CircleShape)
                                            .background(animPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${themeStyle.title} • $modeShortLabel",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = themeDisplayFontFamily(themeStyle)
                                        ),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = animOnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(if (themeStyle == AppThemeStyle.CARBON_VERMILION) 4.dp else 50.dp),
                                    color = if (hasChanged) IosEmerald.copy(alpha = 0.18f) else animPrimary.copy(alpha = 0.15f),
                                    modifier = Modifier.testTag("theme_active_status_pill")
                                ) {
                                    AnimatedContent(
                                        targetState = if (hasChanged) "Diterapkan" else "Aktif",
                                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                        label = "previewStatusBadge"
                                    ) { statusText ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (hasChanged) IosEmerald else animPrimary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = statusText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasChanged) IosEmerald else animPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            // Mini Hero Revenue Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(previewCardRadius))
                                    .background(targetCrisp.heroBrush)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "PENDAPATAN BULAN INI",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = themeLabelFontFamily(themeStyle)
                                            ),
                                            fontSize = 8.sp,
                                            color = Color.White.copy(alpha = 0.72f),
                                            letterSpacing = 0.5.sp
                                        )
                                        Text(
                                            text = "Rp 12.450.000",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(if (previewCtaRadius >= 50.dp) 50.dp else previewCtaRadius))
                                            .background(targetCrisp.heroPillBg)
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "Laporan",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = targetCrisp.heroPillText
                                        )
                                    }
                                }
                            }

                            // Mini bill row card reflecting Surface, Font Pairing, and CTA contrast
                            Surface(
                                shape = RoundedCornerShape(previewCardRadius),
                                color = animSurface,
                                border = if (targetCrisp.cardBorderWidth > 0.dp) {
                                    BorderStroke(
                                        targetCrisp.cardBorderWidth.coerceAtLeast(0.6.dp),
                                        if (themeStyle == AppThemeStyle.LIQUID_GLASS) Color.White.copy(alpha = 0.65f) else animOutlineVariant
                                    )
                                } else null,
                                shadowElevation = if (themeStyle == AppThemeStyle.ARGON) 3.dp else 0.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (themeStyle == AppThemeStyle.CARBON_VERMILION) {
                                        Box(
                                            modifier = Modifier
                                                .padding(vertical = 8.dp)
                                                .width(2.5.dp)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(animPrimary)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Tagihan Pelanggan",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = themeDisplayFontFamily(themeStyle)
                                                ),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = animOnSurfaceVariant
                                            )
                                            Text(
                                                text = "Rp 150.000",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = animOnSurface
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(animSecondary)
                                            )
                                            Surface(
                                                shape = if (previewCtaRadius >= 50.dp) RoundedCornerShape(50) else RoundedCornerShape(previewCtaRadius),
                                                color = animPrimary
                                            ) {
                                                Text(
                                                    text = "Bayar",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = themeLabelFontFamily(themeStyle)
                                                    ),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = animOnPrimary,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Mini Bottom Nav indicator (floating capsule vs docked bar)
                            Surface(
                                shape = if (targetCrisp.isFloatingNav) RoundedCornerShape(50) else RoundedCornerShape(8.dp),
                                color = animDockFill,
                                border = BorderStroke(
                                    0.6.dp,
                                    if (themeStyle == AppThemeStyle.CARBON_VERMILION) Color.White.copy(alpha = 0.14f) else animOutlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth(if (targetCrisp.isFloatingNav) 0.88f else 1f)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(4) { idx ->
                                        val isActiveDot = idx == 0
                                        Box(
                                            modifier = Modifier
                                                .size(
                                                    width = if (isActiveDot) 16.dp else 5.dp,
                                                    height = 4.dp
                                                )
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isActiveDot && themeStyle == AppThemeStyle.CARBON_VERMILION -> animPrimary
                                                        isActiveDot -> animPrimary
                                                        themeStyle == AppThemeStyle.CARBON_VERMILION -> Color.White.copy(alpha = 0.28f)
                                                        else -> animOnSurfaceVariant.copy(alpha = 0.30f)
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = hasChanged) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = IosEmerald.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, IosEmerald.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_change_confirmation_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = IosEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tampilan langsung berubah ke $appliedLabel",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Text(
                    text = "GAYA TEMA",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AppThemeStyle.entries.forEach { style ->
                    val isSelected = themeStyle == style
                    val swatchColors = themeStylePreviewColors(style)
                    val cardBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        animationSpec = tween(180),
                        label = "styleCardBg"
                    )
                    val cardBorder by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = tween(180),
                        label = "styleCardBorder"
                    )

                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = cardBg,
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onThemeStyleChanged?.invoke(style)
                            }
                            .testTag("theme_style_option_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(swatchColors.first, swatchColors.second)
                                        )
                                    ),
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(3.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(swatchColors.third)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = style.title,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (style.isDefault) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = FintechEmerald.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "BAWAAN",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FintechEmerald,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    AnimatedVisibility(
                                        visible = isSelected,
                                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f),
                                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.85f)
                                    ) {
                                        Row {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = "AKTIF",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = style.subtitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 14.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Tema terpilih",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "MODE KECERAHAN",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val isSelected = themeMode == mode
                        val (modeIcon, shortLabel) = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto to "Otomatis"
                            AppThemeMode.LIGHT -> Icons.Default.LightMode to "Terang"
                            AppThemeMode.DARK -> Icons.Default.DarkMode to "Gelap"
                        }
                        val modeBg by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            animationSpec = tween(180),
                            label = "modeBg"
                        )
                        val modeBorder by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            animationSpec = tween(180),
                            label = "modeBorder"
                        )

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onThemeModeChanged?.invoke(mode)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = modeBg,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, modeBorder),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("theme_mode_option_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = shortLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDismiss(true, hasChanged, appliedLabel) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("btn_theme_dialog_done")
            ) {
                Text(
                    text = if (hasChanged) "Terapkan & Selesai" else "Selesai",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp)
    )
}

fun themeStylePreviewColors(style: AppThemeStyle): Triple<Color, Color, Color> = when (style) {
    AppThemeStyle.EDITORIAL_EMERALD -> Triple(Color(0xFF0F172A), Color(0xFF0F766E), Color(0xFF34D399))
    AppThemeStyle.ARGON -> Triple(Color(0xFF172B4D), Color(0xFF5E72E4), Color(0xFF11CDEF))
    AppThemeStyle.LIQUID_GLASS -> Triple(Color(0xFF0C1F38), Color(0xFF0284C7), Color(0xFF5EEAD4))
    AppThemeStyle.CARBON_VERMILION -> Triple(Color(0xFF121215), Color(0xFFFF4D15), Color(0xFFF2F2EF))
    AppThemeStyle.SUNSET_AMBER -> Triple(Color(0xFF1C1917), Color(0xFFB45309), Color(0xFFFBBF24))
}
