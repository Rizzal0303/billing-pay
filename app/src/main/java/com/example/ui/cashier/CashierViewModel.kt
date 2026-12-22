package com.example.ui.cashier

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BillingRepository
import com.example.printer.BluetoothPrinterManager
import com.example.printer.EscPosHelper
import com.example.ui.components.AreaDueFilterHelper
import com.example.ui.components.OdpFilterOption
import com.example.util.PeriodUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Setiap tagihan bulanan yang belum dibayar menjadi 1 kartu tersendiri.
 * Contoh: Jika seorang pelanggan menunggak bulan lalu dan belum bayar bulan ini,
 * akan muncul 2 kartu terpisah di kasir:
 * 1. Kartu tagihan bulan lalu (dengan keterangan "Tunggakan Bulan Lalu")
 * 2. Kartu tagihan bulan ini (dengan keterangan "Tagihan Bulan Ini")
 */
data class BillCardItem(
    val id: String, // e.g. "101_Agustus 2026"
    val customer: CustomerEntity,
    val periodMonth: String, // e.g. "Agustus 2026" atau "September 2026"
    val isPastArrears: Boolean, // true jika bulan lalu / tunggakan lampau
    val isLastMonth: Boolean, // true jika persis bulan lalu
    val isCurrentMonth: Boolean, // true jika bulan ini
    val isOverdue: Boolean,
    val fee: Long,
    val periodTimestamp: Long = 0L
)

data class CustomerGroupedBillItem(
    val customer: CustomerEntity,
    val bills: List<BillCardItem>,
    val totalFee: Long,
    val pastArrearsCount: Int,
    val currentMonthCount: Int,
    val oldestBill: BillCardItem,
    val periodSummary: String
)

object CashierFilterOrderHelper {
    val DEFAULT_ORDER = listOf("ALL", "ARREARS", "CURRENT_MONTH", "TODAY_OVERDUE", "ISOLATED")

    fun sanitizeOrder(savedKeys: List<String>): List<String> {
        val validSet = DEFAULT_ORDER.toSet()
        val deduped = savedKeys.filter { it in validSet }.distinct()
        val missing = DEFAULT_ORDER.filter { it !in deduped }
        return deduped + missing
    }

