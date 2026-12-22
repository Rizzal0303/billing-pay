package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.AppThemeStyle
import com.example.ui.theme.*

/**
 * Latar belakang adaptif mengikuti gaya tema aktif (Solid Crisp, Argon Wash, atau Liquid Glass Orbs).
 */
@Composable
fun CrispBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val crispColors = FintechCrispTheme.colors
    val themeStyle = LocalThemeStyle.current
    val isDark = isAppDarkTheme()

    val orbDrift = if (themeStyle == AppThemeStyle.LIQUID_GLASS) {
        val driftTransition = rememberInfiniteTransition(label = "glassOrbDrift")
        val phase by driftTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glassOrbPhase"
        )
        phase
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(crispColors.backdropBrush)
            .drawBehind {
                when (themeStyle) {
                    AppThemeStyle.LIQUID_GLASS -> {
                        val shiftX = size.width * 0.06f * orbDrift
                        val shiftY = size.height * 0.04f * orbDrift
                        val c1 = Offset(size.width * 0.84f - shiftX, size.height * 0.12f + shiftY)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                                center = c1,
                                radius = size.width * 0.88f
                            ),
                            center = c1,
                            radius = size.width * 0.88f
                        )
                        val c2 = Offset(size.width * 0.14f + shiftX, size.height * 0.74f - shiftY)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowSecondary, Color.Transparent),
                                center = c2,
                                radius = size.width * 0.82f
                            ),
                            center = c2,
                            radius = size.width * 0.82f
                        )
                        val c3 = Offset(size.width * 0.18f - shiftX * 0.5f, size.height * 0.30f + shiftY * 0.7f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (isDark) Color(0xFF818CF8) else Color(0xFF6366F1)).copy(alpha = if (isDark) 0.14f else 0.15f),
                                    Color.Transparent
                                ),
                                center = c3,
                                radius = size.width * 0.68f
                            ),
                            center = c3,
                            radius = size.width * 0.68f
                        )
                    }

                    AppThemeStyle.ARGON -> {
                        val topCenter = Offset(size.width * 0.5f, size.height * 0.04f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                                center = topCenter,
                                radius = size.width * 0.92f
                            ),
                            center = topCenter,
                            radius = size.width * 0.92f
                        )
                        val sideCenter = Offset(size.width * 0.92f, size.height * 0.55f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowSecondary, Color.Transparent),
                                center = sideCenter,
                                radius = size.width * 0.68f
                            ),
                            center = sideCenter,
                            radius = size.width * 0.68f
                        )
                    }

                    AppThemeStyle.EDITORIAL_EMERALD -> {
                        val c1 = Offset(size.width * 0.92f, size.height * 0.06f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                                center = c1,
                                radius = size.width * 0.85f
                            ),
                            center = c1,
                            radius = size.width * 0.85f
                        )
                        val c2 = Offset(size.width * 0.05f, size.height * 0.42f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowSecondary, Color.Transparent),
                                center = c2,
                                radius = size.width * 0.62f
                            ),
                            center = c2,
                            radius = size.width * 0.62f
                        )
                    }

                    AppThemeStyle.CARBON_VERMILION -> {
                        val glowOrigin = Offset(size.width * 0.88f, size.height * 0.05f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                                center = glowOrigin,
                                radius = size.width * 0.72f
                            ),
                            center = glowOrigin,
                            radius = size.width * 0.72f
                        )
                        val dotSpacing = 22.dp.toPx()
                        val dotColor = if (isDark) Color.White.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.042f)
                        val maxRows = ((size.height * 0.42f) / dotSpacing).toInt()
                        val maxCols = (size.width / dotSpacing).toInt()
                        for (row in 0..maxRows) {
                            val fade = (1f - (row.toFloat() / maxRows.coerceAtLeast(1))).coerceIn(0f, 1f)
                            val alpha = dotColor.alpha * fade
                            if (alpha > 0.005f) {
                                val y = row * dotSpacing + dotSpacing * 0.5f
                                for (col in 0..maxCols) {
                                    val x = col * dotSpacing + dotSpacing * 0.5f
                                    drawCircle(
                                        color = dotColor.copy(alpha = alpha),
                                        radius = 1.dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                }
                            }
                        }
                    }

                    AppThemeStyle.SUNSET_AMBER -> {
                        val sunOrigin = Offset(size.width * 0.14f, size.height * 0.04f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowPrimary, Color.Transparent),
                                center = sunOrigin,
                                radius = size.width * 0.90f
                            ),
                            center = sunOrigin,
                            radius = size.width * 0.90f
                        )
                        val warmEdge = Offset(size.width * 0.94f, size.height * 0.62f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.ambientGlowSecondary, Color.Transparent),
                                center = warmEdge,
                                radius = size.width * 0.76f
                            ),
                            center = warmEdge,
                            radius = size.width * 0.76f
                        )
                    }
                }
            },
        content = content
    )
}

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") parallaxProgress: Float = 0f,
    content: @Composable BoxScope.() -> Unit
) = CrispBackdrop(modifier = modifier, content = content)

