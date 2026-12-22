package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

enum class GlassBannerType {
    SUCCESS,
    INFO,
    ERROR
}

data class GlassBannerMessage(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val type: GlassBannerType,
    val isOffline: Boolean = false
)

class GlassNotificationController {
    var currentMessage by mutableStateOf<GlassBannerMessage?>(null)
        private set

    private fun sanitizeRefreshMessage(msg: String): String {
        val lower = msg.lowercase()
        val hasTechnicalLeak = lower.contains("unable to resolve host") ||
            lower.contains("no address associated") ||
            lower.contains("nodename nor servname") ||
            lower.contains("failed to connect to") ||
            lower.contains("network is unreachable") ||
            lower.contains("connection refused") ||
            lower.contains("http://") ||
            lower.contains("https://") ||
            Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""").containsMatchIn(msg)

        if (!hasTechnicalLeak) return msg

        return when {
            lower.contains("timed out") || lower.contains("timeout") ->
                "Koneksi terlalu lambat (waktu habis). Pastikan jaringan stabil lalu coba lagi."
            lower.contains("unable to resolve host") ||
                lower.contains("no address associated") ||
                lower.contains("network is unreachable") ||
                lower.contains("nodename nor servname") ->
                "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda, lalu coba lagi."
            else ->
                "Belum bisa terhubung ke server saat ini. Periksa koneksi internet Anda dan coba lagi."
        }
    }

    fun showRefreshResult(success: Boolean, rawMessage: String) {
        val rawClean = rawMessage.removePrefix("✓").trim()
        val cleanMsg = if (success) rawClean else sanitizeRefreshMessage(rawClean)
        val lower = cleanMsg.lowercase()

        val type = when {
            success -> GlassBannerType.SUCCESS
            cleanMsg.contains("Atur URL", ignoreCase = true) ||
                cleanMsg.contains("Belum diatur", ignoreCase = true) -> GlassBannerType.INFO
            else -> GlassBannerType.ERROR
        }

        val isOfflineIssue = !success && (
            lower.contains("tidak ada koneksi internet") ||
                lower.contains("aktifkan wi-fi") ||
                lower.contains("periksa wi-fi") ||
                lower.contains("menunggu koneksi")
            )

        val title = when {
            type == GlassBannerType.SUCCESS -> "Sinkronisasi Selesai"
            type == GlassBannerType.INFO -> "Server Belum Diatur"
            isOfflineIssue -> "Tidak Ada Internet"
            lower.contains("waktu habis") || lower.contains("terlalu lambat") -> "Koneksi Terlalu Lambat"
            lower.contains("tidak dapat dijangkau") || lower.contains("belum bisa terhubung") -> "Server Belum Merespons"
            else -> "Gagal Sinkronisasi"
        }

        currentMessage = GlassBannerMessage(
            id = System.nanoTime(),
            title = title,
            message = cleanMsg.ifBlank {
                if (success) "Data berhasil diperbarui." else "Terjadi kendala saat memperbarui data."
            },
            type = type,
            isOffline = isOfflineIssue
        )
    }

    fun show(title: String, message: String, type: GlassBannerType = GlassBannerType.INFO) {
        currentMessage = GlassBannerMessage(
            id = System.nanoTime(),
            title = title,
            message = message,
            type = type
        )
    }

    fun dismiss() {
        currentMessage = null
    }
}

val LocalGlassNotifier = staticCompositionLocalOf<GlassNotificationController?> { null }

/**
 * Notifikasi top banner ringkas Modern Fintech Crisp dengan batas tegas.
 */
@Composable
fun GlassNotificationOverlay(
    controller: GlassNotificationController,
    modifier: Modifier = Modifier
) {
    val activeBanner = controller.currentMessage
    var lastRenderedBanner by remember { mutableStateOf<GlassBannerMessage?>(null) }
    if (activeBanner != null) {
        lastRenderedBanner = activeBanner
    }

    val haptic = LocalHapticFeedback.current
    val autoDismissProgress = remember { Animatable(1f) }

    LaunchedEffect(activeBanner?.id) {
        if (activeBanner != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            autoDismissProgress.snapTo(1f)
            autoDismissProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 3200, easing = LinearEasing)
            )
            if (controller.currentMessage?.id == activeBanner.id) {
                controller.dismiss()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val fluidEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
        AnimatedVisibility(
            visible = activeBanner != null,
            enter = slideInVertically(
                initialOffsetY = { -it - 36 },
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 430f)
            ) + fadeIn(animationSpec = tween(220, easing = fluidEase)),
            exit = slideOutVertically(
                targetOffsetY = { -it - 36 },
                animationSpec = tween(190, easing = fluidEase)
            ) + fadeOut(animationSpec = tween(160, easing = fluidEase))
        ) {
            val banner = lastRenderedBanner ?: return@AnimatedVisibility
            CrispNotificationBannerCard(
                banner = banner,
                progress = autoDismissProgress.value,
                onDismiss = { controller.dismiss() }
            )
        }
    }
}

@Composable
private fun CrispNotificationBannerCard(
    banner: GlassBannerMessage,
    progress: Float,
    onDismiss: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val accentColor = when {
        banner.isOffline -> if (isDark) FintechAmber80 else FintechAmber
        banner.type == GlassBannerType.SUCCESS -> if (isDark) FintechTeal80 else FintechTeal
        banner.type == GlassBannerType.INFO -> if (isDark) FintechBlue80 else FintechBlue
        else -> if (isDark) FintechRose80 else FintechRose
    }
    val icon = when {
        banner.isOffline -> Icons.Default.WifiOff
        banner.type == GlassBannerType.SUCCESS -> Icons.Default.CloudDone
        banner.type == GlassBannerType.INFO -> Icons.Default.CloudOff
        else -> Icons.Default.ErrorOutline
    }

    val crispColors = FintechCrispTheme.colors
    Surface(
        shape = RoundedCornerShape(crispColors.cardCornerRadius.coerceAtMost(20.dp)),
        color = if (crispColors.isGlassStyle) crispColors.elevatedFill else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        shadowElevation = if (crispColors.isGlassStyle) 8.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .pointerInput(banner.id) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -18f) {
                        onDismiss()
                    }
                }
            }
            .clickable { onDismiss() }
            .testTag("glass_refresh_notification")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = banner.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Baru saja",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = banner.message,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_dismiss_glass_banner")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup notifikasi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(accentColor.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accentColor)
                )
            }
        }
    }
}
