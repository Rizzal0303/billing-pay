package com.example.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.printer.EscPosHelper
import com.example.ui.theme.*

enum class ButtonState { Pressed, Idle }

/**
 * Efek tekan mikro halus dan responsif untuk kartu dan tombol (Modern Fintech Crisp).
 */
@Composable
fun Modifier.bouncyClick(
    scaleDown: Float = -1f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val crispColors = FintechCrispTheme.colors
    val targetScaleDown = if (scaleDown > 0f) scaleDown else crispColors.pressScaleDown
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) targetScaleDown else 1f,
        animationSpec = spring(
            dampingRatio = crispColors.pressDamping,
            stiffness = crispColors.pressStiffness
        ),
        label = "crispMicroPress"
    )

    return this
        .scale(scale)
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    val up = waitForUpOrCancellation()
                    isPressed = false
                    if (up != null) {
                        onClick()
                    }
                }
            }
        }
}

/**
 * Penghitung nominal Rupiah beranimasi halus dengan tipografi angka tabular.
 */
@Composable
fun AnimatedRollingCurrency(
    targetAmount: Double,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    color: Color = Color.White,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    fontFamily: androidx.compose.ui.text.font.FontFamily = MonoFontFamily,
    durationMs: Int = 550,
    animateIntro: Boolean = true,
    isReady: Boolean = true,
    onAnimationStarted: (() -> Unit)? = null
) {
    val animatedValue = remember {
        Animatable(if (animateIntro) 0f else targetAmount.toFloat())
    }
    var introFinished by remember { mutableStateOf(!animateIntro) }

    LaunchedEffect(targetAmount, isReady) {
        if (!isReady) return@LaunchedEffect
        if (!animateIntro || introFinished) {
            animatedValue.snapTo(targetAmount.toFloat())
        } else {
            onAnimationStarted?.invoke()
            animatedValue.animateTo(
                targetValue = targetAmount.toFloat(),
                animationSpec = tween(
                    durationMillis = durationMs,
                    easing = FastOutSlowInEasing
                )
            )
            introFinished = true
        }
    }

    Text(
        text = EscPosHelper.formatRupiah(animatedValue.value.toLong()),
        style = MaterialTheme.typography.titleLarge.copy(
            fontFamily = fontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            letterSpacing = (-0.6).sp,
            fontFeatureSettings = "tnum"
        ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier
    )
}

/**
 * Kartu berbatas tegas ringan untuk ringkasan metrik dan sub-panel.
 */
@Composable
fun FintechGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    @Suppress("UNUSED_PARAMETER") accentGlowColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

/**
 * Lencana centang animasi ringkas untuk konfirmasi sukses pembayaran.
 */
@Composable
fun AnimatedSuccessCelebration(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    primaryColor: Color = SuccessGreen
) {
    val progress = remember { Animatable(0f) }
    val circleScale = remember { Animatable(0.6f) }
    val checkPath = remember { Path() }
    val animatedCheckPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    LaunchedEffect(Unit) {
        circleScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 480f
            )
        )
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(260, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .scale(circleScale.value)
        ) {
            drawCircle(
                color = primaryColor.copy(alpha = 0.14f),
                radius = size.toPx() / 2f
            )
            drawCircle(
                color = primaryColor,
                radius = size.toPx() / 2.3f
            )

            if (progress.value > 0.01f) {
                val w = size.toPx()
                val h = size.toPx()
                checkPath.reset()
                checkPath.moveTo(w * 0.32f, h * 0.51f)
                checkPath.lineTo(w * 0.46f, h * 0.65f)
                checkPath.lineTo(w * 0.70f, h * 0.37f)

                pathMeasure.setPath(checkPath, false)
                animatedCheckPath.reset()
                pathMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = pathMeasure.length * progress.value,
                    destination = animatedCheckPath,
                    startWithMoveTo = true
                )

                drawPath(
                    path = animatedCheckPath,
                    color = Color.White,
                    style = Stroke(
                        width = 4.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

/**
 * Bingkai QRIS Modern Fintech Crisp yang bersih dan kontras tinggi untuk pemindaian cepat.
 */
@Composable
fun QrisScannerGlowingFrame(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, FintechBlue.copy(alpha = 0.30f)),
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Spesifikasi transisi layar modern yang halus dan responsif (Modern Fintech Crisp).
 */
object FintechTransitions {
    private val fluidEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun tabTransform(forward: Boolean): ContentTransform =
        tabEnter(forward).togetherWith(tabExit(forward))

    fun detailTransform(forward: Boolean): ContentTransform =
        if (forward) {
            detailPushEnter().togetherWith(detailPushExit())
        } else {
            detailPopEnter().togetherWith(detailPopExit())
        }

    fun detailPushEnter(): EnterTransition =
        slideInHorizontally(
            initialOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() },
            animationSpec = tween(durationMillis = 300, easing = fluidEase)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 260, easing = fluidEase)
        ) + scaleIn(
            initialScale = 0.985f,
            animationSpec = tween(durationMillis = 300, easing = fluidEase)
        )

    fun detailPushExit(): ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> -(fullWidth * 0.06f).toInt() },
            animationSpec = tween(durationMillis = 220, easing = fluidEase)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 190, easing = fluidEase)
        ) + scaleOut(
            targetScale = 0.99f,
            animationSpec = tween(durationMillis = 220, easing = fluidEase)
        )

    fun detailPopEnter(): EnterTransition =
        slideInHorizontally(
            initialOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() },
            animationSpec = tween(durationMillis = 280, easing = fluidEase)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 240, easing = fluidEase)
        ) + scaleIn(
            initialScale = 0.99f,
            animationSpec = tween(durationMillis = 280, easing = fluidEase)
        )

    fun detailPopExit(): ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() },
            animationSpec = tween(durationMillis = 220, easing = fluidEase)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 180, easing = fluidEase)
        )

    fun tabEnterForStyle(
        style: com.example.data.auth.AppThemeStyle,
        forward: Boolean
    ): EnterTransition {
        val duration = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> 180
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> 290
            com.example.data.auth.AppThemeStyle.ARGON -> 230
            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> 260
            com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> 250
        }
        val easing = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
            else -> fluidEase
        }
        val offsetRatio = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> 0.04f
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> 0.09f
            else -> 0.065f
        }
        return slideInHorizontally(
            initialOffsetX = { width -> if (forward) (width * offsetRatio).toInt() else -(width * offsetRatio).toInt() },
            animationSpec = tween(durationMillis = duration, easing = easing)
        ) + fadeIn(
            animationSpec = tween(durationMillis = duration, easing = easing)
        ) + scaleIn(
            initialScale = if (style == com.example.data.auth.AppThemeStyle.LIQUID_GLASS) 0.978f else 0.99f,
            animationSpec = tween(durationMillis = duration, easing = easing)
        )
    }

    fun tabExitForStyle(
        style: com.example.data.auth.AppThemeStyle,
        forward: Boolean
    ): ExitTransition {
        val duration = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> 130
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> 210
            com.example.data.auth.AppThemeStyle.ARGON -> 165
            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> 185
            com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> 180
        }
        val easing = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
            else -> fluidEase
        }
        val offsetRatio = when (style) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> 0.04f
            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> 0.09f
            else -> 0.065f
        }
        return slideOutHorizontally(
            targetOffsetX = { width -> if (forward) -(width * offsetRatio * 0.55f).toInt() else (width * offsetRatio * 0.55f).toInt() },
            animationSpec = tween(durationMillis = duration, easing = easing)
        ) + fadeOut(
            animationSpec = tween(durationMillis = duration, easing = easing)
        )
    }

    fun tabTransformForStyle(
        style: com.example.data.auth.AppThemeStyle,
        forward: Boolean
    ): ContentTransform =
        tabEnterForStyle(style, forward).togetherWith(tabExitForStyle(style, forward))

    fun tabEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(
            initialOffsetX = { width -> if (forward) (width * 0.07f).toInt() else -(width * 0.07f).toInt() },
            animationSpec = tween(durationMillis = 260, easing = fluidEase)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 230, easing = fluidEase)
        ) + scaleIn(
            initialScale = 0.988f,
            animationSpec = tween(durationMillis = 260, easing = fluidEase)
        )

    fun tabExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { width -> if (forward) -(width * 0.04f).toInt() else (width * 0.04f).toInt() },
            animationSpec = tween(durationMillis = 190, easing = fluidEase)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 170, easing = fluidEase)
        )
}

typealias LiquidGlassTransitions = FintechTransitions