/**
 * Kartu Modern Fintech Crisp: permukaan solid bersih dengan garis batas tegas 1.dp.
 */
@Composable
fun CrispCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    tintColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val crispColors = FintechCrispTheme.colors
    val resolvedRadius = if (cornerRadius == Dp.Unspecified) crispColors.cardCornerRadius else cornerRadius
    val shape = RoundedCornerShape(resolvedRadius)
    val fill = tintColor ?: crispColors.cardFill
    val resolvedBorderStroke: BorderStroke? = when {
        borderColor != null -> BorderStroke(1.dp, borderColor)
        crispColors.isGlassStyle -> BorderStroke(
            crispColors.cardBorderWidth,
            Brush.linearGradient(
                listOf(
                    crispColors.specularBorderTop,
                    crispColors.specularBorderMid,
                    crispColors.specularBorderBottom
                )
            )
        )
        crispColors.cardBorderWidth > 0.dp -> BorderStroke(crispColors.cardBorderWidth, crispColors.borderColor)
        else -> null
    }

    val animatedFill by animateColorAsState(
        targetValue = fill,
        animationSpec = tween(200),
        label = "crispCardFill"
    )
    val cardElevation = if (tintColor == null) crispColors.cardElevation else 0.dp
    val shadowModifier = if (cardElevation > 0.dp) {
        Modifier.shadow(
            elevation = cardElevation,
            shape = shape,
            ambientColor = crispColors.shadowColor,
            spotColor = crispColors.shadowColor
        )
    } else {
        Modifier
    }

    val sheenOverlay: @Composable BoxScope.() -> Unit = {
        if (crispColors.topSheen != Color.Transparent && tintColor == null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            0.0f to crispColors.topSheen.copy(alpha = 0.22f),
                            0.32f to Color.Transparent,
                            1.0f to Color.Transparent
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = (resolvedRadius * 0.45f).coerceAtLeast(8.dp))
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, crispColors.topSheen, Color.Transparent)
                        )
                    )
            )
        }
    }

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) crispColors.pressScaleDown else 1f,
            animationSpec = spring(
                dampingRatio = crispColors.pressDamping,
                stiffness = crispColors.pressStiffness
            ),
            label = "crispCardPress"
        )
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = animatedFill,
            border = resolvedBorderStroke,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = modifier
                .scale(pressScale)
                .then(shadowModifier)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                sheenOverlay()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    content = content
                )
            }
        }
    } else {
        Surface(
            shape = shape,
            color = animatedFill,
            border = resolvedBorderStroke,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = modifier.then(shadowModifier)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                sheenOverlay()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    content = content
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    tintColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = CrispCard(
    modifier = modifier,
    cornerRadius = cornerRadius.coerceAtMost(24.dp),
    tintColor = tintColor,
    onClick = onClick,
    content = content
)

/**
 * Kartu Ringkasan Editorial Slate & Emerald-Teal: permukaan gelap berkarakter tegas
 * menggantikan kotak gradasi biru terang generik.
 */
@Composable
fun FintechHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    contentPadding: PaddingValues? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val crispColors = FintechCrispTheme.colors
    val themeStyle = LocalThemeStyle.current
    val resolvedRadius = if (cornerRadius == Dp.Unspecified) {
        (crispColors.cardCornerRadius + 2.dp).coerceAtMost(24.dp)
    } else {
        cornerRadius
    }
    val shape = RoundedCornerShape(resolvedRadius)
    val heroBrush = crispColors.heroBrush
    val borderStroke = if (crispColors.isGlassStyle) {
        BorderStroke(
            1.1.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.76f),
                    crispColors.heroBorderColor,
                    Color(0xFF7DD3FC).copy(alpha = 0.34f)
                )
            )
        )
    } else {
        BorderStroke(1.dp, crispColors.heroBorderColor)
    }
    val heroShadow = when (themeStyle) {
        AppThemeStyle.ARGON -> 8.dp
        AppThemeStyle.CARBON_VERMILION -> if (isAppDarkTheme()) 0.dp else 8.dp
        else -> 0.dp
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 600f),
        label = "heroPress"
    )

    Box(
        modifier = modifier
            .scale(pressScale)
            .then(
                if (heroShadow > 0.dp) {
                    Modifier.shadow(
                        elevation = heroShadow,
                        shape = shape,
                        ambientColor = crispColors.shadowColor,
                        spotColor = crispColors.shadowColor
                    )
                } else Modifier
            )
            .clip(shape)
            .background(heroBrush)
            .border(borderStroke, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = Color.White.copy(alpha = 0.16f)),
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        if (crispColors.isGlassStyle) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            0.0f to Color.White.copy(alpha = 0.22f),
                            0.35f to Color.White.copy(alpha = 0.05f),
                            0.72f to Color.Transparent,
                            1.0f to Color(0xFF06B6D4).copy(alpha = 0.14f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = (resolvedRadius * 0.48f).coerceAtLeast(10.dp))
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
        } else if (themeStyle == AppThemeStyle.CARBON_VERMILION) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFF4D15).copy(alpha = 0.12f), Color.Transparent),
                            center = Offset(60f, 30f),
                            radius = 520f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(vertical = 18.dp)
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(crispColors.heroDotColor, crispColors.heroDotColor.copy(alpha = 0.40f))
                        )
                    )
            )
        } else if (themeStyle == AppThemeStyle.ARGON) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.height * 0.92f,
                            center = Offset(size.width * 0.94f, size.height * 0.14f)
                        )
                        drawCircle(
                            color = Color(0xFF22D3EE).copy(alpha = 0.09f),
                            radius = size.height * 0.56f,
                            center = Offset(size.width * 0.78f, size.height * 0.95f)
                        )
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(crispColors.heroDotColor.copy(alpha = 0.15f), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.12f),
                                radius = size.width * 0.55f
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.12f),
                            radius = size.width * 0.55f
                        )
                    }
            )
        }
        val resolvedPadding = contentPadding ?: PaddingValues(
            start = if (themeStyle == AppThemeStyle.CARBON_VERMILION) 20.dp else 18.dp,
            end = 18.dp,
            top = 16.dp,
            bottom = 16.dp
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(resolvedPadding),
            content = content
        )
    }
}

