package com.example.ui.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.BillingRepository
import com.example.ui.components.AreaDueFilterHelper
import com.example.ui.components.OdpFilterOption
import com.example.util.PeriodUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class CustomerBillingSummary(
    val currentPeriod: String,
    val isBillable: Boolean,
    val isCurrentMonthPaid: Boolean,
    val isCurrentMonthOverdue: Boolean,
    val unpaidCurrentCount: Int,
    val unpaidPastCount: Int,
    val totalUnpaidMonths: Int,
    val totalArrearsAmount: Long,
    val unpaidPeriods: List<String> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList()
)

data class CustomerUiState(
    val customers: List<CustomerEntity> = emptyList(),
    val filteredCustomers: List<CustomerEntity> = emptyList(),
    val availablePackages: List<PackagePlanEntity> = emptyList(),
    val customerBillingSummaries: Map<Long, CustomerBillingSummary> = emptyMap(),
    val searchQuery: String = "",
    val selectedFilter: String = "ALL", // "ALL", "ACTIVE", "ISOLATED", "INACTIVE"
    val odpOptions: List<OdpFilterOption> = emptyList(),
    val selectedOdpKey: String? = null,
    val isLoading: Boolean = true,
    val isFormOpen: Boolean = false,
    val editingCustomer: CustomerEntity? = null,
    val isRefreshing: Boolean = false,
    val formError: String? = null,
    val isTechnicianMode: Boolean = false
)

