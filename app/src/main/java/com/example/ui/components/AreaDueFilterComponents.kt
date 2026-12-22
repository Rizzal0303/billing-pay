package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FintechCrispTheme
import com.example.ui.theme.isAppDarkTheme

private val OdpFluidEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Tombol ikon filter Area/ODP ringkas untuk TopAppBar (diletakkan di samping tombol Cari).
 * Menampilkan titik indikator aktif saat filter ODP sedang diterapkan.
 */
@Composable
fun TopBarOdpFilterIconButton(
    hasActiveOdpFilter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "Filter Area / ODP"
) {
    val crispColors = FintechCrispTheme.colors
    val isDark = isAppDarkTheme()
    val onColoredHeader = LocalTopBarOnColoredHeader.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 560f),
        label = "odpBtnScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            onColoredHeader && hasActiveOdpFilter -> Color.White.copy(alpha = 0.28f)
            onColoredHeader -> Color.White.copy(alpha = 0.16f)
            hasActiveOdpFilter -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            crispColors.isGlassStyle -> Color.White.copy(alpha = if (isDark) 0.14f else 0.58f)
            else -> crispColors.cardFill
        },
        animationSpec = tween(220, easing = OdpFluidEasing),
        label = "odpBtnBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            onColoredHeader -> Color.White.copy(alpha = 0.30f)
            hasActiveOdpFilter -> MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
            crispColors.isGlassStyle -> crispColors.specularBorderTop
            else -> crispColors.borderColor
        },
        animationSpec = tween(220, easing = OdpFluidEasing),
        label = "odpBtnBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            onColoredHeader -> Color.White
            hasActiveOdpFilter -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(220, easing = OdpFluidEasing),
        label = "odpBtnTint"
    )

    Box(modifier = modifier) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            interactionSource = interactionSource,
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 0.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .scale(scale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Hub,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = hasActiveOdpFilter,
            enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 500f)) + fadeIn(tween(180)),
            exit = scaleOut(tween(140)) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 4.dp, end = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * Chip status Area/ODP aktif yang tampil ringkas hanya ketika pengguna memilih ODP.
 */
@Composable
fun ActiveOdpFilterChip(
    selectedOdpKey: String?,
    odpOptions: List<OdpFilterOption>,
    onEditClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier,
    summaryText: String? = null
) {
    val resolvedLabel = remember(selectedOdpKey, odpOptions) {
        AreaDueFilterHelper.resolveOdpLabel(selectedOdpKey, odpOptions)
    }

    AnimatedVisibility(
        visible = resolvedLabel != null,
        enter = expandVertically(
            animationSpec = tween(240, easing = OdpFluidEasing)
        ) + fadeIn(tween(200)),
        exit = shrinkVertically(
            animationSpec = tween(180, easing = OdpFluidEasing)
        ) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        val crispColors = FintechCrispTheme.colors
        val displayLabel = buildString {
            append("Area/ODP: ")
            append(resolvedLabel.orEmpty())
            if (!summaryText.isNullOrBlank()) {
                append(" • ")
                append(summaryText)
            }
        }
        Surface(
            onClick = onEditClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .testTag("active_odp_filter_chip")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = displayLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onClearClick,
                    shape = CircleShape,
                    color = crispColors.cardFill,
                    border = BorderStroke(1.dp, crispColors.borderColor),
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("btn_clear_odp_filter")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus filter Area/ODP",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OdpFilterBottomSheet(
    odpOptions: List<OdpFilterOption>,
    selectedOdpKey: String?,
    itemUnitLabel: String,
    onSelectOdp: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    val totalCount = remember(odpOptions) { odpOptions.sumOf { it.count } }
    val filteredOptions = remember(odpOptions, search) {
        val q = search.trim()
        if (q.isEmpty()) odpOptions
        else odpOptions.filter { it.label.contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Filter Area / ODP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pilih lokasi ODP atau area penagihan di lapangan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (odpOptions.size > 4) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari nama ODP atau area...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus pencarian ODP"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("odp_sheet_search_field")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (search.isBlank()) {
                    item(key = "odp_all") {
                        OdpOptionRow(
                            label = "Semua Area / ODP",
                            count = totalCount,
                            itemUnitLabel = itemUnitLabel,
                            selected = selectedOdpKey == null,
                            isNoOdp = false,
                            onClick = { onSelectOdp(null) },
                            modifier = Modifier.testTag("odp_option_all")
                        )
                    }
                }

                if (filteredOptions.isEmpty()) {
                    item(key = "odp_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterAltOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = if (odpOptions.isEmpty()) {
                                    "Belum ada data ODP pelanggan"
                                } else {
                                    "Tidak ada ODP yang cocok"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredOptions,
                        key = { it.key }
                    ) { option ->
                        OdpOptionRow(
                            label = option.label,
                            count = option.count,
                            itemUnitLabel = itemUnitLabel,
                            selected = selectedOdpKey == option.key,
                            isNoOdp = option.key == ODP_FILTER_NONE_KEY,
                            onClick = { onSelectOdp(option.key) },
                            modifier = Modifier.testTag("odp_option_${option.key}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OdpOptionRow(
    label: String,
    count: Int,
    itemUnitLabel: String,
    selected: Boolean,
    isNoOdp: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crispColors = FintechCrispTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else crispColors.cardFill,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else crispColors.borderColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isNoOdp) Icons.Default.LocationOff else Icons.Default.Hub,
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = "$count $itemUnitLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Terpilih",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