    fun moveItem(order: List<String>, fromIndex: Int, toIndex: Int): List<String> {
        if (fromIndex == toIndex || fromIndex !in order.indices || toIndex !in order.indices) return order
        val mutable = order.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun parseSavedOrder(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return DEFAULT_ORDER
        return sanitizeOrder(raw.split(",").map { it.trim() }.filter { it.isNotEmpty() })
    }

    fun serializeOrder(order: List<String>): String = sanitizeOrder(order).joinToString(",")
}

data class CashierUiState(
    val allBillCards: List<BillCardItem> = emptyList(),
    val filteredBillCards: List<BillCardItem> = emptyList(),
    val groupedCustomerBills: List<CustomerGroupedBillItem> = emptyList(),
    val dueFilter: String = "ALL", // "ALL", "ARREARS", "CURRENT_MONTH", "TODAY_OVERDUE", "ISOLATED"
    val odpOptions: List<OdpFilterOption> = emptyList(),
    val selectedOdpKey: String? = null,
    val searchQuery: String = "",
    val currentPeriod: String = "",
    // Modal Checkout State (Mendukung bayar 1 bulan maupun gabungan multi-bulan)
    val selectedBillCard: BillCardItem? = null,
    val selectedBillCards: List<BillCardItem> = emptyList(),
    val availableCustomerBillCards: List<BillCardItem> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val selectedPeriodMonth: String = "",
    val isCheckoutModalOpen: Boolean = false,
    val adminFee: Long = 0,
    val discount: Long = 0,
    val paymentMethod: String = "TUNAI",
    val staffList: List<StaffEntity> = emptyList(),
    val selectedStaff: StaffEntity? = null,
    val isStaffRole: Boolean = false,
    val notes: String = "",
    val isProcessing: Boolean = false,
    val isConfirmed: Boolean = false,
    val lastCompletedReceipt: EscPosHelper.ReceiptData? = null,
    val lastCompletedCustomerPhone: String? = null,
    val errorMessage: String? = null,
    val autoRestoredFromIsolated: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    // QRIS Dinamis & GoPay Merchant
    val showQrisModal: Boolean = false,
    val qrisDynamicResult: com.example.data.qris.DynamicQrisResult? = null,
    val qrisConfig: com.example.data.qris.QrisConfig = com.example.data.qris.QrisConfig(),
    val checkoutSessionId: Long = 0L
)

class CashierViewModel(
    private val repository: BillingRepository,
    val printerManager: BluetoothPrinterManager,
    private val qrisManager: com.example.data.qris.QrisManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(CashierUiState())
    val uiState: StateFlow<CashierUiState> = _uiState.asStateFlow()
    private var observeJob: Job? = null

    fun refreshFromMysql(onComplete: (Boolean, String) -> Unit) {
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val sync = repository.mysqlSyncManager
            if (sync == null || sync.getApiUrl().isBlank()) {
                val localResult = repository.refreshLocalData()
                val latestPeriod = repository.getCurrentMonthPeriod()
                val refreshedQris = qrisManager?.loadConfig() ?: _uiState.value.qrisConfig
                if (latestPeriod != _uiState.value.currentPeriod) {
                    _uiState.update { it.copy(currentPeriod = latestPeriod, qrisConfig = refreshedQris) }
                    observeData(latestPeriod)
                } else {
                    _uiState.update { it.copy(qrisConfig = refreshedQris) }
                }
                delay(280L)
                _uiState.update { it.copy(isRefreshing = false) }
                localResult.fold(
                    onSuccess = { onComplete(true, "") },
                    onFailure = { err ->
                        onComplete(false, err.localizedMessage ?: err.message ?: "Gagal memperbarui data lokal")
                    }
                )
                return@launch
            }
            val result = sync.performFullAutoSync(force = true)
            val latestPeriod = repository.getCurrentMonthPeriod()
            val refreshedQris = qrisManager?.loadConfig() ?: _uiState.value.qrisConfig
            if (latestPeriod != _uiState.value.currentPeriod) {
                _uiState.update { it.copy(currentPeriod = latestPeriod, qrisConfig = refreshedQris, isRefreshing = false) }
                observeData(latestPeriod)
            } else {
                _uiState.update { it.copy(qrisConfig = refreshedQris, isRefreshing = false) }
            }
            result.fold(
                onSuccess = { _ -> onComplete(true, "✓ Data tagihan berhasil disinkronkan!") },
                onFailure = { err -> onComplete(false, err.localizedMessage ?: err.message ?: "Gagal sinkronisasi") }
            )
        }
    }

    init {
        val currentPeriod = repository.getCurrentMonthPeriod()
        val initialQris = qrisManager?.loadConfig() ?: com.example.data.qris.QrisConfig()
        _uiState.update { 
            it.copy(
                currentPeriod = currentPeriod,
                qrisConfig = initialQris
            ) 
        }
        observeData(currentPeriod)
    }

    fun setLoggedInUser(staff: StaffEntity?) {
        if (staff == null) return
        val isStaff = !staff.role.equals("ADMIN", ignoreCase = true)
        _uiState.update { current ->
            current.copy(
                selectedStaff = staff,
                isStaffRole = isStaff
            )
        }
    }

