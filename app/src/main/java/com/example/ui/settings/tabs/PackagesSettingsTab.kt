package com.example.ui.settings.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.PackagePlanEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.components.bouncyClick
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.*

@Composable
fun PackagesSettingsTab(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState,
    isAdmin: Boolean = true
) {
    var packageToDelete by remember { mutableStateOf<PackagePlanEntity?>(null) }

    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)
    val minPrice = remember(uiState.packages) { uiState.packages.minOfOrNull { it.price } }
    val maxPrice = remember(uiState.packages) { uiState.packages.maxOfOrNull { it.price } }
    val minSpeed = remember(uiState.packages) { uiState.packages.minOfOrNull { it.speedMbps } }
    val maxSpeed = remember(uiState.packages) { uiState.packages.maxOfOrNull { it.speedMbps } }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomClearance
            )
        ) {
            // 1. Hero Header Card
            item {
                val heroCrisp = FintechCrispTheme.colors
                FintechHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("packages_hero_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Wifi,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PAKET LAYANAN",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "${uiState.packages.size} Paket Aktif",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    fontSize = 19.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val rangeText = if (minSpeed != null && maxSpeed != null && minPrice != null && maxPrice != null) {
                                    val spdRange = if (minSpeed == maxSpeed) "$minSpeed Mbps" else "$minSpeed–$maxSpeed Mbps"
                                    val prRange = if (minPrice == maxPrice) {
                                        EscPosHelper.formatRupiah(minPrice)
                                    } else {
                                        "${EscPosHelper.formatRupiah(minPrice)} – ${EscPosHelper.formatRupiah(maxPrice)}"
                                    }
                                    "$spdRange • $prRange"
                                } else {
                                    "Atur katalog bandwidth & tarif bulanan"
                                }
                                Text(
                                    text = rangeText,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.openAddPackageDialog()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = heroCrisp.heroPillBg,
                            border = BorderStroke(0.9.dp, heroCrisp.heroPillText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_package_tab")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = heroCrisp.heroPillText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Tambah",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = heroCrisp.heroPillText,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 2. Package List / Empty State
            if (uiState.packages.isEmpty()) {
                item {
                    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .padding(32.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(primaryColor.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Belum Ada Paket",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tambahkan paket langganan untuk mendaftarkan pelanggan.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.openAddPackageDialog()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_add_package_empty")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Paket", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(
                    items = uiState.packages,
                    key = { it.id }
                ) { plan ->
                    ModernPackageItemCard(
                        plan = plan,
                        isAdmin = isAdmin,
                        onEdit = { viewModel.openEditPackageDialog(plan) },
                        onDelete = { packageToDelete = plan }
                    )
                }
            }
        }
    }

    packageToDelete?.let { plan ->
        AlertDialog(
            onDismissRequest = { packageToDelete = null },
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(IosRose.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = IosRose, modifier = Modifier.size(22.dp))
                }
            },
            title = {
                Text(
                    text = "Hapus Paket?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Hapus paket \"${plan.name}\" (${plan.speedMbps} Mbps - ${EscPosHelper.formatRupiah(plan.price)})?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = packageToDelete
                        packageToDelete = null
                        if (target != null) {
                            viewModel.deletePackage(target)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IosRose),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { packageToDelete = null }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (uiState.isPackageDialogOpen) {
        PackageDialog(
            plan = uiState.editingPackage,
            onDismiss = { viewModel.closePackageDialog() },
            onSave = { name, speed, price, desc ->
                viewModel.savePackage(name, speed, price, desc)
            }
        )
    }
}

@Composable
fun ModernPackageItemCard(
    plan: PackagePlanEntity,
    isAdmin: Boolean = true,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (speedGradient, badgeColor, badgeBg) = when {
        plan.speedMbps >= 30 -> Triple(
            listOf(IosIndigo, Color(0xFF4338CA)),
            IosIndigo,
            IosIndigo.copy(alpha = 0.14f)
        )
        plan.speedMbps >= 15 -> Triple(
            listOf(IosBlue, IosBlueDark),
            IosBlue,
            IosBlue.copy(alpha = 0.14f)
        )
        else -> Triple(
            listOf(IosCyanDark, Color(0xFF0E7490)),
            IosCyanDark,
            IosCyan.copy(alpha = 0.15f)
        )
    }

    CrispCard(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("package_plan_card_${plan.id}")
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(speedGradient)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${plan.speedMbps}",
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                fontSize = 16.sp,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = "Mbps",
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 9.sp,
                                lineHeight = 9.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = plan.name,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.5.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = if (plan.speedMbps >= 30) "Cepat" else if (plan.speedMbps >= 15) "Standar" else "Hemat",
                                    color = badgeColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (plan.description.isNotBlank()) plan.description else "Unlimited • Bulanan",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val itemHaptic = LocalHapticFeedback.current
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .bouncyClick {
                                itemHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEdit()
                            }
                            .testTag("btn_edit_package_${plan.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Paket",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    if (isAdmin) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IosRose.copy(alpha = 0.14f),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .bouncyClick {
                                    itemHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDelete()
                                }
                                .testTag("btn_delete_package_${plan.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Hapus Paket",
                                    tint = IosRose,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tarif Bulanan",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.5.sp
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = EscPosHelper.formatRupiah(plan.price),
                        color = IosEmerald,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.5.sp
                    )
                    Text(
                        text = " /bln",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PackageDialog(
    plan: PackagePlanEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, speed: Int, price: Long, desc: String) -> Unit
) {
    var name by remember { mutableStateOf(plan?.name ?: "") }
    var speedStr by remember { mutableStateOf(plan?.speedMbps?.toString() ?: "10") }
    var priceStr by remember { mutableStateOf(plan?.price?.toString() ?: "150000") }
    var desc by remember { mutableStateOf(plan?.description ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedSpeed = speedStr.trim().toIntOrNull()
    val parsedPrice = priceStr.trim().toLongOrNull()
    val previewSpeed = parsedSpeed ?: 0
    val previewPrice = parsedPrice ?: 0L

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("modal_package_plan_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (plan != null) "Edit Paket" else "Tambah Paket",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "Bandwidth & tarif bulanan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Preview Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(IosBlue.copy(alpha = 0.10f))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name.ifBlank { "Nama Paket Baru" },
                        fontWeight = FontWeight.Bold,
                        color = IosBlue,
                        fontSize = 15.sp
                    )
                    Surface(shape = RoundedCornerShape(8.dp), color = IosBlue) {
                        Text(
                            text = "$previewSpeed Mbps",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${EscPosHelper.formatRupiah(previewPrice)} /bln",
                    color = IosEmerald,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    validationError = null
                },
                label = { Text("Nama Paket *") },
                placeholder = { Text("Contoh: Home 20M") },
                leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null, tint = IosBlue, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bandwidth (Mbps) *", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(10, 15, 20, 30, 50).forEach { spd ->
                        val isSelected = parsedSpeed == spd
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) IosBlue else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.bouncyClick {
                                speedStr = spd.toString()
                                validationError = null
                            }
                        ) {
                            Text(
                                text = "${spd}M",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = speedStr,
                onValueChange = {
                    speedStr = it.filter { ch -> ch.isDigit() }
                    validationError = null
                },
                suffix = { Text("Mbps", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = IosBlue) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tarif Bulanan *", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(100000L, 150000L, 200000L, 250000L).forEach { pr ->
                        val isSelected = parsedPrice == pr
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) IosEmerald else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.bouncyClick {
                                priceStr = pr.toString()
                                validationError = null
                            }
                        ) {
                            Text(
                                text = "${pr / 1000}k",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = priceStr,
                onValueChange = {
                    priceStr = it.filter { ch -> ch.isDigit() }
                    validationError = null
                },
                prefix = { Text("Rp ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text("Keterangan (Opsional)") },
                placeholder = { Text("Unlimited • 24 Jam") },
                leadingIcon = { Icon(Icons.Default.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            if (validationError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IosRose.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        color = IosRose,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val validSpeed = parsedSpeed ?: 0
                    val validPrice = parsedPrice ?: 0L
                    when {
                        trimmedName.isEmpty() -> {
                            validationError = "Nama paket wajib diisi."
                        }
                        validSpeed <= 0 -> {
                            validationError = "Bandwidth (Mbps) harus lebih dari 0."
                        }
                        validPrice <= 0L -> {
                            validationError = "Tarif bulanan harus lebih dari Rp 0."
                        }
                        else -> {
                            validationError = null
                            onSave(trimmedName, validSpeed, validPrice, desc.trim())
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_save_package"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (plan != null) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (plan != null) "Simpan Perubahan" else "Tambah Paket",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_cancel_package"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Batal", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}
