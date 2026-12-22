package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.AppThemeStyle
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeToConfirmButton(
    modifier: Modifier = Modifier,
    text: String = "Geser untuk Bayar & Cetak",
    confirmedText: String = "Pembayaran & Struk Berhasil!",
    isProcessing: Boolean = false,
    isConfirmed: Boolean = false,
    enabled: Boolean = true,
    onConfirmed: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isCarbon = LocalThemeStyle.current == AppThemeStyle.CARBON_VERMILION
    val isDark = isAppDarkTheme()

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val thumbSizeDp = 50.dp
    val thumbOuterWidthPx = with(density) { (thumbSizeDp + 10.dp).toPx() }

    val maxDragPx = remember(trackWidthPx, thumbOuterWidthPx) {
        maxOf(0f, trackWidthPx - thumbOuterWidthPx)
    }

    val dragOffset = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(isConfirmed) {
        if (!isConfirmed) {
            dragOffset.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
        } else if (maxDragPx > 0f) {
            dragOffset.snapTo(maxDragPx)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
    val chevronOffset by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chevron"
    )

    val progress = if (maxDragPx > 0f) (dragOffset.value / maxDragPx).coerceIn(0f, 1f) else 0f

    val trackShape = if (isCarbon) CircleShape else RoundedCornerShape(18.dp)
    val thumbShape = if (isCarbon) CircleShape else RoundedCornerShape(14.dp)

    val carbonObsidianTrack = if (isDark) Color(0xFF202026) else Color(0xFF121215)
    val carbonVermilion = MaterialTheme.colorScheme.primary
    val carbonTrackBorder = when {
        isConfirmed -> SuccessGreen.copy(alpha = 0.65f)
        progress > 0.35f -> carbonVermilion.copy(alpha = 0.7f)
        isDark -> Color(0xFF383842)
        else -> Color(0xFF2A2A32)
    }

    val defaultTrack = MaterialTheme.colorScheme.surfaceVariant
    val trackColor by animateColorAsState(
        targetValue = if (isCarbon) {
            when {
                isConfirmed -> SuccessGreen
                isProcessing || progress > 0.72f -> carbonVermilion
                else -> carbonObsidianTrack
            }
        } else {
            when {
                isConfirmed -> FintechTeal
                progress > 0.6f -> FintechBlueDark
                else -> defaultTrack
            }
        },
        animationSpec = tween(180),
        label = "trackColor"
    )

    val sweepBrush = if (isCarbon) {
        Brush.horizontalGradient(
            listOf(Color(0xFFFF4D15), Color(0xFFFF6B35))
        )
    } else {
        FintechGradientPrimary
    }

    val carbonThumbBg by animateColorAsState(
        targetValue = if (progress >= 0.65f || isProcessing) Color.White else carbonVermilion,
        animationSpec = tween(160),
        label = "carbonThumbBg"
    )
    val carbonThumbIconTint by animateColorAsState(
        targetValue = if (progress >= 0.65f || isProcessing) carbonVermilion else Color.White,
        animationSpec = tween(160),
        label = "carbonThumbIconTint"
    )

    fun triggerVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(50)
                }
            }
        } catch (_: Exception) {}
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(trackShape)
            .background(trackColor)
            .border(
                BorderStroke(1.dp, if (isCarbon) carbonTrackBorder else MaterialTheme.colorScheme.outlineVariant),
                trackShape
            )
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .testTag("swipe_to_confirm_button"),
        contentAlignment = Alignment.CenterStart
    ) {
        if (progress > 0f && !isConfirmed) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(with(density) { (dragOffset.value + thumbOuterWidthPx).toDp() })
                    .clip(trackShape)
                    .background(sweepBrush)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isCarbon && !isConfirmed && !isProcessing) 64.dp else 20.dp,
                    end = if (isProcessing && !isConfirmed) 64.dp else 18.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isConfirmed) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = confirmedText,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            } else if (isProcessing) {
                Text(
                    text = "Memproses & Mencetak...",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            } else {
                val idleTextColor = if (isCarbon) {
                    if (progress > 0.35f) Color.White else Color(0xFFF5F5F2)
                } else {
                    if (progress > 0.35f) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                }
                val idleChevronColor = if (isCarbon) {
                    if (progress > 0.35f) Color.White else Color(0xFFFF5C28)
                } else {
                    if (progress > 0.35f) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = text,
                    color = idleTextColor,
                    fontSize = 13.sp,
                    fontWeight = if (isCarbon) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.KeyboardDoubleArrowRight,
                    contentDescription = null,
                    tint = idleChevronColor,
                    modifier = Modifier
                        .size(18.dp)
                        .offset(x = chevronOffset.dp)
                )
            }
        }

        if (!isConfirmed) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
                    .padding(5.dp)
                    .size(thumbSizeDp)
                    .clip(thumbShape)
                    .then(
                        if (isCarbon) {
                            Modifier
                                .background(carbonThumbBg)
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (progress >= 0.65f || isProcessing) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.22f)
                                        }
                                    ),
                                    thumbShape
                                )
                        } else {
                            Modifier.background(
                                Brush.linearGradient(
                                    listOf(
                                        if (progress > 0.7f) FintechTeal else FintechBlue,
                                        if (progress > 0.7f) FintechTealDark else FintechBlueDark
                                    )
                                )
                            )
                        }
                    )
                    .pointerInput(enabled, isProcessing, isConfirmed, maxDragPx) {
                        if (!enabled || isProcessing || isConfirmed || maxDragPx <= 0f) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffset.value >= maxDragPx * 0.75f) {
                                    triggerVibration()
                                    coroutineScope.launch {
                                        dragOffset.animateTo(maxDragPx, spring(stiffness = Spring.StiffnessHigh))
                                        onConfirmed()
                                    }
                                } else {
                                    coroutineScope.launch {
                                        dragOffset.animateTo(0f, spring(dampingRatio = 0.75f))
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    dragOffset.animateTo(0f, spring())
                                }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                val newOffset = (dragOffset.value + dragAmount).coerceIn(0f, maxDragPx)
                                coroutineScope.launch {
                                    dragOffset.snapTo(newOffset)
                                    if (newOffset >= maxDragPx * 0.85f && dragOffset.value < maxDragPx * 0.85f) {
                                        triggerVibration()
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                val thumbTint = if (isCarbon) carbonThumbIconTint else Color.White
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = thumbTint,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = if (progress >= 0.85f) Icons.Default.Check else Icons.Default.Print,
                        contentDescription = "Geser tombol",
                        tint = thumbTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