/**
 * Latar melengkung Argon navy-indigo di bagian atas layar utama agar kartu ringkasan/hero
 * tampak menunggangi (overlap) header dengan mulus. Pada tema selain Argon, langsung
 * merender konten dengan padding standar.
 */
@Composable
fun ArgonOverlapHeaderBackdrop(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = Dp.Unspecified,
    horizontalPadding: Dp = 16.dp,
    topPadding: Dp = 12.dp,
    backdropHeight: Dp = 84.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val crispColors = FintechCrispTheme.colors
    val isDark = isAppDarkTheme()

    if (crispColors.useArgonOverlapHeader) {
        val headerBrush = Brush.horizontalGradient(
            if (isDark) {
                listOf(Color(0xFF162447), Color(0xFF1F3060), Color(0xFF312E81))
            } else {
                listOf(Color(0xFF172B4D), Color(0xFF283C6E), Color(0xFF4353A8))
            }
        )
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(backdropHeight)
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                    .background(headerBrush)
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.height * 1.1f,
                            center = Offset(size.width * 0.90f, size.height * 0.12f)
                        )
                        drawCircle(
                            color = Color(0xFF22D3EE).copy(alpha = 0.09f),
                            radius = size.height * 0.72f,
                            center = Offset(size.width * 0.12f, size.height * 0.96f)
                        )
                    }
            )
            Box(
                modifier = Modifier
                    .then(
                        if (maxContentWidth != Dp.Unspecified) {
                            Modifier.widthIn(max = maxContentWidth)
                        } else Modifier
                    )
                    .fillMaxWidth()
                    .padding(start = horizontalPadding, end = horizontalPadding, top = topPadding),
                content = content
            )
        }
    } else {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .then(
                        if (maxContentWidth != Dp.Unspecified) {
                            Modifier.widthIn(max = maxContentWidth)
                        } else Modifier
                    )
                    .fillMaxWidth()
                    .padding(start = horizontalPadding, end = horizontalPadding, top = topPadding),
                content = content
            )
        }
    }
}

