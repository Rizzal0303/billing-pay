package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.printer.EscPosHelper
import com.example.ui.theme.*
import com.example.util.PdfInvoiceGenerator
import com.example.util.WhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color = BluePrimary,
    backgroundColor: Color = Color.Unspecified,
    tag: String
) {
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors
    val resolvedBg = if (backgroundColor == Color.Unspecified) crispColors.cardFill else backgroundColor

    CrispCard(
        modifier = modifier.testTag(tag),
        tintColor = resolvedBg
    ) {
        when (themeStyle) {
            com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> {
                // Carbon Vermilion Card: Telemetry style with vertical left accent strip and dominant monospace value
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(iconTint.copy(alpha = 0.90f))
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(iconTint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 26.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            com.example.data.auth.AppThemeStyle.ARGON -> {
                // Argon Modern Card: Large circular tinted icon badge on right, clean elevation
                Column(
                    modifier = Modifier
                        .padding(horizontal = 15.dp, vertical = 14.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 23.sp,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(iconTint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> {
                // Liquid Glass Card: Specular frosted icon badge on left alongside title
                Column(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconTint.copy(alpha = 0.16f))
                                .border(
                                    0.8.dp,
                                    iconTint.copy(alpha = 0.36f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 24.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> {
                // Sunset Graphite Card: Tinted pill header badge wrapping icon + title
                Column(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                        .fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = iconTint.copy(alpha = 0.13f),
                        border = BorderStroke(0.8.dp, iconTint.copy(alpha = 0.25f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = iconTint,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 24.sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Editorial top accent hairline
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(iconTint.copy(alpha = 0.85f))
                    )
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 24.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Panel KPI menyatu bergaya Buku Besar (Split Ledger) khusus untuk Editorial Emerald.
 * Menggabungkan dua metrik utama dalam satu kontainer bersekat vertikal tegas.
 */
@Composable
fun EditorialLedgerKpiPanel(
    leftTitle: String,
    leftValue: String,
    leftSubtitle: String,
    leftIcon: ImageVector,
    leftTint: Color,
    leftTag: String,
    onLeftClick: () -> Unit,
    rightTitle: String,
    rightValue: String,
    rightSubtitle: String,
    rightIcon: ImageVector,
    rightTint: Color,
    rightTag: String,
    onRightClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CrispListGroup(
        cornerRadius = 12.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(leftTint.copy(alpha = 0.85f), rightTint.copy(alpha = 0.85f))
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorialLedgerHalfCell(
                title = leftTitle,
                value = leftValue,
                subtitle = leftSubtitle,
                icon = leftIcon,
                iconTint = leftTint,
                onClick = onLeftClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag(leftTag)
            )
            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxHeight()
            )
            EditorialLedgerHalfCell(
                title = rightTitle,
                value = rightValue,
                subtitle = rightSubtitle,
                icon = rightIcon,
                iconTint = rightTint,
                onClick = onRightClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag(rightTag)
            )
        }
    }
}

@Composable
private fun EditorialLedgerHalfCell(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 24.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val (bgColor, textColor, dotColor, label) = when (status.uppercase()) {
        "ACTIVE", "LUNAS", "PAID" -> Quadruple(
            if (isDark) SuccessGreen.copy(alpha = 0.18f) else SuccessGreenLight,
            if (isDark) FintechEmerald80 else SuccessGreenDark,
            SuccessGreen,
            "Lunas / Aktif"
        )
        "ISOLATED", "ISOLIR" -> Quadruple(
            if (isDark) DangerRed.copy(alpha = 0.18f) else DangerRedLight,
            if (isDark) FintechRose80 else DangerRedDark,
            DangerRed,
            "Terisolir"
        )
        "UNPAID", "BELUM LUNAS" -> Quadruple(
            if (isDark) WarningAmber.copy(alpha = 0.18f) else WarningAmberLight,
            if (isDark) FintechAmber80 else WarningAmberDark,
            WarningAmber,
            "Belum Lunas"
        )
        "INACTIVE" -> Quadruple(
            if (isDark) Slate800 else Slate100,
            if (isDark) Slate300 else Slate700,
            Slate400,
            "Nonaktif"
        )
        else -> Quadruple(
            if (isDark) Slate800 else Slate100,
            if (isDark) Slate300 else Slate700,
            Slate400,
            status
        )
    }

    val themeStyle = LocalThemeStyle.current
    val pillShape = when (themeStyle) {
        com.example.data.auth.AppThemeStyle.LIQUID_GLASS,
        com.example.data.auth.AppThemeStyle.SUNSET_AMBER,
        com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> RoundedCornerShape(50)
        com.example.data.auth.AppThemeStyle.ARGON -> RoundedCornerShape(10.dp)
        com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(8.dp)
    }

    Surface(
        modifier = modifier,
        shape = pillShape,
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Dialog Bukti Pembayaran & Struk Modern & Elegan
 * Digunakan setelah pembayaran kasir berhasil maupun saat melihat/mencetak struk di riwayat.
 */
@Composable
fun ReceiptPreviewDialog(
    receiptData: EscPosHelper.ReceiptData,
    isNewlyPaid: Boolean = false,
    customerPhone: String? = null,
    onDismiss: () -> Unit,
    onPrintAgain: () -> Unit,
    onDone: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val receiptText = EscPosHelper.generatePlainTextReceipt(receiptData)
    var selectedTab by remember { mutableStateOf(0) } // 0: Struk Digital, 1: Format Thermal
    val coroutineScope = rememberCoroutineScope()
    var isPrintingLocally by remember { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }
    val dateFormatted = remember(receiptData.date) { sdf.format(Date(receiptData.date)) }

    // Avatar initials
    val initials = remember(receiptData.customerName) {
        receiptData.customerName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifEmpty { "P" }
    }

    // Helper text for WhatsApp
    fun buildWaReceiptText(): String {
        val waTemplate = com.example.util.WhatsAppTemplateManager.getConfig(context).paymentReceiptTemplate
        return com.example.util.WhatsAppTemplateManager.renderPaymentReceipt(
            template = waTemplate,
            businessName = receiptData.businessName,
            businessAddress = receiptData.businessAddress,
            businessPhone = receiptData.businessPhone,
            invoiceNo = receiptData.invoiceNo,
            paidAtMillis = receiptData.date,
            customerName = receiptData.customerName,
            customerCode = receiptData.customerCode,
            period = receiptData.period,
            packageName = receiptData.packageName,
            odpLocation = receiptData.odpLocation,
            monthlyFee = receiptData.monthlyFee,
            adminFee = receiptData.adminFee,
            discount = receiptData.discount,
            totalAmount = receiptData.totalAmount,
            paymentMethod = receiptData.paymentMethod,
            cashierName = receiptData.cashierName,
            footerMessage = receiptData.footerMessage
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CrispCard(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 440.dp)
                .wrapContentHeight()
                .padding(vertical = 12.dp)
                .testTag("receipt_preview_dialog"),
            cornerRadius = 20.dp,
            tintColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                // =========================================================================
                // 1. HEADER (Crisp Receipt Title)
                // =========================================================================
                val isDark = isAppDarkTheme()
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
                            shape = RoundedCornerShape(12.dp),
                            color = if (isNewlyPaid) {
                                SuccessGreen.copy(alpha = if (isDark) 0.20f else 0.12f)
                            } else {
                                if (isDark) BluePrimary.copy(alpha = 0.20f) else BluePrimaryLight
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isNewlyPaid) SuccessGreen.copy(alpha = 0.30f) else BluePrimary.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isNewlyPaid) Icons.Default.CheckCircle else Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = if (isNewlyPaid) SuccessGreen else (if (isDark) BluePrimary80 else BluePrimary),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isNewlyPaid) "Pembayaran Berhasil" else "Bukti Pembayaran",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SuccessGreen.copy(alpha = if (isDark) 0.22f else 0.14f)
                                ) {
                                    Text(
                                        text = "LUNAS",
                                        color = if (isDark) FintechEmerald80 else SuccessGreenDark,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Faktur #${receiptData.invoiceNo} • $dateFormatted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Tutup", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =========================================================================
                // 2. SEGMENTED TAB SWITCHER (Struk Digital vs Format Thermal 58mm)
                // =========================================================================
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = 0 },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedTab == 0) MaterialTheme.colorScheme.surface else Color.Transparent,
                            border = if (selectedTab == 0) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Receipt,
                                        contentDescription = null,
                                        tint = if (selectedTab == 0) (if (isDark) BluePrimary80 else BluePrimary) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Struk Digital",
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selectedTab == 0) (if (isDark) BluePrimary80 else BluePrimary) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = 1 },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedTab == 1) MaterialTheme.colorScheme.surface else Color.Transparent,
                            border = if (selectedTab == 1) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Print,
                                        contentDescription = null,
                                        tint = if (selectedTab == 1) (if (isDark) BluePrimary80 else BluePrimary) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Kertas Thermal",
                                        fontSize = 12.sp,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selectedTab == 1) (if (isDark) BluePrimary80 else BluePrimary) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // =========================================================================
                // 3. MAIN CONTENT: DIGITAL TICKET OR THERMAL PAPER VIEW
                // =========================================================================
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (targetState > initialState) {
                                (slideInHorizontally(
                                    initialOffsetX = { it / 4 },
                                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                                ) + fadeIn(animationSpec = tween(200))).togetherWith(
                                    slideOutHorizontally(
                                        targetOffsetX = { -it / 4 },
                                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                                    ) + fadeOut(animationSpec = tween(180))
                                )
                            } else {
                                (slideInHorizontally(
                                    initialOffsetX = { -it / 4 },
                                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                                ) + fadeIn(animationSpec = tween(200))).togetherWith(
                                    slideOutHorizontally(
                                        targetOffsetX = { it / 4 },
                                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                                    ) + fadeOut(animationSpec = tween(180))
                                )
                            }
                        },
                        label = "ReceiptTabAnim"
                    ) { currentTab ->
                        if (currentTab == 0) {
                            // --- CRISP DIGITAL TICKET RECEIPT ---
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                // Business Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = BluePrimary,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Wifi,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = receiptData.businessName,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                        if (receiptData.businessAddress.isNotBlank()) {
                                            Text(
                                                text = receiptData.businessAddress,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                        if (receiptData.businessPhone.isNotBlank()) {
                                            Text(
                                                text = "WA: ${receiptData.businessPhone}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Invoice Pill & Timestamp
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.clickable {
                                            clipboardManager.setText(AnnotatedString(receiptData.invoiceNo))
                                            Toast.makeText(context, "No. Invoice disalin", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = receiptData.invoiceNo,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Salin",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = dateFormatted,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                val dashColor = MaterialTheme.colorScheme.outlineVariant
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                ) {
                                    drawLine(
                                        color = dashColor,
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, 0f),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                                        strokeWidth = 2f
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Customer & Package Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(FintechBlue, FintechTeal))
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initials,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = receiptData.customerName,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Text(
                                                    text = receiptData.customerCode,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${receiptData.packageName} • ${receiptData.period}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (receiptData.odpLocation.isNotBlank()) {
                                            Text(
                                                text = "ODP: ${receiptData.odpLocation}",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Ledger Breakdown
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ReceiptRowItem(
                                        label = "Biaya Paket Bulanan",
                                        value = EscPosHelper.formatRupiah(receiptData.monthlyFee)
                                    )
                                    if (receiptData.adminFee > 0) {
                                        ReceiptRowItem(
                                            label = "Biaya Admin Kasir",
                                            value = EscPosHelper.formatRupiah(receiptData.adminFee)
                                        )
                                    }
                                    if (receiptData.discount > 0) {
                                        ReceiptRowItem(
                                            label = "Potongan / Diskon",
                                            value = "-${EscPosHelper.formatRupiah(receiptData.discount)}",
                                            valueColor = if (isDark) Color(0xFF6EE7B7) else SuccessGreenDark
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                val dashColor2 = MaterialTheme.colorScheme.outlineVariant
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                ) {
                                    drawLine(
                                        color = dashColor2,
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, 0f),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                                        strokeWidth = 2f
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Total Highlight
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "TOTAL BAYAR",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 1.sp
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isDark) SuccessGreen.copy(alpha = 0.22f) else SuccessGreenLight
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = if (isDark) Color(0xFF6EE7B7) else SuccessGreenDark,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = "LUNAS",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDark) Color(0xFF6EE7B7) else SuccessGreenDark
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = EscPosHelper.formatRupiah(receiptData.totalAmount),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isDark) BluePrimary80 else BluePrimary
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Method & Cashier Badges
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            val icon = when (receiptData.paymentMethod.uppercase()) {
                                                "TRANSFER" -> Icons.Default.AccountBalance
                                                "QRIS" -> Icons.Default.QrCodeScanner
                                                else -> Icons.Default.Payments
                                            }
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (isDark) BluePrimary80 else BluePrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = receiptData.paymentMethod,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }


                                }

                                if (receiptData.footerMessage.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = receiptData.footerMessage,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else {
                        // --- AUTHENTIC THERMAL PAPER 58MM PREVIEW ---
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFBFBFB))
                                .border(1.dp, Slate200, RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = receiptText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }
                }
            }

                Spacer(modifier = Modifier.height(18.dp))

                // =========================================================================
                // 4. ACTION BUTTONS: KIRIM WA, CETAK ULANG, BAGIKAN PDF, SELESAI
                // =========================================================================
                // Indikator Loading Cetak Struk (Anti Double-Click)
                AnimatedVisibility(visible = isPrintingLocally) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) BluePrimary.copy(alpha = 0.20f) else BluePrimaryLight,
                        border = BorderStroke(1.dp, BluePrimary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = if (isDark) BluePrimary80 else BluePrimary,
                                strokeWidth = 2.5.dp
                            )
                            Column {
                                Text(
                                    text = "Sedang Mencetak Struk ke Printer Thermal...",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) BluePrimary80 else BluePrimaryDark
                                )
                                Text(
                                    text = "Mohon tunggu sejenak, tombol terkunci untuk mencegah struk dobel.",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // =========================================================================
                // 4. ACTION BUTTONS: SIMPLE YET ELEGANT (3-TIER HIERARCHY)
                // =========================================================================
                // Baris 1: Aksi Utama Kasir (Kirim WA & Cetak Struk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tombol Kirim WhatsApp
                    Button(
                        onClick = {
                            val waText = buildWaReceiptText()
                            WhatsAppHelper.sendWhatsAppMessage(context, customerPhone, waText)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kirim WA", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }

                    // Tombol Cetak Struk (Anti Double-Click & Loading State)
                    Button(
                        onClick = {
                            if (!isPrintingLocally) {
                                isPrintingLocally = true
                                Toast.makeText(context, "Mengirim struk ke printer thermal...", Toast.LENGTH_SHORT).show()
                                onPrintAgain()
                                coroutineScope.launch {
                                    kotlinx.coroutines.delay(2500)
                                    isPrintingLocally = false
                                }
                            }
                        },
                        enabled = !isPrintingLocally,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BluePrimary,
                            disabledContainerColor = BluePrimary.copy(alpha = 0.5f)
                        )
                    ) {
                        if (isPrintingLocally) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mencetak...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        } else {
                            Icon(imageVector = Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cetak Struk", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Baris 2: Opsi Utilitas (PDF Faktur, Salin Teks, Bagikan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Faktur PDF
                    OutlinedButton(
                        onClick = {
                            PdfInvoiceGenerator.shareInvoicePdf(context, receiptData)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Faktur PDF", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    // Salin Teks
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(buildWaReceiptText()))
                            Toast.makeText(context, "✓ Teks struk berhasil disalin!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Salin Teks", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }

                    // Bagikan
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, buildWaReceiptText())
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Bukti Pembayaran"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bagikan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Baris 3: Tombol Selesai Utama (Penuh & Percaya Diri)
                Button(
                    onClick = {
                        onDone?.invoke() ?: onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant else Slate800,
                        contentColor = if (isDark) MaterialTheme.colorScheme.onSurface else Color.White
                    )
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNewlyPaid) "Selesai & Transaksi Baru" else "Tutup",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptRowItem(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
