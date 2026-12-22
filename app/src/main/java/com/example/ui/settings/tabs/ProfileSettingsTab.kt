package com.example.ui.settings.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.StaffEntity
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.*

@Composable
fun ProfileSettingsTab(
    staff: StaffEntity?,
    viewModel: SettingsViewModel,
    onProfileSaved: (StaffEntity) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    if (staff == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            CrispCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Data profil tidak tersedia",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Silakan masuk kembali untuk memuat ulang detail akun Anda.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    val isDark = isAppDarkTheme()
    val glassColors = LiquidGlassTheme.colors
    val isTargetAdmin = staff.role.equals("ADMIN", ignoreCase = true)
    val roleAccent = when (staff.role.uppercase()) {
        "ADMIN" -> IosIndigo
        "TEKNISI" -> IosEmerald
        else -> IosBlue
    }
    val roleLabel = when (staff.role.uppercase()) {
        "ADMIN" -> "Administrator"
        "KASIR" -> "Kasir Operasional"
        "TEKNISI" -> "Teknisi Lapangan"
        else -> staff.role
    }
    val isPinHashed = staff.pin.length > 8

    var name by remember(staff.id, staff.name) { mutableStateOf(staff.name) }
    var username by remember(staff.id, staff.username) { mutableStateOf(staff.username) }
    var phone by remember(staff.id, staff.phone) { mutableStateOf(staff.phone) }
    var pin by remember(staff.id, staff.pin) { mutableStateOf(if (!isPinHashed) staff.pin else "") }
    var confirmPin by remember(staff.id, staff.pin) { mutableStateOf(if (!isPinHashed) staff.pin else "") }
    var isPinExpanded by rememberSaveable(staff.id, isPinHashed) { mutableStateOf(!isPinHashed) }
    var isPinVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val hasUnsavedChanges = remember(
        name,
        username,
        phone,
        pin,
        confirmPin,
        staff.name,
        staff.username,
        staff.phone,
        staff.pin,
        isPinHashed
    ) {
        name.trim() != staff.name.trim() ||
            username.trim() != staff.username.trim() ||
            phone.trim() != staff.phone.trim() ||
            (isPinHashed && (pin.isNotBlank() || confirmPin.isNotBlank())) ||
            (!isPinHashed && pin != staff.pin)
    }

    val onSaveClick: () -> Unit = save@{
        val trimmedName = name.trim()
        val trimmedUsername = username.trim()
        if (trimmedName.isBlank()) {
            errorMessage = "Nama lengkap tidak boleh kosong!"
            return@save
        }
        if (trimmedUsername.isBlank()) {
            errorMessage = "Username login tidak boleh kosong!"
            return@save
        }
        val effectivePin = if (pin.isNotBlank() || confirmPin.isNotBlank()) {
            if (pin.length < 4) {
                errorMessage = "PIN minimal 4 digit angka!"
                return@save
            }
            if (pin != confirmPin) {
                errorMessage = "Konfirmasi PIN tidak cocok!"
                return@save
            }
            pin.trim()
        } else {
            staff.pin
        }

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        isSaving = true
        viewModel.updateStaffProfile(
            staff = staff,
            name = trimmedName,
            username = trimmedUsername,
            phone = phone.trim(),
            pin = effectivePin
        ) { updatedStaff ->
            isSaving = false
            onProfileSaved(updatedStaff)
            onShowFeedback("Profil ${updatedStaff.name} diperbarui")
            viewModel.setTab(-1)
        }
    }

    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(phoneExtra = 20.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_settings_tab")
    ) {
        val isWideScreen = maxWidth >= 760.dp

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileHeroCard(
                        displayName = name.trim().ifBlank { staff.name },
                        displayUsername = username.trim().ifBlank { staff.username },
                        displayPhone = phone.trim(),
                        roleLabel = roleLabel,
                        isActive = staff.isActive,
                        hasUnsavedChanges = hasUnsavedChanges
                    )
                    ProfilePermissionsCard(isTargetAdmin = isTargetAdmin)
                }

                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 8.dp, bottom = bottomClearance),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileErrorBanner(errorMessage = errorMessage)
                    ProfileAccountInfoCard(
                        name = name,
                        username = username,
                        phone = phone,
                        isTargetAdmin = isTargetAdmin,
                        roleAccent = roleAccent,
                        onNameChanged = {
                            name = it
                            errorMessage = null
                        },
                        onUsernameChanged = {
                            username = it.filter { char -> !char.isWhitespace() }
                            errorMessage = null
                        },
                        onPhoneChanged = {
                            phone = it
                            errorMessage = null
                        }
                    )
                    ProfilePinSecurityCard(
                        isDark = isDark,
                        isPinHashed = isPinHashed,
                        isPinExpanded = isPinExpanded,
                        pin = pin,
                        confirmPin = confirmPin,
                        isPinVisible = isPinVisible,
                        onToggleExpand = {
                            val next = !isPinExpanded
                            isPinExpanded = next
                            if (!next && isPinHashed) {
                                pin = ""
                                confirmPin = ""
                                errorMessage = null
                            }
                        },
                        onPinChanged = { input ->
                            val digitsOnly = input.filter { it.isDigit() }
                            if (digitsOnly.length <= 6) {
                                pin = digitsOnly
                                errorMessage = null
                            }
                        },
                        onConfirmPinChanged = { input ->
                            val digitsOnly = input.filter { it.isDigit() }
                            if (digitsOnly.length <= 6) {
                                confirmPin = digitsOnly
                                errorMessage = null
                            }
                        },
                        onTogglePinVisibility = { isPinVisible = !isPinVisible }
                    )
                    ProfileSaveButton(
                        isSaving = isSaving,
                        onClick = onSaveClick
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProfileHeroCard(
                    displayName = name.trim().ifBlank { staff.name },
                    displayUsername = username.trim().ifBlank { staff.username },
                    displayPhone = phone.trim(),
                    roleLabel = roleLabel,
                    isActive = staff.isActive,
                    hasUnsavedChanges = hasUnsavedChanges
                )

                ProfileErrorBanner(errorMessage = errorMessage)

                ProfileAccountInfoCard(
                    name = name,
                    username = username,
                    phone = phone,
                    isTargetAdmin = isTargetAdmin,
                    roleAccent = roleAccent,
                    onNameChanged = {
                        name = it
                        errorMessage = null
                    },
                    onUsernameChanged = {
                        username = it.filter { char -> !char.isWhitespace() }
                        errorMessage = null
                    },
                    onPhoneChanged = {
                        phone = it
                        errorMessage = null
                    }
                )

                ProfilePinSecurityCard(
                    isDark = isDark,
                    isPinHashed = isPinHashed,
                    isPinExpanded = isPinExpanded,
                    pin = pin,
                    confirmPin = confirmPin,
                    isPinVisible = isPinVisible,
                    onToggleExpand = {
                        val next = !isPinExpanded
                        isPinExpanded = next
                        if (!next && isPinHashed) {
                            pin = ""
                            confirmPin = ""
                            errorMessage = null
                        }
                    },
                    onPinChanged = { input ->
                        val digitsOnly = input.filter { it.isDigit() }
                        if (digitsOnly.length <= 6) {
                            pin = digitsOnly
                            errorMessage = null
                        }
                    },
                    onConfirmPinChanged = { input ->
                        val digitsOnly = input.filter { it.isDigit() }
                        if (digitsOnly.length <= 6) {
                            confirmPin = digitsOnly
                            errorMessage = null
                        }
                    },
                    onTogglePinVisibility = { isPinVisible = !isPinVisible }
                )

                ProfilePermissionsCard(isTargetAdmin = isTargetAdmin)

                ProfileSaveButton(
                    isSaving = isSaving,
                    onClick = onSaveClick
                )
            }
        }
    }
}