/**
 * Pembungkus item daftar agar konten terpusat rapi dengan maxContentWidth pada layar lebar/tablet,
 * sembari menjaga ArgonOverlapHeaderBackdrop tetap membentang penuh (full-bleed).
 */
@Composable
fun AdaptiveCenteredBox(
    maxContentWidth: Dp,
    horizontalPadding: Dp = 16.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            content = content
        )
    }
}

/**
 * Badge ikon adaptif sesuai struktur tiap tema:
 * - ARGON: Lingkaran penuh dengan gradien lembut atau latar bercincin
 * - LIQUID_GLASS: Kotak kaca specular dengan batas kilau atas
 * - CARBON_VERMILION: Lingkaran bersih monokrom/vermilion bertepi halus
 * - SUNSET_AMBER: Squircle hangat 13.dp
 * - EDITORIAL_EMERALD: Sudut presisi 11.dp
 */
@Composable
fun ThemeIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    gradientColors: List<Color>? = null,
    contentDescription: String? = null
) {
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors
    val shape = when (themeStyle) {
        AppThemeStyle.ARGON,
        AppThemeStyle.CARBON_VERMILION -> CircleShape
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(12.dp)
        AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(13.dp)
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(11.dp)
    }

    val useGradient = themeStyle == AppThemeStyle.ARGON && gradientColors != null
    val bgModifier = if (useGradient && gradientColors != null) {
        Modifier.background(Brush.linearGradient(gradientColors))
    } else if (themeStyle == AppThemeStyle.CARBON_VERMILION) {
        Modifier.background(tint.copy(alpha = 0.13f))
    } else {
        Modifier.background(tint.copy(alpha = if (crispColors.isGlassStyle) 0.16f else 0.13f))
    }

    val borderMod = when (themeStyle) {
        AppThemeStyle.LIQUID_GLASS -> Modifier.border(
            width = 0.9.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.72f), tint.copy(alpha = 0.34f))
            ),
            shape = shape
        )
        AppThemeStyle.CARBON_VERMILION -> Modifier.border(
            width = 0.8.dp,
            color = tint.copy(alpha = 0.22f),
            shape = shape
        )
        AppThemeStyle.ARGON -> Modifier.border(
            width = 0.9.dp,
            color = if (useGradient) Color.White.copy(alpha = 0.35f) else tint.copy(alpha = 0.26f),
            shape = shape
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(bgModifier)
            .then(borderMod),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (useGradient) Color.White else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Kartu item adaptif yang mengekspresikan anatomi tiap tema secara struktural:
 * - SUNSET_AMBER: Aksen pita hangat tipis di bagian atas kartu
 * - CARBON_VERMILION / ARGON / LIQUID_GLASS / EDITORIAL_EMERALD: CrispCard dengan radius & elevasi khas tema
 */
@Composable
fun ThemeAccentCard(
    accentColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    tintColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val themeStyle = LocalThemeStyle.current

    CrispCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        tintColor = tintColor,
        borderColor = borderColor,
        onClick = onClick
    ) {
        when (themeStyle) {
            AppThemeStyle.SUNSET_AMBER -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(accentColor.copy(alpha = 0.11f), Color.Transparent),
                                    center = Offset(0f, 0f),
                                    radius = size.width * 0.52f
                                ),
                                center = Offset(0f, 0f),
                                radius = size.width * 0.52f
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        content = content
                    )
                }
            }

            AppThemeStyle.CARBON_VERMILION -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .width(2.5.dp)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.72f))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        content = content
                    )
                }
            }

            else -> {
                content()
            }
        }
    }
}

