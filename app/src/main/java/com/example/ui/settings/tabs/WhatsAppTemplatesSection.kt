package com.example.ui.settings.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.CrispCard
import com.example.ui.settings.SettingsUiState
import com.example.ui.theme.IosEmerald
import com.example.ui.theme.IosEmeraldDark
import com.example.ui.theme.IosRose
import com.example.ui.theme.isAppDarkTheme
import com.example.util.WhatsAppTemplateManager
import com.example.util.WhatsAppTemplateVariable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun WhatsAppTemplatesSection(
    uiState: SettingsUiState,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = isAppDarkTheme()
    val coroutineScope = rememberCoroutineScope()
    val savedConfig by WhatsAppTemplateManager.observeConfig(context).collectAsState()

    // 0: Tagihan Jatuh Tempo, 1: Bukti Pembayaran Lunas
    var selectedTemplateType by remember { mutableIntStateOf(0) }
    var dueFieldValue by remember(savedConfig.dueReminderTemplate) {
        mutableStateOf(
            TextFieldValue(
                text = savedConfig.dueReminderTemplate,
                selection = TextRange(savedConfig.dueReminderTemplate.length)
            )
        )
    }
    var receiptFieldValue by remember(savedConfig.paymentReceiptTemplate) {
        mutableStateOf(
            TextFieldValue(
                text = savedConfig.paymentReceiptTemplate,
                selection = TextRange(savedConfig.paymentReceiptTemplate.length)
            )
        )
    }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val editorBringIntoView = remember { BringIntoViewRequester() }
    val actionsBringIntoView = remember { BringIntoViewRequester() }
    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    fun insertTokenAtCursor(current: TextFieldValue, token: String): TextFieldValue {
        val text = current.text
        val start = current.selection.start.coerceIn(0, text.length)
        val end = current.selection.end.coerceIn(0, text.length)
        val minIdx = minOf(start, end)
        val maxIdx = maxOf(start, end)
        val updated = buildString {
            append(text.substring(0, minIdx))
            append(token)
            append(text.substring(maxIdx))
        }
        val nextCursor = minIdx + token.length
        return TextFieldValue(
            text = updated,
            selection = TextRange(nextCursor)
        )
    }

    val isDueTab = selectedTemplateType == 0
    val activeFieldValue = if (isDueTab) dueFieldValue else receiptFieldValue
    val activeSavedText = if (isDueTab) savedConfig.dueReminderTemplate else savedConfig.paymentReceiptTemplate
    val activeDefaultText = if (isDueTab) {
        WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE
    } else {
        WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE
    }
    val hasUnsavedChanges = activeFieldValue.text.trimEnd() != activeSavedText.trimEnd()
    val isCustomActive = activeFieldValue.text.trim() != activeDefaultText.trim()

    val renderedPreview = remember(
        selectedTemplateType,
        activeFieldValue.text,
        uiState.businessName,
        uiState.businessAddress,
        uiState.businessPhone,
        uiState.footerMessage
    ) {
        if (isDueTab) {
            WhatsAppTemplateManager.renderDueReminderSample(
                template = activeFieldValue.text,
                businessName = uiState.businessName.ifBlank { "Netplus Billing" }
            )
        } else {
            WhatsAppTemplateManager.renderPaymentReceiptSample(
                template = activeFieldValue.text,
                businessName = uiState.businessName.ifBlank { "NETPLUS BILLING" },
                businessAddress = uiState.businessAddress,
                businessPhone = uiState.businessPhone,
                footerMessage = uiState.footerMessage
            )
        }
    }

    Column(
        modifier = Modifier
            .widthIn(max = 840.dp)
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Switcher antara Template Tagihan Jatuh Tempo & Bukti Pembayaran Lunas
        CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(IosEmerald.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF4ADE80) else IosEmeraldDark,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Template Pesan WhatsApp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sesuaikan pesan tagihan & bukti bayar",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCustomActive) IosEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (isCustomActive) "Kustom" else "Bawaan",
                            color = if (isCustomActive) IosEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TemplateTypeSegmentButton(
                        title = "Tagihan Jatuh Tempo",
                        icon = Icons.Default.NotificationsActive,
                        selected = selectedTemplateType == 0,
                        testTag = "segment_wa_due_template",
                        onClick = {
                            if (selectedTemplateType != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTemplateType = 0
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TemplateTypeSegmentButton(
                        title = "Bukti Pembayaran",
                        icon = Icons.Default.ReceiptLong,
                        selected = selectedTemplateType == 1,
                        testTag = "segment_wa_receipt_template",
                        onClick = {
                            if (selectedTemplateType != 1) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedTemplateType = 1
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        AnimatedContent(
            targetState = selectedTemplateType,
            label = "WaTemplateEditorTransition"
        ) { typeIndex ->
            val currentIsDue = typeIndex == 0
            val variables: List<WhatsAppTemplateVariable> = if (currentIsDue) {
                WhatsAppTemplateManager.DUE_TEMPLATE_VARIABLES
            } else {
                WhatsAppTemplateManager.RECEIPT_TEMPLATE_VARIABLES
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Editor Template + Chip Variabel
                CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (currentIsDue) {
                                "Format Pesan Tagihan Jatuh Tempo"
                            } else {
                                "Format Pesan Bukti Pembayaran Lunas"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (currentIsDue) {
                                "Digunakan saat kirim pengingat WA di Dashboard & daftar tagihan Kasir."
                            } else {
                                "Digunakan saat kirim struk/nota lunas WA dari Kasir & Riwayat transaksi."
                            },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = activeFieldValue,
                            onValueChange = { updated ->
                                if (currentIsDue) {
                                    dueFieldValue = updated
                                } else {
                                    receiptFieldValue = updated
                                }
                            },
                            label = { Text("Isi Template Pesan", fontSize = 12.sp) },
                            placeholder = { Text("Tulis isi pesan WhatsApp di sini...", fontSize = 12.sp) },
                            minLines = 6,
                            maxLines = 12,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(editorBringIntoView)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        coroutineScope.launch {
                                            delay(220)
                                            editorBringIntoView.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("input_wa_template_editor")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Sisipkan Variabel Otomatis (ketuk untuk masuk ke kursor):",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            variables.forEach { variable ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = primaryColor.copy(alpha = if (isDark) 0.16f else 0.09f),
                                    border = BorderStroke(0.8.dp, primaryColor.copy(alpha = 0.32f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (currentIsDue) {
                                                dueFieldValue = insertTokenAtCursor(dueFieldValue, variable.token)
                                            } else {
                                                receiptFieldValue = insertTokenAtCursor(receiptFieldValue, variable.token)
                                            }
                                        }
                                        .testTag("chip_wa_var_${variable.token.trim('{', '}')}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddCircleOutline,
                                            contentDescription = null,
                                            tint = primaryColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = variable.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = variable.token,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = primaryColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (currentIsDue) {
                                "Tip: Baris {status_isolir} otomatis disembunyikan bila pelanggan aktif (tidak terisolir)."
                            } else {
                                "Tip: Baris {alamat_usaha}, {wa_usaha}, {odp}, {admin}, dan {diskon} otomatis rapi bila kosong/nol."
                            },
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 14.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(actionsBringIntoView),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showResetConfirmDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, IosRose.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_reset_wa_template")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = IosRose,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Reset Bawaan",
                                    color = IosRose,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Button(
                                onClick = {
                                    val textToSave = activeFieldValue.text
                                    if (textToSave.isBlank()) {
                                        onShowFeedback("Isi template tidak boleh kosong")
                                        return@Button
                                    }
                                    if (currentIsDue) {
                                        WhatsAppTemplateManager.saveDueTemplate(context, textToSave)
                                        onShowFeedback("Template WA tagihan jatuh tempo disimpan")
                                    } else {
                                        WhatsAppTemplateManager.saveReceiptTemplate(context, textToSave)
                                        onShowFeedback("Template WA bukti pembayaran disimpan")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary else IosEmerald,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_save_wa_template")
                            ) {
                                Icon(
                                    imageVector = if (hasUnsavedChanges) Icons.Default.Save else Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasUnsavedChanges) "Simpan Template" else "Tersimpan",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Kartu Pratinjau Langsung ala Balon Chat WhatsApp
                CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = null,
                                    tint = if (isDark) Color(0xFF4ADE80) else IosEmeraldDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pratinjau Pesan WhatsApp",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = IosEmerald.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Contoh Data",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 4.dp,
                                topEnd = 16.dp,
                                bottomStart = 16.dp,
                                bottomEnd = 16.dp
                            ),
                            color = if (isDark) Color(0xFF122C22) else Color(0xFFE7FFDB),
                            border = BorderStroke(
                                1.dp,
                                if (isDark) Color(0xFF1F4B3A) else Color(0xFFC5EAB3)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_wa_template_preview")
                        ) {
                            Text(
                                text = renderedPreview.ifBlank { "(Pratinjau kosong)" },
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = if (isDark) Color(0xFFE5F6EC) else Color(0xFF14291E),
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Reset Template ke Bawaan?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = if (isDueTab) {
                        "Template pesan tagihan jatuh tempo akan dikembalikan ke format standar Netplus Billing."
                    } else {
                        "Template pesan bukti pembayaran lunas akan dikembalikan ke format standar Netplus Billing."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        if (isDueTab) {
                            val updated = WhatsAppTemplateManager.resetDueTemplate(context)
                            dueFieldValue = TextFieldValue(
                                text = updated.dueReminderTemplate,
                                selection = TextRange(updated.dueReminderTemplate.length)
                            )
                            onShowFeedback("Template tagihan direset ke bawaan")
                        } else {
                            val updated = WhatsAppTemplateManager.resetReceiptTemplate(context)
                            receiptFieldValue = TextFieldValue(
                                text = updated.paymentReceiptTemplate,
                                selection = TextRange(updated.paymentReceiptTemplate.length)
                            )
                            onShowFeedback("Template bukti bayar direset ke bawaan")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IosRose,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun TemplateTypeSegmentButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppDarkTheme()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            Color.Transparent
        },
        shadowElevation = if (selected) 1.dp else 0.dp,
        border = if (selected) {
            BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        } else {
            null
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    if (isDark) Color(0xFF4ADE80) else IosEmeraldDark
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
