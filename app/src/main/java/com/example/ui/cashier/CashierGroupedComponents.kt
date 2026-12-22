package com.example.ui.cashier

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.auth.AppThemeStyle
import com.example.printer.EscPosHelper
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.bouncyClick
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDark
import com.example.ui.theme.FintechAmber80
import com.example.ui.theme.FintechRose80
import com.example.ui.theme.LocalThemeStyle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Slate400
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberDark
import com.example.ui.theme.isAppDarkTheme
import com.example.util.MapsHelper
import com.example.util.WhatsAppHelper
import com.example.util.WhatsAppTemplateManager

@Composable
fun CustomerGroupedBillCard(
    groupedItem: CustomerGroupedBillItem,
    totalCustomerUnpaidCount: Int,
    currentDay: Int,
    businessName: String,
    context: Context,
    onPayOldestClick: (CustomerGroupedBillItem) -> Unit,
    onPayAllClick: (CustomerGroupedBillItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    val themeStyle = LocalThemeStyle.current
    val haptic = LocalHapticFeedback.current
    val customer = groupedItem.customer
    val isIsolated = customer.status.equals("ISOLATED", ignoreCase = true)
    val hasPastArrears = groupedItem.pastArrearsCount > 0
    val isLast = groupedItem.bills.size == 1 && groupedItem.oldestBill.isLastMonth
    val isToday = !hasPastArrears && customer.dueDay == currentDay
    val isOverdue = hasPastArrears || customer.dueDay < currentDay
    val billCount = groupedItem.bills.size

    val avatarColors = remember(customer.name) {
        val palettes = listOf(
            listOf(Color(0xFF0F766E), Color(0xFF115E59)),
            listOf(Color(0xFF334155), Color(0xFF1E293B)),
            listOf(Color(0xFF059669), Color(0xFF047857)),
            listOf(Color(0xFFD97706), Color(0xFFB45309)),
            listOf(Color(0xFF0284C7), Color(0xFF0369A1))
        )
        val idx = (customer.name.hashCode() and 0x7FFFFFFF) % palettes.size
        palettes[idx]
    }
    val avatarShape = when (themeStyle) {
        AppThemeStyle.ARGON,
        AppThemeStyle.CARBON_VERMILION -> CircleShape
        AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(13.dp)
        AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(12.dp)
        AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(11.dp)
    }
    val cardAccent = when {
        hasPastArrears || isIsolated -> DangerRed
        isToday -> WarningAmber
        else -> MaterialTheme.colorScheme.primary
    }

    ThemeAccentCard(
        accentColor = cardAccent,
        modifier = modifier
            .bouncyClick {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onPayOldestClick(groupedItem)
            }
            .testTag("grouped_bill_card_${customer.id}"),
        borderColor = if (hasPastArrears || isIsolated) DangerRed.copy(alpha = 0.45f) else null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 1. Header: Avatar + Nama + ID + Paket/Lokasi + Status Badges (Persis layout pernota)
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
                            .clip(avatarShape)
                            .background(Brush.linearGradient(avatarColors))
                            .then(
                                if (themeStyle == AppThemeStyle.LIQUID_GLASS) {
                                    Modifier.border(0.9.dp, Color.White.copy(alpha = 0.55f), avatarShape)
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = customer.name.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = customer.name,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = customer.customerCode,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    softWrap = false,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = Slate400,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = customer.packageName,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val locText = if (MapsHelper.isMapsUrl(customer.address)) {
                                val clean = MapsHelper.cleanAddressText(customer.address)
                                if (clean.isNotBlank()) clean else "Maps 📍"
                            } else {
                                customer.address
                            }
                            val loc = customer.odpLocation.ifEmpty { locText }
                            if (loc.isNotBlank()) {
                                Text(
                                    text = " • $loc",
                                    color = Slate400,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Status Badge (Top-Right sejajar horizontal seperti pernota)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isIsolated) {
                        ThemeStatusPill(
                            text = "ISOLIR",
                            color = DangerRed
                        )
                    }

                    val dueLabel = when {
                        billCount > 1 -> "$billCount Bulan"
                        isLast -> "Bulan Lalu"
                        hasPastArrears -> "Tunggakan"
                        isOverdue -> "Lewat Tgl ${customer.dueDay}"
                        isToday -> "Hari Ini!"
                        else -> "Tgl ${customer.dueDay}"
                    }
                    val dueColor = when {
                        hasPastArrears || isOverdue -> if (isDark) FintechRose80 else DangerRedDark
                        billCount > 1 -> MaterialTheme.colorScheme.primary
                        isToday -> if (isDark) FintechAmber80 else WarningAmberDark
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    ThemeStatusPill(
                        text = dueLabel,
                        color = dueColor
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)
            )

            // 2. Bottom Action Strip: Periode & Nominal Gabungan + Tombol WA + Maps + Bayar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (hasPastArrears) Icons.Default.WarningAmber else Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = if (hasPastArrears) (if (isDark) DangerRed else DangerRedDark) else Slate400,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        if (billCount == 1) {
                            Text(
                                text = when {
                                    isLast -> "Tagihan Lalu: "
                                    hasPastArrears -> "Tunggakan: "
                                    else -> "Tagihan: "
                                },
                                color = if (hasPastArrears) (if (isDark) DangerRed else DangerRedDark) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = groupedItem.periodSummary,
                            color = if (hasPastArrears) (if (isDark) DangerRed else DangerRedDark) else MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = EscPosHelper.formatRupiah(groupedItem.totalFee),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasPastArrears || isIsolated) DangerRed else MaterialTheme.colorScheme.primary,
                        fontSize = 17.sp,
                        maxLines = 1
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) Color(0xFF14532D).copy(alpha = 0.35f) else Color(0xFFDCFCE7),
                        border = BorderStroke(1.dp, if (isDark) Color(0xFF16A34A).copy(alpha = 0.4f) else Color(0xFFBBF7D0)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clickable {
                                val periodLabel = if (billCount > 1) {
                                    "gabungan *${groupedItem.periodSummary}*"
                                } else if (isLast) {
                                    "tunggakan bulan lalu (*${groupedItem.oldestBill.periodMonth}*)"
                                } else if (hasPastArrears) {
                                    "tunggakan lampau (*${groupedItem.oldestBill.periodMonth}*)"
                                } else {
                                    "periode *${groupedItem.oldestBill.periodMonth}*"
                                }
                                val waTemplate = WhatsAppTemplateManager.getConfig(context).dueReminderTemplate
                                val msg = WhatsAppTemplateManager.renderDueReminder(
                                    template = waTemplate,
                                    customerName = customer.name,
                                    customerCode = customer.customerCode,
                                    periodLabel = periodLabel,
                                    totalDueAmount = groupedItem.totalFee,
                                    packageName = customer.packageName,
                                    dueDay = customer.dueDay,
                                    businessName = businessName,
                                    isIsolated = isIsolated
                                )
                                WhatsAppHelper.sendWhatsAppMessage(context, customer.phone, msg)
                            }
                            .testTag("btn_grouped_wa_${customer.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = "Kirim WA",
                                tint = if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    if (MapsHelper.isMapsUrl(customer.address)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDark) Color(0xFF0369A1).copy(alpha = 0.35f) else Color(0xFFE0F2FE),
                            border = BorderStroke(1.dp, if (isDark) Color(0xFF38BDF8).copy(alpha = 0.4f) else Color(0xFFBAE6FD)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clickable {
                                    MapsHelper.openMaps(context, customer.address)
                                }
                                .testTag("btn_grouped_maps_${customer.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = "Buka Maps",
                                    tint = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onPayOldestClick(groupedItem) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasPastArrears || isIsolated) DangerRed else MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("btn_grouped_pay_${customer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Bayar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 3. Banner Bayar Sekaligus (hanya muncul jika punya > 1 bulan belum lunas)
            if (totalCustomerUnpaidCount > 1) {
                val multiTint = MaterialTheme.colorScheme.primary
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = { onPayAllClick(groupedItem) },
                    shape = RoundedCornerShape(12.dp),
                    color = multiTint.copy(alpha = if (isDark) 0.14f else 0.08f),
                    border = BorderStroke(0.8.dp, multiTint.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_pay_all_${customer.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = multiTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Total $totalCustomerUnpaidCount bln belum lunas",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Bayar Sekaligus",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = multiTint
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = multiTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
