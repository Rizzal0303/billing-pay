package com.example.ui.settings.tabs

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.printer.EscPosHelper
import com.example.ui.components.ActiveSearchQueryChip
import com.example.ui.components.CrispCard
import com.example.ui.components.FintechHeroCard
import com.example.ui.components.FloatingKeyboardSearchOverlay
import com.example.ui.components.ThemeAccentCard
import com.example.ui.components.ThemeStatusPill
import com.example.ui.components.TopBarSearchIconButton
import com.example.ui.components.adaptiveBottomClearance
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.dialogs.ExpenseCategoryManagerDialog
import com.example.ui.settings.dialogs.ExpenseDeleteConfirmDialog
import com.example.ui.settings.dialogs.ExpenseFormDialog
import com.example.ui.settings.dialogs.expenseCategoryIcon
import com.example.ui.settings.dialogs.expenseMethodLabel
import com.example.ui.settings.dialogs.parseExpenseColor
import com.example.ui.settings.reports.PeriodSelectorCard
import com.example.ui.settings.reports.ReportCalculator
import com.example.ui.settings.reports.ReportPeriodType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalThemeStyle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.themeDisplayFontFamily
import com.example.ui.theme.themeLabelFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class ExpenseCategoryStat(
    val categoryName: String,
    val colorHex: String,
    val totalAmount: Long,
    val count: Int,
    val sharePercent: Int
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpensesSettingsTab(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState,
    currentStaffName: String,
    onShowFeedback: (String) -> Unit
) {
    val periodFilter = uiState.expensePeriodFilter
    val categories = uiState.expenseCategories
    val allExpenses = uiState.expenses

    var searchQuery by remember { mutableStateOf("") }
    var isSearchOpen by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) } // null = all
    var selectedMethod by remember { mutableStateOf("ALL") }
    var isTotalMasked by remember { mutableStateOf(false) }

    var showExpenseDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var expensePendingDelete by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var preselectedCategoryId by remember { mutableStateOf<Long?>(null) }

    val periodExpenses = remember(allExpenses, periodFilter) {
        if (periodFilter.type == ReportPeriodType.ALL_TIME) {
            allExpenses.sortedByDescending { it.expenseDate }
        } else {
            val (start, end) = ReportCalculator.getPeriodBounds(
                type = periodFilter.type,
                offset = periodFilter.offset,
                nowMillis = System.currentTimeMillis()
            )
            allExpenses.filter { it.expenseDate in start..end }
                .sortedByDescending { it.expenseDate }
        }
    }

    val filteredExpenses = remember(periodExpenses, selectedCategoryId, selectedMethod, searchQuery) {
        periodExpenses.filter { exp ->
            val matchCat = selectedCategoryId == null || exp.categoryId == selectedCategoryId
            val matchMethod = selectedMethod == "ALL" || exp.paymentMethod.equals(selectedMethod, ignoreCase = true)
            val matchSearch = searchQuery.isBlank() ||
                exp.title.contains(searchQuery, ignoreCase = true) ||
                exp.categoryName.contains(searchQuery, ignoreCase = true) ||
                exp.notes.contains(searchQuery, ignoreCase = true) ||
                exp.recordedBy.contains(searchQuery, ignoreCase = true)
            matchCat && matchMethod && matchSearch
        }
    }

    val periodTotal = remember(periodExpenses) { periodExpenses.sumOf { it.amount } }
    val averagePerExpense = remember(periodExpenses, periodTotal) {
        if (periodExpenses.isNotEmpty()) periodTotal / periodExpenses.size else 0L
    }
    val categoryStats = remember(periodExpenses, periodTotal) {
        periodExpenses
            .groupBy { it.categoryName.ifBlank { "Lain-lain" } }
            .map { (name, list) ->
                val sum = list.sumOf { it.amount }
                val pct = if (periodTotal > 0L) ((sum.toDouble() / periodTotal.toDouble()) * 100.0).roundToInt() else 0
                ExpenseCategoryStat(
                    categoryName = name,
                    colorHex = list.firstOrNull()?.categoryColorHex ?: "#64748B",
                    totalAmount = sum,
                    count = list.size,
                    sharePercent = pct
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    val topCategory = categoryStats.firstOrNull()
    val hasActiveFilter = selectedCategoryId != null || selectedMethod != "ALL" || searchQuery.isNotBlank()
    val bottomPadding = adaptiveBottomClearance(phoneExtra = 88.dp)

    if (showExpenseDialog) {
        ExpenseFormDialog(
            existingExpense = editingExpense,
            categories = categories,
            initialCategoryId = preselectedCategoryId,
            onDismiss = {
                showExpenseDialog = false
                editingExpense = null
                preselectedCategoryId = null
            },
            onOpenAddCategory = {
                showCategoryManager = true
            },
            onSave = { title, category, amount, method, dateMillis, notes ->
                viewModel.saveExpense(
                    existing = editingExpense,
                    title = title,
                    category = category,
                    amount = amount,
                    paymentMethod = method,
                    expenseDate = dateMillis,
                    notes = notes,
                    recordedBy = currentStaffName
                ) { ok, msg ->
                    onShowFeedback(msg)
                    if (ok) {
                        showExpenseDialog = false
                        editingExpense = null
                        preselectedCategoryId = null
                    }
                }
            }
        )
    }

    if (showCategoryManager) {
        ExpenseCategoryManagerDialog(
            categories = categories,
            onDismiss = { showCategoryManager = false },
            onSaveCategory = { existing, name, iconKey, colorHex, onDone ->
                viewModel.saveExpenseCategory(existing, name, iconKey, colorHex) { ok, msg, newId ->
                    if (ok && existing == null && newId != null && showExpenseDialog) {
                        preselectedCategoryId = newId
                    }
                    onDone(ok, msg, newId)
                }
            },
            onDeleteCategory = { cat, onDone ->
                viewModel.deleteExpenseCategory(cat) { ok, msg ->
                    if (ok && selectedCategoryId == cat.id) {
                        selectedCategoryId = null
                    }
                    onDone(ok, msg)
                }
            }
        )
    }

    expensePendingDelete?.let { exp ->
        ExpenseDeleteConfirmDialog(
            expense = exp,
            onDismiss = { expensePendingDelete = null },
            onConfirm = {
                viewModel.deleteExpense(exp) { _, msg ->
                    onShowFeedback(msg)
                }
                expensePendingDelete = null
            }
        )
    }

    val openNewExpense: () -> Unit = {
        editingExpense = null
        preselectedCategoryId = null
        showExpenseDialog = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            PeriodSelectorCard(
                                filter = periodFilter,
                                onSelectType = { viewModel.setExpensePeriodFilterType(it) },
                                onPrev = { viewModel.navigateExpensePeriodOffset(-1) },
                                onNext = { viewModel.navigateExpensePeriodOffset(1) },
                                onResetToCurrent = { viewModel.resetExpensePeriodToCurrent() }
                            )
                        }
                        item {
                            ExpenseHeroSummaryCard(
                                totalAmount = periodTotal,
                                count = periodExpenses.size,
                                averageAmount = averagePerExpense,
                                topCategory = topCategory,
                                masked = isTotalMasked,
                                onToggleMask = { isTotalMasked = !isTotalMasked }
                            )
                        }
                        item {
                            ExpenseManageCategoriesButton(
                                categoryCount = categories.size,
                                onManageCategories = { showCategoryManager = true }
                            )
                        }
                        if (categoryStats.isNotEmpty()) {
                            item {
                                ExpenseCategoryDistributionCard(
                                    stats = categoryStats,
                                    masked = isTotalMasked,
                                    defaultExpanded = true
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        stickyHeader(key = "expense_filter_sticky_wide") {
                            ExpenseFilterRow(
                                categories = categories,
                                selectedCategoryId = selectedCategoryId,
                                selectedMethod = selectedMethod,
                                searchQuery = searchQuery,
                                isSearchOpen = isSearchOpen,
                                resultCount = filteredExpenses.size,
                                hasActiveFilter = hasActiveFilter,
                                onSelectCategory = { selectedCategoryId = it },
                                onSelectMethod = { selectedMethod = it },
                                onOpenSearch = { isSearchOpen = true },
                                onClearSearch = { searchQuery = "" },
                                onResetFilters = {
                                    selectedCategoryId = null
                                    selectedMethod = "ALL"
                                    searchQuery = ""
                                }
                            )
                        }
                        if (filteredExpenses.isEmpty()) {
                            item {
                                ExpenseEmptyStateCard(
                                    hasActiveFilter = hasActiveFilter,
                                    onAddClick = openNewExpense,
                                    onResetFilter = {
                                        selectedCategoryId = null
                                        selectedMethod = "ALL"
                                        searchQuery = ""
                                    }
                                )
                            }
                        } else {
                            items(filteredExpenses, key = { it.id }) { exp ->
                                val iconKey = categories.firstOrNull { it.id == exp.categoryId }?.iconKey ?: "OTHER"
                                ExpenseItemCard(
                                    expense = exp,
                                    iconKey = iconKey,
                                    masked = isTotalMasked,
                                    onEdit = {
                                        editingExpense = exp
                                        preselectedCategoryId = exp.categoryId
                                        showExpenseDialog = true
                                    },
                                    onDelete = { expensePendingDelete = exp }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PeriodSelectorCard(
                            filter = periodFilter,
                            onSelectType = { viewModel.setExpensePeriodFilterType(it) },
                            onPrev = { viewModel.navigateExpensePeriodOffset(-1) },
                            onNext = { viewModel.navigateExpensePeriodOffset(1) },
                            onResetToCurrent = { viewModel.resetExpensePeriodToCurrent() }
                        )
                    }
                    item {
                        ExpenseHeroSummaryCard(
                            totalAmount = periodTotal,
                            count = periodExpenses.size,
                            averageAmount = averagePerExpense,
                            topCategory = topCategory,
                            masked = isTotalMasked,
                            onToggleMask = { isTotalMasked = !isTotalMasked }
                        )
                    }
                    item {
                        ExpenseManageCategoriesButton(
                            categoryCount = categories.size,
                            onManageCategories = { showCategoryManager = true }
                        )
                    }
                    if (categoryStats.isNotEmpty()) {
                        item {
                            ExpenseCategoryDistributionCard(
                                stats = categoryStats,
                                masked = isTotalMasked,
                                defaultExpanded = false
                            )
                        }
                    }
                    stickyHeader(key = "expense_filter_sticky_phone") {
                        ExpenseFilterRow(
                            categories = categories,
                            selectedCategoryId = selectedCategoryId,
                            selectedMethod = selectedMethod,
                            searchQuery = searchQuery,
                            isSearchOpen = isSearchOpen,
                            resultCount = filteredExpenses.size,
                            hasActiveFilter = hasActiveFilter,
                            onSelectCategory = { selectedCategoryId = it },
                            onSelectMethod = { selectedMethod = it },
                            onOpenSearch = { isSearchOpen = true },
                            onClearSearch = { searchQuery = "" },
                            onResetFilters = {
                                selectedCategoryId = null
                                selectedMethod = "ALL"
                                searchQuery = ""
                            }
                        )
                    }
                    if (filteredExpenses.isEmpty()) {
                        item {
                            ExpenseEmptyStateCard(
                                hasActiveFilter = hasActiveFilter,
                                onAddClick = openNewExpense,
                                onResetFilter = {
                                    selectedCategoryId = null
                                    selectedMethod = "ALL"
                                    searchQuery = ""
                                }
                            )
                        }
                    } else {
                        items(filteredExpenses, key = { it.id }) { exp ->
                            val iconKey = categories.firstOrNull { it.id == exp.categoryId }?.iconKey ?: "OTHER"
                            ExpenseItemCard(
                                expense = exp,
                                iconKey = iconKey,
                                masked = isTotalMasked,
                                onEdit = {
                                    editingExpense = exp
                                    preselectedCategoryId = exp.categoryId
                                    showExpenseDialog = true
                                },
                                onDelete = { expensePendingDelete = exp }
                            )
                        }
                    }
                }
            }
        }

        // Floating Add Expense Button
        FloatingActionButton(
            onClick = openNewExpense,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = adaptiveBottomClearance(phoneExtra = 18.dp))
                .testTag("fab_add_expense")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Tambah catatan pengeluaran"
            )
        }

        // Floating keyboard search overlay
        FloatingKeyboardSearchOverlay(
            visible = isSearchOpen,
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Cari judul, kategori, atau catatan pengeluaran...",
            inputTestTag = "expense_search_input",
            onDismiss = { isSearchOpen = false }
        )
    }
}

@Composable
private fun ExpenseHeroSummaryCard(
    totalAmount: Long,
    count: Int,
    averageAmount: Long,
    topCategory: ExpenseCategoryStat?,
    masked: Boolean,
    onToggleMask: () -> Unit
) {
    FintechHeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_hero_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TOTAL PENGELUARAN PERIODE",
                    fontFamily = themeLabelFontFamily(LocalThemeStyle.current),
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.5.sp,
                    letterSpacing = 0.9.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                AnimatedContent(
                    targetState = masked,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "expenseTotalMask"
                ) { isHidden ->
                    Text(
                        text = if (isHidden) "Rp •••••••••" else EscPosHelper.formatRupiah(totalAmount),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        fontSize = 25.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("expense_hero_total_text")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$count catatan",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onToggleMask,
                    modifier = Modifier.testTag("btn_toggle_expense_mask")
                ) {
                    Icon(
                        imageVector = if (masked) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (masked) "Tampilkan nominal" else "Sembunyikan nominal",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.11f))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "Kategori Terbesar",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = topCategory?.categoryName ?: "Belum ada",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (topCategory == null) "-"
                    else if (masked) "${topCategory.sharePercent}% dari total"
                    else "${EscPosHelper.formatRupiah(topCategory.totalAmount)} (${topCategory.sharePercent}%)",
                    color = Color(0xFFFDE68A),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.11f))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "Rata-rata / Catat",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (masked) "Rp ••••••" else EscPosHelper.formatRupiah(averageAmount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Otomatis masuk laba bersih",
                    color = Color(0xFF7DD3FC),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ExpenseManageCategoriesButton(
    categoryCount: Int,
    onManageCategories: () -> Unit
) {
    OutlinedButton(
        onClick = onManageCategories,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("btn_manage_expense_categories")
    ) {
        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Kelola Kategori ($categoryCount)",
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExpenseCategoryDistributionCard(
    stats: List<ExpenseCategoryStat>,
    masked: Boolean,
    defaultExpanded: Boolean
) {
    var expanded by remember(defaultExpanded) { mutableStateOf(defaultExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "expenseDistChevron"
    )
    val topStat = stats.firstOrNull()

    CrispCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = Color.Transparent,
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_toggle_expense_distribution")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Distribusi per Kategori",
                            fontFamily = themeDisplayFontFamily(LocalThemeStyle.current),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!expanded && topStat != null) {
                            Text(
                                text = "Terbesar: ${topStat.categoryName} (${topStat.sharePercent}%)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (topStat != null) {
                            val topColor = parseExpenseColor(topStat.colorHex)
                            ThemeStatusPill(
                                text = "${stats.size} kategori",
                                color = topColor
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (expanded) "Tutup distribusi kategori" else "Buka distribusi kategori",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    stats.take(5).forEach { stat ->
                        val color = parseExpenseColor(stat.colorHex)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${stat.categoryName} (${stat.count})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (masked) "${stat.sharePercent}%"
                                    else "${EscPosHelper.formatRupiah(stat.totalAmount)} · ${stat.sharePercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (stat.sharePercent / 100f).coerceIn(0.02f, 1f) },
                                color = color,
                                trackColor = color.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseFilterRow(
    categories: List<ExpenseCategoryEntity>,
    selectedCategoryId: Long?,
    selectedMethod: String,
    searchQuery: String,
    isSearchOpen: Boolean,
    resultCount: Int,
    hasActiveFilter: Boolean,
    onSelectCategory: (Long?) -> Unit,
    onSelectMethod: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onResetFilters: () -> Unit
) {
    var categoryExpanded by remember { mutableStateOf(false) }
    var methodExpanded by remember { mutableStateOf(false) }

    val activeCatName = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Semua Kategori"
    val activeMethodLabel = if (selectedMethod == "ALL") "Semua Metode" else expenseMethodLabel(selectedMethod)

    // Solid opaque backdrop so scrolled expense cards never bleed behind the sticky filter bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = 4.dp, bottom = 6.dp)
    ) {
        CrispCard(
            cornerRadius = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("expense_sticky_filter_bar")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (selectedCategoryId != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (selectedCategoryId != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = { categoryExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("expense_category_filter_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Category,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (selectedCategoryId != null) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeCatName,
                                    fontFamily = themeLabelFontFamily(LocalThemeStyle.current),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedCategoryId != null) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Pilih kategori pengeluaran",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false },
                            modifier = Modifier.heightIn(max = 280.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Semua Kategori", fontWeight = if (selectedCategoryId == null) FontWeight.Bold else FontWeight.Normal) },
                                trailingIcon = if (selectedCategoryId == null) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    onSelectCategory(null)
                                    categoryExpanded = false
                                },
                                modifier = Modifier.testTag("expense_category_filter_all")
                            )
                            HorizontalDivider()
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name, fontWeight = if (selectedCategoryId == cat.id) FontWeight.Bold else FontWeight.Normal) },
                                    trailingIcon = if (selectedCategoryId == cat.id) {
                                        { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        onSelectCategory(cat.id)
                                        categoryExpanded = false
                                    },
                                    modifier = Modifier.testTag("expense_category_filter_${cat.id}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (selectedMethod != "ALL") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (selectedMethod != "ALL") MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = { methodExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("expense_method_filter_dropdown")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (selectedMethod != "ALL") MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeMethodLabel,
                                    fontFamily = themeLabelFontFamily(LocalThemeStyle.current),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selectedMethod != "ALL") MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Pilih metode pembayaran",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = methodExpanded,
                            onDismissRequest = { methodExpanded = false }
                        ) {
                            listOf("ALL" to "Semua Metode", "TUNAI" to "Tunai", "TRANSFER" to "Transfer", "QRIS" to "QRIS").forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, fontWeight = if (selectedMethod == key) FontWeight.Bold else FontWeight.Normal) },
                                    trailingIcon = if (selectedMethod == key) {
                                        { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        onSelectMethod(key)
                                        methodExpanded = false
                                    },
                                    modifier = Modifier.testTag("expense_method_filter_$key")
                                )
                            }
                        }
                    }

                    TopBarSearchIconButton(
                        hasActiveQuery = searchQuery.isNotBlank(),
                        onClick = onOpenSearch,
                        contentDescription = "Cari catatan pengeluaran",
                        modifier = Modifier.testTag("btn_expense_search")
                    )
                }

                if (searchQuery.isNotBlank()) {
                    ActiveSearchQueryChip(
                        query = searchQuery,
                        isSearchOpen = isSearchOpen,
                        onEditClick = onOpenSearch,
                        onClearClick = onClearSearch
                    )
                }

                AnimatedVisibility(visible = hasActiveFilter) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$resultCount catatan ditemukan",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("expense_filter_result_count")
                        )
                        TextButton(
                            onClick = onResetFilters,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_expense_filter_reset")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseItemCard(
    expense: ExpenseEntity,
    iconKey: String,
    masked: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = parseExpenseColor(expense.categoryColorHex)
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")) }

    ThemeAccentCard(
        accentColor = accent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_item_card_${expense.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = expenseCategoryIcon(iconKey),
                    contentDescription = expense.categoryName,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = expense.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThemeStatusPill(
                        text = expense.categoryName.ifBlank { "Lain-lain" },
                        color = accent
                    )
                    ThemeStatusPill(
                        text = expenseMethodLabel(expense.paymentMethod),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "${dateFmt.format(Date(expense.expenseDate))} • ${expense.recordedBy.ifBlank { "Admin" }}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (expense.notes.isNotBlank()) {
                    Text(
                        text = expense.notes,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = if (masked) "-Rp ••••••" else "-${EscPosHelper.formatRupiah(expense.amount)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = DangerRed,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("btn_edit_expense_${expense.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit pengeluaran ${expense.title}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("btn_delete_expense_${expense.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus pengeluaran ${expense.title}",
                        tint = DangerRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpenseEmptyStateCard(
    hasActiveFilter: Boolean,
    onAddClick: () -> Unit,
    onResetFilter: () -> Unit
) {
    CrispCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasActiveFilter) "Tidak Ada Pengeluaran yang Cocok" else "Belum Ada Catatan Pengeluaran",
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasActiveFilter) "Ubah kata kunci atau reset filter untuk melihat catatan lainnya."
                else "Catat biaya operasional ISP seperti bandwidth, listrik, kabel, atau gaji teknisi.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasActiveFilter) {
                OutlinedButton(
                    onClick = onResetFilter,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_expense_empty_reset_filter")
                ) {
                    Text("Reset Filter", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_empty_add_expense")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Pengeluaran Pertama", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
