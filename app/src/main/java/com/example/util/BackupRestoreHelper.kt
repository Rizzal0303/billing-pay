package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.example.data.local.entity.*
import com.example.data.repository.BillingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupMetadata(
    val appName: String,
    val version: String,
    val exportedAt: Long,
    val formattedDate: String,
    val deviceModel: String,
    val totalCustomers: Int,
    val totalPackages: Int,
    val totalTransactions: Int,
    val totalBills: Int,
    val totalSettlements: Int,
    val totalStaff: Int,
    val totalExpenseCategories: Int = 0,
    val totalExpenses: Int = 0
)

data class AppSettingsBackup(
    val businessName: String = "",
    val businessAddress: String = "",
    val businessPhone: String = "",
    val footerMessage: String = "",
    val receiptTemplate: String = "MODERN",
    val feedLines: Int = 1,
    val isAutoCutEnabled: Boolean = false,
    val printerMacAddress: String? = null,
    val printerName: String? = null,
    val qrisRawPayload: String = "",
    val qrisMerchantName: String = "",
    val qrisMerchantCity: String = "",
    val qrisNmid: String = "",
    val qrisIsCustom: Boolean = false,
    val mysqlPublicUrl: String = "",
    val mysqlApiKey: String = "",
    val waDueTemplate: String = "",
    val waReceiptTemplate: String = ""
)

data class BackupPayload(
    val metadata: BackupMetadata,
    val customers: List<CustomerEntity>,
    val packages: List<PackagePlanEntity>,
    val transactions: List<TransactionEntity>,
    val bills: List<BillEntity>,
    val settlements: List<SettlementBatchEntity>,
    val staffList: List<StaffEntity>,
    val settings: AppSettingsBackup? = null,
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList()
)

data class RestoreResult(
    val isSuccess: Boolean,
    val message: String,
    val restoredCustomers: Int = 0,
    val restoredPackages: Int = 0,
    val restoredTransactions: Int = 0,
    val restoredBills: Int = 0,
    val restoredSettlements: Int = 0,
    val restoredStaff: Int = 0,
    val restoredExpenses: Int = 0
)

data class BackupFileEntry(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long
)

data class SavedBackupFolder(
    val uriString: String,
    val label: String,
    val isPermissionValid: Boolean
)

object BackupRestoreHelper {

    private const val APP_IDENTIFIER = "Netplus Billing"
    private const val APP_VERSION = "3.0"
    private const val BACKUP_PREFS_NAME = "gobilling_backup_prefs"
    private const val KEY_BACKUP_TREE_URI = "backup_tree_uri"
    private const val KEY_BACKUP_TREE_LABEL = "backup_tree_label"

    fun saveBackupFolderTreeUri(context: Context, treeUri: Uri): SavedBackupFolder {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val label = resolveFolderDisplayName(context, treeUri)
        context.getSharedPreferences(BACKUP_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BACKUP_TREE_URI, treeUri.toString())
            .putString(KEY_BACKUP_TREE_LABEL, label)
            .apply()
        val valid = isTreeUriAccessible(context, treeUri)
        return SavedBackupFolder(
            uriString = treeUri.toString(),
            label = label,
            isPermissionValid = valid
        )
    }

    fun getSavedBackupFolder(context: Context): SavedBackupFolder? {
        val prefs = context.getSharedPreferences(BACKUP_PREFS_NAME, Context.MODE_PRIVATE)
        val uriString = prefs.getString(KEY_BACKUP_TREE_URI, null)?.trim().orEmpty()
        if (uriString.isBlank()) return null
        val savedLabel = prefs.getString(KEY_BACKUP_TREE_LABEL, "")?.trim().orEmpty()
        val treeUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val isValid = isTreeUriAccessible(context, treeUri)
        val label = if (isValid) {
            resolveFolderDisplayName(context, treeUri).ifBlank { savedLabel.ifBlank { "Folder Cadangan" } }
        } else {
            savedLabel.ifBlank { "Folder Cadangan" }
        }
        return SavedBackupFolder(
            uriString = uriString,
            label = label,
            isPermissionValid = isValid
        )
    }