    private fun observeData(currentPeriod: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            combine(
                repository.allCustomers,
                repository.allTransactions,
                repository.allBills
            ) { customers, transactions, bills ->
                val transactionsByCustomer = transactions.groupBy { it.customerId }
                val billsByCustomer = bills.groupBy { it.customerId }
                val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

                // Pelanggan yang ditagih: ACTIVE dan ISOLATED
                val billableCustomers = customers.filter {
                    it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("ISOLATED", ignoreCase = true)
                }

                val billCards = mutableListOf<BillCardItem>()

                for (cust in billableCustomers) {
                    val custTransactions = transactionsByCustomer[cust.id] ?: emptyList()
                    // Periode yang lunas bersumber dari transaksi aktif. Jika transaksi dihapus, tagihan otomatis muncul kembali.
                    val paidPeriods = custTransactions.map { it.periodMonth }.toSet()

                    // Dapatkan periode yang seharusnya dibayar dari saat daftar sampai bulan sekarang
                    val eligiblePeriods = PeriodUtils.getEligiblePeriodsForCustomer(cust.createdAt, maxPastMonths = 6)
                    val unpaidPeriods = eligiblePeriods.filter { !paidPeriods.contains(it) }

                    // Untuk setiap periode yang belum dibayar, buat 1 KARTU TERSENDIRI di kasir
                    for (period in unpaidPeriods) {
                        val isPast = PeriodUtils.isPastPeriod(period)
                        val isLast = PeriodUtils.isLastMonth(period)
                        val isCurr = period.equals(currentPeriod, ignoreCase = true)
                        val isOverdue = (cust.dueDay <= currentDay && isCurr) || isPast
                        val periodTime = PeriodUtils.parsePeriod(period).timeInMillis

                        billCards.add(
                            BillCardItem(
                                id = "${cust.id}_$period",
                                customer = cust,
                                periodMonth = period,
                                isPastArrears = isPast,
                                isLastMonth = isLast,
                                isCurrentMonth = isCurr,
                                isOverdue = isOverdue,
                                fee = cust.monthlyFee,
                                periodTimestamp = periodTime
                            )
                        )
                    }
                }

                // Pengurutan kartu tagihan:
                // 1. Tagihan terisolir paling atas
                // 2. Tunggakan bulan lalu duluan (kronologis dari yang paling lama menunggak)
                // 3. Kemudian tagihan bulan ini berdasarkan tanggal jatuh tempo
                billCards.sortWith(
                    compareByDescending<BillCardItem> { it.customer.status.equals("ISOLATED", ignoreCase = true) }
                        .thenByDescending { it.isPastArrears }
                        .thenBy { it.periodTimestamp }
                        .thenBy { it.customer.dueDay }
                )

                billCards
            }.conflate().flowOn(Dispatchers.Default).collect { billCards ->
                val odpOptions = AreaDueFilterHelper.buildOdpOptions(billCards.map { it.customer.odpLocation })
                _uiState.update { current ->
                    val filtered = applyFilter(
                        list = billCards,
                        query = current.searchQuery,
                        dueFilter = current.dueFilter,
                        selectedOdpKey = current.selectedOdpKey
                    )
                    val grouped = buildGroupedCustomerBills(filtered)
                    current.copy(
                        allBillCards = billCards,
                        odpOptions = odpOptions,
                        filteredBillCards = filtered,
                        groupedCustomerBills = grouped,
                        isLoading = false
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.activeStaff.collect { staffList ->
                _uiState.update { current ->
                    val staffToSelect = current.selectedStaff ?: staffList.firstOrNull()
                    current.copy(
                        staffList = staffList,
                        selectedStaff = staffToSelect
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.appSettings.collect { settings ->
                if (settings != null) {
                    printerManager.syncWithSettings(settings)
                    qrisManager?.syncWithSettings(settings)
                    val updatedCfg = qrisManager?.configState?.value
                    if (updatedCfg != null) {
                        _uiState.update { it.copy(qrisConfig = updatedCfg) }
                    }
                    refreshDynamicQrisIfActive()
                }
            }
        }

        qrisManager?.let { qm ->
            viewModelScope.launch {
                qm.configState.collect { cfg ->
                    _uiState.update { it.copy(qrisConfig = cfg) }
                    refreshDynamicQrisIfActive()
                }
            }
        }
    }

    private fun applyFilter(
        list: List<BillCardItem>,
        query: String,
        dueFilter: String,
        selectedOdpKey: String?
    ): List<BillCardItem> {
        val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val queryTrimmed = query.trim()

        return list.filter { item ->
            val cust = item.customer
            val matchesQuery = queryTrimmed.isEmpty() ||
                    cust.name.contains(queryTrimmed, ignoreCase = true) ||
                    cust.customerCode.contains(queryTrimmed, ignoreCase = true) ||
                    cust.phone.contains(queryTrimmed) ||
                    cust.address.contains(queryTrimmed, ignoreCase = true) ||
                    cust.odpLocation.contains(queryTrimmed, ignoreCase = true) ||
                    item.periodMonth.contains(queryTrimmed, ignoreCase = true)

            val matchesFilter = when (dueFilter) {
                "ARREARS" -> item.isPastArrears
                "CURRENT_MONTH" -> item.isCurrentMonth
                "TODAY_OVERDUE" -> (cust.dueDay <= currentDay && item.isCurrentMonth) || item.isPastArrears
                "UPCOMING" -> cust.dueDay > currentDay && item.isCurrentMonth
                "ISOLATED" -> cust.status.equals("ISOLATED", ignoreCase = true)
                else -> true
            }

            val matchesOdp = AreaDueFilterHelper.matchesOdpFilter(cust.odpLocation, selectedOdpKey)

            matchesQuery && matchesFilter && matchesOdp
        }
    }

    private fun buildGroupedCustomerBills(filteredBills: List<BillCardItem>): List<CustomerGroupedBillItem> {
        if (filteredBills.isEmpty()) return emptyList()
        return filteredBills
            .groupBy { it.customer.id }
            .values
            .map { groupBills ->
                val sortedBills = groupBills.sortedBy { it.periodTimestamp }
                val customer = sortedBills.first().customer
                CustomerGroupedBillItem(
                    customer = customer,
                    bills = sortedBills,
                    totalFee = sortedBills.sumOf { it.fee },
                    pastArrearsCount = sortedBills.count { it.isPastArrears },
                    currentMonthCount = sortedBills.count { it.isCurrentMonth },
                    oldestBill = sortedBills.first(),
                    periodSummary = PeriodUtils.formatMultiplePeriods(sortedBills.map { it.periodMonth })
                )
            }
            .sortedWith(
                compareByDescending<CustomerGroupedBillItem> { it.customer.status.equals("ISOLATED", ignoreCase = true) }
                    .thenByDescending { it.pastArrearsCount > 0 }
                    .thenByDescending { it.pastArrearsCount }
                    .thenBy { it.oldestBill.periodTimestamp }
                    .thenBy { it.customer.dueDay }
                    .thenBy { it.customer.name.lowercase() }
            )
    }

    private var searchDebounceJob: kotlinx.coroutines.Job? = null

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchDebounceJob?.cancel()
        if (query.isBlank()) {
            val current = _uiState.value
            val filtered = applyFilter(
                list = current.allBillCards,
                query = "",
                dueFilter = current.dueFilter,
                selectedOdpKey = current.selectedOdpKey
            )
            val grouped = buildGroupedCustomerBills(filtered)
            _uiState.update { it.copy(filteredBillCards = filtered, groupedCustomerBills = grouped) }
        } else {
            searchDebounceJob = viewModelScope.launch(Dispatchers.Default) {
                kotlinx.coroutines.delay(180)
                val current = _uiState.value
                val filtered = applyFilter(
                    list = current.allBillCards,
                    query = query,
                    dueFilter = current.dueFilter,
                    selectedOdpKey = current.selectedOdpKey
                )
                val grouped = buildGroupedCustomerBills(filtered)
                _uiState.update { it.copy(filteredBillCards = filtered, groupedCustomerBills = grouped) }
            }
        }
    }

    fun setDueFilter(filter: String) {
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.allBillCards,
                query = current.searchQuery,
                dueFilter = filter,
                selectedOdpKey = current.selectedOdpKey
            )
            current.copy(
                dueFilter = filter,
                filteredBillCards = filtered,
                groupedCustomerBills = buildGroupedCustomerBills(filtered)
            )
        }
    }

    fun setOdpFilter(odpKey: String?) {
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.allBillCards,
                query = current.searchQuery,
                dueFilter = current.dueFilter,
                selectedOdpKey = odpKey
            )
            current.copy(
                selectedOdpKey = odpKey,
                filteredBillCards = filtered,
                groupedCustomerBills = buildGroupedCustomerBills(filtered)
            )
        }
    }

