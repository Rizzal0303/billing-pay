package com.example.ui.settings.tabs

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.qris.QrisConfig
import com.example.printer.EscPosHelper
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechTransitions
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.*
import com.example.util.QrisEngine

@Composable
fun QrisSettingsTab(
    viewModel: SettingsViewModel,
    qrisConfig: QrisConfig,
    onShowFeedback: (String) -> Unit,
    uiState: SettingsUiState = SettingsUiState()
) {
    var activeSection by remember { mutableIntStateOf(0) } // 0: QRIS Merchant, 1: Template WA
    var isProcessingImage by remember { mutableStateOf(false) }
    var showManualPayloadDialog by remember { mutableStateOf(false) }
    var manualPayloadInput by remember { mutableStateOf("") }
    var previewTestAmount by remember { mutableStateOf(150000L) }
    var previewBitmap by remember(qrisConfig.rawPayload, previewTestAmount) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(qrisConfig.rawPayload, previewTestAmount) {
        try {
            val payloadToRender = QrisEngine.makeDynamicQris(
                staticPayload = qrisConfig.rawPayload,
                amount = previewTestAmount,
                invoiceNumber = "SIMULASI-001"
            )
            previewBitmap = QrisEngine.generateQrBitmap(payloadToRender, sizePx = 480)
        } catch (e: Exception) {
            previewBitmap = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingImage = true
            viewModel.processUploadedQrisImage(
                uri = uri,
                onSuccess = { merchantName ->
                    isProcessingImage = false
                    onShowFeedback("QRIS '$merchantName' berhasil disimpan")
                },
                onError = { errorMsg ->
                    isProcessingImage = false
                    onShowFeedback(errorMsg)
                }
            )
        }
    }

    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            val segmentWidth = (maxWidth - 4.dp) / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (activeSection == 0) 0.dp else segmentWidth + 4.dp,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "qrisWaSegmentOffset"
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .height(48.dp)
            ) {}

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isQris = activeSection == 0
                val isWa = activeSection == 1
                val qrisTint by animateColorAsState(
                    targetValue = if (isQris) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "qrisTabTint"
                )
                val waTint by animateColorAsState(
                    targetValue = if (isWa) IosEmeraldDark else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "waTabTint"
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (activeSection != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSection = 0
                            }
                        }
                        .testTag("tab_segment_qris_merchant"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = qrisTint,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "QRIS Merchant",
                        fontSize = 12.5.sp,
                        fontWeight = if (isQris) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isQris) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (activeSection != 1) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSection = 1
                            }
                        }
                        .testTag("tab_segment_wa_template"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        tint = waTint,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Template WA",
                        fontSize = 12.5.sp,
                        fontWeight = if (isWa) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isWa) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedContent(
            targetState = activeSection,
            transitionSpec = { FintechTransitions.tabTransform(forward = targetState > initialState) },
            label = "QrisWaSectionTransition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { section ->
            if (section == 1) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    WhatsAppTemplatesSection(
                        uiState = uiState,
                        onShowFeedback = onShowFeedback
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .padding(bottom = bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
        // Hero Card: Status & Info QRIS
        CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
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
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(primaryColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "QRIS Merchant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Konversi dinamis otomatis sesuai tagihan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (qrisConfig.isCustomUploaded) IosEmerald.copy(alpha = 0.14f) else primaryColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = if (qrisConfig.isCustomUploaded) "Kustom" else "Standar",
                            color = if (qrisConfig.isCustomUploaded) IosEmerald else primaryColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Nama Merchant", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = qrisConfig.merchantName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Wilayah", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = qrisConfig.merchantCity,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("NMID", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = qrisConfig.nmid,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Mata Uang", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "IDR (Rupiah)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Peringatan Kompatibilitas QRIS Merchant
        val isDanaDetected = remember(qrisConfig.rawPayload) {
            QrisEngine.isDanaMerchant(qrisConfig.rawPayload)
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isDanaDetected) IosRose.copy(alpha = 0.11f) else WarningAmber.copy(alpha = 0.12f),
            border = BorderStroke(
                1.dp,
                if (isDanaDetected) IosRose.copy(alpha = 0.45f) else WarningAmber.copy(alpha = 0.48f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("qris_dynamic_compatibility_warning")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Peringatan QRIS Merchant",
                    tint = if (isDanaDetected) IosRose else WarningAmberDark,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Peringatan Kompatibilitas QRIS",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDanaDetected) IosRose else WarningAmberDark
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sebagian penyedia QRIS merchant (seperti DANA Bisnis atau bank tertentu) menolak pembayaran dari QRIS statis yang diubah paksa menjadi QRIS dinamis. Gunakan QRIS merchant yang mendukung konversi dinamis seperti GoPay Merchant agar pembayaran tidak gagal.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                    if (isDanaDetected) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Terdeteksi QRIS DANA: transaksi berisiko ditolak oleh sistem DANA saat pembayaran.",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IosRose,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // Section: Aksi Upload / Input QRIS
        CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Ganti QRIS Merchant",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Pilih gambar QRIS dari galeri untuk membaca payload otomatis.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (isProcessingImage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = primaryColor)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Membaca barcode QRIS...", fontSize = 13.sp, color = primaryColor)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_upload_qris_image"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pilih Foto", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                manualPayloadInput = qrisConfig.rawPayload
                                showManualPayloadDialog = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Input String", fontSize = 13.sp)
                        }
                    }
                }

                if (qrisConfig.isCustomUploaded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetQrisToDefault {
                                onShowFeedback("QRIS dikembalikan ke template standar")
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = IosRose)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset ke Standar", color = IosRose, fontSize = 12.sp)
                    }
                }

            }
        }

        // Section: Pratinjau QRIS Dinamis
        CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            text = "Simulasi QRIS Dinamis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Uji pindai nominal otomatis",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(220.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Pratinjau QRIS Dinamis",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(30.dp), color = primaryColor)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NOMINAL SIMULASI",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = EscPosHelper.formatRupiah(previewTestAmount),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryColor
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(50000L, 100000L, 150000L, 200000L).forEach { amount ->
                        val isSelected = previewTestAmount == amount
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                previewTestAmount = amount
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSelected) primaryColor.copy(alpha = 0.13f) else Color.Transparent
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) primaryColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "${amount / 1000}rb",
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        }
                }
            }
        }
    }

    if (showManualPayloadDialog) {
        AlertDialog(
            onDismissRequest = { showManualPayloadDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Input String QRIS",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Tempel payload teks QRIS ('000201...'):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = manualPayloadInput,
                        onValueChange = { manualPayloadInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("0002010102112667...", fontSize = 11.sp) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveManualQrisPayload(
                            payload = manualPayloadInput,
                            onSuccess = { name ->
                                showManualPayloadDialog = false
                                onShowFeedback("String QRIS '$name' disimpan")
                            },
                            onError = { err ->
                                onShowFeedback(err)
                            }
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualPayloadDialog = false }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