/**
 * Pill / tag status adaptif sesuai bentuk tiap tema.
 */
@Composable
fun ThemeStatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val themeStyle = LocalThemeStyle.current
    val shape = when (themeStyle) {
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(50)
        AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(10.dp)
        AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(4.dp)
        AppThemeStyle.ARGON -> RoundedCornerShape(50)
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(6.dp)
    }
    val useUppercase = themeStyle == AppThemeStyle.CARBON_VERMILION
    Surface(
        shape = shape,
        color = color.copy(alpha = if (themeStyle == AppThemeStyle.LIQUID_GLASS) 0.17f else 0.12f),
        border = if (themeStyle == AppThemeStyle.EDITORIAL_EMERALD || themeStyle == AppThemeStyle.SUNSET_AMBER) {
            null
        } else {
            BorderStroke(
                width = 0.75.dp,
                color = color.copy(alpha = if (themeStyle == AppThemeStyle.CARBON_VERMILION) 0.34f else 0.24f)
            )
        },
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.5.dp, vertical = 3.5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = if (useUppercase) text.uppercase() else text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = themeLabelFontFamily(themeStyle)
                ),
                color = color,
                fontSize = if (useUppercase) 9.5.sp else 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (useUppercase) 0.45.sp else 0.1.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Kontainer daftar datar berkelompok (grouped ledger rows) berbatas tegas dengan divider internal.
 */
@Composable
fun CrispListGroup(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    tintColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val crispColors = FintechCrispTheme.colors
    val resolvedRadius = if (cornerRadius == Dp.Unspecified) crispColors.cardCornerRadius else cornerRadius
    val shape = RoundedCornerShape(resolvedRadius)
    val resolvedBorderStroke: BorderStroke? = when {
        borderColor != null -> BorderStroke(1.dp, borderColor)
        crispColors.isGlassStyle -> BorderStroke(
            crispColors.cardBorderWidth,
            Brush.linearGradient(
                listOf(
                    crispColors.specularBorderTop,
                    crispColors.specularBorderMid,
                    crispColors.specularBorderBottom
                )
            )
        )
        crispColors.cardBorderWidth > 0.dp -> BorderStroke(crispColors.cardBorderWidth, crispColors.borderColor)
        else -> null
    }
    val elevation = if (tintColor == null) crispColors.cardElevation else 0.dp
    Surface(
        shape = shape,
        color = tintColor ?: crispColors.cardFill,
        border = resolvedBorderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation = elevation,
                        shape = shape,
                        ambientColor = crispColors.shadowColor,
                        spotColor = crispColors.shadowColor
                    )
                } else Modifier
            )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (crispColors.topSheen != Color.Transparent && tintColor == null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                0.0f to crispColors.topSheen.copy(alpha = 0.18f),
                                0.30f to Color.Transparent,
                                1.0f to Color.Transparent
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = (resolvedRadius * 0.45f).coerceAtLeast(8.dp))
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, crispColors.topSheen, Color.Transparent)
                            )
                        )
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
fun DeepOceanHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    @Suppress("UNUSED_PARAMETER") accentOrbColor: Color = FintechTeal,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = FintechHeroCard(
    modifier = modifier,
    cornerRadius = cornerRadius.coerceAtMost(22.dp),
    onClick = onClick,
    content = content
)

