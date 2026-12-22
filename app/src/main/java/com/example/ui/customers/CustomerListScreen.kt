package com.example.ui.customers

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.util.DateFormatter
import com.example.util.MapsHelper
import com.example.util.PeriodUtils
import com.example.util.WhatsAppHelper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.TransactionEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.ActiveOdpFilterChip
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.AdaptiveThemeTopBar
import com.example.ui.components.AdminPinPromptDialog
import com.example.ui.components.ArgonOverlapHeaderBackdrop
import com.example.ui.components.CrispCard
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassFilterPill
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.LocalTopBarOnColoredHeader
import com.example.ui.components.OdpFilterBottomSheet
import com.example.ui.components.PullRefreshWrapper
import com.example.ui.components.StatusBadge
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.TopBarOdpFilterIconButton
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.components.UserProfileDialog
import com.example.ui.theme.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    viewModel: CustomerViewModel,
    isAdmin: Boolean = true,
    isTechnician: Boolean = false,
    currentStaff: StaffEntity? = null,
    onLogout: (() -> Unit)? = null,
    onVerifyAdminPin: (suspend (String) -> Boolean)? = null,
    onNavigateToCashier: ((Long) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    if (onBackClick != null && !isTechnician) {
        BackHandler { onBackClick() }
    }

    LaunchedEffect(isTechnician) {
        viewModel.setTechnicianMode(isTechnician)
    }

    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val glassNotifier = com.example.ui.components.LocalGlassNotifier.current
    var customerToDelete by remember { mutableStateOf<CustomerEntity?>(null) }
    var customerPendingAuthDelete by remember { mutableStateOf<CustomerEntity?>(null) }
    var detailCustomerId by remember { mutableStateOf<Long?>(null) }
    var showTechnicianProfileDialog by remember { mutableStateOf(false) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var isOdpFilterOpen by remember { mutableStateOf(false) }

    if (customerPendingAuthDelete != null) {
        AdminPinPromptDialog(
            actionTitle = "Otorisasi Hapus Pelanggan",
            actionDescription = "Masukkan PIN Administrator untuk menghapus pelanggan.",
            onDismiss = { customerPendingAuthDelete = null },
            onVerify = { pin -> onVerifyAdminPin?.invoke(pin) ?: false },
            onSuccess = {
                val target = customerPendingAuthDelete
                customerPendingAuthDelete = null
                if (target != null) {
                    customerToDelete = target
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val activeCount = uiState.customers.count { it.status.equals("ACTIVE", ignoreCase = true) }
            val isolatedCount = uiState.customers.count { it.status.equals("ISOLATED", ignoreCase = true) }
            AdaptiveThemeTopBar(
                hasOverlapHeaderBelow = true,
                navigationIcon = {
                    if (onBackClick != null && !isTechnician) {
                        GlassCircleIconButton(
                            onClick = onBackClick,
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .testTag("btn_customer_back")
                        )
                    }
                },
                title = {
                    val onColoredHeader = LocalTopBarOnColoredHeader.current
                    Column {
                        Text(
                            text = "Pelanggan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp
                        )
                        val isolirSuffix = if (isolatedCount > 0) " • $isolatedCount isolir" else ""
                        Text(
                            text = "${uiState.customers.size} terdaftar • $activeCount aktif$isolirSuffix",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isolatedCount > 0) {
                                if (onColoredHeader) Color(0xFFFCA5A5) else DangerRed
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    val onColoredHeader = LocalTopBarOnColoredHeader.current
                    val crispColors = FintechCrispTheme.colors
                    val themeStyle = LocalThemeStyle.current
                    val isDark = isAppDarkTheme()
                    val isGlassPill = crispColors.isGlassStyle && !onColoredHeader
                    val isCarbonPill = themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION && !onColoredHeader
                    val useCapsulePill = isGlassPill || isCarbonPill
                    TopBarOdpFilterIconButton(
                        hasActiveOdpFilter = uiState.selectedOdpKey != null,
                        onClick = { isOdpFilterOpen = true },
                        contentDescription = "Filter area atau ODP",
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("btn_open_odp_filter_customer")
                    )
                    TopBarSearchIconButton(
                        hasActiveQuery = uiState.searchQuery.isNotBlank(),
                        onClick = { isSearchOpen = true },
                        contentDescription = "Cari pelanggan",
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("btn_open_search_customer")
                    )
                    if (isTechnician) {
                        val staffFirstName = currentStaff?.name?.trim()?.split(" ")?.firstOrNull()?.ifBlank { null }
                            ?: "Teknisi"
                        val techTint = if (onColoredHeader) Color(0xFF6EE7B7) else SuccessGreen
                        Surface(
                            onClick = { showTechnicianProfileDialog = true },
                            shape = if (useCapsulePill) RoundedCornerShape(50) else RoundedCornerShape(10.dp),
                            color = when {
                                onColoredHeader -> Color.White.copy(alpha = 0.16f)
                                isGlassPill -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
                                isCarbonPill -> crispColors.cardFill
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = when {
                                onColoredHeader -> BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
                                isGlassPill -> BorderStroke(
                                    1.dp,
                                    Brush.verticalGradient(
                                        listOf(crispColors.specularBorderTop, crispColors.specularBorderBottom)
                                    )
                                )
                                isCarbonPill -> BorderStroke(1.dp, crispColors.borderColor)
                                else -> BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.45f))
                            },
                            shadowElevation = if (isCarbonPill && !isDark) 2.dp else 0.dp,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("technician_user_profile_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(techTint)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = techTint,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = staffFirstName,
                                    color = if (onColoredHeader) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Menu profil teknisi",
                                    tint = if (onColoredHeader) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = { viewModel.openAddDialog() },
                            shape = if (useCapsulePill) RoundedCornerShape(50) else RoundedCornerShape(10.dp),
                            color = if (onColoredHeader) Color.White else MaterialTheme.colorScheme.primary,
                            contentColor = if (onColoredHeader) MaterialTheme.colorScheme.primary else Color.White,
                            border = if (isGlassPill) {
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                            } else null,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("fab_add_customer")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tambah",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PullRefreshWrapper(
                isRefreshing = uiState.isRefreshing,
                onRefresh = {
                    viewModel.refreshFromMysql { success, msg ->
                        if (msg.isNotBlank()) {
                            if (glassNotifier != null) {
                                glassNotifier.showRefreshResult(success, msg)
                            } else {
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArgonOverlapHeaderBackdrop(
                        maxContentWidth = 1120.dp,
                        horizontalPadding = 16.dp,
                        topPadding = 8.dp,
                        backdropHeight = 44.dp
                    ) {
                        CrispCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActiveSearchQueryChip(
                                    query = uiState.searchQuery,
                                    isSearchOpen = isSearchOpen,
                                    onEditClick = { isSearchOpen = true },
                                    onClearClick = { viewModel.onSearchQueryChanged("") }
                                )

                                ActiveOdpFilterChip(
                                    selectedOdpKey = uiState.selectedOdpKey,
                                    odpOptions = uiState.odpOptions,
                                    summaryText = "${uiState.filteredCustomers.size} dari ${uiState.customers.size} pelanggan",
                                    onEditClick = { isOdpFilterOpen = true },
                                    onClearClick = { viewModel.setOdpFilter(null) }
                                )

                                // Filter Pills with Live Counts
                                val activeTotal = remember(uiState.customers) {
                                    uiState.customers.count { it.status.equals("ACTIVE", ignoreCase = true) }
                                }
                                val isolatedTotal = remember(uiState.customers) {
                                    uiState.customers.count { it.status.equals("ISOLATED", ignoreCase = true) }
                                }
                                val inactiveTotal = remember(uiState.customers) {
                                    uiState.customers.count { it.status.equals("INACTIVE", ignoreCase = true) }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "ALL" to "Semua (${uiState.customers.size})",
                                        "ACTIVE" to "Aktif ($activeTotal)",
                                        "ISOLATED" to "Isolir ($isolatedTotal)",
                                        "INACTIVE" to "Nonaktif ($inactiveTotal)"
                                    ).forEach { (key, label) ->
                                        GlassFilterPill(
                                            label = label,
                                            selected = uiState.selectedFilter == key,
                                            isAlert = key == "ISOLATED",
                                            hasAlertCount = key == "ISOLATED" && isolatedTotal > 0,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.onFilterSelected(key)
                                            },
                                            modifier = Modifier.testTag("customer_filter_pill_$key")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val showSkeleton = uiState.isLoading || (uiState.isRefreshing && uiState.filteredCustomers.isEmpty())
                    val bottomClearance = com.example.ui.components.adaptiveBottomClearance(
                        phoneExtra = 20.dp
                    )
                    if (showSkeleton) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            val columns = if (maxWidth >= 720.dp) 2 else 1
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = bottomClearance)
                            ) {
                                items(
                                    count = 3,
                                    key = { "customer_skeleton_$it" },
                                    contentType = { "skeleton" }
                                ) {
                                    GlassSkeletonCard(modifier = Modifier.animateItem())
                                }
                            }
                        }
                    } else if (uiState.filteredCustomers.isEmpty()) {
                        val hasCustomers = uiState.customers.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = bottomClearance),
                            contentAlignment = Alignment.Center
                        ) {
                            CrispCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (hasCustomers) Icons.Default.FilterAltOff else Icons.Default.SearchOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = if (hasCustomers) "Pelanggan Tidak Ditemukan" else "Belum Ada Pelanggan",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = when {
                                            hasCustomers -> "Tidak ada pelanggan yang sesuai dengan filter status, ODP/area, atau pencarian."
                                            isTechnician -> "Belum ada data pelanggan yang sesuai."
                                            else -> "Ketuk tombol Tambah untuk mendaftarkan pelanggan."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    if (hasCustomers) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        OutlinedButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.resetAllFilters()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_customer_empty_reset_filter")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reset Semua Filter", fontWeight = FontWeight.Bold)
                                        }
                                    } else if (!isTechnician) {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.openAddDialog()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_customer_empty_add")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PersonAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tambah Pelanggan", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 1120.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            val columns = if (maxWidth >= 720.dp) 2 else 1
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = bottomClearance)
                            ) {
                                items(
                                    items = uiState.filteredCustomers,
                                    key = { it.id },
                                    contentType = { "customer_card" }
                                ) { customer ->
                                    CustomerCardItem(
                                        modifier = Modifier.animateItem(),
                                        customer = customer,
                                        isTechnician = isTechnician,
                                        onOpenDetail = { detailCustomerId = customer.id },
                                        onPayClick = if (isTechnician) null else onNavigateToCashier?.let { nav -> { nav(customer.id) } },
                                        onChatWa = {
                                            val msg = "Halo Bpk/Ibu *${customer.name}* (ID: ${customer.customerCode}),\nKami dari layanan Netplus Billing. Ada yang bisa kami bantu terkait koneksi internet Anda?"
                                            WhatsAppHelper.sendWhatsAppMessage(context, customer.phone, msg)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

        FloatingKeyboardSearchOverlay(
            visible = isSearchOpen,
            query = uiState.searchQuery,
            onQueryChange = { viewModel.onSearchQueryChanged(it) },
            placeholder = "Cari nama, ID, WA, atau alamat...",
            inputTestTag = "customer_search_field",
            onDismiss = { isSearchOpen = false }
        )

        if (isOdpFilterOpen) {
            OdpFilterBottomSheet(
                odpOptions = uiState.odpOptions,
                selectedOdpKey = uiState.selectedOdpKey,
                itemUnitLabel = "pelanggan",
                onSelectOdp = { key ->
                    viewModel.setOdpFilter(key)
                    isOdpFilterOpen = false
                },
                onDismiss = { isOdpFilterOpen = false }
            )
        }
    }
    }

    if (showTechnicianProfileDialog && isTechnician) {
        UserProfileDialog(
            currentStaff = currentStaff,
            onDismiss = { showTechnicianProfileDialog = false },
            onLogout = {
                showTechnicianProfileDialog = false
                onLogout?.invoke()
            }
        )
    }

    val detailCustomer = remember(detailCustomerId, uiState.customers) {
        detailCustomerId?.let { id -> uiState.customers.firstOrNull { it.id == id } }
    }
    if (detailCustomer != null) {
        CustomerDetailBottomSheet(
            customer = detailCustomer,
            billingSummary = uiState.customerBillingSummaries[detailCustomer.id],
            isAdmin = isAdmin,
            isTechnician = isTechnician,
            onDismiss = { detailCustomerId = null },
            onOpenMaps = {
                MapsHelper.openMaps(context, detailCustomer.address)
            },
            onEditClick = {
                detailCustomerId = null
                if (!isTechnician) viewModel.openEditDialog(detailCustomer)
            },
            onToggleStatus = {
                if (!isTechnician) viewModel.toggleCustomerStatus(detailCustomer)
            },
            onDeleteClick = {
                detailCustomerId = null
                if (!isTechnician) {
                    if (isAdmin) {
                        customerToDelete = detailCustomer
                    } else {
                        customerPendingAuthDelete = detailCustomer
                    }
                }
            }
        )
    }

    // Add / Edit Dialog
    if (!isTechnician && uiState.isFormOpen) {
        AddEditCustomerDialog(
            customer = uiState.editingCustomer,
            existingCustomers = uiState.customers,
            availablePackages = uiState.availablePackages,
            externalError = uiState.formError,
            onClearExternalError = { viewModel.clearFormError() },
            onDismiss = { viewModel.closeDialog() },
            onSave = { code, name, phone, address, odp, packageId, dueDay, ip, status, onDone ->
                viewModel.saveCustomer(
                    code = code,
                    name = name,
                    phone = phone,
                    address = address,
                    odp = odp,
                    packageId = packageId,
                    dueDay = dueDay,
                    ipOrPppoe = ip,
                    status = status,
                    onResult = onDone
                )
            }
        )
    }

    // Delete Confirmation Dialog
    if (!isTechnician) {
        customerToDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { customerToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DangerRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = DangerRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Hapus Pelanggan?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus data pelanggan ${customer.name} (${customer.customerCode})? Data tidak dapat dikembalikan.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomer(customer)
                        customerToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { customerToDelete = null }) {
                    Text("Batal", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
        }
    }
}

@Composable
fun CustomerCardItem(
    modifier: Modifier = Modifier,
    customer: CustomerEntity,
    isTechnician: Boolean = false,
    onOpenDetail: () -> Unit,
    onPayClick: (() -> Unit)? = null,
    onChatWa: () -> Unit
) {
    val context = LocalContext.current
    val isDark = isAppDarkTheme()
    val avatarGradient = remember(customer.name) {
        val colorPairs = listOf(
            listOf(Color(0xFF0F766E), Color(0xFF115E59)),
            listOf(Color(0xFF334155), Color(0xFF1E293B)),
            listOf(Color(0xFF059669), Color(0xFF047857)),
            listOf(Color(0xFFD97706), Color(0xFFB45309)),
            listOf(Color(0xFF0284C7), Color(0xFF0369A1))
        )
        val idx = (customer.name.hashCode() and 0x7FFFFFFF) % colorPairs.size
        colorPairs[idx]
    }

    val isMaps = remember(customer.address) { MapsHelper.isMapsUrl(customer.address) }
    val cleanAddress = remember(customer.address) { MapsHelper.cleanAddressText(customer.address) }
    val hasAddress = customer.address.isNotBlank()
    val themeStyle = LocalThemeStyle.current
    val cardAccent = when (customer.status.uppercase()) {
        "ISOLATED" -> DangerRed
        "INACTIVE" -> Slate400
        else -> MaterialTheme.colorScheme.primary
    }
    val avatarShape = when (themeStyle) {
        com.example.data.auth.AppThemeStyle.ARGON,
        com.example.data.auth.AppThemeStyle.CARBON_VERMILION -> CircleShape
        com.example.data.auth.AppThemeStyle.SUNSET_AMBER -> RoundedCornerShape(13.dp)
        com.example.data.auth.AppThemeStyle.LIQUID_GLASS -> RoundedCornerShape(12.dp)
        com.example.data.auth.AppThemeStyle.EDITORIAL_EMERALD -> RoundedCornerShape(11.dp)
    }

    ThemeAccentCard(
        accentColor = cardAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("customer_card_${customer.id}"),
        onClick = onOpenDetail
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // 1. Header Row: Avatar + Nama + ID & Kontak + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(avatarShape)
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(avatarGradient))
                            .then(
                                if (themeStyle == com.example.data.auth.AppThemeStyle.LIQUID_GLASS) {
                                    Modifier.border(0.9.dp, Color.White.copy(alpha = 0.55f), avatarShape)
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = customer.name.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = customer.name,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = customer.customerCode,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (customer.phone.isNotBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = customer.phone,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                StatusBadge(status = customer.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Concise Plan, Due Date & Monthly Fee Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.11f)
                        ) {
                            Text(
                                text = customer.packageName,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Jatuh Tempo Tgl ${customer.dueDay}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    val subLocation = listOfNotNull(
                        customer.odpLocation.takeIf { it.isNotBlank() }?.let { "ODP $it" },
                        cleanAddress.takeIf { it.isNotBlank() } ?: if (isMaps) "Maps Tersimpan" else null
                    ).joinToString(" • ")
                    if (subLocation.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = subLocation,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = EscPosHelper.formatRupiah(customer.monthlyFee),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp
                    )
                    Text(
                        text = "/ bulan",
                        color = Slate400,
                        fontSize = 10.sp
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 0.8.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // 3. Clean Quick Actions + Detail Trigger
            val cardHaptic = LocalHapticFeedback.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChatWa()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("btn_customer_wa_${customer.id}"),
                        shape = RoundedCornerShape(10.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isDark) Color(0xFF14532D).copy(alpha = 0.35f) else WhatsAppGreenLight
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = "Chat WhatsApp",
                            tint = if (isDark) Color(0xFF4ADE80) else WhatsAppGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (hasAddress) {
                        FilledTonalIconButton(
                            onClick = {
                                cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                MapsHelper.openMaps(context, customer.address)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("btn_customer_maps_${customer.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isDark) Color(0xFF0369A1).copy(alpha = 0.35f) else Color(0xFFE0F2FE)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Buka Google Maps",
                                tint = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (onPayClick != null) {
                        FilledTonalButton(
                            onClick = {
                                cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPayClick()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 42.dp)
                                .testTag("btn_customer_cashier_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PointOfSale,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Bayar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Surface(
                    onClick = {
                        cardHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenDetail()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 42.dp)
                        .testTag("btn_customer_detail_${customer.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (isTechnician) "Detail" else "Kelola",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Buka detail pelanggan",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailBottomSheet(
    customer: CustomerEntity,
    billingSummary: CustomerBillingSummary?,
    isAdmin: Boolean,
    isTechnician: Boolean,
    onDismiss: () -> Unit,
    onOpenMaps: () -> Unit,
    onEditClick: () -> Unit,
    onToggleStatus: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isDark = isAppDarkTheme()
    val isMaps = remember(customer.address) { MapsHelper.isMapsUrl(customer.address) }
    val cleanAddress = remember(customer.address) { MapsHelper.cleanAddressText(customer.address) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentPeriod = billingSummary?.currentPeriod ?: remember { PeriodUtils.getCurrentPeriod() }
    val recentTransactions: List<TransactionEntity> = billingSummary?.recentTransactions.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("modal_customer_detail_${customer.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = customer.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${customer.customerCode} • ${customer.phone.ifBlank { "Tanpa No. WA" }}",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = customer.status)
            }

            // Info teknis & langganan
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Paket Layanan", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(customer.packageName, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Iuran Bulanan", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${EscPosHelper.formatRupiah(customer.monthlyFee)} (Tgl ${customer.dueDay})",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (customer.odpLocation.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Lokasi ODP", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(customer.odpLocation, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (customer.ipOrPppoe.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("IP / PPPoE", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(customer.ipOrPppoe, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            // Status Tagihan Bulan Ini & Total Tunggakan
            val isBillable = billingSummary?.isBillable
                ?: (customer.status.equals("ACTIVE", ignoreCase = true) || customer.status.equals("ISOLATED", ignoreCase = true))
            val totalUnpaidMonths = billingSummary?.totalUnpaidMonths ?: 0
            val unpaidPastCount = billingSummary?.unpaidPastCount ?: 0
            val isCurrentMonthPaid = billingSummary?.isCurrentMonthPaid ?: false
            val isCurrentMonthOverdue = billingSummary?.isCurrentMonthOverdue ?: false
            val totalArrearsAmount = billingSummary?.totalArrearsAmount ?: 0L

            val statusAccent = when {
                !isBillable -> Slate500
                totalUnpaidMonths == 0 -> SuccessGreen
                unpaidPastCount > 0 || isCurrentMonthOverdue -> DangerRed
                else -> WarningAmber
            }
            val statusLabel = when {
                !isBillable -> "Nonaktif"
                totalUnpaidMonths == 0 -> "Lunas"
                unpaidPastCount > 0 && isCurrentMonthPaid -> "Tunggakan Lama"
                isCurrentMonthOverdue || unpaidPastCount > 0 -> "Menunggak"
                else -> "Belum Bayar"
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = statusAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, statusAccent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_customer_billing_status_${customer.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    !isBillable -> Icons.Default.PauseCircleOutline
                                    totalUnpaidMonths == 0 -> Icons.Default.Verified
                                    else -> Icons.Default.WarningAmber
                                },
                                contentDescription = null,
                                tint = statusAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tagihan $currentPeriod",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusAccent.copy(alpha = if (isDark) 0.25f else 0.16f)
                        ) {
                            Text(
                                text = statusLabel,
                                color = statusAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (!isBillable) {
                        Text(
                            text = "Pelanggan berstatus nonaktif, tidak ada penagihan bulan ini.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (totalUnpaidMonths == 0) {
                        Text(
                            text = "Pembayaran bulan berjalan sudah lunas dan tidak ada tunggakan.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (totalUnpaidMonths > 1) {
                                    "Total Tunggakan ($totalUnpaidMonths bln)"
                                } else {
                                    "Total Tagihan Belum Lunas"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = EscPosHelper.formatRupiah(totalArrearsAmount),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusAccent
                            )
                        }
                        val detailNote = when {
                            unpaidPastCount > 0 && !isCurrentMonthPaid ->
                                "Termasuk $unpaidPastCount bulan tunggakan sebelumnya + tagihan bulan ini."
                            unpaidPastCount > 0 && isCurrentMonthPaid ->
                                "Bulan ini sudah lunas, masih ada $unpaidPastCount bulan tunggakan lama."
                            isCurrentMonthOverdue ->
                                "Melewati tanggal jatuh tempo (tgl ${customer.dueDay})."
                            else ->
                                "Jatuh tempo setiap tanggal ${customer.dueDay}."
                        }
                        Text(
                            text = detailNote,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Riwayat Singkat 2-3 Pembayaran Terakhir
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section_customer_recent_history_${customer.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Riwayat Pembayaran Terakhir",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (recentTransactions.isNotEmpty()) {
                        Text(
                            text = "${recentTransactions.size} terbaru",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (recentTransactions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Belum ada riwayat pembayaran tercatat.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    recentTransactions.forEach { trx ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customer_history_item_${trx.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = trx.periodMonth,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DateFormatter.formatShortDateTime(trx.paidAt)} • ${trx.paymentMethod}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = EscPosHelper.formatRupiah(trx.totalAmount),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Lunas",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (customer.address.isNotBlank()) {
                Surface(
                    onClick = onOpenMaps,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isMaps) {
                        if (isDark) Color(0xFF0369A1).copy(alpha = 0.22f) else Color(0xFFF0F9FF)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isMaps) Color(0xFF0284C7).copy(alpha = 0.38f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Lokasi Pelanggan",
                            tint = if (isMaps) (if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (cleanAddress.isNotBlank()) cleanAddress else "Titik Lokasi Google Maps Tersimpan",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buka Maps",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isMaps) (if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)) else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Kelola Pelanggan (Edit / Isolir / Hapus)
            if (!isTechnician) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEditClick,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_customer_edit_${customer.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    FilledTonalButton(
                        onClick = onToggleStatus,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (customer.status == "ACTIVE") {
                                if (isDark) DangerRedDark.copy(alpha = 0.25f) else DangerRedLight
                            } else {
                                if (isDark) SuccessGreenDark.copy(alpha = 0.25f) else SuccessGreenLight
                            },
                            contentColor = if (customer.status == "ACTIVE") DangerRed else SuccessGreen
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_customer_toggle_status_${customer.id}")
                    ) {
                        Icon(
                            imageVector = if (customer.status == "ACTIVE") Icons.Default.Block else Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (customer.status == "ACTIVE") "Isolir" else "Aktifkan",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isAdmin) {
                        FilledTonalIconButton(
                            onClick = onDeleteClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isDark) DangerRedDark.copy(alpha = 0.25f) else DangerRedLight
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_customer_delete_${customer.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus Pelanggan",
                                tint = DangerRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerDialog(
    customer: CustomerEntity?,
    existingCustomers: List<CustomerEntity> = emptyList(),
    availablePackages: List<com.example.data.local.entity.PackagePlanEntity>,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        code: String,
        name: String,
        phone: String,
        address: String,
        odp: String,
        packageId: Long,
        dueDay: Int,
        ip: String,
        status: String,
        onDone: (Boolean, String?) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    var code by remember { mutableStateOf(customer?.customerCode ?: "") }
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var phone by remember { mutableStateOf(customer?.phone ?: "") }
    var address by remember { mutableStateOf(customer?.address ?: "") }
    var odp by remember { mutableStateOf(customer?.odpLocation ?: "") }
    var ip by remember { mutableStateOf(customer?.ipOrPppoe ?: "") }
    var dueDayStr by remember { mutableStateOf(customer?.dueDay?.toString() ?: "10") }
    var status by remember { mutableStateOf(customer?.status ?: "ACTIVE") }

    val defaultPackageId = customer?.packageId ?: availablePackages.firstOrNull()?.id ?: 1L
    var selectedPackageId by remember { mutableLongStateOf(defaultPackageId) }
    var packageDropdownExpanded by remember { mutableStateOf(false) }

    val selectedPlan = availablePackages.firstOrNull { it.id == selectedPackageId }

    val duplicateNameCustomer = remember(name, existingCustomers, customer?.id) {
        val normalizedInput = name.trim().replace(Regex("\\s+"), " ")
        if (normalizedInput.isBlank()) {
            null
        } else {
            existingCustomers.firstOrNull { existing ->
                existing.id != (customer?.id ?: 0L) &&
                    existing.name.trim().replace(Regex("\\s+"), " ")
                        .equals(normalizedInput, ignoreCase = true)
            }
        }
    }
    val nameErrorText = when {
        duplicateNameCustomer != null ->
            "Nama \"${duplicateNameCustomer.name}\" sudah terdaftar (${duplicateNameCustomer.customerCode})"
        !externalError.isNullOrBlank() -> externalError
        else -> null
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(externalError) {
        if (!externalError.isNullOrBlank()) {
            isSaving = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("modal_add_edit_customer_sheet")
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
                        text = if (customer != null) "Edit Pelanggan" else "Pelanggan Baru",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (customer != null) {
                        Text(
                            text = "${customer.customerCode} • ${customer.status}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name.ifBlank { "Nama Pelanggan" },
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = code.ifBlank { "AUTO-ID" },
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${selectedPlan?.name ?: "Pilih Paket"} (${selectedPlan?.speedMbps ?: 0} Mbps) • ${EscPosHelper.formatRupiah(selectedPlan?.price ?: 0L)}/bln",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section 1: Data Identitas & Kontak
            Text(
                text = "Identitas & Kontak Pelanggan",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (externalError != null) onClearExternalError()
                },
                label = { Text("Nama Lengkap Pelanggan *") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = if (nameErrorText != null) DangerRed else BluePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                placeholder = { Text("Contoh: Bpk. Bambang Sutrisno") },
                isError = nameErrorText != null,
                supportingText = if (nameErrorText != null) {
                    {
                        Text(
                            text = nameErrorText,
                            color = DangerRed,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_customer_name"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kode Pelanggan") },
                    placeholder = { Text("Auto: NET-xxxxxx") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. WhatsApp *") },
                    placeholder = { Text("0812xxxx") },
                    leadingIcon = { Icon(Icons.Default.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Alamat / Link Google Maps *") },
                placeholder = { Text("Alamat rumah atau link https://maps.app.goo.gl/...") },
                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = Slate500, modifier = Modifier.size(20.dp)) },
                supportingText = {
                    if (MapsHelper.isMapsUrl(address)) {
                        Text("Tautan Google Maps terdeteksi", color = BluePrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Bisa diisi alamat teks atau tautan pin Google Maps", fontSize = 11.sp)
                    }
                },
                trailingIcon = {
                    if (address.isNotBlank()) {
                        IconButton(onClick = { MapsHelper.openMaps(context, address) }) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Uji Titik Lokasi",
                                tint = if (MapsHelper.isMapsUrl(address)) BluePrimary else Slate500
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Section 2: Pilihan Paket Internet
            Text(
                text = "Pilih Paket Internet Langganan",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            ExposedDropdownMenuBox(
                expanded = packageDropdownExpanded,
                onExpandedChange = { packageDropdownExpanded = !packageDropdownExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = selectedPlan?.let { "${it.name} (${it.speedMbps} Mbps) • ${EscPosHelper.formatRupiah(it.price)}/bln" } ?: "Pilih Paket Internet",
                    onValueChange = {},
                    readOnly = true,
                    leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null, tint = BluePrimary, modifier = Modifier.size(20.dp)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = packageDropdownExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    )
                )

                ExposedDropdownMenu(
                    expanded = packageDropdownExpanded,
                    onDismissRequest = { packageDropdownExpanded = false }
                ) {
                    availablePackages.forEach { plan ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "${plan.name} (${plan.speedMbps} Mbps)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "${EscPosHelper.formatRupiah(plan.price)}/bulan",
                                        fontSize = 11.sp,
                                        color = BluePrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            },
                            onClick = {
                                selectedPackageId = plan.id
                                packageDropdownExpanded = false
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Section 3: Data Teknis & Jatuh Tempo
            Text(
                text = "Pengaturan Teknis & Jatuh Tempo",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dueDayStr,
                    onValueChange = { dueDayStr = it },
                    label = { Text("Jatuh Tempo (Tgl)") },
                    placeholder = { Text("1-28") },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = odp,
                    onValueChange = { odp = it },
                    label = { Text("Box ODP / Port") },
                    placeholder = { Text("ODP-01 Port 3") },
                    leadingIcon = { Icon(Icons.Default.Router, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("Akun PPPoE / IP Static (Opsional)") },
                placeholder = { Text("user_bambang@net / 192.168.10.25") },
                leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null, tint = Slate500, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Status Pelanggan (Chips Style seperti Metode Bayar Kasir)
            Text(
                text = "Status Pelanggan",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple("ACTIVE", "AKTIF", SuccessGreen),
                    Triple("ISOLATED", "ISOLIR", WarningAmber),
                    Triple("INACTIVE", "NONAKTIF", DangerRed)
                ).forEach { (statKey, statLabel, statColor) ->
                    val isSelected = status == statKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) statColor else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { status = statKey }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statLabel,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TAGIHAN BULANAN",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Setiap tanggal ${dueDayStr.ifBlank { "10" }}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                Text(
                    text = EscPosHelper.formatRupiah(selectedPlan?.price ?: 0L),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 22.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (customer == null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tagihan pertama dimulai ${com.example.util.PeriodUtils.getCurrentPeriod()}.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Button(
                onClick = {
                    if (isSaving) return@Button
                    if (name.isBlank()) {
                        Toast.makeText(context, "Nama pelanggan wajib diisi", Toast.LENGTH_SHORT).show()
                    } else if (duplicateNameCustomer != null) {
                        Toast.makeText(
                            context,
                            "Nama pelanggan \"${duplicateNameCustomer.name}\" sudah ada, gunakan nama lain",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (phone.isBlank()) {
                        Toast.makeText(context, "Nomor WhatsApp wajib diisi", Toast.LENGTH_SHORT).show()
                    } else {
                        isSaving = true
                        val parsedDueDay = dueDayStr.toIntOrNull() ?: 10
                        onSave(code, name, phone, address, odp, selectedPackageId, parsedDueDay, ip, status) { ok, err ->
                            if (!ok) {
                                isSaving = false
                                if (!err.isNullOrBlank()) {
                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_save_customer"),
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
                        imageVector = if (customer != null) Icons.Default.Check else Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (customer != null) "Simpan Perubahan" else "Tambah Pelanggan",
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
                    .testTag("btn_cancel_customer"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Batal", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

