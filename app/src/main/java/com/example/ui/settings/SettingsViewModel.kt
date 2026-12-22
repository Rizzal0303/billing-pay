package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.printer.EscPosHelper
import com.example.printer.PairedPrinter
import com.example.printer.PrinterStatus
import com.example.ui.settings.reports.DailyChartPoint
import com.example.ui.settings.reports.PeriodFilterState
import com.example.ui.settings.reports.ReportExportHelper
import com.example.ui.settings.reports.ReportPeriodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

import com.example.data.local.entity.BillEntity
import com.example.ui.settings.reports.DailyFinancialRow
import com.example.ui.settings.reports.PackageRevenueBreakdown
import com.example.ui.settings.reports.ReportCalculator
import com.example.ui.settings.reports.StaffRevenueBreakdown

data class FinancialReportData(
    val totalRevenue: Long = 0,
    val totalExpenses: Long = 0,
    val expenseCount: Int = 0,
    val todayExpenses: Long = 0,
    val netProfit: Long = 0,
    val profitMarginPercent: Int? = null,
    val transactionCount: Int = 0,
    val cashTotal: Long = 0,
    val transferTotal: Long = 0,
    val qrisTotal: Long = 0,
    val basePackageTotal: Long = 0,
    val adminFeeTotal: Long = 0,
    val discountTotal: Long = 0,
    val depositedCashTotal: Long = 0,
    val undepositedCashTotal: Long = 0,
    val nonCashTotal: Long = 0,
    val averagePerTransaction: Long = 0,
    val dailyAverageRevenue: Long = 0,
    val activeDaysCount: Int = 0,
    val periodDaysSpan: Int = 1,
    val todayRevenue: Long = 0,
    val todayTransactionCount: Int = 0,
    val yesterdayRevenue: Long = 0,
    val dailyDeltaPercent: Int? = null,
    val previousPeriodRevenue: Long = 0,
    val periodDeltaPercent: Int? = null,
    val unpaidBillCount: Int = 0,
    val unpaidBillTotal: Long = 0,
    val staffBreakdown: Map<String, Long> = emptyMap(),
    val staffDetails: List<StaffRevenueBreakdown> = emptyList(),
    val packageDetails: List<PackageRevenueBreakdown> = emptyList(),
    val dailyBreakdown: List<DailyFinancialRow> = emptyList(),
    val bestDay: DailyFinancialRow? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val chartPoints: List<DailyChartPoint> = emptyList(),
    val peakPoint: DailyChartPoint? = null
)

data class SettingsUiState(
    val currentTab: Int = -1, // -1: Hub Overview, 0: Printer, 1: Paket Internet, 2: Staff, 3: Laporan
    // Printer Settings
    val businessName: String = "",
    val businessAddress: String = "",
    val businessPhone: String = "",
    val footerMessage: String = "",
    val receiptTemplate: String = "MODERN",
    val isAutoCutEnabled: Boolean = false,
    val feedLines: Int = 0,
    val pairedPrinters: List<PairedPrinter> = emptyList(),
    val selectedPrinterMac: String? = null,
    val selectedPrinterName: String? = null,
    val printerStatus: PrinterStatus = PrinterStatus.Idle,
    // Master Packages
    val packages: List<PackagePlanEntity> = emptyList(),
    val editingPackage: PackagePlanEntity? = null,
    val isPackageDialogOpen: Boolean = false,
    // Master Staff
    val staffList: List<StaffEntity> = emptyList(),
    val editingStaff: StaffEntity? = null,
    val isStaffDialogOpen: Boolean = false,
    // Expenses & Expense Categories (Admin only)
    val expenses: List<ExpenseEntity> = emptyList(),
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expensePeriodFilter: PeriodFilterState = PeriodFilterState(type = ReportPeriodType.MONTHLY, offset = 0),
    // Financial Reports & Period Filter
    val reportData: FinancialReportData = FinancialReportData(),
    val periodFilter: PeriodFilterState = PeriodFilterState(type = ReportPeriodType.MONTHLY, offset = 0),
    val selectedChartPoint: DailyChartPoint? = null,
    val currentPeriod: String = "",
    val customerCount: Int = 0,
    // MySQL Server REST API Settings
    val mysqlApiUrl: String = "",
    val mysqlPublicUrl: String = "",
    val mysqlLocalUrl: String = "",
    val mysqlEndpointMode: String = "AUTO",
    val activeEndpointSummary: String = "",
    val isSpeedTesting: Boolean = false,
    val speedTestResult: String? = null,
    val mysqlApiKey: String = "",
    val mysqlAutoSync: Boolean = true,
    val mysqlLastSyncTime: String = "",
    val mysqlLastSyncStatus: String = "",
    val isUsingEmbeddedDefaults: Boolean = false,
    val isMysqlTesting: Boolean = false,
    val isMysqlSyncing: Boolean = false,
    val pendingSyncCount: Int = 0,
    // Local File Backup & Restore
    val isExportingBackup: Boolean = false,
    val isRestoringBackup: Boolean = false,
    val lastBackupFileName: String = "",
    val lastBackupTime: String = "",
    val lastBackupSize: String = "",
    val lastBackupRecordCount: String = "",
    val lastExportedFile: java.io.File? = null,
    val backupFolderUri: String? = null,
    val backupFolderLabel: String = "",
    val isBackupFolderPermissionLost: Boolean = false,
    val exportedBackups: List<com.example.util.BackupFileEntry> = emptyList(),
    val isLoadingBackupFiles: Boolean = false,
    val lastExportedBackupEntry: com.example.util.BackupFileEntry? = null,
    // QRIS & GoPay Merchant
    val qrisConfig: com.example.data.qris.QrisConfig = com.example.data.qris.QrisConfig()
)