/**
 * Tombol ikon melingkar berbatas tegas untuk TopAppBar & kontrol navigasi.
 */
@Composable
fun GlassCircleIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val crispColors = FintechCrispTheme.colors
    val isDark = isAppDarkTheme()
    val onColoredHeader = LocalTopBarOnColoredHeader.current
    val resolvedBg = when {
        onColoredHeader -> Color.White.copy(alpha = 0.16f)
        crispColors.isGlassStyle -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
        else -> crispColors.cardFill
    }
    val resolvedBorderStroke = when {
        onColoredHeader -> BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
        crispColors.isGlassStyle -> BorderStroke(
            1.dp,
            Brush.verticalGradient(listOf(crispColors.specularBorderTop, crispColors.specularBorderBottom))
        )
        else -> BorderStroke(1.dp, crispColors.borderColor)
    }
    val resolvedTint = if (onColoredHeader) Color.White else tint
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 560f),
        label = "circleBtnPress"
    )
    val themeStyle = LocalThemeStyle.current
    val resolvedElevation = if (themeStyle == AppThemeStyle.CARBON_VERMILION && !isDark && !onColoredHeader) 2.dp else 0.dp
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = resolvedBg,
        border = resolvedBorderStroke,
        shadowElevation = resolvedElevation,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .scale(scale)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = resolvedTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Pill filter Modern Editorial Crisp berbatas tegas.
 */
@Composable
fun GlassFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false,
    hasAlertCount: Boolean = false
) {
    val isDark = isAppDarkTheme()
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors
    val scheme = MaterialTheme.colorScheme

    val pillShape = when (themeStyle) {
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(10.dp)
        AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(8.dp)
        AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(14.dp)
        AppThemeStyle.ARGON,
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(50)
    }

    val targetContainerColor = when {
        selected && isAlert -> DangerRed
        selected -> when (themeStyle) {
            AppThemeStyle.CARBON_VERMILION -> if (isDark) scheme.primary else Color(0xFF141416)
            AppThemeStyle.LIQUID_GLASS -> scheme.primary.copy(alpha = if (isDark) 0.90f else 0.94f)
            else -> scheme.primary
        }
        else -> crispColors.cardFill
    }
    val targetBorderColor = when {
        selected && isAlert -> DangerRed
        selected -> targetContainerColor
        isAlert && hasAlertCount -> DangerRed.copy(alpha = if (isDark) 0.48f else 0.42f)
        crispColors.cardBorderWidth <= 0.dp -> Color.Transparent
        else -> crispColors.borderColor
    }
    val targetTextColor = when {
        selected && isAlert -> Color.White
        selected -> when (themeStyle) {
            AppThemeStyle.CARBON_VERMILION -> if (isDark) Color(0xFF1F0700) else Color.White
            else -> scheme.onPrimary
        }
        isAlert && hasAlertCount -> if (isDark) FintechRose80 else DangerRedDark
        else -> scheme.onSurfaceVariant
    }

    val containerColor by animateColorAsState(targetContainerColor, tween(200), label = "pillBg")
    val borderColor by animateColorAsState(targetBorderColor, tween(200), label = "pillBorder")
    val textColor by animateColorAsState(targetTextColor, tween(200), label = "pillText")

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (isPressed) crispColors.pressScaleDown else 1f,
        animationSpec = spring(
            dampingRatio = crispColors.pressDamping,
            stiffness = crispColors.pressStiffness
        ),
        label = "pillPressScale"
    )
    val borderStroke = if (borderColor == Color.Transparent) {
        null
    } else {
        BorderStroke(crispColors.cardBorderWidth.coerceAtLeast(0.75.dp), borderColor)
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = pillShape,
        color = containerColor,
        border = borderStroke,
        shadowElevation = 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .scale(pillScale)
            .then(
                if (selected && themeStyle == AppThemeStyle.ARGON) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = pillShape,
                        ambientColor = scheme.primary.copy(alpha = 0.35f),
                        spotColor = scheme.primary.copy(alpha = 0.35f)
                    )
                } else Modifier
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = themeLabelFontFamily(themeStyle),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/**
 * Header bagian rapi dengan aksi pintas opsional.
 */