@Composable
private fun ProfileHeroCard(
    displayName: String,
    displayUsername: String,
    displayPhone: String,
    roleLabel: String,
    isActive: Boolean,
    hasUnsavedChanges: Boolean
) {
    FintechHeroCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_profile_hero")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.12f)
                            )
                        )
                    )
                    .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.ifBlank { "U" }.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PROFIL PETUGAS",
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = displayName.ifBlank { "Pengguna" },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("@")
                        append(displayUsername.ifBlank { "user" })
                        if (displayPhone.isNotBlank()) {
                            append(" • ")
                            append(displayPhone)
                        }
                    },
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.26f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = roleLabel,
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isActive) Color(0xFF4ADE80).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.16f),
                border = BorderStroke(
                    0.8.dp,
                    if (isActive) Color(0xFF4ADE80).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.26f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isActive) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.7f))
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isActive) "Aktif" else "Nonaktif",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (hasUnsavedChanges) {
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = IosAmber.copy(alpha = 0.28f),
                    border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.48f))
                ) {
                    Text(
                        text = "Belum disimpan",
                        color = Color(0xFFFEF3C7),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileErrorBanner(errorMessage: String?) {
    val glassColors = LiquidGlassTheme.colors
    AnimatedVisibility(
        visible = errorMessage != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = IosRose.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, IosRose.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = IosRose,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = errorMessage.orEmpty(),
                    color = glassColors.dangerText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ProfileAccountInfoCard(
    name: String,
    username: String,
    phone: String,
    isTargetAdmin: Boolean,
    roleAccent: Color,
    onNameChanged: (String) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onPhoneChanged: (String) -> Unit
) {
    val isDark = isAppDarkTheme()
    val focusManager = LocalFocusManager.current

    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(roleAccent.copy(alpha = if (isDark) 0.22f else 0.12f))
                        .border(0.8.dp, roleAccent.copy(alpha = 0.30f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ManageAccounts,
                        contentDescription = null,
                        tint = roleAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Informasi Akun",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Identitas & kontak petugas yang tampil di struk",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = onNameChanged,
                label = { Text(if (isTargetAdmin) "Nama Lengkap Admin" else "Nama Lengkap") },
                placeholder = { Text("Masukkan nama lengkap") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Badge,
                        contentDescription = null,
                        tint = roleAccent
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_edit_admin_name"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChanged,
                label = { Text("Username Login") },
                placeholder = { Text("admin") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AlternateEmail,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_edit_admin_username"),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = phone,
                onValueChange = onPhoneChanged,
                label = { Text("No. HP / WhatsApp") },
                placeholder = { Text("081234567890") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_edit_admin_phone"),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun ProfilePinSecurityCard(
    isDark: Boolean,
    isPinHashed: Boolean,
    isPinExpanded: Boolean,
    pin: String,
    confirmPin: String,
    isPinVisible: Boolean,
    onToggleExpand: () -> Unit,
    onPinChanged: (String) -> Unit,
    onConfirmPinChanged: (String) -> Unit,
    onTogglePinVisibility: () -> Unit
) {
    val glassColors = LiquidGlassTheme.colors
    val focusManager = LocalFocusManager.current

    CrispCard(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_profile_pin_security")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(IosAmber.copy(alpha = if (isDark) 0.22f else 0.14f))
                            .border(0.8.dp, IosAmber.copy(alpha = 0.34f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = glassColors.warningText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keamanan & PIN",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isPinHashed) "PIN login terenkripsi aktif" else "Atur PIN masuk 4–6 digit",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isPinHashed) {
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onToggleExpand,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_toggle_profile_pin_section")
                    ) {
                        Icon(
                            imageVector = if (isPinExpanded) Icons.Default.Close else Icons.Default.Key,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isPinExpanded) "Tutup" else "Ubah PIN",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isPinExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IosAmber.copy(alpha = if (isDark) 0.14f else 0.10f),
                        border = BorderStroke(0.8.dp, IosAmber.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = glassColors.warningText,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPinHashed) {
                                    "Masukkan 4–6 digit PIN baru lalu konfirmasi di bawah."
                                } else {
                                    "PIN 4–6 digit digunakan untuk masuk dan otorisasi menu."
                                },
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = pin,
                        onValueChange = onPinChanged,
                        label = { Text(if (isPinHashed) "PIN Baru" else "PIN Masuk (4-6 Digit)") },
                        placeholder = { Text("Masukkan 4-6 digit angka") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = glassColors.warningText
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = onTogglePinVisibility) {
                                Icon(
                                    imageVector = if (isPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPinVisible) "Sembunyikan PIN" else "Tampilkan PIN",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        visualTransformation = if (isPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_admin_pin"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = onConfirmPinChanged,
                        label = { Text("Konfirmasi PIN") },
                        placeholder = { Text("Ketik ulang PIN") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LockReset,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        visualTransformation = if (isPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_admin_confirm_pin"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilePermissionsCard(isTargetAdmin: Boolean) {
    val isDark = isAppDarkTheme()
    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(IosEmerald.copy(alpha = if (isDark) 0.20f else 0.12f))
                        .border(0.8.dp, IosEmerald.copy(alpha = 0.28f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFF6EE7B7) else IosEmeraldDark,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Hak Akses Akun",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (isTargetAdmin) {
                ProfilePermissionRow(allowed = true, text = "POS Kasir, cetak struk thermal & kirim WhatsApp")
                ProfilePermissionRow(allowed = true, text = "Kelola pelanggan, paket WiFi & akun staf")
                ProfilePermissionRow(allowed = true, text = "Setoran kas, void transaksi & laporan keuangan")
            } else {
                ProfilePermissionRow(allowed = true, text = "POS Kasir, cetak struk thermal & kirim WhatsApp")
                ProfilePermissionRow(allowed = true, text = "Lihat data pelanggan & pengaturan printer")
                ProfilePermissionRow(allowed = false, text = "Void transaksi, paket, staf & laporan (Khusus Admin)")
            }
        }
    }
}

@Composable
private fun ProfileSaveButton(
    isSaving: Boolean,
    onClick: () -> Unit
) {
    Button(
        enabled = !isSaving,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("btn_save_edit_admin_profile")
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Menyimpan...", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        } else {
            Icon(
                imageVector = Icons.Default.Save,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Simpan Perubahan Profil", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        }
    }
}

@Composable
private fun ProfilePermissionRow(allowed: Boolean, text: String) {
    val glassColors = LiquidGlassTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (allowed) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = null,
            tint = if (allowed) glassColors.successText else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            color = if (allowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 16.sp
        )
    }
}