class SettingsViewModel(
    val repository: BillingRepository,
    private val printerManager: BluetoothPrinterManager,
    private val mysqlSyncManager: com.example.data.sync.MysqlSyncManager? = null,
    val qrisManager: com.example.data.qris.QrisManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
        observeData()
    }

    private fun loadSettings() {
        val currentQris = qrisManager?.loadConfig() ?: com.example.data.qris.QrisConfig()
        _uiState.update {
            it.copy(
                qrisConfig = currentQris,
                businessName = printerManager.getBusinessName(),
                businessAddress = printerManager.getBusinessAddress(),
                businessPhone = printerManager.getBusinessPhone(),
                footerMessage = printerManager.getFooterMessage(),
                receiptTemplate = printerManager.getReceiptTemplate(),
                isAutoCutEnabled = printerManager.isAutoCutEnabled(),
                feedLines = printerManager.getFeedLines(),
                selectedPrinterMac = printerManager.getSelectedPrinterAddress(),
                selectedPrinterName = printerManager.getSelectedPrinterName(),
                currentPeriod = repository.getCurrentMonthPeriod(),
                mysqlApiUrl = mysqlSyncManager?.getApiUrl() ?: "",
                mysqlPublicUrl = mysqlSyncManager?.getPublicApiUrl() ?: "",
                mysqlLocalUrl = mysqlSyncManager?.getLocalApiUrl() ?: "",
                mysqlEndpointMode = mysqlSyncManager?.getEndpointMode() ?: "AUTO",
                activeEndpointSummary = mysqlSyncManager?.activeEndpointInfoState?.value?.statusDescription ?: "",
                mysqlApiKey = mysqlSyncManager?.getApiKey() ?: "",
                mysqlAutoSync = mysqlSyncManager?.isAutoSyncEnabled() ?: true,
                mysqlLastSyncTime = mysqlSyncManager?.getLastSyncFormatted() ?: "",
                mysqlLastSyncStatus = mysqlSyncManager?.getLastSyncStatus() ?: "Belum dikonfigurasi",
                isUsingEmbeddedDefaults = false
            )
        }
        com.example.util.WhatsAppTemplateManager.getConfig(printerManager.getAppContext())
        refreshPairedPrinters()
    }

    private var cachedAllTransactions: List<TransactionEntity> = emptyList()
    private var cachedUnpaidBills: List<BillEntity> = emptyList()
    private var cachedAllExpenses: List<ExpenseEntity> = emptyList()
    private var reportCalcJob: Job? = null

    private fun observeData() {
        mysqlSyncManager?.let { sync ->
            viewModelScope.launch {
                sync.activeEndpointInfoState.collect { info ->
                    _uiState.update { it.copy(activeEndpointSummary = info.statusDescription) }
                }
            }
        }

        viewModelScope.launch {
            repository.totalCustomerCount.collect { count ->
                _uiState.update { it.copy(customerCount = count) }
            }
        }

        viewModelScope.launch {
            repository.pendingSyncCount.collect { count ->
                _uiState.update { it.copy(pendingSyncCount = count) }
            }
        }

        viewModelScope.launch {
            repository.allPlans.collect { list ->
                _uiState.update { it.copy(packages = list) }
            }
        }

        viewModelScope.launch {
            repository.allStaff.collect { list ->
                _uiState.update { it.copy(staffList = list) }
            }
        }

        viewModelScope.launch {
            repository.allTransactions.conflate().collect { transactions ->
                cachedAllTransactions = transactions
                recalculateReportData()
            }
        }

        viewModelScope.launch {
            repository.unpaidBills.conflate().collect { bills ->
                cachedUnpaidBills = bills
                recalculateReportData()
            }
        }

        viewModelScope.launch {
            repository.allExpenses.conflate().collect { expenses ->
                cachedAllExpenses = expenses
                _uiState.update { it.copy(expenses = expenses) }
                recalculateReportData()
            }
        }

        viewModelScope.launch {
            repository.allExpenseCategories.collect { categories ->
                _uiState.update { it.copy(expenseCategories = categories) }
            }
        }

        viewModelScope.launch {
            printerManager.printerStatus.collect { status ->
                _uiState.update { it.copy(printerStatus = status) }
            }
        }

        qrisManager?.let { qm ->
            viewModelScope.launch {
                qm.configState.collect { cfg ->
                    _uiState.update { it.copy(qrisConfig = cfg) }
                }
            }
        }

        viewModelScope.launch {
            repository.appSettings.collect { settings ->
                if (settings != null) {
                    printerManager.syncWithSettings(settings)
                    qrisManager?.syncWithSettings(settings)
                    _uiState.update {
                        it.copy(
                            businessName = settings.businessName,
                            businessAddress = settings.businessAddress,
                            businessPhone = settings.businessPhone,
                            footerMessage = settings.footerMessage,
                            receiptTemplate = settings.receiptTemplate,
                            feedLines = settings.feedLines,
                            selectedPrinterMac = settings.printerMacAddress ?: it.selectedPrinterMac,
                            selectedPrinterName = settings.printerName ?: it.selectedPrinterName,
                            qrisConfig = it.qrisConfig.copy(
                                rawPayload = settings.qrisRawPayload,
                                merchantName = settings.qrisMerchantName,
                                merchantCity = settings.qrisMerchantCity,
                                nmid = settings.qrisNmid,
                                isCustomUploaded = settings.qrisIsCustom,
                                imagePath = settings.qrisImagePath
                            )
                        )
                    }
                }
            }
        }
    }

    fun setPeriodFilterType(type: ReportPeriodType) {
        _uiState.update {
            it.copy(
                periodFilter = it.periodFilter.copy(type = type, offset = 0),
                selectedChartPoint = null
            )
        }
        recalculateReportData()
    }

    fun navigatePeriodOffset(delta: Int) {
        _uiState.update {
            val newOffset = it.periodFilter.offset + delta
            it.copy(
                periodFilter = it.periodFilter.copy(offset = newOffset),
                selectedChartPoint = null
            )
        }
        recalculateReportData()
    }

    fun resetPeriodToCurrent() {
        _uiState.update {
            it.copy(
                periodFilter = it.periodFilter.copy(offset = 0),
                selectedChartPoint = null
            )
        }
        recalculateReportData()
    }

    fun setSelectedChartPoint(point: DailyChartPoint?) {
        _uiState.update { it.copy(selectedChartPoint = point) }
    }

    fun inspectDay(timestampMillis: Long) {
        if (timestampMillis <= 0L) return
        val dayOffset = ReportCalculator.calculateDayOffsetFromNow(timestampMillis)
        _uiState.update {
            it.copy(
                periodFilter = PeriodFilterState(type = ReportPeriodType.DAILY, offset = dayOffset),
                selectedChartPoint = null
            )
        }
        recalculateReportData()
    }

    fun printCurrentPeriodReport(printedBy: String = "Admin", onResult: (Boolean, String) -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            val res = ReportExportHelper.printThermalReport(
                printerManager = printerManager,
                businessName = state.businessName,
                periodTitle = state.periodFilter.getDisplayRangeTitle(),
                periodType = state.periodFilter.type,
                reportData = state.reportData,
                printedBy = printedBy
            )
            res.fold(
                onSuccess = { onResult(true, "Laporan berhasil dicetak ke printer") },
                onFailure = { err -> onResult(false, err.localizedMessage ?: "Gagal mencetak laporan") }
            )
        }
    }

    private fun recalculateReportData() {
        val filter = _uiState.value.periodFilter
        val trxSnapshot = cachedAllTransactions
        val billsSnapshot = cachedUnpaidBills
        val expensesSnapshot = cachedAllExpenses
        reportCalcJob?.cancel()
        reportCalcJob = viewModelScope.launch(Dispatchers.Default) {
            val calculated = ReportCalculator.calculate(
                allTransactions = trxSnapshot,
                unpaidBills = billsSnapshot,
                filter = filter,
                allExpenses = expensesSnapshot
            )
            _uiState.update {
                it.copy(reportData = calculated)
            }
        }
    }

    // --- Expense Period Filter & CRUD (Admin only) ---

    fun setExpensePeriodFilterType(type: ReportPeriodType) {
        _uiState.update {
            it.copy(expensePeriodFilter = it.expensePeriodFilter.copy(type = type, offset = 0))
        }
    }

    fun navigateExpensePeriodOffset(delta: Int) {
        _uiState.update {
            it.copy(expensePeriodFilter = it.expensePeriodFilter.copy(offset = it.expensePeriodFilter.offset + delta))
        }
    }

    fun resetExpensePeriodToCurrent() {
        _uiState.update {
            it.copy(expensePeriodFilter = it.expensePeriodFilter.copy(offset = 0))
        }
    }

    fun saveExpense(
        existing: ExpenseEntity?,
        title: String,
        category: ExpenseCategoryEntity,
        amount: Long,
        paymentMethod: String,
        expenseDate: Long,
        notes: String,
        recordedBy: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            onComplete(false, "Judul pengeluaran wajib diisi")
            return
        }
        if (amount <= 0L) {
            onComplete(false, "Nominal pengeluaran harus lebih dari Rp 0")
            return
        }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                if (existing == null) {
                    val entity = ExpenseEntity(
                        title = cleanTitle,
                        categoryId = category.id,
                        categoryName = category.name,
                        categoryColorHex = category.colorHex,
                        amount = amount,
                        paymentMethod = paymentMethod.uppercase(),
                        expenseDate = expenseDate,
                        notes = notes.trim(),
                        recordedBy = recordedBy.ifBlank { "Admin" },
                        createdAt = now,
                        updatedAt = now
                    )
                    val id = repository.insertExpense(entity)
                    if (id > 0L) {
                        onComplete(true, "Catatan pengeluaran berhasil ditambahkan")
                    } else {
                        onComplete(false, "Gagal menyimpan catatan pengeluaran")
                    }
                } else {
                    val updated = existing.copy(
                        title = cleanTitle,
                        categoryId = category.id,
                        categoryName = category.name,
                        categoryColorHex = category.colorHex,
                        amount = amount,
                        paymentMethod = paymentMethod.uppercase(),
                        expenseDate = expenseDate,
                        notes = notes.trim(),
                        updatedAt = now
                    )
                    repository.updateExpense(updated)
                    onComplete(true, "Catatan pengeluaran berhasil diperbarui")
                }
            } catch (e: Exception) {
                onComplete(false, e.localizedMessage ?: "Gagal menyimpan pengeluaran")
            }
        }
    }

    fun deleteExpense(
        expense: ExpenseEntity,
        onComplete: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.deleteExpense(expense)
                onComplete(true, "Catatan pengeluaran dihapus")
            } catch (e: Exception) {
                onComplete(false, e.localizedMessage ?: "Gagal menghapus pengeluaran")
            }
        }
    }

    fun saveExpenseCategory(
        existing: ExpenseCategoryEntity?,
        name: String,
        iconKey: String,
        colorHex: String,
        onComplete: (Boolean, String, Long?) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            onComplete(false, "Nama kategori wajib diisi", null)
            return
        }
        val duplicate = _uiState.value.expenseCategories.any {
            it.name.equals(cleanName, ignoreCase = true) && (existing == null || it.id != existing.id)
        }
        if (duplicate) {
            onComplete(false, "Kategori \"$cleanName\" sudah ada", null)
            return
        }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                if (existing == null) {
                    val entity = ExpenseCategoryEntity(
                        name = cleanName,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        isDefault = false,
                        updatedAt = now
                    )
                    val newId = repository.insertExpenseCategory(entity)
                    onComplete(true, "Kategori \"$cleanName\" ditambahkan", newId)
                } else {
                    val updated = existing.copy(
                        name = cleanName,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        updatedAt = now
                    )
                    repository.updateExpenseCategory(updated)
                    onComplete(true, "Kategori \"$cleanName\" diperbarui", updated.id)
                }
            } catch (e: Exception) {
                onComplete(false, e.localizedMessage ?: "Gagal menyimpan kategori", null)
            }
        }
    }

    fun deleteExpenseCategory(
        category: ExpenseCategoryEntity,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (category.isDefault) {
            onComplete(false, "Kategori bawaan ISP tidak dapat dihapus")
            return
        }
        viewModelScope.launch {
            try {
                repository.deleteExpenseCategory(category)
                onComplete(true, "Kategori \"${category.name}\" dihapus")
            } catch (e: Exception) {
                onComplete(false, e.localizedMessage ?: "Gagal menghapus kategori")
            }
        }
    }

    fun setTab(tab: Int) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun refreshPairedPrinters() {
        viewModelScope.launch(Dispatchers.IO) {
            val paired = printerManager.getPairedPrinters()
            _uiState.update { it.copy(pairedPrinters = paired) }
        }
    }

    fun savePrinterConfig(
        name: String,
        address: String,
        phone: String,
        footer: String,
        template: String
    ) {
        printerManager.setBusinessName(name)
        printerManager.setBusinessAddress(address)
        printerManager.setBusinessPhone(phone)
        printerManager.setFooterMessage(footer)
        printerManager.setReceiptTemplate(template)
        _uiState.update {
            it.copy(
                businessName = name,
                businessAddress = address,
                businessPhone = phone,
                footerMessage = footer,
                receiptTemplate = template
            )
        }
        viewModelScope.launch {
            repository.savePrinterSettings(
                businessName = name,
                businessAddress = address,
                businessPhone = phone,
                footerMessage = footer,
                receiptTemplate = template,
                feedLines = _uiState.value.feedLines,
                isAutoCut = _uiState.value.isAutoCutEnabled,
                printerMac = _uiState.value.selectedPrinterMac,
                printerName = _uiState.value.selectedPrinterName
            )
        }
    }

    fun selectPrinter(printer: PairedPrinter) {
        printerManager.setSelectedPrinter(printer.name, printer.address)
        _uiState.update {
            it.copy(
                selectedPrinterMac = printer.address,
                selectedPrinterName = printer.name
            )
        }
        viewModelScope.launch {
            repository.savePrinterSettings(
                businessName = _uiState.value.businessName,
                businessAddress = _uiState.value.businessAddress,
                businessPhone = _uiState.value.businessPhone,
                footerMessage = _uiState.value.footerMessage,
                receiptTemplate = _uiState.value.receiptTemplate,
                feedLines = _uiState.value.feedLines,
                isAutoCut = _uiState.value.isAutoCutEnabled,
                printerMac = printer.address,
                printerName = printer.name
            )
        }
    }

    fun setAutoCut(enabled: Boolean) {
        printerManager.setAutoCutEnabled(enabled)
        _uiState.update { it.copy(isAutoCutEnabled = enabled) }
        viewModelScope.launch {
            repository.savePrinterSettings(
                businessName = _uiState.value.businessName,
                businessAddress = _uiState.value.businessAddress,
                businessPhone = _uiState.value.businessPhone,
                footerMessage = _uiState.value.footerMessage,
                receiptTemplate = _uiState.value.receiptTemplate,
                feedLines = _uiState.value.feedLines,
                isAutoCut = enabled,
                printerMac = _uiState.value.selectedPrinterMac,
                printerName = _uiState.value.selectedPrinterName
            )
        }
    }

    fun setFeedLines(lines: Int) {
        val clamped = lines.coerceIn(0, 5)
        printerManager.setFeedLines(clamped)
        _uiState.update { it.copy(feedLines = clamped) }
        viewModelScope.launch {
            repository.savePrinterSettings(
                businessName = _uiState.value.businessName,
                businessAddress = _uiState.value.businessAddress,
                businessPhone = _uiState.value.businessPhone,
                footerMessage = _uiState.value.footerMessage,
                receiptTemplate = _uiState.value.receiptTemplate,
                feedLines = clamped,
                isAutoCut = _uiState.value.isAutoCutEnabled,
                printerMac = _uiState.value.selectedPrinterMac,
                printerName = _uiState.value.selectedPrinterName
            )
        }
    }

    fun printTestReceipt() {
        val testData = EscPosHelper.ReceiptData(
            businessName = _uiState.value.businessName,
            businessAddress = _uiState.value.businessAddress,
            businessPhone = _uiState.value.businessPhone,
            invoiceNo = "TEST-PRINT-58MM",
            customerName = "PELANGGAN UJI COBA",
            customerCode = "WIFI-TEST",
            packageName = "Paket Family 20 Mbps",
            odpLocation = "ODP-TEST Port 1",
            period = _uiState.value.currentPeriod,
            monthlyFee = 175000,
            adminFee = 2500,
            discount = 0,
            totalAmount = 177500,
            paymentMethod = "TUNAI",
            cashierName = "Admin Netplus Billing",
            template = _uiState.value.receiptTemplate,
            footerMessage = "UJI COBA CETAK STRUK THERMAL 58MM BERHASIL!"
        )

        viewModelScope.launch {
            printerManager.printReceipt(testData)
        }
    }

    // Master Packages CRUD
    fun openAddPackageDialog() {
        _uiState.update { it.copy(isPackageDialogOpen = true, editingPackage = null) }
    }

    fun openEditPackageDialog(plan: PackagePlanEntity) {
        _uiState.update { it.copy(isPackageDialogOpen = true, editingPackage = plan) }
    }

    fun closePackageDialog() {
        _uiState.update { it.copy(isPackageDialogOpen = false, editingPackage = null) }
    }

    fun savePackage(name: String, speed: Int, price: Long, desc: String) {
        viewModelScope.launch {
            val editing = _uiState.value.editingPackage
            if (editing != null) {
                repository.updatePlan(editing.copy(name = name, speedMbps = speed, price = price, description = desc))
            } else {
                repository.insertPlan(PackagePlanEntity(name = name, speedMbps = speed, price = price, description = desc))
            }
            closePackageDialog()
        }
    }

    fun deletePackage(plan: PackagePlanEntity) {
        viewModelScope.launch {
            repository.deletePlan(plan)
        }
    }

    // Master Staff CRUD
    fun openAddStaffDialog() {
        _uiState.update { it.copy(isStaffDialogOpen = true, editingStaff = null) }
    }

    fun openEditStaffDialog(staff: StaffEntity) {
        _uiState.update { it.copy(isStaffDialogOpen = true, editingStaff = staff) }
    }

    fun closeStaffDialog() {
        _uiState.update { it.copy(isStaffDialogOpen = false, editingStaff = null) }
    }

    fun saveStaff(username: String, name: String, role: String, phone: String, pin: String) {
        viewModelScope.launch {
            val editing = _uiState.value.editingStaff
            if (editing != null) {
                repository.updateStaff(editing.copy(username = username, name = name, role = role, phone = phone, pin = pin))
            } else {
                repository.insertStaff(StaffEntity(username = username, name = name, role = role, phone = phone, pin = pin))
            }
            closeStaffDialog()
        }
    }

    fun deleteStaff(staff: StaffEntity) {
        viewModelScope.launch {
            repository.deleteStaff(staff)
        }
    }

    fun updateStaffPin(staffId: Long, newPin: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val staff = repository.getStaffById(staffId) ?: return@launch
            repository.updateStaff(staff.copy(pin = newPin))
            onComplete()
        }
    }

    fun updateStaffProfile(
        staff: StaffEntity,
        name: String,
        username: String,
        phone: String,
        pin: String,
        onComplete: (StaffEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val finalPin = if (pin.isNotBlank()) pin.trim() else staff.pin
            val updated = staff.copy(
                name = name.trim(),
                username = username.trim(),
                phone = phone.trim(),
                pin = finalPin
            )
            repository.updateStaff(updated)
            onComplete(updated)
        }
    }

    // MySQL Server Settings & Sync
    fun saveMysqlSettings(url: String, key: String, autoSync: Boolean) {
        val sync = mysqlSyncManager
        sync?.apply {
            setApiUrl(url)
            setApiKey(key)
            setAutoSyncEnabled(autoSync)
        }
        val activeUrl = sync?.getApiUrl() ?: url.trim()
        val activeKey = sync?.getApiKey() ?: key.trim()
        val isEmbedded = sync?.isUsingEmbeddedDefaults() ?: false
        _uiState.update {
            it.copy(
                mysqlApiUrl = activeUrl,
                mysqlPublicUrl = activeUrl,
                mysqlLocalUrl = "",
                mysqlApiKey = activeKey,
                mysqlAutoSync = autoSync,
                isUsingEmbeddedDefaults = isEmbedded
            )
        }
        if (activeUrl.isNotBlank() && sync != null) {
            viewModelScope.launch {
                sync.performFullAutoSync()
                _uiState.update {
                    it.copy(
                        mysqlLastSyncTime = sync.getLastSyncFormatted(),
                        mysqlLastSyncStatus = sync.getLastSyncStatus(),
                        activeEndpointSummary = "Server: $activeUrl",
                        isUsingEmbeddedDefaults = sync.isUsingEmbeddedDefaults()
                    )
                }
            }
        }
    }

    fun saveMysqlDualSettings(
        publicUrl: String,
        localUrl: String,
        mode: String,
        key: String,
        autoSync: Boolean
    ) {
        // Forwarding call to unified saveMysqlSettings
        val primaryUrl = publicUrl.ifBlank { localUrl }
        saveMysqlSettings(primaryUrl, key, autoSync)
    }

    fun resetMysqlToEmbeddedDefaults(onFinished: () -> Unit = {}) {
        val sync = mysqlSyncManager ?: return
        sync.resetToEmbeddedDefaults()
        _uiState.update {
            it.copy(
                mysqlApiUrl = sync.getApiUrl(),
                mysqlPublicUrl = sync.getPublicApiUrl(),
                mysqlLocalUrl = "",
                mysqlEndpointMode = "PUBLIC",
                mysqlApiKey = sync.getApiKey(),
                isUsingEmbeddedDefaults = false,
                activeEndpointSummary = "Konfigurasi REST API dikosongkan"
            )
        }
        onFinished()
    }

    fun runDualSpeedTest(
        publicUrl: String,
        localUrl: String,
        key: String,
        onResult: (com.example.data.sync.MysqlSyncManager.DualEndpointTestResult) -> Unit
    ) {
        val sync = mysqlSyncManager ?: return
        _uiState.update { it.copy(isSpeedTesting = true) }
        viewModelScope.launch {
            val res = sync.testDualEndpoints(localUrlInput = localUrl, publicUrlInput = publicUrl, keyInput = key)
            _uiState.update {
                it.copy(
                    isSpeedTesting = false,
                    speedTestResult = res.summary,
                    activeEndpointSummary = res.summary,
                    mysqlApiUrl = res.fastestUrl
                )
            }
            onResult(res)
        }
    }

    fun testMysqlConnection(url: String, key: String, onResult: (Boolean, String) -> Unit) {
        val sync = mysqlSyncManager ?: run {
            onResult(false, "Modul MySQL Sync belum siap")
            return
        }
        _uiState.update { it.copy(isMysqlTesting = true) }
        viewModelScope.launch {
            val res = sync.testConnection(url, key)
            _uiState.update { it.copy(isMysqlTesting = false) }
            res.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { err -> onResult(false, err.localizedMessage ?: err.message ?: "Koneksi gagal") }
            )
        }
    }

    fun uploadAllToMysql(onResult: (Boolean, String) -> Unit) {
        val sync = mysqlSyncManager ?: run {
            onResult(false, "Modul MySQL Sync belum siap")
            return
        }
        _uiState.update { it.copy(isMysqlSyncing = true) }
        viewModelScope.launch {
            val res = sync.uploadAllToMysql()
            _uiState.update {
                it.copy(
                    isMysqlSyncing = false,
                    mysqlLastSyncTime = sync.getLastSyncFormatted(),
                    mysqlLastSyncStatus = sync.getLastSyncStatus()
                )
            }
            res.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { err -> onResult(false, err.localizedMessage ?: err.message ?: "Upload gagal") }
            )
        }
    }

    fun downloadAllFromMysql(onResult: (Boolean, String) -> Unit) {
        val sync = mysqlSyncManager ?: run {
            onResult(false, "Modul MySQL Sync belum siap")
            return
        }
        _uiState.update { it.copy(isMysqlSyncing = true) }
        viewModelScope.launch {
            val res = sync.downloadAllFromMysql()
            _uiState.update {
                it.copy(
                    isMysqlSyncing = false,
                    mysqlLastSyncTime = sync.getLastSyncFormatted(),
                    mysqlLastSyncStatus = sync.getLastSyncStatus()
                )
            }
            res.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { err -> onResult(false, err.localizedMessage ?: err.message ?: "Download gagal") }
            )
        }
    }

    fun triggerFullAutoSync(
        forceFullReconcile: Boolean = false,
        onResult: (Boolean, String) -> Unit
    ) {
        val sync = mysqlSyncManager ?: run {
            onResult(false, "Modul MySQL Sync belum siap")
            return
        }
        _uiState.update { it.copy(isMysqlSyncing = true) }
        viewModelScope.launch {
            val res = sync.performFullAutoSync(force = true, forceFullReconcile = forceFullReconcile)
            _uiState.update {
                it.copy(
                    isMysqlSyncing = false,
                    mysqlLastSyncTime = sync.getLastSyncFormatted(),
                    mysqlLastSyncStatus = sync.getLastSyncStatus()
                )
            }
            res.fold(
                onSuccess = { msg -> onResult(true, msg) },
                onFailure = { err -> onResult(false, err.localizedMessage ?: err.message ?: "Sinkronisasi gagal") }
            )
        }
    }

    // -------------------------------------------------------------
    // LOCAL BACKUP & RESTORE METHODS
    // -------------------------------------------------------------
    private fun buildCurrentAppSettingsBackup(): com.example.util.AppSettingsBackup {
        val qris = _uiState.value.qrisConfig
        return com.example.util.AppSettingsBackup(
            businessName = printerManager.getBusinessName(),
            businessAddress = printerManager.getBusinessAddress(),
            businessPhone = printerManager.getBusinessPhone(),
            footerMessage = printerManager.getFooterMessage(),
            receiptTemplate = printerManager.getReceiptTemplate(),
            feedLines = printerManager.getFeedLines(),
            isAutoCutEnabled = _uiState.value.isAutoCutEnabled,
            printerMacAddress = _uiState.value.selectedPrinterMac,
            printerName = _uiState.value.selectedPrinterName,
            qrisRawPayload = qris.rawPayload,
            qrisMerchantName = qris.merchantName,
            qrisMerchantCity = qris.merchantCity,
            qrisNmid = qris.nmid,
            qrisIsCustom = qris.isCustomUploaded,
            mysqlPublicUrl = mysqlSyncManager?.getPublicApiUrl() ?: "",
            mysqlApiKey = mysqlSyncManager?.getApiKey() ?: "",
            waDueTemplate = com.example.util.WhatsAppTemplateManager.getConfig(printerManager.getAppContext()).dueReminderTemplate,
            waReceiptTemplate = com.example.util.WhatsAppTemplateManager.getConfig(printerManager.getAppContext()).paymentReceiptTemplate
        )
    }

    fun loadBackupFolderAndFiles(context: android.content.Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBackupFiles = true) }
            val savedFolder = withContext(Dispatchers.IO) {
                com.example.util.BackupRestoreHelper.getSavedBackupFolder(context)
            }
            if (savedFolder == null) {
                _uiState.update {
                    it.copy(
                        backupFolderUri = null,
                        backupFolderLabel = "",
                        isBackupFolderPermissionLost = false,
                        exportedBackups = emptyList(),
                        isLoadingBackupFiles = false
                    )
                }
                return@launch
            }
            if (!savedFolder.isPermissionValid) {
                _uiState.update {
                    it.copy(
                        backupFolderUri = null,
                        backupFolderLabel = savedFolder.label,
                        isBackupFolderPermissionLost = true,
                        exportedBackups = emptyList(),
                        isLoadingBackupFiles = false
                    )
                }
                return@launch
            }
            val listResult = com.example.util.BackupRestoreHelper.listBackupFilesInFolder(
                context = context,
                treeUri = android.net.Uri.parse(savedFolder.uriString)
            )
            listResult.fold(
                onSuccess = { entries ->
                    _uiState.update {
                        it.copy(
                            backupFolderUri = savedFolder.uriString,
                            backupFolderLabel = savedFolder.label,
                            isBackupFolderPermissionLost = false,
                            exportedBackups = entries,
                            isLoadingBackupFiles = false
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            backupFolderUri = null,
                            backupFolderLabel = savedFolder.label,
                            isBackupFolderPermissionLost = true,
                            exportedBackups = emptyList(),
                            isLoadingBackupFiles = false
                        )
                    }
                }
            )
        }
    }

    fun onBackupFolderSelected(
        context: android.content.Context,
        treeUri: android.net.Uri,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBackupFiles = true) }
            val saved = withContext(Dispatchers.IO) {
                com.example.util.BackupRestoreHelper.saveBackupFolderTreeUri(context, treeUri)
            }
            if (!saved.isPermissionValid) {
                _uiState.update {
                    it.copy(
                        backupFolderUri = null,
                        backupFolderLabel = saved.label,
                        isBackupFolderPermissionLost = true,
                        exportedBackups = emptyList(),
                        isLoadingBackupFiles = false
                    )
                }
                onComplete(false, "Izin akses folder tidak diberikan.")
                return@launch
            }
            val files = com.example.util.BackupRestoreHelper.listBackupFilesInFolder(context, treeUri)
                .getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    backupFolderUri = saved.uriString,
                    backupFolderLabel = saved.label,
                    isBackupFolderPermissionLost = false,
                    exportedBackups = files,
                    isLoadingBackupFiles = false
                )
            }
            onComplete(true, saved.label)
        }
    }

    fun exportBackupToSelectedFolder(
        context: android.content.Context,
        onResult: (Boolean, String, com.example.util.BackupFileEntry?) -> Unit
    ) {
        if (_uiState.value.isExportingBackup) return
        val folderUriString = _uiState.value.backupFolderUri
        if (folderUriString.isNullOrBlank()) {
            onResult(false, "Pilih folder tujuan terlebih dahulu.", null)
            return
        }
        _uiState.update { it.copy(isExportingBackup = true) }

        viewModelScope.launch {
            val treeUri = android.net.Uri.parse(folderUriString)
            val res = com.example.util.BackupRestoreHelper.exportDatabaseToFolder(
                context = context,
                treeUri = treeUri,
                repository = repository,
                businessName = _uiState.value.businessName.ifBlank { "Netplus Billing" },
                appSettings = buildCurrentAppSettingsBackup()
            )
            res.fold(
                onSuccess = { entry ->
                    val sizeKb = String.format(Locale.US, "%.1f KB", entry.sizeBytes / 1024.0)
                    val timeStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID")).format(Date())
                    val refreshedFiles = com.example.util.BackupRestoreHelper.listBackupFilesInFolder(context, treeUri)
                        .getOrElse { listOf(entry) + _uiState.value.exportedBackups.filterNot { it.uriString == entry.uriString } }
                    _uiState.update {
                        it.copy(
                            isExportingBackup = false,
                            lastExportedBackupEntry = entry,
                            lastBackupFileName = entry.name,
                            lastBackupTime = timeStr,
                            lastBackupSize = sizeKb,
                            exportedBackups = refreshedFiles
                        )
                    }
                    onResult(true, "✓ File cadangan berhasil dibuat: ${entry.name} ($sizeKb)", entry)
                },
                onFailure = { err ->
                    val savedCheck = withContext(Dispatchers.IO) {
                        com.example.util.BackupRestoreHelper.getSavedBackupFolder(context)
                    }
                    val permLost = savedCheck == null || !savedCheck.isPermissionValid
                    _uiState.update {
                        it.copy(
                            isExportingBackup = false,
                            backupFolderUri = if (permLost) null else it.backupFolderUri,
                            isBackupFolderPermissionLost = permLost,
                            exportedBackups = if (permLost) emptyList() else it.exportedBackups
                        )
                    }
                    onResult(false, "Gagal mengekspor cadangan: ${err.localizedMessage ?: err.message}", null)
                }
            )
        }
    }

    fun readBackupEntryForRestore(
        context: android.content.Context,
        entry: com.example.util.BackupFileEntry,
        onResult: (Result<com.example.util.BackupPayload>) -> Unit
    ) {
        viewModelScope.launch {
            val res = com.example.util.BackupRestoreHelper.readBackupFromUri(
                context = context,
                uri = android.net.Uri.parse(entry.uriString)
            )
            onResult(res)
        }
    }

    fun deleteBackupEntry(
        context: android.content.Context,
        entry: com.example.util.BackupFileEntry,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = com.example.util.BackupRestoreHelper.deleteBackupDocument(
                context = context,
                uri = android.net.Uri.parse(entry.uriString)
            )
            res.fold(
                onSuccess = {
                    val folderUriStr = _uiState.value.backupFolderUri
                    val updatedList = if (!folderUriStr.isNullOrBlank()) {
                        com.example.util.BackupRestoreHelper.listBackupFilesInFolder(
                            context = context,
                            treeUri = android.net.Uri.parse(folderUriStr)
                        ).getOrElse { _uiState.value.exportedBackups.filterNot { it.uriString == entry.uriString } }
                    } else {
                        _uiState.value.exportedBackups.filterNot { it.uriString == entry.uriString }
                    }
                    _uiState.update {
                        it.copy(
                            exportedBackups = updatedList,
                            lastExportedBackupEntry = if (it.lastExportedBackupEntry?.uriString == entry.uriString) null else it.lastExportedBackupEntry
                        )
                    }
                    onResult(true, "File ${entry.name} dihapus.")
                },
                onFailure = { err ->
                    onResult(false, err.localizedMessage ?: "Gagal menghapus file cadangan.")
                }
            )
        }
    }

    fun shareBackupEntry(context: android.content.Context, entry: com.example.util.BackupFileEntry) {
        com.example.util.BackupRestoreHelper.shareBackupUri(
            context = context,
            uri = android.net.Uri.parse(entry.uriString),
            fileName = entry.name
        )
    }

    fun exportLocalBackup(
        context: android.content.Context,
        onResult: (Boolean, String, java.io.File?) -> Unit
    ) {
        if (_uiState.value.isExportingBackup) return
        _uiState.update { it.copy(isExportingBackup = true) }

        viewModelScope.launch {
            val res = com.example.util.BackupRestoreHelper.exportDatabaseToJson(
                context = context,
                repository = repository,
                businessName = _uiState.value.businessName.ifBlank { "Netplus Billing" },
                appSettings = buildCurrentAppSettingsBackup()
            )

            res.fold(
                onSuccess = { file ->
                    val sizeKb = String.format(Locale.US, "%.1f KB", file.length() / 1024.0)
                    val timeStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID")).format(Date())
                    _uiState.update {
                        it.copy(
                            isExportingBackup = false,
                            lastExportedFile = file,
                            lastBackupFileName = file.name,
                            lastBackupTime = timeStr,
                            lastBackupSize = sizeKb
                        )
                    }
                    onResult(true, "✓ File cadangan berhasil dibuat: ${file.name} ($sizeKb)", file)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isExportingBackup = false) }
                    onResult(false, "Gagal mengekspor cadangan: ${err.localizedMessage ?: err.message}", null)
                }
            )
        }
    }

    fun shareLastBackup(context: android.content.Context) {
        val lastEntry = _uiState.value.lastExportedBackupEntry
        if (lastEntry != null) {
            shareBackupEntry(context, lastEntry)
            return
        }
        val latestInFolder = _uiState.value.exportedBackups.firstOrNull()
        if (latestInFolder != null) {
            shareBackupEntry(context, latestInFolder)
            return
        }
        val file = _uiState.value.lastExportedFile
        if (file != null && file.exists()) {
            com.example.util.BackupRestoreHelper.shareBackupFile(context, file)
        } else if (!_uiState.value.backupFolderUri.isNullOrBlank()) {
            exportBackupToSelectedFolder(context) { success, _, entry ->
                if (success && entry != null) {
                    shareBackupEntry(context, entry)
                }
            }
        } else {
            exportLocalBackup(context) { success, _, newFile ->
                if (success && newFile != null) {
                    com.example.util.BackupRestoreHelper.shareBackupFile(context, newFile)
                }
            }
        }
    }

    fun restoreLocalBackup(
        payload: com.example.util.BackupPayload,
        cleanReplace: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        if (_uiState.value.isRestoringBackup) return
        _uiState.update { it.copy(isRestoringBackup = true) }

        viewModelScope.launch {
            // Restore Settings if present in payload
            payload.settings?.let { s ->
                if (s.businessName.isNotBlank()) printerManager.setBusinessName(s.businessName)
                if (s.businessAddress.isNotBlank()) printerManager.setBusinessAddress(s.businessAddress)
                if (s.businessPhone.isNotBlank()) printerManager.setBusinessPhone(s.businessPhone)
                if (s.footerMessage.isNotBlank()) printerManager.setFooterMessage(s.footerMessage)
                if (s.receiptTemplate.isNotBlank()) printerManager.setReceiptTemplate(s.receiptTemplate)
                if (s.feedLines in 0..5) printerManager.setFeedLines(s.feedLines)
                if (!s.printerMacAddress.isNullOrBlank()) {
                    printerManager.setSelectedPrinter(s.printerName ?: "Printer Thermal", s.printerMacAddress)
                }

                if (s.qrisRawPayload.isNotBlank()) {
                    repository.saveQrisSettings(
                        rawPayload = s.qrisRawPayload,
                        merchantName = s.qrisMerchantName,
                        merchantCity = s.qrisMerchantCity,
                        nmid = s.qrisNmid,
                        isCustom = s.qrisIsCustom,
                        imagePath = null
                    )
                }

                repository.savePrinterSettings(
                    businessName = s.businessName.ifBlank { printerManager.getBusinessName() },
                    businessAddress = s.businessAddress.ifBlank { printerManager.getBusinessAddress() },
                    businessPhone = s.businessPhone.ifBlank { printerManager.getBusinessPhone() },
                    footerMessage = s.footerMessage.ifBlank { printerManager.getFooterMessage() },
                    receiptTemplate = s.receiptTemplate.ifBlank { printerManager.getReceiptTemplate() },
                    feedLines = s.feedLines,
                    isAutoCut = s.isAutoCutEnabled,
                    printerMac = s.printerMacAddress,
                    printerName = s.printerName
                )

                if (s.mysqlPublicUrl.isNotBlank()) {
                    mysqlSyncManager?.setPublicApiUrl(s.mysqlPublicUrl)
                }
                if (s.mysqlApiKey.isNotBlank()) {
                    mysqlSyncManager?.setApiKey(s.mysqlApiKey)
                }
                if (s.waDueTemplate.isNotBlank() || s.waReceiptTemplate.isNotBlank()) {
                    com.example.util.WhatsAppTemplateManager.saveTemplates(
                        context = printerManager.getAppContext(),
                        dueTemplate = s.waDueTemplate.takeIf { it.isNotBlank() },
                        receiptTemplate = s.waReceiptTemplate.takeIf { it.isNotBlank() }
                    )
                }

                _uiState.update {
                    it.copy(
                        businessName = printerManager.getBusinessName(),
                        businessAddress = printerManager.getBusinessAddress(),
                        businessPhone = printerManager.getBusinessPhone(),
                        footerMessage = printerManager.getFooterMessage(),
                        receiptTemplate = printerManager.getReceiptTemplate(),
                        feedLines = printerManager.getFeedLines(),
                        selectedPrinterMac = s.printerMacAddress ?: it.selectedPrinterMac,
                        selectedPrinterName = s.printerName ?: it.selectedPrinterName,
                        mysqlPublicUrl = mysqlSyncManager?.getPublicApiUrl() ?: it.mysqlPublicUrl,
                        mysqlApiKey = mysqlSyncManager?.getApiKey() ?: it.mysqlApiKey
                    )
                }
            }

            val result = com.example.util.BackupRestoreHelper.restoreDatabase(
                repository = repository,
                payload = payload,
                cleanReplace = cleanReplace
            )
            if (result.isSuccess && cleanReplace) {
                mysqlSyncManager?.resetDeltaCursor()
            }

            _uiState.update { it.copy(isRestoringBackup = false) }
            val extraNote = if (payload.settings != null) "\n(Pengaturan printer & QRIS GoPay Merchant juga berhasil dipulihkan)" else ""
            onResult(result.isSuccess, "${result.message}$extraNote")
        }
    }

    fun processUploadedQrisImage(
        uri: android.net.Uri,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val qm = qrisManager ?: run {
            onError("QRIS Manager belum diinisialisasi")
            return
        }
        viewModelScope.launch {
            val result = qm.processUploadedQrisImage(uri)
            result.fold(
                onSuccess = { data ->
                    repository.saveQrisSettings(
                        rawPayload = data.rawPayload,
                        merchantName = data.merchantName,
                        merchantCity = data.merchantCity,
                        nmid = data.nmid,
                        isCustom = true,
                        imagePath = qm.configState.value.imagePath
                    )
                    onSuccess(data.merchantName)
                },
                onFailure = { err -> onError(err.message ?: "Gagal memproses gambar QRIS") }
            )
        }
    }

    fun saveManualQrisPayload(
        payload: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val qm = qrisManager ?: run {
            onError("QRIS Manager belum diinisialisasi")
            return
        }
        val result = qm.saveManualPayload(payload)
        result.fold(
            onSuccess = { data ->
                viewModelScope.launch {
                    repository.saveQrisSettings(
                        rawPayload = data.rawPayload,
                        merchantName = data.merchantName,
                        merchantCity = data.merchantCity,
                        nmid = data.nmid,
                        isCustom = true,
                        imagePath = null
                    )
                }
                onSuccess(data.merchantName)
            },
            onFailure = { err -> onError(err.message ?: "Format string QRIS tidak valid") }
        )
    }

    fun resetQrisToDefault(onSuccess: () -> Unit) {
        qrisManager?.resetToDefault()
        viewModelScope.launch {
            repository.saveQrisSettings(
                rawPayload = com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD,
                merchantName = "NETPLUS BILLING",
                merchantCity = "INDONESIA",
                nmid = "ID1020000000000",
                isCustom = false,
                imagePath = null
            )
            onSuccess()
        }
    }
}

class SettingsViewModelFactory(
    private val repository: BillingRepository,
    private val printerManager: BluetoothPrinterManager,
    private val mysqlSyncManager: com.example.data.sync.MysqlSyncManager? = null,
    private val qrisManager: com.example.data.qris.QrisManager? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(repository, printerManager, mysqlSyncManager, qrisManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
