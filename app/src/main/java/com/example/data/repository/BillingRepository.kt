package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.SettlementBatchEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.sync.EditConflictException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BillingRepository(private val db: AppDatabase) {
    // Bills / Tagihan Terpusat (Room + MySQL)
    val allBills: Flow<List<BillEntity>> = db.billDao().getAllBills()
    val unpaidBills: Flow<List<BillEntity>> = db.billDao().getUnpaidBills()
    val unpaidBillCount: Flow<Int> = db.billDao().getUnpaidBillCount()
    val totalUnpaidAmount: Flow<Long> = db.billDao().getTotalUnpaidAmount()

    // Customers
    val allCustomers: Flow<List<CustomerEntity>> = db.customerDao().getAllCustomers()
    val activeCustomerCount: Flow<Int> = db.customerDao().getActiveCustomerCount()
    val totalCustomerCount: Flow<Int> = db.customerDao().getTotalCustomerCount()
    val pendingSyncCount: Flow<Int> = db.syncQueueDao().getPendingCount()
    val allSyncConflicts: Flow<List<SyncConflictEntity>> = db.syncConflictDao().getAllConflictsFlow()
    val syncConflictCount: Flow<Int> = db.syncConflictDao().getConflictCount()

    fun searchCustomers(query: String): Flow<List<CustomerEntity>> = db.customerDao().searchCustomers(query)
    suspend fun getCustomerById(id: Long): CustomerEntity? = db.customerDao().getCustomerById(id)

    var mysqlSyncManager: com.example.data.sync.MysqlSyncManager? = null

    private suspend fun syncDirectPush(
        entityType: String,
        entityId: Long,
        action: String,
        baseUpdatedAt: Long = 0L,
        pushCall: suspend (com.example.data.sync.MysqlSyncManager) -> Result<Boolean>
    ) {
        val sync = mysqlSyncManager ?: return
        if (sync.getApiUrl().isBlank()) return
        sync.enqueuePending(entityType, entityId, action, baseUpdatedAt = baseUpdatedAt)
        try {
            val res = pushCall(sync)
            if (res.isSuccess) {
                db.syncQueueDao().deleteByEntity(entityType, entityId)
                db.syncConflictDao().deleteByEntity(entityType, entityId)
            } else {
                val err = res.exceptionOrNull()
                if (err is EditConflictException) {
                    sync.recordConflictFromServerException(err, baseUpdatedAt)
                }
            }
        } catch (_: Exception) {
            // Biarkan di antrean pending sync untuk di-retry otomatis
        }
    }

    fun normalizeCustomerName(rawName: String): String =
        rawName.trim().replace(Regex("\\s+"), " ")

    suspend fun findCustomerWithSameName(name: String, excludeId: Long = 0L): CustomerEntity? {
        val normalizedTarget = normalizeCustomerName(name)
        if (normalizedTarget.isBlank()) return null
        return db.customerDao().getAllCustomersSync().firstOrNull { existing ->
            existing.id != excludeId &&
                normalizeCustomerName(existing.name).equals(normalizedTarget, ignoreCase = true)
        }
    }

    suspend fun insertCustomer(customer: CustomerEntity): Long {
        val cleanName = normalizeCustomerName(customer.name)
        if (customer.id == 0L) {
            val duplicate = findCustomerWithSameName(cleanName)
            if (duplicate != null) {
                throw IllegalArgumentException("Nama pelanggan \"${duplicate.name}\" sudah terdaftar (${duplicate.customerCode})")
            }
        }
        val now = System.currentTimeMillis()
        val toSave = if (customer.id == 0L) {
            customer.copy(id = com.example.util.IdGenerator.generateUniqueId(), name = cleanName, updatedAt = now)
        } else {
            customer.copy(name = cleanName, updatedAt = now)
        }
        db.customerDao().insertCustomer(toSave)
        val saved = toSave
        syncDirectPush("CUSTOMER", saved.id, "UPSERT") { it.pushCustomer(saved) }
        return saved.id
    }

    suspend fun updateCustomer(customer: CustomerEntity) {
        val baseUpdatedAt = db.customerDao().getCustomerById(customer.id)?.updatedAt ?: customer.updatedAt
        val updatedCustomer = customer.copy(updatedAt = System.currentTimeMillis())
        db.customerDao().updateCustomer(updatedCustomer)
        // Perbarui nominal tagihan berjalan yang belum dibayar (UNPAID) untuk pelanggan ini
        db.billDao().updateUnpaidBillsForCustomer(
            customerId = updatedCustomer.id,
            newAmount = updatedCustomer.monthlyFee,
            packageName = updatedCustomer.packageName
        )
        syncDirectPush("CUSTOMER", updatedCustomer.id, "UPSERT", baseUpdatedAt = baseUpdatedAt) {
            it.pushCustomer(updatedCustomer, expectedUpdatedAt = baseUpdatedAt)
        }
    }

    suspend fun deleteCustomer(customer: CustomerEntity) {
        db.customerDao().deleteCustomer(customer)
        syncDirectPush("CUSTOMER", customer.id, "DELETE") { it.deleteCustomer(customer.id) }
    }

    // Packages
    val activePlans: Flow<List<PackagePlanEntity>> = db.packagePlanDao().getAllActivePlans()
    val allPlans: Flow<List<PackagePlanEntity>> = db.packagePlanDao().getAllPlans()

    suspend fun insertPlan(plan: PackagePlanEntity): Long {
        val now = System.currentTimeMillis()
        val toSave = if (plan.id == 0L) {
            plan.copy(id = com.example.util.IdGenerator.generateUniqueId(), updatedAt = now)
        } else {
            plan.copy(updatedAt = now)
        }
        db.packagePlanDao().insertPlan(toSave)
        val saved = toSave
        syncDirectPush("PACKAGE", saved.id, "UPSERT") { it.pushPackagePlan(saved) }
        return saved.id
    }

    suspend fun updatePlan(plan: PackagePlanEntity) {
        val baseUpdatedAt = db.packagePlanDao().getPlanById(plan.id)?.updatedAt ?: plan.updatedAt
        val updatedPlan = plan.copy(updatedAt = System.currentTimeMillis())
        db.packagePlanDao().updatePlan(updatedPlan)
        syncDirectPush("PACKAGE", updatedPlan.id, "UPSERT", baseUpdatedAt = baseUpdatedAt) {
            it.pushPackagePlan(updatedPlan, expectedUpdatedAt = baseUpdatedAt)
        }
    }

    suspend fun deletePlan(plan: PackagePlanEntity) {
        db.packagePlanDao().deletePlan(plan)
        syncDirectPush("PACKAGE", plan.id, "DELETE") { it.deletePackagePlan(plan.id) }
    }

    // Transactions
    val allTransactions: Flow<List<TransactionEntity>> = db.transactionDao().getAllTransactions()
    fun getTransactionsByMonth(month: String): Flow<List<TransactionEntity>> = db.transactionDao().getTransactionsByMonth(month)
    fun getTotalRevenueByMonth(month: String): Flow<Long> = db.transactionDao().getTotalRevenueByMonth(month)
    val totalRevenueAllTime: Flow<Long> = db.transactionDao().getTotalRevenueAllTime()

    suspend fun insertTransactionSilently(transaction: TransactionEntity) {
        db.transactionDao().insertTransaction(transaction)
    }

    suspend fun insertTransaction(transaction: TransactionEntity): Result<Long> {
        // 1. Cek lokal terlebih dahulu
        val existing = db.transactionDao().findTransactionForPeriod(transaction.customerId, transaction.periodMonth)
        if (existing != null) {
            return Result.failure(
                com.example.util.DuplicatePaymentException(
                    existing.invoiceNumber,
                    "Tagihan pelanggan '${transaction.customerName}' untuk periode ${transaction.periodMonth} sudah lunas (No. Faktur: ${existing.invoiceNumber})."
                )
            )
        }

        val now = System.currentTimeMillis()
        val toSave = if (transaction.id == 0L) {
            transaction.copy(id = com.example.util.IdGenerator.generateUniqueId(), updatedAt = now)
        } else {
            transaction.copy(updatedAt = now)
        }
        db.transactionDao().insertTransaction(toSave)
        val saved = toSave

        val sync = mysqlSyncManager
        if (sync != null && sync.getApiUrl().isNotBlank()) {
            sync.enqueuePending("TRANSACTION", saved.id, "UPSERT")
            try {
                val res = sync.pushTransaction(saved)
                if (res.isSuccess) {
                    db.syncQueueDao().deleteByEntity("TRANSACTION", saved.id)
                } else {
                    val ex = res.exceptionOrNull()
                    if (ex is com.example.util.DuplicatePaymentException) {
                        // Rollback lokal: Hapus transaksi ganda agar tidak tersimpan di HP ini
                        db.transactionDao().deleteTransactionById(saved.id)
                        db.syncQueueDao().deleteByEntity("TRANSACTION", saved.id)
                        try { sync.reconcileAndMergeFromMysql() } catch (_: Exception) {}
                        return Result.failure(ex)
                    }
                }
            } catch (e: Exception) {
                if (e is com.example.util.DuplicatePaymentException) {
                    db.transactionDao().deleteTransactionById(saved.id)
                    db.syncQueueDao().deleteByEntity("TRANSACTION", saved.id)
                    try { sync.reconcileAndMergeFromMysql() } catch (_: Exception) {}
                    return Result.failure(e)
                }
            }
        }

        // Sinkronkan status tagihan (bills) di database lokal & server
        try {
            val existingBill = db.billDao().getBillByCustomerAndPeriod(saved.customerId, saved.periodMonth)
            if (existingBill != null) {
                val updatedBill = existingBill.copy(
                    status = "PAID",
                    paidAt = saved.paidAt,
                    paymentMethod = saved.paymentMethod,
                    paidVia = if (saved.paymentMethod.equals("MANDIRI", ignoreCase = true)) "SELF_PAYMENT" else "CASHIER",
                    cashierName = saved.cashierName,
                    invoiceNumber = saved.invoiceNumber,
                    notes = saved.notes
                )
                db.billDao().updateBill(updatedBill)
            } else {
                val periodCode = try {
                    com.example.util.PeriodUtils.parsePeriod(saved.periodMonth).let {
                        SimpleDateFormat("yyyyMM", Locale.US).format(it.time)
                    }
                } catch (_: Exception) { "202610" }
                val newBill = BillEntity(
                    id = com.example.util.IdGenerator.generateUniqueId(),
                    billCode = "BILL-${saved.customerCode}-$periodCode",
                    customerId = saved.customerId,
                    customerCode = saved.customerCode,
                    customerName = saved.customerName,
                    packageName = saved.packageName,
                    periodMonth = saved.periodMonth,
                    amount = saved.monthlyFee,
                    adminFee = saved.adminFee,
                    discount = saved.discount,
                    totalAmount = saved.totalAmount,
                    status = "PAID",
                    paidAt = saved.paidAt,
                    paymentMethod = saved.paymentMethod,
                    paidVia = if (saved.paymentMethod.equals("MANDIRI", ignoreCase = true)) "SELF_PAYMENT" else "CASHIER",
                    cashierName = saved.cashierName,
                    invoiceNumber = saved.invoiceNumber,
                    notes = saved.notes
                )
                db.billDao().insertBill(newBill)
            }
        } catch (_: Exception) {
            // Abaikan kesalahan non-fatal sinkronisasi tagihan
        }

        return Result.success(saved.id)
    }

    // -------------------------------------------------------------
    // OPERASI BILLS / TAGIHAN RESMI (ROOM INTERNAL)
    // -------------------------------------------------------------
    suspend fun getBillByCustomerAndPeriod(customerId: Long, periodMonth: String): BillEntity? =
        db.billDao().getBillByCustomerAndPeriod(customerId, periodMonth)

    suspend fun getBillById(id: Long): BillEntity? = db.billDao().getBillById(id)
    suspend fun getBillByCode(code: String): BillEntity? = db.billDao().getBillByCode(code)

    suspend fun insertBill(bill: BillEntity): Long {
        val now = System.currentTimeMillis()
        val toSave = if (bill.id == 0L) {
            bill.copy(id = com.example.util.IdGenerator.generateUniqueId(), updatedAt = now)
        } else {
            bill.copy(updatedAt = now)
        }
        db.billDao().insertBill(toSave)
        return toSave.id
    }

    suspend fun updateBill(bill: BillEntity) {
        db.billDao().updateBill(bill.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteBill(bill: BillEntity) {
        db.billDao().deleteBill(bill)
    }

    suspend fun markBillAsPaid(
        billId: Long,
        paidAt: Long,
        paymentMethod: String,
        paidVia: String,
        cashierName: String,
        invoiceNumber: String
    ) {
        db.billDao().markBillAsPaid(billId, paidAt, paymentMethod, paidVia, cashierName, invoiceNumber)
    }

    /**
     * Otomatis menerbitkan tagihan awal bulan untuk semua pelanggan aktif
     * Jika tagihan untuk periode tersebut sudah ada di database, tagihan tidak akan diduplikasi.
     */
    suspend fun generateMonthlyBillsForPeriod(
        periodMonth: String,
        defaultAdminFee: Long = 0L
    ): Result<Int> {
        val allCust = db.customerDao().getAllCustomersSync()
        val billableCustomers = allCust.filter {
            it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("ISOLATED", ignoreCase = true)
        }

        if (billableCustomers.isEmpty()) {
            return Result.success(0)
        }

        val periodCal = com.example.util.PeriodUtils.parsePeriod(periodMonth)
        val periodCode = SimpleDateFormat("yyyyMM", Locale.US).format(periodCal.time)
        var generatedCount = 0

        for (cust in billableCustomers) {
            // Cek apakah tagihan di database sudah ada
            val existing = db.billDao().getBillByCustomerAndPeriod(cust.id, periodMonth)
            if (existing != null) continue

            // Cek apakah transaksi sudah dibayar sebelumnya
            val existingTrx = db.transactionDao().findTransactionForPeriod(cust.id, periodMonth)
            val isPaid = existingTrx != null

            val dueCal = periodCal.clone() as java.util.Calendar
            dueCal.set(java.util.Calendar.DAY_OF_MONTH, cust.dueDay.coerceIn(1, 28))
            dueCal.set(java.util.Calendar.HOUR_OF_DAY, 23)
            dueCal.set(java.util.Calendar.MINUTE, 59)

            val total = cust.monthlyFee + defaultAdminFee
            val billCode = "BILL-${cust.customerCode}-$periodCode"

            val bill = BillEntity(
                id = com.example.util.IdGenerator.generateUniqueId(),
                billCode = billCode,
                customerId = cust.id,
                customerCode = cust.customerCode,
                customerName = cust.name,
                packageId = cust.packageId,
                packageName = cust.packageName,
                periodMonth = periodMonth,
                dueDate = dueCal.timeInMillis,
                amount = cust.monthlyFee,
                adminFee = defaultAdminFee,
                discount = 0L,
                totalAmount = total,
                status = if (isPaid) "PAID" else "UNPAID",
                createdAt = System.currentTimeMillis(),
                paidAt = existingTrx?.paidAt,
                paymentMethod = existingTrx?.paymentMethod ?: "",
                paidVia = if (isPaid) "CASHIER" else "",
                cashierName = existingTrx?.cashierName ?: "",
                invoiceNumber = existingTrx?.invoiceNumber,
                notes = if (isPaid) "Lunas via Kasir" else "Tagihan otomatis awal bulan"
            )

            db.billDao().insertBill(bill)
            generatedCount++
        }

        return Result.success(generatedCount)
    }

    suspend fun checkAndGenerateMonthlyBills(): Result<Int> {
        val currentPeriod = getCurrentMonthPeriod()
        return generateMonthlyBillsForPeriod(currentPeriod)
    }

    suspend fun refreshLocalData(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val billsResult = checkAndGenerateMonthlyBills()
            getAppSettingsSync()
            billsResult
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun insertMultipleTransactions(transactions: List<TransactionEntity>): Result<List<Long>> {
        if (transactions.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada periode tagihan yang dipilih."))
        }
        // 1. Cek duplikasi lokal untuk seluruh periode
        for (trx in transactions) {
            val existing = db.transactionDao().findTransactionForPeriod(trx.customerId, trx.periodMonth)
            if (existing != null) {
                return Result.failure(
                    com.example.util.DuplicatePaymentException(
                        existing.invoiceNumber,
                        "Tagihan pelanggan '${trx.customerName}' periode ${trx.periodMonth} sudah lunas (No. Faktur: ${existing.invoiceNumber}). Pembayaran dobel dibatalkan!"
                    )
                )
            }
        }

        val savedIds = mutableListOf<Long>()
        for (trx in transactions) {
            val result = insertTransaction(trx)
            if (result.isFailure) {
                return Result.failure(result.exceptionOrNull() ?: Exception("Gagal memproses transaksi periode ${trx.periodMonth}"))
            }
            savedIds.add(result.getOrThrow())
        }
        return Result.success(savedIds)
    }

    suspend fun getTransactionsByCustomerSync(customerId: Long): List<TransactionEntity> =
        db.transactionDao().getTransactionsByCustomerSync(customerId)

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        db.transactionDao().deleteTransaction(transaction)
        try {
            val bill = db.billDao().getBillByCustomerAndPeriod(transaction.customerId, transaction.periodMonth)
            if (bill != null) {
                db.billDao().updateBill(
                    bill.copy(
                        status = "UNPAID",
                        paidAt = null,
                        paymentMethod = "",
                        paidVia = "",
                        cashierName = "",
                        invoiceNumber = null,
                        notes = "Tagihan dipulihkan (transaksi dibatalkan/dihapus)"
                    )
                )
            }
        } catch (_: Exception) {
            // non-fatal
        }
        syncDirectPush("TRANSACTION", transaction.id, "DELETE") { it.deleteTransaction(transaction.id) }
    }

    suspend fun deleteTransactionById(id: Long) {
        val trx = db.transactionDao().getTransactionById(id)
        if (trx != null) {
            deleteTransaction(trx)
        } else {
            db.transactionDao().deleteTransactionById(id)
            syncDirectPush("TRANSACTION", id, "DELETE") { it.deleteTransaction(id) }
        }
    }

    suspend fun markTransactionPrinted(id: Long) = db.transactionDao().markAsPrinted(id)
    suspend fun findTransactionForPeriod(customerId: Long, periodMonth: String): TransactionEntity? =
        db.transactionDao().findTransactionForPeriod(customerId, periodMonth)

    // Staff
    val allStaff: Flow<List<StaffEntity>> = db.staffDao().getAllStaff()
    val activeStaff: Flow<List<StaffEntity>> = db.staffDao().getActiveStaff()
    suspend fun getStaffById(id: Long): StaffEntity? = db.staffDao().getStaffById(id)
    suspend fun getStaffByUsername(username: String): StaffEntity? = db.staffDao().getStaffByUsername(username)

    suspend fun authenticate(username: String, pin: String): StaffEntity? {
        val staff = db.staffDao().getStaffByUsernameOrPhone(username.trim()) ?: return null
        if (com.example.util.SecurityUtils.verifyPin(pin, staff.pin)) {
            // Migrasi otomatis PIN plain text lama ke format hash SHA-256 tersensitisasi
            if (!com.example.util.SecurityUtils.isHashed(staff.pin)) {
                val upgraded = staff.copy(pin = com.example.util.SecurityUtils.hashPin(pin))
                db.staffDao().updateStaff(upgraded)
                return upgraded
            }
            return staff
        }
        return null
    }

    suspend fun getActiveAdminPins(): List<String> =
        db.staffDao().getActiveAdmins().map { it.pin }.filter { it.isNotBlank() }

    suspend fun verifyAdminPin(pin: String): Boolean {
        val trimmedPin = pin.trim()
        if (trimmedPin.isBlank()) return false
        val admins = db.staffDao().getActiveAdmins()
        if (admins.isEmpty()) {
            val allStaff = db.staffDao().getAllStaffSync()
            return allStaff.isEmpty() && trimmedPin == "1234"
        }
        return admins.any { admin ->
            com.example.util.SecurityUtils.verifyPin(trimmedPin, admin.pin)
        }
    }

    suspend fun insertStaff(staff: StaffEntity): Long {
        val securePin = if (!com.example.util.SecurityUtils.isHashed(staff.pin)) {
            com.example.util.SecurityUtils.hashPin(staff.pin)
        } else {
            staff.pin
        }
        val staffToSave = staff.copy(
            id = if (staff.id == 0L) com.example.util.IdGenerator.generateUniqueId() else staff.id,
            pin = securePin,
            updatedAt = System.currentTimeMillis()
        )
        db.staffDao().insertStaff(staffToSave)
        val saved = staffToSave
        syncDirectPush("STAFF", saved.id, "UPSERT") { it.pushStaff(saved) }
        return saved.id
    }

    suspend fun updateStaff(staff: StaffEntity) {
        val baseUpdatedAt = db.staffDao().getStaffById(staff.id)?.updatedAt ?: staff.updatedAt
        val securePin = if (!com.example.util.SecurityUtils.isHashed(staff.pin)) {
            com.example.util.SecurityUtils.hashPin(staff.pin)
        } else {
            staff.pin
        }
        val staffToSave = staff.copy(pin = securePin, updatedAt = System.currentTimeMillis())
        db.staffDao().updateStaff(staffToSave)
        syncDirectPush("STAFF", staffToSave.id, "UPSERT", baseUpdatedAt = baseUpdatedAt) {
            it.pushStaff(staffToSave, expectedUpdatedAt = baseUpdatedAt)
        }
    }

    suspend fun deleteStaff(staff: StaffEntity) {
        db.staffDao().deleteStaff(staff)
        syncDirectPush("STAFF", staff.id, "DELETE") { it.deleteStaff(staff.id) }
    }

    // Settlement / Setoran
    val allSettlementBatches: Flow<List<SettlementBatchEntity>> = db.settlementDao().getAllSettlementBatches()
    fun getSettlementBatchesByMonth(month: String): Flow<List<SettlementBatchEntity>> =
        db.settlementDao().getSettlementBatchesByMonth(month)
    fun getUndepositedTransactionsByMonth(month: String): Flow<List<TransactionEntity>> =
        db.transactionDao().getUndepositedTransactionsByMonth(month)
    fun getTransactionsByBatchId(batchId: Long): Flow<List<TransactionEntity>> =
        db.transactionDao().getTransactionsByBatchId(batchId)
    suspend fun getTransactionsByBatchIdSync(batchId: Long): List<TransactionEntity> =
        db.transactionDao().getTransactionsByBatchIdSync(batchId)
    suspend fun getSettlementBatchById(id: Long): SettlementBatchEntity? =
        db.settlementDao().getSettlementBatchById(id)

    fun generateSettlementBatchNumber(): String {
        val sdf = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault())
        val rnd = (100..999).random()
        return "STR-${sdf.format(Date())}-$rnd"
    }

    suspend fun createSettlementBatch(
        periodMonth: String,
        cashierName: String,
        recipientName: String,
        selectedTransactions: List<TransactionEntity>,
        notes: String = ""
    ): Result<SettlementBatchEntity> {
        if (selectedTransactions.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pilih minimal satu data transaksi pelanggan untuk disetorkan."))
        }

        // Strict enforcement: Ensure none of the selected transactions are already deposited for this month
        val alreadyDeposited = selectedTransactions.filter { it.isDeposited }
        if (alreadyDeposited.isNotEmpty()) {
            val names = alreadyDeposited.joinToString { it.customerName }
            return Result.failure(
                IllegalStateException("Pelanggan ($names) sudah pernah disetorkan untuk bulan $periodMonth dan tidak dapat disetorkan ulang kecuali beda bulan!")
            )
        }

        val totalAmount = selectedTransactions.sumOf { it.totalAmount }
        val totalCashAmount = selectedTransactions
            .filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }
            .sumOf { it.totalAmount }
        val totalNonCashAmount = totalAmount - totalCashAmount
        val now = System.currentTimeMillis()
        val batchNumber = generateSettlementBatchNumber()

        val batchEntity = SettlementBatchEntity(
            id = com.example.util.IdGenerator.generateUniqueId(),
            batchNumber = batchNumber,
            periodMonth = periodMonth,
            cashierName = cashierName,
            recipientName = recipientName.ifBlank { "Owner / Bendahara" },
            totalAmount = totalAmount,
            totalCashAmount = totalCashAmount,
            totalNonCashAmount = totalNonCashAmount,
            customerCount = selectedTransactions.size,
            notes = notes,
            createdAt = now,
            updatedAt = now
        )

        db.settlementDao().insertSettlementBatch(batchEntity)
        val batchId = batchEntity.id
        val transactionIds = selectedTransactions.map { it.id }

        db.transactionDao().markTransactionsDeposited(
            transactionIds = transactionIds,
            batchId = batchId,
            batchNumber = batchNumber,
            depositedAt = now
        )

        val savedBatch = batchEntity.copy(id = batchId)

        // Offline-first sync queue: Enqueue settlement batch and deposited transactions
        syncDirectPush("SETTLEMENT", batchId, "UPSERT") { it.pushSettlementBatch(savedBatch) }
        val updatedTrxs = db.transactionDao().getTransactionsByBatchIdSync(batchId)
        for (trx in updatedTrxs) {
            syncDirectPush("TRANSACTION", trx.id, "UPSERT") { it.pushTransaction(trx) }
        }

        return Result.success(savedBatch)
    }

    suspend fun ensureDefaultStaffExist() {
        if (db.staffDao().getActiveAdmins().isEmpty() && db.staffDao().getStaffByUsername("admin") == null) {
            db.staffDao().insertStaff(
                StaffEntity(
                    username = "admin",
                    name = "Administrator",
                    role = "ADMIN",
                    phone = "",
                    pin = com.example.util.SecurityUtils.hashPin("1234")
                )
            )
        }
    }

    fun getCurrentMonthPeriod(): String {
        val sdf = SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))
        return sdf.format(Date())
    }

    fun generateInvoiceNumber(): String {
        val sdf = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault())
        val rnd = (100..999).random()
        return "INV-${sdf.format(Date())}-$rnd"
    }

    // -------------------------------------------------------------
    // PENGELUARAN & KATEGORI OPERASIONAL ISP (ROOM + MYSQL SYNC)
    // -------------------------------------------------------------
    val allExpenseCategories: Flow<List<ExpenseCategoryEntity>> = db.expenseCategoryDao().getAllCategories()
    val allExpenses: Flow<List<ExpenseEntity>> = db.expenseDao().getAllExpenses()
    val expenseCount: Flow<Int> = db.expenseDao().getExpenseCount()

    suspend fun getAllExpenseCategoriesSync(): List<ExpenseCategoryEntity> = db.expenseCategoryDao().getAllCategoriesSync()
    suspend fun getAllExpensesSync(): List<ExpenseEntity> = db.expenseDao().getAllExpensesSync()

    suspend fun ensureDefaultExpenseCategoriesExist() {
        if (db.expenseCategoryDao().getAllCategoriesSync().isEmpty()) {
            val now = System.currentTimeMillis()
            db.expenseCategoryDao().insertCategories(
                AppDatabase.DEFAULT_EXPENSE_CATEGORIES.map { it.copy(updatedAt = now) }
            )
        }
    }

    suspend fun insertExpenseCategory(category: ExpenseCategoryEntity): Long {
        val cleanName = category.name.trim().replace(Regex("\\s+"), " ")
        require(cleanName.isNotEmpty()) { "Nama kategori tidak boleh kosong" }
        val existing = db.expenseCategoryDao().getAllCategoriesSync().firstOrNull {
            it.id != category.id && it.name.equals(cleanName, ignoreCase = true)
        }
        require(existing == null) { "Kategori \"$cleanName\" sudah ada" }
        val now = System.currentTimeMillis()
        val toSave = if (category.id == 0L) {
            category.copy(
                id = com.example.util.IdGenerator.generateUniqueId(),
                name = cleanName,
                isDefault = false,
                updatedAt = now
            )
        } else {
            category.copy(name = cleanName, updatedAt = now)
        }
        db.expenseCategoryDao().insertCategory(toSave)
        syncDirectPush("EXPENSE_CATEGORY", toSave.id, "UPSERT") { it.pushExpenseCategory(toSave) }
        return toSave.id
    }

    suspend fun updateExpenseCategory(category: ExpenseCategoryEntity) {
        val cleanName = category.name.trim().replace(Regex("\\s+"), " ")
        require(cleanName.isNotEmpty()) { "Nama kategori tidak boleh kosong" }
        val existing = db.expenseCategoryDao().getAllCategoriesSync().firstOrNull {
            it.id != category.id && it.name.equals(cleanName, ignoreCase = true)
        }
        require(existing == null) { "Kategori \"$cleanName\" sudah ada" }
        val baseUpdatedAt = db.expenseCategoryDao().getCategoryById(category.id)?.updatedAt ?: category.updatedAt
        val updated = category.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        db.expenseCategoryDao().updateCategory(updated)
        syncDirectPush("EXPENSE_CATEGORY", updated.id, "UPSERT", baseUpdatedAt = baseUpdatedAt) {
            it.pushExpenseCategory(updated, expectedUpdatedAt = baseUpdatedAt)
        }
    }

    suspend fun deleteExpenseCategory(category: ExpenseCategoryEntity) {
        require(!category.isDefault) { "Kategori bawaan tidak dapat dihapus" }
        db.expenseCategoryDao().deleteCategory(category)
        syncDirectPush("EXPENSE_CATEGORY", category.id, "DELETE") { it.deleteExpenseCategory(category.id) }
    }

    suspend fun insertExpense(expense: ExpenseEntity): Long {
        val cleanTitle = expense.title.trim().replace(Regex("\\s+"), " ")
        require(cleanTitle.isNotEmpty()) { "Judul pengeluaran tidak boleh kosong" }
        require(expense.amount > 0L) { "Nominal pengeluaran harus lebih dari 0" }
        val now = System.currentTimeMillis()
        val toSave = if (expense.id == 0L) {
            expense.copy(
                id = com.example.util.IdGenerator.generateUniqueId(),
                title = cleanTitle,
                notes = expense.notes.trim(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            expense.copy(
                title = cleanTitle,
                notes = expense.notes.trim(),
                updatedAt = now
            )
        }
        db.expenseDao().insertExpense(toSave)
        syncDirectPush("EXPENSE", toSave.id, "UPSERT") { it.pushExpense(toSave) }
        return toSave.id
    }

    suspend fun updateExpense(expense: ExpenseEntity) {
        val cleanTitle = expense.title.trim().replace(Regex("\\s+"), " ")
        require(cleanTitle.isNotEmpty()) { "Judul pengeluaran tidak boleh kosong" }
        require(expense.amount > 0L) { "Nominal pengeluaran harus lebih dari 0" }
        val baseUpdatedAt = db.expenseDao().getExpenseById(expense.id)?.updatedAt ?: expense.updatedAt
        val updated = expense.copy(
            title = cleanTitle,
            notes = expense.notes.trim(),
            updatedAt = System.currentTimeMillis()
        )
        db.expenseDao().updateExpense(updated)
        syncDirectPush("EXPENSE", updated.id, "UPSERT", baseUpdatedAt = baseUpdatedAt) {
            it.pushExpense(updated, expectedUpdatedAt = baseUpdatedAt)
        }
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        db.expenseDao().deleteExpense(expense)
        syncDirectPush("EXPENSE", expense.id, "DELETE") { it.deleteExpense(expense.id) }
    }

    // -------------------------------------------------------------
    // BACKUP & RESTORE DATA LOKAL (ROOM DATABASE)
    // -------------------------------------------------------------
    suspend fun getAllCustomersSync(): List<CustomerEntity> = db.customerDao().getAllCustomersSync()
    suspend fun getAllPlansSync(): List<PackagePlanEntity> = db.packagePlanDao().getAllPlansSync()
    suspend fun getAllTransactionsSync(): List<TransactionEntity> = db.transactionDao().getAllTransactionsSync()
    suspend fun getAllBillsSync(): List<BillEntity> = db.billDao().getAllBillsSync()
    suspend fun getAllSettlementBatchesSync(): List<SettlementBatchEntity> = db.settlementDao().getAllSettlementBatchesSync()
    suspend fun getAllStaffSync(): List<StaffEntity> = db.staffDao().getAllStaffSync()

    suspend fun restoreAllData(
        customers: List<CustomerEntity>,
        plans: List<PackagePlanEntity>,
        transactions: List<TransactionEntity>,
        bills: List<BillEntity>,
        batches: List<SettlementBatchEntity>,
        staffList: List<StaffEntity>,
        cleanReplace: Boolean,
        expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
        expenses: List<ExpenseEntity> = emptyList()
    ) {
        if (cleanReplace) {
            db.customerDao().clearAllCustomers()
            db.packagePlanDao().clearAllPlans()
            db.transactionDao().clearAllTransactions()
            db.billDao().clearAllBills()
            db.settlementDao().clearAllSettlements()
            if (staffList.isNotEmpty()) {
                db.staffDao().clearAllStaff()
            }
            if (expenseCategories.isNotEmpty()) {
                db.expenseCategoryDao().clearAllCategories()
            }
            if (expenses.isNotEmpty()) {
                db.expenseDao().clearAllExpenses()
            }
        }

        if (customers.isNotEmpty()) db.customerDao().insertCustomers(customers)
        if (plans.isNotEmpty()) db.packagePlanDao().insertPlans(plans)
        if (transactions.isNotEmpty()) db.transactionDao().insertTransactions(transactions)
        if (bills.isNotEmpty()) db.billDao().insertBills(bills)
        if (batches.isNotEmpty()) db.settlementDao().insertSettlementBatches(batches)
        if (staffList.isNotEmpty()) {
            db.staffDao().insertStaffList(staffList)
        } else {
            ensureDefaultStaffExist()
        }
        if (expenseCategories.isNotEmpty()) {
            db.expenseCategoryDao().insertCategories(expenseCategories)
        } else {
            ensureDefaultExpenseCategoriesExist()
        }
        if (expenses.isNotEmpty()) {
            db.expenseDao().insertExpenses(expenses)
        }
    }

    // -------------------------------------------------------------
    // App Settings (Printer, Format Struk & QRIS GoPay Merchant)
    // -------------------------------------------------------------
    val appSettings: Flow<com.example.data.local.entity.AppSettingsEntity?> = db.appSettingsDao().getSettings()

    suspend fun getAppSettingsSync(): com.example.data.local.entity.AppSettingsEntity {
        val existing = db.appSettingsDao().getSettingsSync()
        if (existing != null) return existing
        val defaultSettings = com.example.data.local.entity.AppSettingsEntity()
        db.appSettingsDao().insertOrUpdate(defaultSettings)
        return defaultSettings
    }

    suspend fun savePrinterSettings(
        businessName: String,
        businessAddress: String,
        businessPhone: String,
        footerMessage: String,
        receiptTemplate: String,
        feedLines: Int,
        isAutoCut: Boolean = false,
        printerMac: String? = null,
        printerName: String? = null
    ) {
        val current = getAppSettingsSync()
        val updated = current.copy(
            businessName = businessName,
            businessAddress = businessAddress,
            businessPhone = businessPhone,
            footerMessage = footerMessage,
            receiptTemplate = receiptTemplate,
            feedLines = feedLines,
            isAutoCutEnabled = isAutoCut,
            printerMacAddress = printerMac ?: current.printerMacAddress,
            printerName = printerName ?: current.printerName,
            updatedAt = System.currentTimeMillis()
        )
        db.appSettingsDao().insertOrUpdate(updated)
        syncDirectPush("SETTINGS", 1L, "UPSERT") { it.pushAppSettings(updated) }
    }

    suspend fun saveQrisSettings(
        rawPayload: String,
        merchantName: String,
        merchantCity: String,
        nmid: String,
        isCustom: Boolean,
        imagePath: String?
    ) {
        val current = getAppSettingsSync()
        val updated = current.copy(
            qrisRawPayload = rawPayload,
            qrisMerchantName = merchantName,
            qrisMerchantCity = merchantCity,
            qrisNmid = nmid,
            qrisIsCustom = isCustom,
            qrisImagePath = imagePath ?: current.qrisImagePath,
            updatedAt = System.currentTimeMillis()
        )
        db.appSettingsDao().insertOrUpdate(updated)
        syncDirectPush("SETTINGS", 1L, "UPSERT") { it.pushAppSettings(updated) }
    }

    suspend fun restoreAppSettings(settings: com.example.data.local.entity.AppSettingsEntity) {
        db.appSettingsDao().insertOrUpdate(settings)
    }
}

