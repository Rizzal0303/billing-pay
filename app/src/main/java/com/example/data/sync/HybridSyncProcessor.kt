package com.example.data.sync

import com.example.data.local.AppDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.SettlementBatchEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.TransactionEntity
import org.json.JSONArray
import org.json.JSONObject

class HybridSyncProcessor(
    private val db: AppDatabase,
    private val applySettings: suspend (JSONObject, Boolean) -> Boolean
) {
    companion object {
        const val SYNC_MODE_FULL = "FULL"
        const val SYNC_MODE_DELTA = "DELTA"
        const val DELETE_CHUNK_SIZE = 500
    }

    data class FullSyncOutcome(
        val serverTime: Long,
        val customerCount: Int,
        val packageCount: Int,
        val transactionCount: Int,
        val settlementCount: Int,
        val staffCount: Int,
        val conflictCount: Int = 0,
        val summary: String
    )

    data class DeltaSyncOutcome(
        val serverTime: Long,
        val upsertedCount: Int,
        val deletedCount: Int,
        val conflictCount: Int = 0,
        val summary: String
    )

    private data class PendingIdsSnapshot(
        val customerIds: Set<Long>,
        val packageIds: Set<Long>,
        val transactionIds: Set<Long>,
        val settlementIds: Set<Long>,
        val staffIds: Set<Long>,
        val expenseCategoryIds: Set<Long>,
        val expenseIds: Set<Long>,
        val hasPendingSettings: Boolean,
        val baseUpdatedAtByKey: Map<Pair<String, Long>, Long>,
        val actionByKey: Map<Pair<String, Long>, String>
    )

    private suspend fun loadPendingSnapshot(): PendingIdsSnapshot {
        val pendingList = db.syncQueueDao().getAllPending()
        val baseMap = mutableMapOf<Pair<String, Long>, Long>()
        val actionMap = mutableMapOf<Pair<String, Long>, String>()
        for (item in pendingList) {
            val key = item.entityType to item.entityId
            baseMap[key] = item.baseUpdatedAt
            actionMap[key] = item.action
        }
        return PendingIdsSnapshot(
            customerIds = pendingList.filter { it.entityType == "CUSTOMER" }.map { it.entityId }.toSet(),
            packageIds = pendingList.filter { it.entityType == "PACKAGE" }.map { it.entityId }.toSet(),
            transactionIds = pendingList.filter { it.entityType == "TRANSACTION" }.map { it.entityId }.toSet(),
            settlementIds = pendingList.filter { it.entityType == "SETTLEMENT" }.map { it.entityId }.toSet(),
            staffIds = pendingList.filter { it.entityType == "STAFF" }.map { it.entityId }.toSet(),
            expenseCategoryIds = pendingList.filter { it.entityType == "EXPENSE_CATEGORY" }.map { it.entityId }.toSet(),
            expenseIds = pendingList.filter { it.entityType == "EXPENSE" }.map { it.entityId }.toSet(),
            hasPendingSettings = pendingList.any { it.entityType == "SETTINGS" },
            baseUpdatedAtByKey = baseMap,
            actionByKey = actionMap
        )
    }

    private suspend fun evaluateConflict(
        pending: PendingIdsSnapshot,
        entityType: String,
        entityId: Long,
        displayTitle: String,
        localUpdatedAt: Long,
        serverUpdatedAt: Long,
        localJson: String,
        serverJson: String
    ): Boolean {
        val key = entityType to entityId
        if (pending.actionByKey[key] != "UPSERT") return false
        val baseUpdatedAt = pending.baseUpdatedAtByKey[key] ?: 0L
        if (baseUpdatedAt <= 0L || serverUpdatedAt <= baseUpdatedAt) return false

        return if (SyncConflictHelper.hasMeaningfulDiff(entityType, localJson, serverJson)) {
            db.syncConflictDao().upsertConflict(
                SyncConflictEntity(
                    entityType = entityType,
                    entityId = entityId,
                    displayTitle = displayTitle,
                    localUpdatedAt = localUpdatedAt,
                    serverUpdatedAt = serverUpdatedAt,
                    baseUpdatedAt = baseUpdatedAt,
                    localJson = localJson,
                    serverJson = serverJson,
                    detectedAt = System.currentTimeMillis()
                )
            )
            true
        } else {
            db.syncConflictDao().deleteByEntity(entityType, entityId)
            false
        }
    }

    private suspend fun detectCustomerConflicts(
        serverList: List<CustomerEntity>,
        pending: PendingIdsSnapshot
    ): Int {
        var count = 0
        for (server in serverList) {
            if (server.id !in pending.customerIds) continue
            val local = db.customerDao().getCustomerById(server.id) ?: continue
            val hasConflict = evaluateConflict(
                pending = pending,
                entityType = "CUSTOMER",
                entityId = server.id,
                displayTitle = server.name.ifBlank { local.name },
                localUpdatedAt = local.updatedAt,
                serverUpdatedAt = server.updatedAt,
                localJson = SyncConflictHelper.customerToJson(local).toString(),
                serverJson = SyncConflictHelper.customerToJson(server).toString()
            )
            if (hasConflict) count++
        }
        return count
    }

    private suspend fun detectPackageConflicts(
        serverList: List<PackagePlanEntity>,
        pending: PendingIdsSnapshot
    ): Int {
        var count = 0
        for (server in serverList) {
            if (server.id !in pending.packageIds) continue
            val local = db.packagePlanDao().getPlanById(server.id) ?: continue
            val hasConflict = evaluateConflict(
                pending = pending,
                entityType = "PACKAGE",
                entityId = server.id,
                displayTitle = server.name.ifBlank { local.name },
                localUpdatedAt = local.updatedAt,
                serverUpdatedAt = server.updatedAt,
                localJson = SyncConflictHelper.packageToJson(local).toString(),
                serverJson = SyncConflictHelper.packageToJson(server).toString()
            )
            if (hasConflict) count++
        }
        return count
    }

    private suspend fun detectStaffConflicts(
        serverList: List<StaffEntity>,
        pending: PendingIdsSnapshot
    ): Int {
        var count = 0
        for (server in serverList) {
            if (server.id !in pending.staffIds) continue
            val local = db.staffDao().getStaffById(server.id) ?: continue
            val hasConflict = evaluateConflict(
                pending = pending,
                entityType = "STAFF",
                entityId = server.id,
                displayTitle = server.name.ifBlank { local.name },
                localUpdatedAt = local.updatedAt,
                serverUpdatedAt = server.updatedAt,
                localJson = SyncConflictHelper.staffToJson(local).toString(),
                serverJson = SyncConflictHelper.staffToJson(server).toString()
            )
            if (hasConflict) count++
        }
        return count
    }

    private suspend fun detectExpenseCategoryConflicts(
        serverList: List<ExpenseCategoryEntity>,
        pending: PendingIdsSnapshot
    ): Int {
        var count = 0
        for (server in serverList) {
            if (server.id !in pending.expenseCategoryIds) continue
            val local = db.expenseCategoryDao().getCategoryById(server.id) ?: continue
            val hasConflict = evaluateConflict(
                pending = pending,
                entityType = "EXPENSE_CATEGORY",
                entityId = server.id,
                displayTitle = server.name.ifBlank { local.name },
                localUpdatedAt = local.updatedAt,
                serverUpdatedAt = server.updatedAt,
                localJson = SyncConflictHelper.expenseCategoryToJson(local).toString(),
                serverJson = SyncConflictHelper.expenseCategoryToJson(server).toString()
            )
            if (hasConflict) count++
        }
        return count
    }

    private suspend fun detectExpenseConflicts(
        serverList: List<ExpenseEntity>,
        pending: PendingIdsSnapshot
    ): Int {
        var count = 0
        for (server in serverList) {
            if (server.id !in pending.expenseIds) continue
            val local = db.expenseDao().getExpenseById(server.id) ?: continue
            val hasConflict = evaluateConflict(
                pending = pending,
                entityType = "EXPENSE",
                entityId = server.id,
                displayTitle = server.title.ifBlank { local.title },
                localUpdatedAt = local.updatedAt,
                serverUpdatedAt = server.updatedAt,
                localJson = SyncConflictHelper.expenseToJson(local).toString(),
                serverJson = SyncConflictHelper.expenseToJson(server).toString()
            )
            if (hasConflict) count++
        }
        return count
    }

    suspend fun applyFullReconcile(
        json: JSONObject,
        forceSettings: Boolean,
        clearOnEmptyServer: Boolean
    ): FullSyncOutcome {
        val data = json.getJSONObject("data")
        val serverTime = json.optLong("server_time", 0L)
        val fallbackNow = if (serverTime > 0L) serverTime else System.currentTimeMillis()
        val pending = loadPendingSnapshot()
        var conflictCount = 0

        // 1. Customers
        val customersArray = data.optJSONArray("customers")
        val customerList = parseCustomers(customersArray, fallbackNow)
        if (customersArray != null) {
            conflictCount += detectCustomerConflicts(customerList, pending)
            val safeToInsert = customerList.filter { it.id !in pending.customerIds }
            if (safeToInsert.isNotEmpty()) {
                db.customerDao().insertCustomers(safeToInsert)
            }
            val keepIds = (customerList.map { it.id } + pending.customerIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.customerDao().deleteCustomersNotIn(keepIds)
            } else if (clearOnEmptyServer && pending.customerIds.isEmpty()) {
                db.customerDao().clearAllCustomers()
            }
        }

        // 2. Packages
        val packagesArray = data.optJSONArray("packages")
        val packageList = parsePackages(packagesArray, fallbackNow)
        if (packagesArray != null) {
            conflictCount += detectPackageConflicts(packageList, pending)
            val safeToInsert = packageList.filter { it.id !in pending.packageIds }
            if (safeToInsert.isNotEmpty()) {
                db.packagePlanDao().insertPlans(safeToInsert)
            }
            val keepIds = (packageList.map { it.id } + pending.packageIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.packagePlanDao().deletePlansNotIn(keepIds)
            } else if (clearOnEmptyServer && pending.packageIds.isEmpty()) {
                db.packagePlanDao().clearAllPlans()
            }
        }

        // 3. Transactions
        val transactionsArray = data.optJSONArray("transactions")
        val transactionList = parseTransactions(transactionsArray, fallbackNow)
        if (transactionsArray != null) {
            val deduplicated = transactionList.distinctBy { "${it.customerId}_${it.periodMonth}" }
            val safeToInsert = deduplicated.filter { it.id !in pending.transactionIds }
            if (safeToInsert.isNotEmpty()) {
                db.transactionDao().insertTransactions(safeToInsert)
            }
            val keepIds = (deduplicated.map { it.id } + pending.transactionIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.transactionDao().deleteTransactionsNotIn(keepIds)
            } else if (clearOnEmptyServer && pending.transactionIds.isEmpty()) {
                db.transactionDao().clearAllTransactions()
            }

            for (tx in deduplicated) {
                db.billDao().markBillAsPaidByCustomerAndPeriod(
                    customerId = tx.customerId,
                    periodMonth = tx.periodMonth,
                    paidAt = tx.paidAt,
                    paymentMethod = tx.paymentMethod,
                    cashierName = tx.cashierName,
                    invoiceNumber = tx.invoiceNumber
                )
            }
        }

        // 4. Settlement Batches
        val settlementsArray = data.optJSONArray("settlements") ?: data.optJSONArray("settlement_batches")
        val settlementList = parseSettlements(settlementsArray, fallbackNow)
        if (settlementsArray != null) {
            val safeToInsert = settlementList.filter { it.id !in pending.settlementIds }
            if (safeToInsert.isNotEmpty()) {
                db.settlementDao().insertSettlementBatches(safeToInsert)
            }
            val keepIds = (settlementList.map { it.id } + pending.settlementIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.settlementDao().deleteSettlementsNotIn(keepIds)
            } else if (clearOnEmptyServer && pending.settlementIds.isEmpty()) {
                db.settlementDao().clearAllSettlements()
            }
        }

        // 5. Staff
        val staffArray = data.optJSONArray("staff")
        val staffList = parseStaff(staffArray, fallbackNow)
        if (staffArray != null) {
            conflictCount += detectStaffConflicts(staffList, pending)
            val safeToInsert = staffList.filter { it.id !in pending.staffIds }
            if (safeToInsert.isNotEmpty()) {
                db.staffDao().insertStaffList(safeToInsert)
            }
            val keepIds = (staffList.map { it.id } + pending.staffIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.staffDao().deleteStaffNotIn(keepIds)
            }
        }

        // 6. Expense Categories (aman untuk server PHP lama jika field belum dikirim)
        val expenseCategoriesArray = data.optJSONArray("expense_categories")
        val expenseCategoryList = parseExpenseCategories(expenseCategoriesArray, fallbackNow)
        if (expenseCategoriesArray != null) {
            conflictCount += detectExpenseCategoryConflicts(expenseCategoryList, pending)
            val safeToInsert = expenseCategoryList.filter { it.id !in pending.expenseCategoryIds }
            if (safeToInsert.isNotEmpty()) {
                db.expenseCategoryDao().insertCategories(safeToInsert)
            }
            val keepIds = (expenseCategoryList.map { it.id } + pending.expenseCategoryIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.expenseCategoryDao().deleteCategoriesNotIn(keepIds)
            }
        }

        // 7. Expenses (aman untuk server PHP lama jika field belum dikirim)
        val expensesArray = data.optJSONArray("expenses")
        val expenseList = parseExpenses(expensesArray, fallbackNow)
        if (expensesArray != null) {
            conflictCount += detectExpenseConflicts(expenseList, pending)
            val safeToInsert = expenseList.filter { it.id !in pending.expenseIds }
            if (safeToInsert.isNotEmpty()) {
                db.expenseDao().insertExpenses(safeToInsert)
            }
            val keepIds = (expenseList.map { it.id } + pending.expenseIds).distinct()
            if (keepIds.isNotEmpty()) {
                db.expenseDao().deleteExpensesNotIn(keepIds)
            } else if (clearOnEmptyServer && pending.expenseIds.isEmpty()) {
                db.expenseDao().clearAllExpenses()
            }
        }

        // 8. Settings
        val settingsObj = data.optJSONObject("settings")
        if (settingsObj != null && !pending.hasPendingSettings) {
            applySettings(settingsObj, forceSettings)
        }

        val baseSummary = if (forceSettings) {
            "Sukses unduh: ${customerList.size} Pelanggan, ${packageList.size} Paket, ${transactionList.size} Transaksi, ${settlementList.size} Setoran"
        } else {
            "Data seragam (Full): ${customerList.size} Pelanggan, ${transactionList.size} Transaksi, ${settlementList.size} Setoran"
        }
        val summary = if (conflictCount > 0) {
            "$baseSummary • $conflictCount konflik edit perlu ditinjau"
        } else {
            baseSummary
        }

        return FullSyncOutcome(
            serverTime = serverTime,
            customerCount = customerList.size,
            packageCount = packageList.size,
            transactionCount = transactionList.size,
            settlementCount = settlementList.size,
            staffCount = staffList.size,
            conflictCount = conflictCount,
            summary = summary
        )
    }

    suspend fun applyDeltaPayload(json: JSONObject): DeltaSyncOutcome {
        val data = json.optJSONObject("data") ?: JSONObject()
        val serverTime = json.optLong("server_time", 0L)
        val fallbackNow = if (serverTime > 0L) serverTime else System.currentTimeMillis()
        val pending = loadPendingSnapshot()

        var upsertedCount = 0
        var deletedCount = 0
        var conflictCount = 0

        // 1. Apply Deletes from Tombstones first (respecting pending local changes)
        val deletedObj = data.optJSONObject("deleted")
        if (deletedObj != null) {
            val delCustomers = parseIdArray(deletedObj.optJSONArray("customers"))
                .filter { it !in pending.customerIds }
            if (delCustomers.isNotEmpty()) {
                delCustomers.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.customerDao().deleteCustomersByIds(chunk)
                }
                deletedCount += delCustomers.size
            }

            val delPackages = parseIdArray(deletedObj.optJSONArray("packages"))
                .filter { it !in pending.packageIds }
            if (delPackages.isNotEmpty()) {
                delPackages.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.packagePlanDao().deletePlansByIds(chunk)
                }
                deletedCount += delPackages.size
            }

            val delTransactions = parseIdArray(deletedObj.optJSONArray("transactions"))
                .filter { it !in pending.transactionIds }
            if (delTransactions.isNotEmpty()) {
                val restoreNow = System.currentTimeMillis()
                delTransactions.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    val existingTxs = db.transactionDao().getTransactionsByIdsSync(chunk)
                    for (tx in existingTxs) {
                        db.billDao().restoreBillUnpaidByCustomerAndPeriod(
                            customerId = tx.customerId,
                            periodMonth = tx.periodMonth,
                            updatedAt = restoreNow
                        )
                    }
                    db.transactionDao().deleteTransactionsByIds(chunk)
                }
                deletedCount += delTransactions.size
            }

            val delSettlements = parseIdArray(deletedObj.optJSONArray("settlements"))
                .filter { it !in pending.settlementIds }
            if (delSettlements.isNotEmpty()) {
                delSettlements.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.settlementDao().deleteSettlementsByIds(chunk)
                }
                deletedCount += delSettlements.size
            }

            val delStaff = parseIdArray(deletedObj.optJSONArray("staff"))
                .filter { it !in pending.staffIds }
            if (delStaff.isNotEmpty()) {
                delStaff.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.staffDao().deleteStaffByIds(chunk)
                }
                deletedCount += delStaff.size
            }

            val delExpenseCategories = parseIdArray(deletedObj.optJSONArray("expense_categories"))
                .filter { it !in pending.expenseCategoryIds }
            if (delExpenseCategories.isNotEmpty()) {
                delExpenseCategories.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.expenseCategoryDao().deleteCategoriesByIds(chunk)
                }
                deletedCount += delExpenseCategories.size
            }

            val delExpenses = parseIdArray(deletedObj.optJSONArray("expenses"))
                .filter { it !in pending.expenseIds }
            if (delExpenses.isNotEmpty()) {
                delExpenses.chunked(DELETE_CHUNK_SIZE).forEach { chunk ->
                    db.expenseDao().deleteExpensesByIds(chunk)
                }
                deletedCount += delExpenses.size
            }
        }

        // 2. Apply Delta Upserts (respecting pending local changes & detecting edit conflicts)
        val allCustomers = parseCustomers(data.optJSONArray("customers"), fallbackNow)
        conflictCount += detectCustomerConflicts(allCustomers, pending)
        val customers = allCustomers.filter { it.id !in pending.customerIds }
        if (customers.isNotEmpty()) {
            db.customerDao().insertCustomers(customers)
            upsertedCount += customers.size
        }

        val allPackages = parsePackages(data.optJSONArray("packages"), fallbackNow)
        conflictCount += detectPackageConflicts(allPackages, pending)
        val packages = allPackages.filter { it.id !in pending.packageIds }
        if (packages.isNotEmpty()) {
            db.packagePlanDao().insertPlans(packages)
            upsertedCount += packages.size
        }

        val transactions = parseTransactions(data.optJSONArray("transactions"), fallbackNow)
            .distinctBy { "${it.customerId}_${it.periodMonth}" }
            .filter { it.id !in pending.transactionIds }
        if (transactions.isNotEmpty()) {
            db.transactionDao().insertTransactions(transactions)
            for (tx in transactions) {
                db.billDao().markBillAsPaidByCustomerAndPeriod(
                    customerId = tx.customerId,
                    periodMonth = tx.periodMonth,
                    paidAt = tx.paidAt,
                    paymentMethod = tx.paymentMethod,
                    cashierName = tx.cashierName,
                    invoiceNumber = tx.invoiceNumber
                )
            }
            upsertedCount += transactions.size
        }

        val settlementsArray = data.optJSONArray("settlements") ?: data.optJSONArray("settlement_batches")
        val settlements = parseSettlements(settlementsArray, fallbackNow)
            .filter { it.id !in pending.settlementIds }
        if (settlements.isNotEmpty()) {
            db.settlementDao().insertSettlementBatches(settlements)
            upsertedCount += settlements.size
        }

        val allStaff = parseStaff(data.optJSONArray("staff"), fallbackNow)
        conflictCount += detectStaffConflicts(allStaff, pending)
        val staff = allStaff.filter { it.id !in pending.staffIds }
        if (staff.isNotEmpty()) {
            db.staffDao().insertStaffList(staff)
            upsertedCount += staff.size
        }

        val allExpenseCategories = parseExpenseCategories(data.optJSONArray("expense_categories"), fallbackNow)
        conflictCount += detectExpenseCategoryConflicts(allExpenseCategories, pending)
        val expenseCategories = allExpenseCategories.filter { it.id !in pending.expenseCategoryIds }
        if (expenseCategories.isNotEmpty()) {
            db.expenseCategoryDao().insertCategories(expenseCategories)
            upsertedCount += expenseCategories.size
        }

        val allExpenses = parseExpenses(data.optJSONArray("expenses"), fallbackNow)
        conflictCount += detectExpenseConflicts(allExpenses, pending)
        val expenses = allExpenses.filter { it.id !in pending.expenseIds }
        if (expenses.isNotEmpty()) {
            db.expenseDao().insertExpenses(expenses)
            upsertedCount += expenses.size
        }

        val settingsObj = data.optJSONObject("settings")
        if (settingsObj != null && !pending.hasPendingSettings) {
            if (applySettings(settingsObj, false)) {
                upsertedCount++
            }
        }

        val summary = when {
            conflictCount > 0 -> "Delta sync: $conflictCount konflik edit ditemukan"
            upsertedCount == 0 && deletedCount == 0 -> "Delta sync: Tidak ada perubahan baru"
            else -> "Delta sync: $upsertedCount data diperbarui, $deletedCount data dihapus"
        }

        return DeltaSyncOutcome(
            serverTime = serverTime,
            upsertedCount = upsertedCount,
            deletedCount = deletedCount,
            conflictCount = conflictCount,
            summary = summary
        )
    }

    private fun parseIdArray(array: JSONArray?): List<Long> {
        if (array == null) return emptyList()
        val ids = mutableListOf<Long>()
        for (i in 0 until array.length()) {
            val id = array.optLong(i, 0L)
            if (id > 0L) ids.add(id)
        }
        return ids.distinct()
    }

    private fun parseCustomers(array: JSONArray?, fallbackNow: Long): List<CustomerEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<CustomerEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                CustomerEntity(
                    id = obj.optLong("id"),
                    customerCode = obj.optString("customerCode"),
                    name = obj.optString("name"),
                    phone = obj.optString("phone"),
                    address = obj.optString("address"),
                    odpLocation = obj.optString("odpLocation", ""),
                    packageId = obj.optLong("packageId"),
                    packageName = obj.optString("packageName"),
                    monthlyFee = obj.optLong("monthlyFee"),
                    dueDay = obj.optInt("dueDay", 10),
                    ipOrPppoe = obj.optString("ipOrPppoe", ""),
                    status = obj.optString("status", "ACTIVE"),
                    createdAt = obj.optLong("createdAt", fallbackNow),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parsePackages(array: JSONArray?, fallbackNow: Long): List<PackagePlanEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<PackagePlanEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                PackagePlanEntity(
                    id = obj.optLong("id"),
                    name = obj.optString("name"),
                    speedMbps = obj.optInt("speedMbps"),
                    price = obj.optLong("price"),
                    description = obj.optString("description", ""),
                    isActive = obj.optBoolean("isActive", true),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parseTransactions(array: JSONArray?, fallbackNow: Long): List<TransactionEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<TransactionEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val settlementId = if (obj.isNull("settlementBatchId")) null else obj.optLong("settlementBatchId")
            val settlementNum = if (obj.isNull("settlementBatchNumber")) null else obj.optString("settlementBatchNumber")
            val depositedAt = if (obj.isNull("depositedAt")) null else obj.optLong("depositedAt")
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow

            list.add(
                TransactionEntity(
                    id = obj.optLong("id"),
                    invoiceNumber = obj.optString("invoiceNumber"),
                    customerId = obj.optLong("customerId"),
                    customerName = obj.optString("customerName"),
                    customerCode = obj.optString("customerCode"),
                    packageName = obj.optString("packageName"),
                    monthlyFee = obj.optLong("monthlyFee"),
                    adminFee = obj.optLong("adminFee", 0L),
                    discount = obj.optLong("discount", 0L),
                    totalAmount = obj.optLong("totalAmount"),
                    periodMonth = obj.optString("periodMonth"),
                    paymentMethod = obj.optString("paymentMethod", "TUNAI"),
                    cashierName = obj.optString("cashierName", "Kasir Utama"),
                    cashierRole = obj.optString("cashierRole", "KASIR"),
                    notes = obj.optString("notes", ""),
                    paidAt = obj.optLong("paidAt", fallbackNow),
                    isPrinted = obj.optBoolean("isPrinted", false),
                    isDeposited = obj.optBoolean("isDeposited", false),
                    settlementBatchId = settlementId,
                    settlementBatchNumber = settlementNum,
                    depositedAt = depositedAt,
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parseSettlements(array: JSONArray?, fallbackNow: Long): List<SettlementBatchEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<SettlementBatchEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                SettlementBatchEntity(
                    id = obj.optLong("id"),
                    batchNumber = obj.optString("batchNumber"),
                    periodMonth = obj.optString("periodMonth"),
                    cashierName = obj.optString("cashierName"),
                    recipientName = obj.optString("recipientName", "Owner / Admin"),
                    totalAmount = obj.optLong("totalAmount"),
                    totalCashAmount = obj.optLong("totalCashAmount", 0L),
                    totalNonCashAmount = obj.optLong("totalNonCashAmount", 0L),
                    customerCount = obj.optInt("customerCount", 0),
                    notes = obj.optString("notes", ""),
                    createdAt = obj.optLong("createdAt", fallbackNow),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parseStaff(array: JSONArray?, fallbackNow: Long): List<StaffEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<StaffEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                StaffEntity(
                    id = obj.optLong("id"),
                    username = obj.optString("username"),
                    name = obj.optString("name"),
                    role = obj.optString("role", "KASIR"),
                    phone = obj.optString("phone", ""),
                    pin = obj.optString("pin", "1234"),
                    isActive = obj.optBoolean("isActive", true),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parseExpenseCategories(array: JSONArray?, fallbackNow: Long): List<ExpenseCategoryEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<ExpenseCategoryEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                ExpenseCategoryEntity(
                    id = obj.optLong("id"),
                    name = obj.optString("name"),
                    iconKey = obj.optString("iconKey", "OTHER"),
                    colorHex = obj.optString("colorHex", "#64748B"),
                    isDefault = obj.optBoolean("isDefault", false),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }

    private fun parseExpenses(array: JSONArray?, fallbackNow: Long): List<ExpenseEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<ExpenseEntity>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val syncUpdated = obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L } ?: fallbackNow
            list.add(
                ExpenseEntity(
                    id = obj.optLong("id"),
                    title = obj.optString("title"),
                    categoryId = obj.optLong("categoryId", 0L),
                    categoryName = obj.optString("categoryName", "Lain-lain"),
                    categoryColorHex = obj.optString("categoryColorHex", "#64748B"),
                    amount = obj.optLong("amount", 0L),
                    paymentMethod = obj.optString("paymentMethod", "TUNAI"),
                    expenseDate = obj.optLong("expenseDate", fallbackNow),
                    notes = obj.optString("notes", ""),
                    recordedBy = obj.optString("recordedBy", "Admin"),
                    createdAt = obj.optLong("createdAt", fallbackNow),
                    updatedAt = syncUpdated
                )
            )
        }
        return list
    }
}