    fun resetAllFilters() {
        searchDebounceJob?.cancel()
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.allBillCards,
                query = "",
                dueFilter = "ALL",
                selectedOdpKey = null
            )
            current.copy(
                searchQuery = "",
                dueFilter = "ALL",
                selectedOdpKey = null,
                filteredBillCards = filtered,
                groupedCustomerBills = buildGroupedCustomerBills(filtered)
            )
        }
    }

    // =========================================================================
    // MODAL CHECKOUT SINGLE / MULTI-PERIODE
    // =========================================================================

    fun openGroupedCheckoutModal(groupedItem: CustomerGroupedBillItem) {
        val sortedBills = groupedItem.bills.sortedBy { it.periodTimestamp }
        if (sortedBills.isEmpty()) return
        viewModelScope.launch {
            val customer = groupedItem.customer
            for (bill in sortedBills) {
                val localTrx = repository.findTransactionForPeriod(customer.id, bill.periodMonth)
                if (localTrx != null) {
                    _uiState.update {
                        it.copy(
                            errorMessage = "Tagihan '${customer.name}' untuk periode ${bill.periodMonth} SUDAH LUNAS (No. Faktur: ${localTrx.invoiceNumber}). Tidak dapat membayar dobel!"
                        )
                    }
                    return@launch
                }
            }

            val customerBills = _uiState.value.allBillCards
                .filter { it.customer.id == customer.id }
                .sortedBy { it.periodTimestamp }
                .ifEmpty { sortedBills }

            val summaryPeriod = PeriodUtils.formatMultiplePeriods(sortedBills.map { it.periodMonth })

            _uiState.update {
                it.copy(
                    selectedBillCard = sortedBills.first(),
                    selectedBillCards = sortedBills,
                    availableCustomerBillCards = customerBills,
                    selectedCustomer = customer,
                    selectedPeriodMonth = summaryPeriod,
                    isCheckoutModalOpen = true,
                    isConfirmed = false,
                    isProcessing = false,
                    adminFee = 0L,
                    discount = 0L,
                    paymentMethod = "TUNAI",
                    notes = "",
                    showQrisModal = false,
                    qrisDynamicResult = null,
                    errorMessage = null,
                    autoRestoredFromIsolated = false,
                    checkoutSessionId = it.checkoutSessionId + 1L
                )
            }
        }
    }

    fun openCheckoutModal(billCard: BillCardItem, selectAllCustomerBills: Boolean = false) {
        viewModelScope.launch {
            val customer = billCard.customer
            val period = billCard.periodMonth

            // Validasi apakah tagihan periode ini sudah lunas secara lokal
            val localTrx = repository.findTransactionForPeriod(customer.id, period)
            if (localTrx != null) {
                _uiState.update {
                    it.copy(
                        errorMessage = "Tagihan '${customer.name}' untuk periode $period SUDAH LUNAS (No. Faktur: ${localTrx.invoiceNumber}). Tidak dapat membayar dobel!"
                    )
                }
                return@launch
            }

            val customerBills = _uiState.value.allBillCards
                .filter { it.customer.id == customer.id }
                .sortedBy { it.periodTimestamp }
                .ifEmpty { listOf(billCard) }

            val initialSelection = if (selectAllCustomerBills && customerBills.size > 1) {
                customerBills
            } else {
                listOf(billCard)
            }.sortedBy { it.periodTimestamp }

            val summaryPeriod = PeriodUtils.formatMultiplePeriods(initialSelection.map { it.periodMonth })

            _uiState.update {
                it.copy(
                    selectedBillCard = initialSelection.first(),
                    selectedBillCards = initialSelection,
                    availableCustomerBillCards = customerBills,
                    selectedCustomer = customer,
                    selectedPeriodMonth = summaryPeriod,
                    isCheckoutModalOpen = true,
                    isConfirmed = false,
                    isProcessing = false,
                    adminFee = 0L,
                    discount = 0L,
                    paymentMethod = "TUNAI",
                    notes = "",
                    showQrisModal = false,
                    qrisDynamicResult = null,
                    errorMessage = null,
                    autoRestoredFromIsolated = false,
                    checkoutSessionId = it.checkoutSessionId + 1L
                )
            }
        }
    }

    fun toggleCheckoutBillCard(billCard: BillCardItem) {
        _uiState.update { current ->
            val currentList = current.selectedBillCards
            val exists = currentList.any { it.id == billCard.id }
            val updatedList = if (exists) {
                // Pertahankan minimal 1 periode terpilih agar total tidak kosong
                if (currentList.size <= 1) return@update current
                currentList.filterNot { it.id == billCard.id }
            } else {
                (currentList + billCard).distinctBy { it.id }
            }.sortedBy { it.periodTimestamp }

            val newSubtotal = updatedList.sumOf { it.fee }
            val clampedDiscount = current.discount.coerceIn(0L, newSubtotal)
            val summaryPeriod = PeriodUtils.formatMultiplePeriods(updatedList.map { it.periodMonth })

            current.copy(
                selectedBillCard = updatedList.first(),
                selectedBillCards = updatedList,
                selectedPeriodMonth = summaryPeriod,
                discount = clampedDiscount
            )
        }
        refreshDynamicQrisIfActive()
    }

    fun toggleSelectAllCustomerBillCards() {
        _uiState.update { current ->
            val available = current.availableCustomerBillCards.sortedBy { it.periodTimestamp }
            if (available.size <= 1) return@update current

            val allSelected = available.all { cand -> current.selectedBillCards.any { it.id == cand.id } }
            val updatedList = if (allSelected) {
                listOf(current.selectedBillCard ?: available.first())
            } else {
                available
            }
            val newSubtotal = updatedList.sumOf { it.fee }
            val clampedDiscount = current.discount.coerceIn(0L, newSubtotal)
            val summaryPeriod = PeriodUtils.formatMultiplePeriods(updatedList.map { it.periodMonth })

            current.copy(
                selectedBillCard = updatedList.first(),
                selectedBillCards = updatedList,
                selectedPeriodMonth = summaryPeriod,
                discount = clampedDiscount
            )
        }
        refreshDynamicQrisIfActive()
    }

    private fun resetCheckoutFormFields(
        state: CashierUiState,
        errorMessage: String? = state.errorMessage
    ): CashierUiState = state.copy(
        isCheckoutModalOpen = false,
        selectedBillCard = null,
        selectedBillCards = emptyList(),
        availableCustomerBillCards = emptyList(),
        selectedCustomer = null,
        selectedPeriodMonth = "",
        isConfirmed = false,
        isProcessing = false,
        adminFee = 0L,
        discount = 0L,
        paymentMethod = "TUNAI",
        notes = "",
        showQrisModal = false,
        qrisDynamicResult = null,
        errorMessage = errorMessage
    )

    fun closeCheckoutModal() {
        _uiState.update { resetCheckoutFormFields(it) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun selectCustomerById(customerId: Long) {
        viewModelScope.launch {
            val customerCards = _uiState.value.allBillCards
                .filter { it.customer.id == customerId }
                .sortedBy { it.periodTimestamp }
            val firstCard = customerCards.firstOrNull()
            if (firstCard != null) {
                openCheckoutModal(firstCard, selectAllCustomerBills = customerCards.size > 1)
            } else {
                val customer = repository.getCustomerById(customerId)
                if (customer != null) {
                    val currentPeriod = repository.getCurrentMonthPeriod()
                    val fallbackCard = BillCardItem(
                        id = "${customer.id}_$currentPeriod",
                        customer = customer,
                        periodMonth = currentPeriod,
                        isPastArrears = false,
                        isLastMonth = false,
                        isCurrentMonth = true,
                        isOverdue = customer.dueDay <= Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
                        fee = customer.monthlyFee
                    )
                    openCheckoutModal(fallbackCard)
                }
            }
        }
    }

    fun setPaymentMethod(method: String) {
        _uiState.update { it.copy(paymentMethod = method) }
        if (method == "QRIS") {
            openQrisPaymentDialog()
        }
    }

    fun openQrisPaymentDialog() {
        val snapshot = _uiState.value
        if (!snapshot.isCheckoutModalOpen || snapshot.selectedCustomer == null) return
        val sessionId = snapshot.checkoutSessionId
        val total = calculateTotal()
        val invoiceNo = repository.generateInvoiceNumber()
        val qm = qrisManager
        viewModelScope.launch(Dispatchers.Default) {
            val dynamicRes = qm?.generateDynamicQris(total, invoiceNo)
            _uiState.update { current ->
                if (!current.isCheckoutModalOpen || current.checkoutSessionId != sessionId) {
                    current
                } else {
                    current.copy(
                        paymentMethod = "QRIS",
                        showQrisModal = true,
                        qrisDynamicResult = dynamicRes,
                        qrisConfig = qm?.configState?.value ?: current.qrisConfig
                    )
                }
            }
        }
    }

    fun closeQrisPaymentDialog() {
        _uiState.update { it.copy(showQrisModal = false) }
    }

    fun confirmQrisPayment() {
        _uiState.update { it.copy(showQrisModal = false) }
        confirmAndPrintTransaction()
    }

    private fun refreshDynamicQrisIfActive() {
        val state = _uiState.value
        val qm = qrisManager
        if (state.isCheckoutModalOpen && state.paymentMethod == "QRIS" && qm != null) {
            val sessionId = state.checkoutSessionId
            val total = calculateTotal()
            val inv = state.qrisDynamicResult?.invoiceNumber ?: repository.generateInvoiceNumber()
            viewModelScope.launch(Dispatchers.Default) {
                val dynamicRes = qm.generateDynamicQris(total, inv)
                _uiState.update { current ->
                    if (!current.isCheckoutModalOpen || current.checkoutSessionId != sessionId || current.paymentMethod != "QRIS") {
                        current
                    } else {
                        current.copy(qrisDynamicResult = dynamicRes)
                    }
                }
            }
        }
    }

    fun setAdminFee(fee: Long) {
        _uiState.update { it.copy(adminFee = fee) }
        refreshDynamicQrisIfActive()
    }

    fun setDiscount(disc: Long) {
        _uiState.update { current ->
            val maxFee = calculateSubtotalFeeForState(current).takeIf { it > 0L } ?: Long.MAX_VALUE
            val validDisc = disc.coerceIn(0L, maxFee)
            current.copy(discount = validDisc)
        }
        refreshDynamicQrisIfActive()
    }

    fun setSelectedStaff(staff: StaffEntity) {
        _uiState.update { it.copy(selectedStaff = staff) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    private fun calculateSubtotalFeeForState(state: CashierUiState): Long {
        return if (state.selectedBillCards.isNotEmpty()) {
            state.selectedBillCards.sumOf { it.fee }
        } else {
            state.selectedCustomer?.monthlyFee ?: 0L
        }
    }

    fun calculateSubtotalFee(): Long = calculateSubtotalFeeForState(_uiState.value)

    fun calculateTotal(): Long {
        val state = _uiState.value
        val fee = calculateSubtotalFeeForState(state)
        return maxOf(0L, fee + state.adminFee - state.discount)
    }

    fun confirmAndPrintTransaction() {
        val state = _uiState.value
        val customer = state.selectedCustomer ?: return
        val cardsToPay = state.selectedBillCards
            .ifEmpty { listOfNotNull(state.selectedBillCard) }
            .sortedBy { it.periodTimestamp }
        if (state.isProcessing || cardsToPay.isEmpty()) return

        _uiState.update { it.copy(isProcessing = true, errorMessage = null) }

        viewModelScope.launch {
            val sync = repository.mysqlSyncManager
            val hasServer = sync != null && sync.getApiUrl().isNotBlank()

            // 1. Cek lokal & server untuk SEMUA periode yang dipilih sebelum menyimpan satupun
            for (card in cardsToPay) {
                val period = card.periodMonth
                val localTrx = repository.findTransactionForPeriod(customer.id, period)
                if (localTrx != null) {
                    _uiState.update {
                        resetCheckoutFormFields(
                            it,
                            errorMessage = "Tagihan '${customer.name}' periode $period SUDAH LUNAS di perangkat ini (No. Faktur: ${localTrx.invoiceNumber}). Pembayaran dobel dibatalkan!"
                        )
                    }
                    return@launch
                }

                if (hasServer) {
                    val serverCheck = sync!!.checkPaymentStatusOnServer(customer.id, period)
                    if (serverCheck != null && serverCheck.isPaid) {
                        serverCheck.existingTransaction?.let { serverTrx ->
                            repository.insertTransactionSilently(serverTrx)
                        }
                        _uiState.update {
                            resetCheckoutFormFields(
                                it,
                                errorMessage = "Perhatian: Pelanggan '${customer.name}' periode $period BARU SAJA DIBAYAR di HP/Kasir lain (${serverCheck.cashierName ?: "Kasir"}, No. Faktur: ${serverCheck.invoiceNumber}). Invoice ganda dicegah!"
                            )
                        }
                        return@launch
                    }
                }
            }

            // 2. Siapkan entitas transaksi per periode (1 faktur gabungan pada struk, biaya admin & diskon tidak dihitung ganda)
            val baseInvoiceNo = repository.generateInvoiceNumber()
            val nowMillis = System.currentTimeMillis()
            val cashier = state.selectedStaff?.name ?: "Kasir Utama"
            val cashierRole = state.selectedStaff?.role ?: "KASIR"
            val periodSummary = PeriodUtils.formatMultiplePeriods(cardsToPay.map { it.periodMonth })
            val subtotalFee = cardsToPay.sumOf { it.fee }
            val grandTotal = maxOf(0L, subtotalFee + state.adminFee - state.discount)

            var remainingDiscount = state.discount
            val transactions = cardsToPay.mapIndexed { idx, card ->
                val rowAdminFee = if (idx == 0) state.adminFee else 0L
                val maxApplicableDiscount = card.fee + rowAdminFee
                val rowDiscount = minOf(remainingDiscount, maxApplicableDiscount)
                remainingDiscount -= rowDiscount
                val rowTotal = maxOf(0L, card.fee + rowAdminFee - rowDiscount)
                val rowInvoiceNo = if (cardsToPay.size == 1) baseInvoiceNo else "$baseInvoiceNo-${idx + 1}"
                val rowNotes = if (cardsToPay.size > 1) {
                    val tag = "Gabungan ${cardsToPay.size} Bln ($baseInvoiceNo)"
                    if (state.notes.isBlank()) tag else "${state.notes.trim()} • $tag"
                } else {
                    state.notes
                }

                TransactionEntity(
                    invoiceNumber = rowInvoiceNo,
                    customerId = customer.id,
                    customerName = customer.name,
                    customerCode = customer.customerCode,
                    packageName = customer.packageName,
                    monthlyFee = card.fee,
                    adminFee = rowAdminFee,
                    discount = rowDiscount,
                    totalAmount = rowTotal,
                    periodMonth = card.periodMonth,
                    paymentMethod = state.paymentMethod,
                    cashierName = cashier,
                    cashierRole = cashierRole,
                    notes = rowNotes,
                    paidAt = nowMillis,
                    isPrinted = false
                )
            }

            val savedIdsResult: Result<List<Long>> = if (transactions.size == 1) {
                repository.insertTransaction(transactions.first()).map { listOf(it) }
            } else {
                repository.insertMultipleTransactions(transactions)
            }

            savedIdsResult.fold(
                onSuccess = { savedIds ->
                    // Otomatis pulihkan status jika sebelumnya ISOLATED
                    var wasRestored = false
                    if (customer.status.equals("ISOLATED", ignoreCase = true)) {
                        repository.updateCustomer(customer.copy(status = "ACTIVE"))
                        wasRestored = true
                    }

                    // Siapkan 1 Struk Gabungan untuk semua periode yang dibayar
                    val receiptData = EscPosHelper.ReceiptData(
                        businessName = printerManager.getBusinessName(),
                        businessAddress = printerManager.getBusinessAddress(),
                        businessPhone = printerManager.getBusinessPhone(),
                        invoiceNo = baseInvoiceNo,
                        customerName = customer.name,
                        customerCode = customer.customerCode,
                        packageName = customer.packageName,
                        odpLocation = customer.odpLocation,
                        period = periodSummary,
                        monthlyFee = subtotalFee,
                        adminFee = state.adminFee,
                        discount = state.discount,
                        totalAmount = grandTotal,
                        paymentMethod = state.paymentMethod,
                        cashierName = cashier,
                        date = nowMillis,
                        template = printerManager.getReceiptTemplate(),
                        footerMessage = if (wasRestored) {
                            "Status internet Anda telah AKTIF kembali. Terima kasih!"
                        } else {
                            printerManager.getFooterMessage()
                        }
                    )

                    printerManager.printReceipt(receiptData)
                    savedIds.forEach { trxId ->
                        repository.markTransactionPrinted(trxId)
                    }

                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            isConfirmed = true,
                            lastCompletedReceipt = receiptData,
                            lastCompletedCustomerPhone = customer.phone,
                            autoRestoredFromIsolated = wasRestored
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        resetCheckoutFormFields(
                            it,
                            errorMessage = error.message ?: "Gagal memproses pembayaran: Terjadi kesalahan atau duplikasi."
                        )
                    }
                }
            )
        }
    }

    fun reprintLastReceipt() {
        val receipt = _uiState.value.lastCompletedReceipt ?: return
        viewModelScope.launch {
            printerManager.printReceipt(receipt)
        }
    }
}

class CashierViewModelFactory(
    private val repository: BillingRepository,
    private val printerManager: BluetoothPrinterManager,
    private val qrisManager: com.example.data.qris.QrisManager? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CashierViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CashierViewModel(repository, printerManager, qrisManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