@Composable
fun GlassSectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            when (themeStyle) {
                AppThemeStyle.CARBON_VERMILION -> {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                AppThemeStyle.SUNSET_AMBER -> {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                else -> {}
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = themeDisplayFontFamily(themeStyle)
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (themeStyle == AppThemeStyle.EDITORIAL_EMERALD) {
                Spacer(modifier = Modifier.width(12.dp))
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = crispColors.borderColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (actionText != null && onActionClick != null) {
            Spacer(modifier = Modifier.width(10.dp))
            val actionShape = when (themeStyle) {
                AppThemeStyle.ARGON,
                AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(50)
                AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(8.dp)
                AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(12.dp)
                AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(8.dp)
            }
            val actionBg = when {
                themeStyle == AppThemeStyle.LIQUID_GLASS -> crispColors.cardFill
                themeStyle == AppThemeStyle.CARBON_VERMILION -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
            }
            val actionBorder: BorderStroke? = when {
                themeStyle == AppThemeStyle.LIQUID_GLASS -> BorderStroke(0.9.dp, crispColors.specularBorderTop)
                themeStyle == AppThemeStyle.CARBON_VERMILION -> null
                themeStyle == AppThemeStyle.EDITORIAL_EMERALD -> BorderStroke(0.6.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                else -> null
            }
            Surface(
                onClick = onActionClick,
                shape = actionShape,
                color = actionBg,
                border = actionBorder
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = themeLabelFontFamily(themeStyle)
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun glassContainerColor(elevated: Boolean = false): Color {
    val crispColors = FintechCrispTheme.colors
    return if (elevated) crispColors.elevatedFill else crispColors.containerFill
}

@Composable
fun glassBorderBrush(): Brush {
    return SolidColor(FintechCrispTheme.colors.borderColor)
}

@Composable
fun rememberGlassShimmerBrush(): Brush {
    val crispColors = FintechCrispTheme.colors
    val transition = rememberInfiniteTransition(label = "crispShimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crispShimmerTranslate"
    )
    val shimmerColors = listOf(
        crispColors.shimmerBase,
        crispColors.shimmerHighlight,
        crispColors.shimmerBase
    )
    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 0f)
    )
}

@Composable
fun GlassSkeletonCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    showFooter: Boolean = true
) {
    val shimmerBrush = rememberGlassShimmerBrush()
    CrispCard(
        cornerRadius = cornerRadius,
        modifier = modifier.fillMaxWidth()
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(shimmerBrush)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.38f)
                                .height(11.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmerBrush)
                )
            }

            if (showFooter) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(118.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(shimmerBrush)
                    )
                }
            }
        }
    }
}

@Composable
fun GlassSkeletonList(
    count: Int = 3,
    showFooter: Boolean = true,
    modifier: Modifier = Modifier,
    verticalSpacing: Dp = 12.dp
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing)
    ) {
        repeat(count) {
            GlassSkeletonCard(showFooter = showFooter)
        }
    }
}
