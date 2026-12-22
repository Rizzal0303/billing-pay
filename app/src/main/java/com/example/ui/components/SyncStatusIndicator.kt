package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.MysqlSyncManager
import com.example.data.sync.NetworkMonitor
import com.example.data.sync.SyncTransportMode
import com.example.data.sync.SyncWorkScheduler
import com.example.ui.theme.*
import com.example.util.DateFormatter
import kotlinx.coroutines.launch

@Composable
fun SyncStatusChip(
    networkMonitor: NetworkMonitor,
    mysqlSyncManager: MysqlSyncManager,
    modifier: Modifier = Modifier,
    onNavigateToSettings: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val isOnline by networkMonitor.isOnline.collectAsState()
    val isSyncing by mysqlSyncManager.isSyncing.collectAsState()
    val pendingCount by mysqlSyncManager.pendingQueueCount.collectAsState(initial = 0)
    val conflictCount by mysqlSyncManager.syncConflictCount.collectAsState(initial = 0)
    val transportMode by mysqlSyncManager.transportModeState.collectAsState()
    val isDark = isAppDarkTheme()
    val crispColors = FintechCrispTheme.colors
    val onColoredHeader = LocalTopBarOnColoredHeader.current
    val clickHandler = onClick ?: onNavigateToSettings
    val themeStyle = LocalThemeStyle.current
    val isGlassChip = crispColors.isGlassStyle && !onColoredHeader
    val chipShape = if (isGlassChip || themeStyle == com.example.data.auth.AppThemeStyle.CARBON_VERMILION) {
        RoundedCornerShape(50)
    } else {
        RoundedCornerShape(10.dp)
    }

    val (bgColor, textColor, borderColor, icon) = if (onColoredHeader) {
        when {
            isSyncing -> Quad(
                Color.White.copy(alpha = 0.22f),
                Color.White,
                Color.White.copy(alpha = 0.40f),
                Icons.Default.Sync
            )
            conflictCount > 0 -> Quad(
                Color(0xFFB45309).copy(alpha = 0.90f),
                Color.White,
                Color(0xFFFCD34D).copy(alpha = 0.75f),
                Icons.Default.Warning
            )
            !isOnline -> {
                if (pendingCount > 0) {
                    Quad(
                        Color(0xFF991B1B).copy(alpha = 0.85f),
                        Color.White,
                        Color(0xFFFCA5A5).copy(alpha = 0.65f),
                        Icons.Default.CloudOff
                    )
                } else {
                    Quad(
                        Color.White.copy(alpha = 0.16f),
                        Color.White,
                        Color.White.copy(alpha = 0.30f),
                        Icons.Default.CloudOff
                    )
                }
            }
            mysqlSyncManager.getApiUrl().isBlank() -> Quad(
                Color.White.copy(alpha = 0.16f),
                Color.White,
                Color.White.copy(alpha = 0.30f),
                Icons.Default.Storage
            )
            pendingCount > 0 -> Quad(
                Color(0xFF92400E).copy(alpha = 0.85f),
                Color.White,
                Color(0xFFFCD34D).copy(alpha = 0.65f),
                Icons.Default.CloudUpload
            )
            else -> Quad(
                Color.White.copy(alpha = 0.18f),
                Color.White,
                Color(0xFF6EE7B7).copy(alpha = 0.60f),
                Icons.Default.CloudDone
            )
        }
    } else if (isGlassChip) {
        val frostedNeutral = Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
        when {
            isSyncing -> Quad(
                FintechBlue.copy(alpha = if (isDark) 0.24f else 0.16f),
                if (isDark) FintechBlue80 else FintechBlueDark,
                FintechBlue.copy(alpha = 0.42f),
                Icons.Default.Sync
            )
            conflictCount > 0 -> Quad(
                WarningAmber.copy(alpha = if (isDark) 0.26f else 0.18f),
                if (isDark) FintechAmber80 else WarningAmberDark,
                WarningAmber.copy(alpha = 0.48f),
                Icons.Default.Warning
            )
            !isOnline -> {
                if (pendingCount > 0) {
                    Quad(
                        DangerRed.copy(alpha = if (isDark) 0.24f else 0.16f),
                        if (isDark) FintechRose80 else DangerRedDark,
                        DangerRed.copy(alpha = 0.42f),
                        Icons.Default.CloudOff
                    )
                } else {
                    Quad(
                        frostedNeutral,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        crispColors.specularBorderMid,
                        Icons.Default.CloudOff
                    )
                }
            }
            mysqlSyncManager.getApiUrl().isBlank() -> Quad(
                frostedNeutral,
                MaterialTheme.colorScheme.onSurfaceVariant,
                crispColors.specularBorderMid,
                Icons.Default.Storage
            )
            pendingCount > 0 -> Quad(
                WarningAmber.copy(alpha = if (isDark) 0.24f else 0.16f),
                if (isDark) FintechAmber80 else WarningAmberDark,
                WarningAmber.copy(alpha = 0.42f),
                Icons.Default.CloudUpload
            )
            else -> Quad(
                FintechTeal.copy(alpha = if (isDark) 0.22f else 0.15f),
                if (isDark) FintechTeal80 else FintechTealDark,
                FintechTeal.copy(alpha = 0.40f),
                Icons.Default.CloudDone
            )
        }
    } else {
        when {
            isSyncing -> {
                Quad(
                    if (isDark) FintechBlue.copy(alpha = 0.20f) else FintechBlueLight,
                    if (isDark) FintechBlue80 else FintechBlueDark,
                    FintechBlue.copy(alpha = 0.35f),
                    Icons.Default.Sync
                )
            }
            conflictCount > 0 -> {
                Quad(
                    if (isDark) WarningAmber.copy(alpha = 0.24f) else WarningAmberLight,
                    if (isDark) FintechAmber80 else WarningAmberDark,
                    WarningAmber.copy(alpha = 0.45f),
                    Icons.Default.Warning
                )
            }
            !isOnline -> {
                if (pendingCount > 0) {
                    Quad(
                        if (isDark) DangerRed.copy(alpha = 0.20f) else DangerRedLight,
                        if (isDark) FintechRose80 else DangerRedDark,
                        DangerRed.copy(alpha = 0.35f),
                        Icons.Default.CloudOff
                    )
                } else {
                    Quad(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        MaterialTheme.colorScheme.outlineVariant,
                        Icons.Default.CloudOff
                    )
                }
            }
            mysqlSyncManager.getApiUrl().isBlank() -> {
                Quad(
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    MaterialTheme.colorScheme.outlineVariant,
                    Icons.Default.Storage
                )
            }
            pendingCount > 0 -> {
                Quad(
                    if (isDark) WarningAmber.copy(alpha = 0.20f) else WarningAmberLight,
                    if (isDark) FintechAmber80 else WarningAmberDark,
                    WarningAmber.copy(alpha = 0.35f),
                    Icons.Default.CloudUpload
                )
            }
            else -> {
                Quad(
                    if (isDark) FintechTeal.copy(alpha = 0.20f) else FintechTealLight,
                    if (isDark) FintechTeal80 else FintechTealDark,
                    FintechTeal.copy(alpha = 0.35f),
                    Icons.Default.CloudDone
                )
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "sync_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Surface(
        shape = chipShape,
        color = bgColor,
        border = if (isGlassChip) {
            BorderStroke(
                1.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(crispColors.specularBorderTop, borderColor)
                )
            )
        } else {
            BorderStroke(1.dp, borderColor)
        },
        modifier = modifier
            .clip(chipShape)
            .then(
                if (clickHandler != null) {
                    Modifier.clickable { clickHandler() }
                } else Modifier
            )
            .testTag("chip_sync_status")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier
                    .size(13.dp)
                    .then(if (isSyncing) Modifier.rotate(rotation) else Modifier)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = when {
                    isSyncing -> "Sinkron..."
                    conflictCount > 0 -> "$conflictCount Konflik"
                    mysqlSyncManager.getApiUrl().isBlank() -> "Lokal"
                    !isOnline -> if (pendingCount > 0) "$pendingCount antre" else "Offline"
                    pendingCount > 0 -> "$pendingCount Antre"
                    transportMode == SyncTransportMode.REALTIME -> "Live"
                    else -> "Online"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SyncStatusBottomSheet(
    networkMonitor: NetworkMonitor,
    mysqlSyncManager: MysqlSyncManager,
    onDismiss: () -> Unit,
    onOpenServerSettings: () -> Unit
) {
    val isOnline by networkMonitor.isOnline.collectAsState()
    val isSyncing by mysqlSyncManager.isSyncing.collectAsState()
    val pendingItems by mysqlSyncManager.pendingQueueFlow.collectAsState(initial = emptyList())
    val conflicts by mysqlSyncManager.syncConflictsFlow.collectAsState(initial = emptyList())
    val lastSyncTime by mysqlSyncManager.lastSyncTimeState.collectAsState()
    val lastSyncStatus by mysqlSyncManager.lastSyncStatusState.collectAsState()
    val lastSyncMode by mysqlSyncManager.lastSyncModeState.collectAsState()
    val transportMode by mysqlSyncManager.transportModeState.collectAsState()
    val context = LocalContext.current
    val isBgSyncScheduled by remember(context) {
        SyncWorkScheduler.observePeriodicScheduled(context)
    }.collectAsState(initial = false)
    val isDark = isAppDarkTheme()
    val scope = rememberCoroutineScope()

    val apiUrl = mysqlSyncManager.getApiUrl().trim()
    val isLocalMode = apiUrl.isBlank()
    val isEffectiveOnline = isOnline && !isLocalMode

    var isProbing by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<MysqlSyncManager.ProbeResult?>(null) }
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var showConflictDialog by remember { mutableStateOf(false) }
    var isResolvingConflict by remember { mutableStateOf(false) }

    suspend fun runHealthCheck() {
        if (!isEffectiveOnline) return
        isProbing = true
        probeResult = mysqlSyncManager.probeEndpoint(
            url = apiUrl,
            key = mysqlSyncManager.getApiKey(),
            timeoutMs = 4500L
        )
        isProbing = false
    }

    LaunchedEffect(isEffectiveOnline, apiUrl) {
        if (isEffectiveOnline) {
            runHealthCheck()
        } else {
            probeResult = null
            isProbing = false
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("modal_sync_status_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (conflicts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarningAmber.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_sync_conflict_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Konflik Edit",
                                tint = WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${conflicts.size} Konflik Edit Terdeteksi",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Ada data yang diedit bersamaan di perangkat lain. Pilih versi yang benar agar perubahan tidak saling menimpa.",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showConflictDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_open_conflict_resolver")
                        ) {
                            Text(
                                text = "Tinjau & Selesaikan",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (!isEffectiveOnline) {
                val badgeAccent = if (!isOnline && pendingItems.isNotEmpty()) DangerRed else if (!isOnline) WarningAmber else Slate500
                val statusTitle = if (isLocalMode) "Mode Lokal" else "Perangkat Offline"
                val statusBadge = if (isLocalMode) "Lokal" else "Offline"
                val statusSubtitle = if (isLocalMode) {
                    "Server sinkronisasi belum dihubungkan. Semua data tersimpan aman di penyimpanan lokal."
                } else {
                    "Koneksi internet sedang terputus. Perubahan disimpan di antrean dan dikirim otomatis saat online."
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLocalMode) Icons.Default.Storage else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = statusTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = statusBadge,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeAccent
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
                    ) {
                        Text(
                            text = statusBadge,
                            color = badgeAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = statusSubtitle,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Kartu Total Antrean Sinkronisasi
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_sync_queue_summary")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Total Antrean Sinkronisasi",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (pendingItems.isEmpty()) "Tidak ada data tertunda" else "Menunggu koneksi / server",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${pendingItems.size} Data",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (pendingItems.isNotEmpty()) WarningAmber else SuccessGreen,
                                modifier = Modifier.testTag("txt_pending_queue_total")
                            )
                        }

                        if (pendingItems.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val groupedCounts = remember(pendingItems) {
                                pendingItems.groupingBy { it.entityType }.eachCount()
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                groupedCounts.forEach { (entityType, count) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Text(
                                            text = "${formatEntityLabel(entityType)} ($count)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onDismiss()
                        onOpenServerSettings()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_open_server_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pengaturan Server", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            } else {
                // Status Online: Cek Kesehatan Server Otomatis
                val currentProbe = probeResult
                val healthState = when {
                    isProbing && currentProbe == null -> Quad(FintechBlue, "Mengecek...", "Menguji respon server", Icons.Default.Sync)
                    currentProbe == null -> Quad(FintechTeal, "Siap", "Terhubung ke jaringan", Icons.Default.CloudDone)
                    !currentProbe.isSuccess -> Quad(DangerRed, "Bermasalah", "Server tidak merespon", Icons.Default.ErrorOutline)
                    currentProbe.latencyMs <= 450L -> Quad(SuccessGreen, "Sehat", "Respon sangat cepat", Icons.Default.CheckCircle)
                    currentProbe.latencyMs <= 1300L -> Quad(FintechTeal, "Stabil", "Koneksi server normal", Icons.Default.CloudDone)
                    else -> Quad(WarningAmber, "Lambat", "Latensi server tinggi", Icons.Default.Speed)
                }
                val accentColor = healthState.first
                val badgeText = healthState.second
                val subtitleText = healthState.third
                val statusIcon = healthState.fourth

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isProbing) {
                                CircularProgressIndicator(
                                    color = accentColor,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Kesehatan Server",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = subtitleText,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                    ) {
                        Text(
                            text = badgeText,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("badge_server_health")
                        )
                    }
                }

                // Kartu Metrik Kesehatan Server
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_server_health_summary")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Kondisi Server", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = when {
                                    isProbing && currentProbe == null -> "Menguji koneksi..."
                                    currentProbe?.isSuccess == true -> "Terhubung"
                                    currentProbe != null -> "Gagal terhubung"
                                    else -> "Siap"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Latensi Respon", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = when {
                                    isProbing && currentProbe == null -> "..."
                                    currentProbe != null && currentProbe.latencyMs >= 0 -> "${currentProbe.latencyMs} ms"
                                    else -> "-"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Antrean Tertunda", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${pendingItems.size} Data",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (pendingItems.isNotEmpty()) WarningAmber else SuccessGreen
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sinkron Terakhir", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (lastSyncTime > 0L) DateFormatter.formatShortDateTime(lastSyncTime) else "Belum pernah",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (lastSyncMode.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Mode Sinkron", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val isDelta = lastSyncMode == com.example.data.sync.HybridSyncProcessor.SYNC_MODE_DELTA
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = (if (isDelta) FintechTeal else FintechBlue).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isDelta) "Hybrid Delta (Cepat)" else "Full Reconcile",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDelta) FintechTeal else FintechBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saluran Live", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val (liveLabel, liveColor) = when (transportMode) {
                                SyncTransportMode.REALTIME -> "Real-Time" to SuccessGreen
                                SyncTransportMode.POLLING_FALLBACK -> "Polling Fallback" to WarningAmber
                                SyncTransportMode.IDLE -> "Siaga" to Slate500
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = liveColor.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("badge_sync_transport_mode")
                            ) {
                                Text(
                                    text = liveLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = liveColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Background Sync", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val bgActive = isBgSyncScheduled && mysqlSyncManager.isAutoSyncEnabled()
                            Text(
                                text = if (bgActive) "Aktif (15 mnt)" else "Nonaktif",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (bgActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("text_background_sync_status")
                            )
                        }

                        if (currentProbe != null && !currentProbe.isSuccess) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = currentProbe.message,
                                fontSize = 11.5.sp,
                                color = DangerRed
                            )
                        } else if (lastSyncStatus.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = lastSyncStatus,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (syncFeedback != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FintechBlue.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = syncFeedback ?: "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!isProbing) {
                                scope.launch { runHealthCheck() }
                            }
                        },
                        enabled = !isProbing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_recheck_server_health")
                    ) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cek Ulang", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            if (!isSyncing) {
                                scope.launch {
                                    syncFeedback = null
                                    val syncResult = mysqlSyncManager.performFullAutoSync(force = true)
                                    syncFeedback = syncResult.fold(
                                        onSuccess = { it },
                                        onFailure = { it.localizedMessage ?: "Gagal sinkronisasi" }
                                    )
                                    runHealthCheck()
                                }
                            }
                        },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_sync_now_from_sheet")
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSyncing) "Sinkron..." else "Sinkronkan", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenServerSettings()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("btn_open_server_settings_online")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pengaturan Server", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
            }
        }
    }

    if (showConflictDialog && conflicts.isNotEmpty()) {
        SyncConflictResolutionDialog(
            conflicts = conflicts,
            isResolving = isResolvingConflict,
            onResolve = { conflict, resolution ->
                if (!isResolvingConflict) {
                    scope.launch {
                        isResolvingConflict = true
                        val result = mysqlSyncManager.resolveConflict(conflict, resolution)
                        isResolvingConflict = false
                        syncFeedback = result.fold(
                            onSuccess = { it },
                            onFailure = { it.localizedMessage ?: "Gagal menyelesaikan konflik" }
                        )
                        if (conflicts.size <= 1) {
                            showConflictDialog = false
                        }
                    }
                }
            },
            onDismiss = { showConflictDialog = false }
        )
    }
}

private fun formatEntityLabel(entityType: String): String = when (entityType) {
    "CUSTOMER" -> "Pelanggan"
    "TRANSACTION" -> "Transaksi"
    "PACKAGE" -> "Paket"
    "SETTLEMENT" -> "Setoran"
    "STAFF" -> "Staf"
    "EXPENSE" -> "Pengeluaran"
    "EXPENSE_CATEGORY" -> "Kategori Pengeluaran"
    "SETTINGS" -> "Pengaturan"
    else -> entityType
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

