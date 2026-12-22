package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.StaffEntity
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileBottomSheet(
    currentStaff: StaffEntity?,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onEditProfile: () -> Unit,
    onLogout: () -> Unit
) {
    val isDark = isAppDarkTheme()
    var confirmingLogout by remember { mutableStateOf(false) }

    val roleCode = when {
        isAdmin -> "ADMIN"
        currentStaff?.role.equals("TEKNISI", ignoreCase = true) -> "TEKNISI"
        else -> currentStaff?.role?.uppercase() ?: "KASIR"
    }
    val roleFullLabel = when (roleCode) {
        "ADMIN" -> "Administrator"
        "TEKNISI" -> "Staff Teknisi"
        "KASIR" -> "Staff Kasir"
        else -> roleCode
    }
    val roleAccent = when (roleCode) {
        "ADMIN" -> IosIndigo
        "TEKNISI" -> IosEmerald
        else -> IosBlue
    }
    val staffDisplayName = currentStaff?.name?.trim()?.ifBlank { null }
        ?: if (isAdmin) "Administrator" else "Petugas Kasir"
    val username = currentStaff?.username?.trim().orEmpty()
    val phone = currentStaff?.phone?.trim().orEmpty()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("modal_user_profile_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row (Matching SyncStatusBottomSheet)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(roleAccent, IosCyanDark))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = staffDisplayName.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = staffDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (username.isNotBlank()) "@$username" else roleFullLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = roleAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
                ) {
                    Text(
                        text = roleCode,
                        color = roleAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("badge_profile_sheet_role")
                    )
                }
            }

            // Soft Account Summary Card (Matching SyncStatusBottomSheet card style)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_profile_sheet_summary")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileSummaryRow(label = "Nama Petugas", value = staffDisplayName)
                    if (username.isNotBlank()) {
                        ProfileSummaryRow(label = "Username", value = "@$username")
                    }
                    ProfileSummaryRow(label = "Peran Akses", value = roleFullLabel, valueColor = roleAccent)
                    if (phone.isNotBlank()) {
                        ProfileSummaryRow(label = "Nomor HP", value = phone)
                    }
                }
            }

            // Actions or Inline Logout Confirmation
            AnimatedContent(
                targetState = confirmingLogout,
                label = "ProfileSheetLogoutAnim"
            ) { isConfirming ->
                if (isConfirming) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = IosRose.copy(alpha = if (isDark) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, IosRose.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Yakin ingin keluar akun?",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = if (isDark) Color(0xFFFDA4AF) else IosRose
                                )
                                Text(
                                    text = "Anda perlu memasukkan username dan PIN lagi saat masuk.",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { confirmingLogout = false },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Batal", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                Button(
                                    onClick = {
                                        confirmingLogout = false
                                        onDismiss()
                                        onLogout()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = IosRose,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_profile_confirm_logout_btn")
                                ) {
                                    Text("Ya, Keluar", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onDismiss()
                                onEditProfile()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dashboard_profile_edit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ManageAccounts,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Edit Profil & Ganti PIN",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        OutlinedButton(
                            onClick = { confirmingLogout = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = IosRose),
                            border = BorderStroke(1.dp, IosRose.copy(alpha = 0.40f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dashboard_profile_logout_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Logout,
                                contentDescription = null,
                                tint = IosRose,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Keluar / Ganti Akun",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun UserProfileDialog(
    currentStaff: StaffEntity?,
    onDismiss: () -> Unit,
    onLogout: () -> Unit
) {
    if (currentStaff == null) return

    val isAdmin = currentStaff.role.equals("ADMIN", ignoreCase = true)
    val isTechnician = currentStaff.role.equals("TEKNISI", ignoreCase = true)
    val roleColor = if (isAdmin) IosIndigo else SuccessGreen
    val roleLabel = when (currentStaff.role.uppercase()) {
        "ADMIN" -> "Administrator"
        "KASIR" -> "Staff Kasir"
        "TEKNISI" -> "Staff Teknisi"
        else -> currentStaff.role
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CrispCard(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .wrapContentHeight()
                .padding(vertical = 16.dp)
                .testTag("user_profile_dialog"),
            cornerRadius = 20.dp,
            tintColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profil Petugas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Profile Identity Row (clean single-layer glass tint, no nested border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(roleColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                            contentDescription = null,
                            tint = roleColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentStaff.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "@${currentStaff.username} • ${currentStaff.phone.ifEmpty { "-" }}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = roleColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = roleLabel,
                                color = roleColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Hak Akses",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isAdmin) {
                        PermissionItem(allowed = true, text = "POS Kasir, cetak struk & WhatsApp")
                        PermissionItem(allowed = true, text = "Kelola pelanggan, paket WiFi & staff")
                        PermissionItem(allowed = true, text = "Settlement, void transaksi & laporan keuangan")
                    } else if (isTechnician) {
                        PermissionItem(allowed = true, text = "Lihat data pelanggan, lokasi Maps & hubungi WhatsApp")
                        PermissionItem(allowed = false, text = "Dashboard, Kasir POS, Riwayat, Setoran & Pengaturan")
                        PermissionItem(allowed = false, text = "Tambah, edit, isolir & hapus pelanggan")
                    } else {
                        PermissionItem(allowed = true, text = "POS Kasir, cetak struk & WhatsApp")
                        PermissionItem(allowed = true, text = "Lihat pelanggan & pengaturan printer")
                        PermissionItem(allowed = false, text = "Void transaksi, paket, staff & laporan keuangan (Khusus Admin)")
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onLogout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("logout_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Icon(imageVector = Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun PermissionItem(allowed: Boolean, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (allowed) Icons.Default.CheckCircle else Icons.Default.Cancel,
            contentDescription = null,
            tint = if (allowed) SuccessGreen else DangerRed,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 11.sp,
            color = if (allowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 15.sp
        )
    }
}