    private fun isTreeUriAccessible(context: Context, treeUri: Uri): Boolean {
        val hasPersistedGrant = runCatching {
            context.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == treeUri && perm.isReadPermission && perm.isWritePermission
            }
        }.getOrDefault(false)
        if (!hasPersistedGrant) return false

        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }.getOrDefault(false)
    }

    private fun resolveFolderDisplayName(context: Context, treeUri: Uri): String {
        val queried = runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
        if (!queried.isNullOrBlank()) return queried

        val rawDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrDefault("")
        val subPath = rawDocId.substringAfter(':', rawDocId)
        return when {
            subPath.isNotBlank() && subPath != "primary" -> subPath
            else -> "Penyimpanan Internal"
        }
    }

    private suspend fun buildBackupJsonPayload(
        repository: BillingRepository,
        businessName: String,
        appSettings: AppSettingsBackup?
    ): Pair<String, String> {
        val customers = repository.getAllCustomersSync()
        val packages = repository.getAllPlansSync()
        val transactions = repository.getAllTransactionsSync()
        val bills = repository.getAllBillsSync()
        val settlements = repository.getAllSettlementBatchesSync()
        val staffList = repository.getAllStaffSync()
        val expenseCategories = repository.getAllExpenseCategoriesSync()
        val expenses = repository.getAllExpensesSync()

        val now = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        val formattedDate = dateFormat.format(Date(now))
        val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val fileNameDate = fileDateFormat.format(Date(now))

        val deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        val rootJson = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("version", APP_VERSION)
            put("business_name", businessName)
            put("exported_at_millis", now)
            put("exported_at_formatted", formattedDate)
            put("device", deviceModel)

            val summaryObj = JSONObject().apply {
                put("customers_count", customers.size)
                put("packages_count", packages.size)
                put("transactions_count", transactions.size)
                put("bills_count", bills.size)
                put("settlements_count", settlements.size)
                put("staff_count", staffList.size)
                put("expense_categories_count", expenseCategories.size)
                put("expenses_count", expenses.size)
                put("total_revenue", transactions.sumOf { it.totalAmount })
                put("total_expenses", expenses.sumOf { it.amount })
            }
            put("summary", summaryObj)

            // Customers Array
            val custArray = JSONArray()
            customers.forEach { c ->
                custArray.put(JSONObject().apply {
                    put("id", c.id)
                    put("customerCode", c.customerCode)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("address", c.address)
                    put("odpLocation", c.odpLocation)
                    put("packageId", c.packageId)
                    put("packageName", c.packageName)
                    put("monthlyFee", c.monthlyFee)
                    put("dueDay", c.dueDay)
                    put("ipOrPppoe", c.ipOrPppoe)
                    put("status", c.status)
                    put("createdAt", c.createdAt)
                })
            }
            put("customers", custArray)

            // Packages Array
            val pkgArray = JSONArray()
            packages.forEach { p ->
                pkgArray.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("speedMbps", p.speedMbps)
                    put("price", p.price)
                    put("description", p.description)
                    put("isActive", p.isActive)
                })
            }
            put("packages", pkgArray)

            // Transactions Array
            val trxArray = JSONArray()
            transactions.forEach { t ->
                trxArray.put(JSONObject().apply {
                    put("id", t.id)
                    put("invoiceNumber", t.invoiceNumber)
                    put("customerId", t.customerId)
                    put("customerName", t.customerName)
                    put("customerCode", t.customerCode)
                    put("packageName", t.packageName)
                    put("monthlyFee", t.monthlyFee)
                    put("adminFee", t.adminFee)
                    put("discount", t.discount)
                    put("totalAmount", t.totalAmount)
                    put("periodMonth", t.periodMonth)
                    put("paymentMethod", t.paymentMethod)
                    put("cashierName", t.cashierName)
                    put("cashierRole", t.cashierRole)
                    put("notes", t.notes)
                    put("paidAt", t.paidAt)
                    put("isPrinted", t.isPrinted)
                    put("isDeposited", t.isDeposited)
                    put("settlementBatchId", t.settlementBatchId ?: JSONObject.NULL)
                    put("settlementBatchNumber", t.settlementBatchNumber ?: JSONObject.NULL)
                    put("depositedAt", t.depositedAt ?: JSONObject.NULL)
                })
            }
            put("transactions", trxArray)

            // Bills Array
            val billArray = JSONArray()
            bills.forEach { b ->
                billArray.put(JSONObject().apply {
                    put("id", b.id)
                    put("billCode", b.billCode)
                    put("customerId", b.customerId)
                    put("customerCode", b.customerCode)
                    put("customerName", b.customerName)
                    put("packageId", b.packageId)
                    put("packageName", b.packageName)
                    put("periodMonth", b.periodMonth)
                    put("dueDate", b.dueDate)
                    put("amount", b.amount)
                    put("adminFee", b.adminFee)
                    put("discount", b.discount)
                    put("totalAmount", b.totalAmount)
                    put("status", b.status)
                    put("createdAt", b.createdAt)
                    put("paidAt", b.paidAt ?: JSONObject.NULL)
                    put("paymentMethod", b.paymentMethod)
                    put("paidVia", b.paidVia)
                    put("cashierName", b.cashierName)
                    put("invoiceNumber", b.invoiceNumber ?: JSONObject.NULL)
                    put("notes", b.notes)
                })
            }
            put("bills", billArray)

            // Settlement Batches Array
            val stlArray = JSONArray()
            settlements.forEach { s ->
                stlArray.put(JSONObject().apply {
                    put("id", s.id)
                    put("batchNumber", s.batchNumber)
                    put("periodMonth", s.periodMonth)
                    put("cashierName", s.cashierName)
                    put("recipientName", s.recipientName)
                    put("totalAmount", s.totalAmount)
                    put("totalCashAmount", s.totalCashAmount)
                    put("totalNonCashAmount", s.totalNonCashAmount)
                    put("customerCount", s.customerCount)
                    put("notes", s.notes)
                    put("createdAt", s.createdAt)
                })
            }
            put("settlements", stlArray)

            // Staff Array
            val stfArray = JSONArray()
            staffList.forEach { st ->
                stfArray.put(JSONObject().apply {
                    put("id", st.id)
                    put("username", st.username)
                    put("name", st.name)
                    put("role", st.role)
                    put("phone", st.phone)
                    put("pin", st.pin)
                    put("isActive", st.isActive)
                })
            }
            put("staff", stfArray)

            // Expense Categories Array
            val ecArray = JSONArray()
            expenseCategories.forEach { ec ->
                ecArray.put(JSONObject().apply {
                    put("id", ec.id)
                    put("name", ec.name)
                    put("iconKey", ec.iconKey)
                    put("colorHex", ec.colorHex)
                    put("isDefault", ec.isDefault)
                })
            }
            put("expense_categories", ecArray)

            // Expenses Array
            val exArray = JSONArray()
            expenses.forEach { ex ->
                exArray.put(JSONObject().apply {
                    put("id", ex.id)
                    put("title", ex.title)
                    put("categoryId", ex.categoryId)
                    put("categoryName", ex.categoryName)
                    put("categoryColorHex", ex.categoryColorHex)
                    put("amount", ex.amount)
                    put("paymentMethod", ex.paymentMethod)
                    put("expenseDate", ex.expenseDate)
                    put("notes", ex.notes)
                    put("recordedBy", ex.recordedBy)
                    put("createdAt", ex.createdAt)
                })
            }
            put("expenses", exArray)

            // App Settings (Receipt, Business Info, MySQL Config, QRIS)
            if (appSettings != null) {
                val settingsObj = JSONObject().apply {
                    put("business_name", appSettings.businessName)
                    put("business_address", appSettings.businessAddress)
                    put("business_phone", appSettings.businessPhone)
                    put("footer_message", appSettings.footerMessage)
                    put("receipt_template", appSettings.receiptTemplate)
                    put("feed_lines", appSettings.feedLines)
                    put("is_auto_cut", appSettings.isAutoCutEnabled)
                    put("printer_mac", appSettings.printerMacAddress ?: "")
                    put("printer_name", appSettings.printerName ?: "")
                    put("qris_raw_payload", appSettings.qrisRawPayload)
                    put("qris_merchant_name", appSettings.qrisMerchantName)
                    put("qris_merchant_city", appSettings.qrisMerchantCity)
                    put("qris_nmid", appSettings.qrisNmid)
                    put("qris_is_custom", appSettings.qrisIsCustom)
                    put("mysql_public_url", appSettings.mysqlPublicUrl)
                    put("mysql_api_key", appSettings.mysqlApiKey)
                    if (appSettings.waDueTemplate.isNotBlank()) {
                        put("wa_due_template", appSettings.waDueTemplate)
                    }
                    if (appSettings.waReceiptTemplate.isNotBlank()) {
                        put("wa_receipt_template", appSettings.waReceiptTemplate)
                    }
                }
                put("settings", settingsObj)
            }
        }

        val fileName = "netplus_billing_backup_${fileNameDate}.json"
        return fileName to rootJson.toString(2)
    }

    /**
     * Mengekspor seluruh database Room ke folder SAF pilihan pengguna sebagai file JSON
     */
    suspend fun exportDatabaseToFolder(
        context: Context,
        treeUri: Uri,
        repository: BillingRepository,
        businessName: String = "Netplus Billing",
        appSettings: AppSettingsBackup? = null
    ): Result<BackupFileEntry> = withContext(Dispatchers.IO) {
        try {
            if (!isTreeUriAccessible(context, treeUri)) {
                return@withContext Result.failure(
                    IllegalStateException("Izin akses folder dicabut atau folder tidak ditemukan. Pilih ulang folder tujuan.")
                )
            }
            val (fileName, jsonContent) = buildBackupJsonPayload(
                repository = repository,
                businessName = businessName,
                appSettings = appSettings
            )
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/json",
                fileName
            ) ?: return@withContext Result.failure(
                IllegalStateException("Gagal membuat file cadangan di folder tujuan.")
            )

            val bytes = jsonContent.toByteArray(Charsets.UTF_8)
            val stream = runCatching {
                context.contentResolver.openOutputStream(createdUri, "wt")
            }.getOrNull() ?: context.contentResolver.openOutputStream(createdUri)

            stream?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext Result.failure(
                IllegalStateException("Tidak dapat menulis ke file cadangan di folder tujuan.")
            )

            var actualName = fileName
            var actualSize = bytes.size.toLong()
            var actualModified = System.currentTimeMillis()
            runCatching {
                context.contentResolver.query(
                    createdUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                        if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { actualName = it }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) actualSize = cursor.getLong(sizeIdx).coerceAtLeast(bytes.size.toLong())
                        if (modIdx >= 0 && !cursor.isNull(modIdx)) actualModified = cursor.getLong(modIdx)
                    }
                }
            }

            Result.success(
                BackupFileEntry(
                    uriString = createdUri.toString(),
                    name = actualName,
                    sizeBytes = actualSize,
                    lastModified = actualModified
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Memindai daftar file .json dari folder SAF pilihan pengguna
     */
    suspend fun listBackupFilesInFolder(
        context: Context,
        treeUri: Uri
    ): Result<List<BackupFileEntry>> = withContext(Dispatchers.IO) {
        try {
            if (!isTreeUriAccessible(context, treeUri)) {
                return@withContext Result.failure(
                    IllegalStateException("Izin akses folder tidak tersedia.")
                )
            }
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val entries = mutableListOf<BackupFileEntry>()

            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (docId.isNullOrBlank() || name.isNullOrBlank()) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (!name.endsWith(".json", ignoreCase = true)) continue

                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    entries.add(
                        BackupFileEntry(
                            uriString = docUri.toString(),
                            name = name,
                            sizeBytes = size,
                            lastModified = modified
                        )
                    )
                }
            }

            Result.success(entries.sortedByDescending { it.lastModified })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readBackupFromUri(
        context: Context,
        uri: Uri
    ): Result<BackupPayload> = withContext(Dispatchers.IO) {
        try {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader().use { it.readText() }
            } ?: return@withContext Result.failure(
                IllegalStateException("File cadangan tidak dapat dibuka.")
            )
            parseBackupJson(jsonString)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteBackupDocument(
        context: Context,
        uri: Uri
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
            if (deleted) {
                Result.success(true)
            } else {
                Result.failure(IllegalStateException("File tidak dapat dihapus dari folder."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareBackupUri(context: Context, uri: Uri, fileName: String) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Cadangan Database Netplus Billing - $fileName")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Berikut adalah file cadangan database lokal Netplus Billing ($fileName). Simpan di tempat yang aman."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan / Simpan File Cadangan")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Gagal melampirkan file: ${e.localizedMessage}")
            }
            val chooser = Intent.createChooser(fallback, "Kirim Cadangan")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    /**
     * Mengekspor seluruh database Room ke file JSON lokal yang tersimpan di memori internal/backups
     */
    suspend fun exportDatabaseToJson(
        context: Context,
        repository: BillingRepository,
        businessName: String = "Netplus Billing",
        appSettings: AppSettingsBackup? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val (fileName, jsonContent) = buildBackupJsonPayload(
                repository = repository,
                businessName = businessName,
                appSettings = appSettings
            )

            val backupDir = File(context.filesDir, "backups").apply {
                if (!exists()) mkdirs()
            }
            val backupFile = File(backupDir, fileName)

            FileOutputStream(backupFile).use { fos ->
                fos.write(jsonContent.toByteArray(Charsets.UTF_8))
                fos.flush()
            }

            // Retain only the latest 15 local backups to avoid unbounded disk usage
            backupDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".json") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(15)
                ?.forEach { old -> runCatching { old.delete() } }

            Result.success(backupFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Membagikan file cadangan ke aplikasi lain (WhatsApp, Google Drive, Email, File Manager)
     */
    fun shareBackupFile(context: Context, backupFile: File) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, backupFile)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Cadangan Database Netplus Billing - ${backupFile.name}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Berikut adalah file cadangan database lokal Netplus Billing (${backupFile.name}). Simpan di tempat yang aman."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Bagikan / Simpan File Cadangan")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            // Fallback teks jika URI gagal
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Gagal melampirkan file: ${e.localizedMessage}")
            }
            context.startActivity(Intent.createChooser(fallback, "Kirim Cadangan"))
        }
    }

    /**
     * Membaca dan memvalidasi struktur JSON cadangan
     */
    fun parseBackupJson(jsonString: String): Result<BackupPayload> {
        return try {
            val root = JSONObject(jsonString)

            val appName = root.optString("app", "Netplus Billing")
            val version = root.optString("version", "2.1")
            val exportedAt = root.optLong("exported_at_millis", System.currentTimeMillis())
            val formattedDate = root.optString("exported_at_formatted", "-")
            val deviceModel = root.optString("device", "Android Device")

            // Parse Customers
            val customers = mutableListOf<CustomerEntity>()
            val custArray = root.optJSONArray("customers")
            if (custArray != null) {
                for (i in 0 until custArray.length()) {
                    val o = custArray.getJSONObject(i)
                    customers.add(
                        CustomerEntity(
                            id = o.optLong("id", 0L),
                            customerCode = o.optString("customerCode", "NET-001"),
                            name = o.optString("name", "Pelanggan"),
                            phone = o.optString("phone", ""),
                            address = o.optString("address", ""),
                            odpLocation = o.optString("odpLocation", ""),
                            packageId = o.optLong("packageId", 1L),
                            packageName = o.optString("packageName", "Paket"),
                            monthlyFee = o.optLong("monthlyFee", 100000L),
                            dueDay = o.optInt("dueDay", 10),
                            ipOrPppoe = o.optString("ipOrPppoe", ""),
                            status = o.optString("status", "ACTIVE"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            // Parse Packages
            val packages = mutableListOf<PackagePlanEntity>()
            val pkgArray = root.optJSONArray("packages")
            if (pkgArray != null) {
                for (i in 0 until pkgArray.length()) {
                    val o = pkgArray.getJSONObject(i)
                    packages.add(
                        PackagePlanEntity(
                            id = o.optLong("id", 0L),
                            name = o.optString("name", "Paket"),
                            speedMbps = o.optInt("speedMbps", 10),
                            price = o.optLong("price", 100000L),
                            description = o.optString("description", ""),
                            isActive = o.optBoolean("isActive", true)
                        )
                    )
                }
            }

            // Parse Transactions
            val transactions = mutableListOf<TransactionEntity>()
            val trxArray = root.optJSONArray("transactions")
            if (trxArray != null) {
                for (i in 0 until trxArray.length()) {
                    val o = trxArray.getJSONObject(i)
                    transactions.add(
                        TransactionEntity(
                            id = o.optLong("id", 0L),
                            invoiceNumber = o.optString("invoiceNumber", "INV-001"),
                            customerId = o.optLong("customerId", 0L),
                            customerName = o.optString("customerName", "Pelanggan"),
                            customerCode = o.optString("customerCode", "NET-001"),
                            packageName = o.optString("packageName", "Paket"),
                            monthlyFee = o.optLong("monthlyFee", 100000L),
                            adminFee = o.optLong("adminFee", 0L),
                            discount = o.optLong("discount", 0L),
                            totalAmount = o.optLong("totalAmount", 100000L),
                            periodMonth = o.optString("periodMonth", "Oktober 2026"),
                            paymentMethod = o.optString("paymentMethod", "TUNAI"),
                            cashierName = o.optString("cashierName", "Kasir"),
                            cashierRole = o.optString("cashierRole", "KASIR"),
                            notes = o.optString("notes", ""),
                            paidAt = o.optLong("paidAt", System.currentTimeMillis()),
                            isPrinted = o.optBoolean("isPrinted", false),
                            isDeposited = o.optBoolean("isDeposited", false),
                            settlementBatchId = if (o.isNull("settlementBatchId")) null else o.optLong("settlementBatchId"),
                            settlementBatchNumber = if (o.isNull("settlementBatchNumber")) null else o.optString("settlementBatchNumber"),
                            depositedAt = if (o.isNull("depositedAt")) null else o.optLong("depositedAt")
                        )
                    )
                }
            }

            // Parse Bills
            val bills = mutableListOf<BillEntity>()
            val billArray = root.optJSONArray("bills")
            if (billArray != null) {
                for (i in 0 until billArray.length()) {
                    val o = billArray.getJSONObject(i)
                    bills.add(
                        BillEntity(
                            id = o.optLong("id", 0L),
                            billCode = o.optString("billCode", "BILL-001"),
                            customerId = o.optLong("customerId", 0L),
                            customerCode = o.optString("customerCode", "NET-001"),
                            customerName = o.optString("customerName", "Pelanggan"),
                            packageId = o.optLong("packageId", 1L),
                            packageName = o.optString("packageName", "Paket"),
                            periodMonth = o.optString("periodMonth", "Oktober 2026"),
                            dueDate = o.optLong("dueDate", 0L),
                            amount = o.optLong("amount", 100000L),
                            adminFee = o.optLong("adminFee", 0L),
                            discount = o.optLong("discount", 0L),
                            totalAmount = o.optLong("totalAmount", 100000L),
                            status = o.optString("status", "UNPAID"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            paidAt = if (o.isNull("paidAt")) null else o.optLong("paidAt"),
                            paymentMethod = o.optString("paymentMethod", ""),
                            paidVia = o.optString("paidVia", ""),
                            cashierName = o.optString("cashierName", ""),
                            invoiceNumber = if (o.isNull("invoiceNumber")) null else o.optString("invoiceNumber"),
                            notes = o.optString("notes", "")
                        )
                    )
                }
            }

            // Parse Settlements
            val settlements = mutableListOf<SettlementBatchEntity>()
            val stlArray = root.optJSONArray("settlements")
            if (stlArray != null) {
                for (i in 0 until stlArray.length()) {
                    val o = stlArray.getJSONObject(i)
                    settlements.add(
                        SettlementBatchEntity(
                            id = o.optLong("id", 0L),
                            batchNumber = o.optString("batchNumber", "STR-001"),
                            periodMonth = o.optString("periodMonth", "Oktober 2026"),
                            cashierName = o.optString("cashierName", "Kasir"),
                            recipientName = o.optString("recipientName", "Admin"),
                            totalAmount = o.optLong("totalAmount", 0L),
                            totalCashAmount = o.optLong("totalCashAmount", 0L),
                            totalNonCashAmount = o.optLong("totalNonCashAmount", 0L),
                            customerCount = o.optInt("customerCount", 0),
                            notes = o.optString("notes", ""),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            // Parse Staff
            val staffList = mutableListOf<StaffEntity>()
            val stfArray = root.optJSONArray("staff")
            if (stfArray != null) {
                for (i in 0 until stfArray.length()) {
                    val o = stfArray.getJSONObject(i)
                    staffList.add(
                        StaffEntity(
                            id = o.optLong("id", 0L),
                            username = o.optString("username", "user"),
                            name = o.optString("name", "Staff"),
                            role = o.optString("role", "KASIR"),
                            phone = o.optString("phone", ""),
                            pin = o.optString("pin", "1234"),
                            isActive = o.optBoolean("isActive", true)
                        )
                    )
                }
            }

            // Parse Expense Categories (Optional)
            val expenseCategories = mutableListOf<ExpenseCategoryEntity>()
            val ecArray = root.optJSONArray("expense_categories")
            if (ecArray != null) {
                for (i in 0 until ecArray.length()) {
                    val o = ecArray.getJSONObject(i)
                    expenseCategories.add(
                        ExpenseCategoryEntity(
                            id = o.optLong("id", 0L),
                            name = o.optString("name", "Lain-lain"),
                            iconKey = o.optString("iconKey", "OTHER"),
                            colorHex = o.optString("colorHex", "#64748B"),
                            isDefault = o.optBoolean("isDefault", false)
                        )
                    )
                }
            }

            // Parse Expenses (Optional)
            val expenses = mutableListOf<ExpenseEntity>()
            val exArray = root.optJSONArray("expenses")
            if (exArray != null) {
                for (i in 0 until exArray.length()) {
                    val o = exArray.getJSONObject(i)
                    expenses.add(
                        ExpenseEntity(
                            id = o.optLong("id", 0L),
                            title = o.optString("title", "Pengeluaran"),
                            categoryId = o.optLong("categoryId", 0L),
                            categoryName = o.optString("categoryName", "Lain-lain"),
                            categoryColorHex = o.optString("categoryColorHex", "#64748B"),
                            amount = o.optLong("amount", 0L),
                            paymentMethod = o.optString("paymentMethod", "TUNAI"),
                            expenseDate = o.optLong("expenseDate", System.currentTimeMillis()),
                            notes = o.optString("notes", ""),
                            recordedBy = o.optString("recordedBy", "Admin"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val metadata = BackupMetadata(
                appName = appName,
                version = version,
                exportedAt = exportedAt,
                formattedDate = formattedDate,
                deviceModel = deviceModel,
                totalCustomers = customers.size,
                totalPackages = packages.size,
                totalTransactions = transactions.size,
                totalBills = bills.size,
                totalSettlements = settlements.size,
                totalStaff = staffList.size,
                totalExpenseCategories = expenseCategories.size,
                totalExpenses = expenses.size
            )

            // Parse Settings (Optional)
            val settingsObj = root.optJSONObject("settings")
            val settings = if (settingsObj != null) {
                AppSettingsBackup(
                    businessName = settingsObj.optString("business_name", ""),
                    businessAddress = settingsObj.optString("business_address", ""),
                    businessPhone = settingsObj.optString("business_phone", ""),
                    footerMessage = settingsObj.optString("footer_message", ""),
                    receiptTemplate = settingsObj.optString("receipt_template", "MODERN"),
                    feedLines = settingsObj.optInt("feed_lines", 1),
                    isAutoCutEnabled = settingsObj.optBoolean("is_auto_cut", false),
                    printerMacAddress = settingsObj.optString("printer_mac", "").ifBlank { null },
                    printerName = settingsObj.optString("printer_name", "").ifBlank { null },
                    qrisRawPayload = settingsObj.optString("qris_raw_payload", ""),
                    qrisMerchantName = settingsObj.optString("qris_merchant_name", ""),
                    qrisMerchantCity = settingsObj.optString("qris_merchant_city", ""),
                    qrisNmid = settingsObj.optString("qris_nmid", ""),
                    qrisIsCustom = settingsObj.optBoolean("qris_is_custom", false),
                    mysqlPublicUrl = settingsObj.optString("mysql_public_url", ""),
                    mysqlApiKey = settingsObj.optString("mysql_api_key", ""),
                    waDueTemplate = settingsObj.optString("wa_due_template", ""),
                    waReceiptTemplate = settingsObj.optString("wa_receipt_template", "")
                )
            } else null

            Result.success(
                BackupPayload(
                    metadata = metadata,
                    customers = customers,
                    packages = packages,
                    transactions = transactions,
                    bills = bills,
                    settlements = settlements,
                    staffList = staffList,
                    settings = settings,
                    expenseCategories = expenseCategories,
                    expenses = expenses
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Memulihkan data cadangan ke database Room lokal
     * @param cleanReplace jika true, bersihkan tabel lama terlebih dahulu. Jika false, lakukan merge/update.
     */
    suspend fun restoreDatabase(
        repository: BillingRepository,
        payload: BackupPayload,
        cleanReplace: Boolean = false
    ): RestoreResult = withContext(Dispatchers.IO) {
        try {
            repository.restoreAllData(
                customers = payload.customers,
                plans = payload.packages,
                transactions = payload.transactions,
                bills = payload.bills,
                batches = payload.settlements,
                staffList = payload.staffList,
                cleanReplace = cleanReplace,
                expenseCategories = payload.expenseCategories,
                expenses = payload.expenses
            )

            payload.settings?.let { s ->
                val appSettingsEntity = com.example.data.local.entity.AppSettingsEntity(
                    id = "GLOBAL_CONFIG",
                    businessName = s.businessName.ifBlank { "NETPLUS BILLING" },
                    businessAddress = s.businessAddress,
                    businessPhone = s.businessPhone,
                    footerMessage = s.footerMessage,
                    receiptTemplate = s.receiptTemplate.ifBlank { "MODERN" },
                    feedLines = s.feedLines,
                    isAutoCutEnabled = s.isAutoCutEnabled,
                    printerMacAddress = s.printerMacAddress,
                    printerName = s.printerName,
                    qrisRawPayload = s.qrisRawPayload.ifBlank { com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD },
                    qrisMerchantName = s.qrisMerchantName.ifBlank { "NETPLUS BILLING" },
                    qrisMerchantCity = s.qrisMerchantCity.ifBlank { "INDONESIA" },
                    qrisNmid = s.qrisNmid.ifBlank { "ID0000000000000" },
                    qrisIsCustom = s.qrisIsCustom,
                    updatedAt = System.currentTimeMillis()
                )
                repository.restoreAppSettings(appSettingsEntity)
            }

            RestoreResult(
                isSuccess = true,
                message = if (cleanReplace) "Database berhasil dipulihkan bersih dari file cadangan." else "Data berhasil digabungkan dengan database lokal.",
                restoredCustomers = payload.customers.size,
                restoredPackages = payload.packages.size,
                restoredTransactions = payload.transactions.size,
                restoredBills = payload.bills.size,
                restoredSettlements = payload.settlements.size,
                restoredStaff = payload.staffList.size,
                restoredExpenses = payload.expenses.size
            )
        } catch (e: Exception) {
            RestoreResult(
                isSuccess = false,
                message = "Gagal memulihkan database: ${e.localizedMessage}"
            )
        }
    }
}