class CustomerViewModel(
    private val repository: BillingRepository,
    isTechnicianMode: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(CustomerUiState(isTechnicianMode = isTechnicianMode))
    val uiState: StateFlow<CustomerUiState> = _uiState.asStateFlow()

    fun setTechnicianMode(enabled: Boolean) {
        if (_uiState.value.isTechnicianMode != enabled) {
            _uiState.update {
                it.copy(
                    isTechnicianMode = enabled,
                    isFormOpen = if (enabled) false else it.isFormOpen,
                    editingCustomer = if (enabled) null else it.editingCustomer,
                    formError = if (enabled) null else it.formError
                )
            }
        }
    }

    fun refreshFromMysql(onComplete: (Boolean, String) -> Unit) {
        _uiState.update { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            val sync = repository.mysqlSyncManager
            if (sync == null || sync.getApiUrl().isBlank()) {
                val localResult = repository.refreshLocalData()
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
            _uiState.update { it.copy(isRefreshing = false) }
            result.fold(
                onSuccess = { msg -> onComplete(true, "✓ Data pelanggan berhasil disinkronkan!") },
                onFailure = { err -> onComplete(false, err.localizedMessage ?: err.message ?: "Gagal sinkronisasi") }
            )
        }
    }

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            combine(
                repository.allCustomers,
                repository.activePlans,
                repository.allTransactions
            ) { customers, packages, transactions ->
                val currentPeriod = repository.getCurrentMonthPeriod()
                val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                val transactionsByCustomer = transactions.groupBy { it.customerId }
                val summaries = customers.associate { customer ->
                    val custTransactions = transactionsByCustomer[customer.id].orEmpty()
                    customer.id to buildBillingSummary(
                        customer = customer,
                        transactions = custTransactions,
                        currentPeriod = currentPeriod,
                        currentDay = currentDay
                    )
                }
                Triple(customers, packages, summaries)
            }.conflate().flowOn(Dispatchers.Default).collect { (customers, packages, summaries) ->
                val odpOptions = AreaDueFilterHelper.buildOdpOptions(customers.map { it.odpLocation })
                _uiState.update { current ->
                    val filtered = applyFilter(
                        list = customers,
                        query = current.searchQuery,
                        filter = current.selectedFilter,
                        selectedOdpKey = current.selectedOdpKey
                    )
                    current.copy(
                        customers = customers,
                        filteredCustomers = filtered,
                        availablePackages = packages,
                        customerBillingSummaries = summaries,
                        odpOptions = odpOptions,
                        isLoading = false
                    )
                }
            }
        }
    }

    companion object {
        internal fun buildBillingSummary(
            customer: CustomerEntity,
            transactions: List<TransactionEntity>,
            currentPeriod: String,
            currentDay: Int
        ): CustomerBillingSummary {
            val sortedRecent = transactions
                .sortedByDescending { it.paidAt }
                .take(3)
            val isBillable = customer.status.equals("ACTIVE", ignoreCase = true) ||
                customer.status.equals("ISOLATED", ignoreCase = true)

            if (!isBillable) {
                return CustomerBillingSummary(
                    currentPeriod = currentPeriod,
                    isBillable = false,
                    isCurrentMonthPaid = false,
                    isCurrentMonthOverdue = false,
                    unpaidCurrentCount = 0,
                    unpaidPastCount = 0,
                    totalUnpaidMonths = 0,
                    totalArrearsAmount = 0L,
                    unpaidPeriods = emptyList(),
                    recentTransactions = sortedRecent
                )
            }

            val paidPeriods = transactions.map { it.periodMonth }
            val eligiblePeriods = PeriodUtils.getEligiblePeriodsForCustomer(
                createdAt = customer.createdAt,
                maxPastMonths = 6
            )
            val unpaidPeriods = eligiblePeriods.filter { period ->
                paidPeriods.none { it.equals(period, ignoreCase = true) }
            }
            val isCurrentMonthPaid = unpaidPeriods.none { it.equals(currentPeriod, ignoreCase = true) }
            val unpaidPastCount = unpaidPeriods.count { PeriodUtils.isPastPeriod(it) }
            val unpaidCurrentCount = if (isCurrentMonthPaid) 0 else 1
            val totalUnpaidMonths = unpaidPeriods.size
            val totalArrearsAmount = totalUnpaidMonths.toLong() * customer.monthlyFee
            val isCurrentMonthOverdue = !isCurrentMonthPaid && customer.dueDay <= currentDay

            return CustomerBillingSummary(
                currentPeriod = currentPeriod,
                isBillable = true,
                isCurrentMonthPaid = isCurrentMonthPaid,
                isCurrentMonthOverdue = isCurrentMonthOverdue,
                unpaidCurrentCount = unpaidCurrentCount,
                unpaidPastCount = unpaidPastCount,
                totalUnpaidMonths = totalUnpaidMonths,
                totalArrearsAmount = totalArrearsAmount,
                unpaidPeriods = unpaidPeriods,
                recentTransactions = sortedRecent
            )
        }
    }

    private var searchDebounceJob: kotlinx.coroutines.Job? = null

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchDebounceJob?.cancel()
        if (query.isBlank()) {
            val current = _uiState.value
            val filtered = applyFilter(
                list = current.customers,
                query = "",
                filter = current.selectedFilter,
                selectedOdpKey = current.selectedOdpKey
            )
            _uiState.update { it.copy(filteredCustomers = filtered) }
        } else {
            searchDebounceJob = viewModelScope.launch(Dispatchers.Default) {
                kotlinx.coroutines.delay(180)
                val current = _uiState.value
                val filtered = applyFilter(
                    list = current.customers,
                    query = query,
                    filter = current.selectedFilter,
                    selectedOdpKey = current.selectedOdpKey
                )
                _uiState.update { it.copy(filteredCustomers = filtered) }
            }
        }
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.customers,
                query = current.searchQuery,
                filter = filter,
                selectedOdpKey = current.selectedOdpKey
            )
            current.copy(selectedFilter = filter, filteredCustomers = filtered)
        }
    }

    fun setOdpFilter(odpKey: String?) {
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.customers,
                query = current.searchQuery,
                filter = current.selectedFilter,
                selectedOdpKey = odpKey
            )
            current.copy(selectedOdpKey = odpKey, filteredCustomers = filtered)
        }
    }

    fun resetAllFilters() {
        searchDebounceJob?.cancel()
        _uiState.update { current ->
            val filtered = applyFilter(
                list = current.customers,
                query = "",
                filter = "ALL",
                selectedOdpKey = null
            )
            current.copy(
                searchQuery = "",
                selectedFilter = "ALL",
                selectedOdpKey = null,
                filteredCustomers = filtered
            )
        }
    }

    private fun applyFilter(
        list: List<CustomerEntity>,
        query: String,
        filter: String,
        selectedOdpKey: String?
    ): List<CustomerEntity> {
        val queryTrimmed = query.trim()
        return list.filter { item ->
            val matchesFilter = when (filter) {
                "ACTIVE" -> item.status == "ACTIVE"
                "ISOLATED" -> item.status == "ISOLATED"
                "INACTIVE" -> item.status == "INACTIVE"
                else -> true
            }
            val matchesQuery = queryTrimmed.isEmpty() ||
                    item.name.contains(queryTrimmed, ignoreCase = true) ||
                    item.customerCode.contains(queryTrimmed, ignoreCase = true) ||
                    item.phone.contains(queryTrimmed) ||
                    item.address.contains(queryTrimmed, ignoreCase = true) ||
                    item.odpLocation.contains(queryTrimmed, ignoreCase = true)

            val matchesOdp = AreaDueFilterHelper.matchesOdpFilter(item.odpLocation, selectedOdpKey)

            matchesFilter && matchesQuery && matchesOdp
        }
    }

    fun openAddDialog() {
        if (_uiState.value.isTechnicianMode) return
        _uiState.update { it.copy(isFormOpen = true, editingCustomer = null, formError = null) }
    }

    fun openEditDialog(customer: CustomerEntity) {
        if (_uiState.value.isTechnicianMode) return
        _uiState.update { it.copy(isFormOpen = true, editingCustomer = customer, formError = null) }
    }

    fun closeDialog() {
        _uiState.update { it.copy(isFormOpen = false, editingCustomer = null, formError = null) }
    }

    fun clearFormError() {
        _uiState.update { it.copy(formError = null) }
    }

    fun saveCustomer(
        code: String,
        name: String,
        phone: String,
        address: String,
        odp: String,
        packageId: Long,
        dueDay: Int,
        ipOrPppoe: String,
        status: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        if (_uiState.value.isTechnicianMode) {
            onResult(false, "Akun Teknisi hanya dapat melihat data, menghubungi WA, dan membuka Maps")
            return
        }
        viewModelScope.launch {
            val cleanName = repository.normalizeCustomerName(name)
            if (cleanName.isBlank()) {
                val msg = "Nama pelanggan wajib diisi"
                _uiState.update { it.copy(formError = msg) }
                onResult(false, msg)
                return@launch
            }

            val editing = _uiState.value.editingCustomer
            val duplicate = repository.findCustomerWithSameName(
                name = cleanName,
                excludeId = editing?.id ?: 0L
            )
            if (duplicate != null) {
                val msg = "Nama pelanggan \"${duplicate.name}\" sudah terdaftar (${duplicate.customerCode})"
                _uiState.update { it.copy(formError = msg) }
                onResult(false, msg)
                return@launch
            }

            val selectedPlan = _uiState.value.availablePackages.firstOrNull { it.id == packageId }
            val planName = selectedPlan?.name ?: "Paket WiFi"
            val fee = selectedPlan?.price ?: 150000L

            if (editing != null) {
                // Update
                val updated = editing.copy(
                    customerCode = code.trim(),
                    name = cleanName,
                    phone = phone.trim(),
                    address = address.trim(),
                    odpLocation = odp.trim(),
                    packageId = packageId,
                    packageName = planName,
                    monthlyFee = fee,
                    dueDay = dueDay,
                    ipOrPppoe = ipOrPppoe.trim(),
                    status = status
                )
                repository.updateCustomer(updated)
            } else {
                // Create
                val newCode = if (code.isNotBlank()) code.trim() else generateCustomerCode()
                val newCustomer = CustomerEntity(
                    customerCode = newCode,
                    name = cleanName,
                    phone = phone.trim(),
                    address = address.trim(),
                    odpLocation = odp.trim(),
                    packageId = packageId,
                    packageName = planName,
                    monthlyFee = fee,
                    dueDay = dueDay,
                    ipOrPppoe = ipOrPppoe.trim(),
                    status = status
                )
                repository.insertCustomer(newCustomer)
            }
            closeDialog()
            onResult(true, null)
        }
    }

    private fun generateCustomerCode(): String {
        val existingCodes = _uiState.value.customers.map { it.customerCode.trim() }.toSet()
        repeat(100) {
            val randomNum = kotlin.random.Random.nextInt(100000, 1000000)
            val candidate = "NET-$randomNum"
            if (!existingCodes.contains(candidate)) {
                return candidate
            }
        }
        val fallbackNum = kotlin.random.Random.nextInt(100000, 1000000)
        return "NET-$fallbackNum"
    }

    fun deleteCustomer(customer: CustomerEntity) {
        if (_uiState.value.isTechnicianMode) return
        viewModelScope.launch {
            repository.deleteCustomer(customer)
        }
    }

    fun toggleCustomerStatus(customer: CustomerEntity) {
        if (_uiState.value.isTechnicianMode) return
        viewModelScope.launch {
            val newStatus = if (customer.status == "ACTIVE") "ISOLATED" else "ACTIVE"
            repository.updateCustomer(customer.copy(status = newStatus))
        }
    }
}

class CustomerViewModelFactory(
    private val repository: BillingRepository,
    private val isTechnicianMode: Boolean = false
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CustomerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CustomerViewModel(repository, isTechnicianMode) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
