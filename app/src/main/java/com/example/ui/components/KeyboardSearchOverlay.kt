package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FintechCrispTheme
import kotlinx.coroutines.delay

private val SearchFluidEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Tombol ikon pencarian ringkas modern untuk TopAppBar atau header bagian.
 * Menampilkan titik indikator aktif saat filter pencarian sedang diterapkan.
 */
@Composable
fun TopBarSearchIconButton(
    hasActiveQuery: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Cari"
) {
    val crispColors = FintechCrispTheme.colors
    val isDark = com.example.ui.theme.isAppDarkTheme()
    val onColoredHeader = LocalTopBarOnColoredHeader.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 560f),
        label = "searchBtnScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            onColoredHeader && hasActiveQuery -> Color.White.copy(alpha = 0.28f)
            onColoredHeader -> Color.White.copy(alpha = 0.16f)
            hasActiveQuery -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            crispColors.isGlassStyle -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
            else -> crispColors.cardFill
        },
        animationSpec = tween(220, easing = SearchFluidEasing),
        label = "searchBtnBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            onColoredHeader -> Color.White.copy(alpha = 0.30f)
            hasActiveQuery -> MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
            crispColors.isGlassStyle -> crispColors.specularBorderTop
            else -> crispColors.borderColor
        },
        animationSpec = tween(220, easing = SearchFluidEasing),
        label = "searchBtnBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            onColoredHeader -> Color.White
            hasActiveQuery -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220, easing = SearchFluidEasing),
        label = "searchBtnTint"
    )

    Box(modifier = modifier) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            interactionSource = interactionSource,
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 0.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .scale(scale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = hasActiveQuery,
            enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 500f)) + fadeIn(tween(180)),
            exit = scaleOut(tween(140)) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * Chip status pencarian aktif yang tampil ringkas saat overlay pencarian ditutup
 * namun kata kunci masih menyaring daftar.
 */
@Composable
fun ActiveSearchQueryChip(
    query: String,
    isSearchOpen: Boolean,
    onEditClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = query.isNotBlank() && !isSearchOpen,
        enter = expandVertically(
            animationSpec = tween(240, easing = SearchFluidEasing)
        ) + fadeIn(tween(200)),
        exit = shrinkVertically(
            animationSpec = tween(180, easing = SearchFluidEasing)
        ) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        val crispColors = FintechCrispTheme.colors
        Surface(
            onClick = onEditClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Filter: \"$query\"",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onClearClick,
                    shape = CircleShape,
                    color = crispColors.cardFill,
                    border = BorderStroke(1.dp, crispColors.borderColor),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus filter pencarian",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Kolom pencarian mengambang modern yang menempel tepat di atas keyboard (IME)
 * saat tombol logo pencarian diklik.
 */
@Composable
fun FloatingKeyboardSearchOverlay(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    inputTestTag: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val hasBottomNavBar = LocalHasVisibleBottomNavBar.current

    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density)
    val isFloatingNav = FintechCrispTheme.colors.isFloatingNav
    val bottomInsetDp = with(density) {
        when {
            imeBottomPx > 0 -> imeBottomPx.toDp()
            hasBottomNavBar && isFloatingNav -> navBarBottomPx.toDp() + 88.dp
            hasBottomNavBar -> 0.dp
            else -> navBarBottomPx.toDp()
        }
    }

    BackHandler(enabled = visible) {
        keyboardController?.hide()
        onDismiss()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim redup halus di atas konten daftar agar tetap terbaca sambil memfokuskan input
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220, easing = SearchFluidEasing)),
            exit = fadeOut(tween(160, easing = SearchFluidEasing)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        keyboardController?.hide()
                        onDismiss()
                    }
            )
        }

        // Bilah pencarian mengambang tepat di atas keyboard
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 430f),
                initialOffsetY = { fullHeight -> fullHeight + 60 }
            ) + fadeIn(tween(220, easing = SearchFluidEasing)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(220, easing = SearchFluidEasing)
            ),
            exit = slideOutVertically(
                animationSpec = tween(170, easing = SearchFluidEasing),
                targetOffsetY = { fullHeight -> fullHeight + 40 }
            ) + fadeOut(tween(150, easing = SearchFluidEasing)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInsetDp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                delay(45)
                try {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                } catch (_: IllegalStateException) {
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.25.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Serap klik pada permukaan kartu pencarian */ }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    onDismiss()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag(inputTestTag)
                        )
                    }

                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = scaleIn(spring(dampingRatio = 0.72f, stiffness = 520f)) + fadeIn(tween(150)),
                        exit = scaleOut(tween(120)) + fadeOut(tween(120))
                    ) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQueryChange("")
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus teks",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            keyboardController?.hide()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selesai mencari",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tutup",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
