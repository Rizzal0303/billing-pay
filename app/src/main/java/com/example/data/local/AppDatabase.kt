package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.BillDao
import com.example.data.local.dao.CustomerDao
import com.example.data.local.dao.ExpenseCategoryDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.PackagePlanDao
import com.example.data.local.dao.SettlementDao
import com.example.data.local.dao.StaffDao
import com.example.data.local.dao.SyncConflictDao
import com.example.data.local.dao.SyncQueueDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.SettlementBatchEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncQueueEntity
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

@Database(
    entities = [
        CustomerEntity::class,
        PackagePlanEntity::class,
        TransactionEntity::class,
        StaffEntity::class,
        SettlementBatchEntity::class,
        SyncQueueEntity::class,
        BillEntity::class,
        AppSettingsEntity::class,
        ExpenseCategoryEntity::class,
        ExpenseEntity::class,
        SyncConflictEntity::class
    ],
    version = 13,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun packagePlanDao(): PackagePlanDao
    abstract fun transactionDao(): TransactionDao
    abstract fun staffDao(): StaffDao
    abstract fun settlementDao(): SettlementDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun syncConflictDao(): SyncConflictDao
    abstract fun billDao(): BillDao
    abstract fun appSettingsDao(): com.example.data.local.dao.AppSettingsDao
    abstract fun expenseCategoryDao(): ExpenseCategoryDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Bersihkan seluruh data operasional saat pembaruan ke Go billing
                db.execSQL("DELETE FROM customers")
                db.execSQL("DELETE FROM package_plans")
                db.execSQL("DELETE FROM transactions")
                db.execSQL("DELETE FROM bills")
                db.execSQL("DELETE FROM settlement_batches")
                db.execSQL("DELETE FROM pending_sync_queue")
                db.execSQL("DELETE FROM app_settings")
                // Pertahankan hanya akun admin bawaan aplikasi
                db.execSQL("DELETE FROM staff_members WHERE UPPER(TRIM(role)) != 'ADMIN'")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE customers ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE package_plans ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE settlement_batches ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE staff_members ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE bills ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expense_categories_name` ON `expense_categories` (`name`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `categoryColorHex` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `expenseDate` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `recordedBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_categoryId` ON `expenses` (`categoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_expenseDate` ON `expenses` (`expenseDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_paymentMethod` ON `expenses` (`paymentMethod`)"
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pending_sync_queue` ADD COLUMN `baseUpdatedAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_conflicts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` INTEGER NOT NULL,
                        `displayTitle` TEXT NOT NULL,
                        `localJson` TEXT NOT NULL,
                        `serverJson` TEXT NOT NULL,
                        `baseUpdatedAt` INTEGER NOT NULL,
                        `localUpdatedAt` INTEGER NOT NULL,
                        `serverUpdatedAt` INTEGER NOT NULL,
                        `detectedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_conflicts_entityType_entityId` ON `sync_conflicts` (`entityType`, `entityId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_conflicts_detectedAt` ON `sync_conflicts` (`detectedAt`)"
                )
            }
        }

        val DEFAULT_EXPENSE_CATEGORIES: List<ExpenseCategoryEntity> = listOf(
            ExpenseCategoryEntity(id = 1L, name = "Bandwidth / Upstream", iconKey = "BANDWIDTH", colorHex = "#0EA5E9", isDefault = true),
            ExpenseCategoryEntity(id = 2L, name = "Listrik & Utilitas", iconKey = "ELECTRICITY", colorHex = "#F59E0B", isDefault = true),
            ExpenseCategoryEntity(id = 3L, name = "Kabel & Perangkat", iconKey = "EQUIPMENT", colorHex = "#8B5CF6", isDefault = true),
            ExpenseCategoryEntity(id = 4L, name = "Gaji & Fee Teknisi", iconKey = "SALARY", colorHex = "#10B981", isDefault = true),
            ExpenseCategoryEntity(id = 5L, name = "BBM & Transport", iconKey = "TRANSPORT", colorHex = "#F97316", isDefault = true),
            ExpenseCategoryEntity(id = 6L, name = "Sewa & Perizinan", iconKey = "RENT", colorHex = "#14B8A6", isDefault = true),
            ExpenseCategoryEntity(id = 7L, name = "Lain-lain", iconKey = "OTHER", colorHex = "#64748B", isDefault = true)
        )

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                performOneTimePreferencesCleanup(appContext)

                val instance = Room.databaseBuilder(
                    appContext,
                    AppDatabase::class.java,
                    "billingku_database"
                )
                    .addMigrations(MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            INSTANCE?.let { database ->
                                CoroutineScope(Dispatchers.IO).launch {
                                    populateInitialData(database, appContext)
                                }
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            INSTANCE?.let { database ->
                                CoroutineScope(Dispatchers.IO).launch {
                                    ensureDefaultStaffAndSettings(database, appContext)
                                }
                            }
                        }
                    })
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private fun performOneTimePreferencesCleanup(context: Context) {
            val initPrefs = context.getSharedPreferences("go_billing_init_prefs", Context.MODE_PRIVATE)
            if (initPrefs.getBoolean("v1_clean_reset_done", false)) return

            // Hapus REST API dan Secret API bawaan serta status sinkronisasi lama
            context.getSharedPreferences("mysql_sync_prefs", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()

            // Reset konfigurasi QRIS ke bawaan Go billing & hapus gambar QRIS unggahan lama
            context.getSharedPreferences("billingku_qris_config", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            try {
                val oldQrisFile = File(context.filesDir, "qris_merchant_uploaded.png")
                if (oldQrisFile.exists()) oldQrisFile.delete()
            } catch (_: Exception) {}

            // Reset konfigurasi printer & nama usaha ke Go billing
            context.getSharedPreferences("billingku_printer_prefs", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()

            // Set tema default ke Adaptif Sistem (Terang/Gelap otomatis)
            val authPrefs = context.getSharedPreferences("billingku_auth_session", Context.MODE_PRIVATE)
            authPrefs.edit()
                .putString("app_theme_mode", "SYSTEM")
                .commit()

            initPrefs.edit().putBoolean("v1_clean_reset_done", true).commit()

            performNetplusRebrandPreferencesMigration(context, initPrefs)
        }

        internal fun performNetplusRebrandPreferencesMigration(
            context: Context,
            initPrefs: android.content.SharedPreferences =
                context.getSharedPreferences("go_billing_init_prefs", Context.MODE_PRIVATE)
        ) {
            if (initPrefs.getBoolean("v3_netplus_prefs_rebrand_done", false)) return

            val legacyDefaultNames = setOf("GO BILLING", "BILLINGKU WIFI NETWORK", "BILLINGKU")
            val printerPrefs = context.getSharedPreferences("billingku_printer_prefs", Context.MODE_PRIVATE)
            val savedBusiness = printerPrefs.getString("business_name", null)?.trim().orEmpty()
            val savedFooter = printerPrefs.getString("footer_message", null)?.trim().orEmpty()
            val printerEditor = printerPrefs.edit()
            if (savedBusiness.uppercase(java.util.Locale.US) in legacyDefaultNames) {
                printerEditor.putString("business_name", "NETPLUS BILLING")
            }
            if (savedFooter.contains("Go billing", ignoreCase = true) ||
                savedFooter.contains("Billingku", ignoreCase = true)
            ) {
                printerEditor.putString("footer_message", "Terima kasih telah menggunakan layanan Netplus Billing.")
            }
            printerEditor.commit()

            val qrisPrefs = context.getSharedPreferences("billingku_qris_config", Context.MODE_PRIVATE)
            val isCustomQris = qrisPrefs.getBoolean("is_custom", false)
            val savedQrisPayload = qrisPrefs.getString("raw_payload", null)?.trim().orEmpty()
            val savedMerchant = qrisPrefs.getString("merchant_name", null)?.trim().orEmpty()
            val oldDefaultQris =
                "00020101021126670016ID.CO.GOPAY.WWW011893600000000000000002150000000000000000303UMI51440014ID.LINKAJA.WWW02150000000000000000303UMI5204541153033605802ID5910GO BILLING6009INDONESIA61051011063045F0E"
            val qrisEditor = qrisPrefs.edit()
            if (!isCustomQris && (savedQrisPayload.isBlank() || savedQrisPayload == oldDefaultQris)) {
                qrisEditor.putString("raw_payload", com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)
            }
            if (savedMerchant.uppercase(java.util.Locale.US) in legacyDefaultNames) {
                qrisEditor.putString("merchant_name", "NETPLUS BILLING")
            }
            qrisEditor.commit()

            initPrefs.edit().putBoolean("v3_netplus_prefs_rebrand_done", true).commit()
        }

        private suspend fun populateInitialData(db: AppDatabase, context: Context) {
            ensureDefaultStaffAndSettings(db, context)
        }

        internal suspend fun migrateLegacyBrandingSettings(
            db: AppDatabase,
            context: Context,
            initPrefs: android.content.SharedPreferences =
                context.getSharedPreferences("go_billing_init_prefs", Context.MODE_PRIVATE)
        ) {
            val settingsDao = db.appSettingsDao()
            val existingSettings = settingsDao.getSettingsSync()
            if (existingSettings == null) {
                settingsDao.insertOrUpdate(AppSettingsEntity())
            } else if (!initPrefs.getBoolean("v3_netplus_settings_rebrand_done", false)) {
                val legacyNames = setOf("GO BILLING", "BILLINGKU WIFI NETWORK", "BILLINGKU")
                val oldDefaultQris =
                    "00020101021126670016ID.CO.GOPAY.WWW011893600000000000000002150000000000000000303UMI51440014ID.LINKAJA.WWW02150000000000000000303UMI5204541153033605802ID5910GO BILLING6009INDONESIA61051011063045F0E"

                val newBusinessName = if (existingSettings.businessName.isBlank() ||
                    existingSettings.businessName.trim().uppercase(java.util.Locale.US) in legacyNames
                ) {
                    "NETPLUS BILLING"
                } else {
                    existingSettings.businessName
                }

                val newFooterMessage = if (existingSettings.footerMessage.contains("Go billing", ignoreCase = true) ||
                    existingSettings.footerMessage.contains("Billingku", ignoreCase = true)
                ) {
                    "Terima kasih telah menggunakan layanan Netplus Billing."
                } else {
                    existingSettings.footerMessage
                }

                val newQrisMerchant = if (existingSettings.qrisMerchantName.isBlank() ||
                    existingSettings.qrisMerchantName.trim().uppercase(java.util.Locale.US) in legacyNames
                ) {
                    "NETPLUS BILLING"
                } else {
                    existingSettings.qrisMerchantName
                }

                val newQrisPayload = if (!existingSettings.qrisIsCustom &&
                    (existingSettings.qrisRawPayload.isBlank() || existingSettings.qrisRawPayload.trim() == oldDefaultQris)
                ) {
                    com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
                } else {
                    existingSettings.qrisRawPayload
                }

                if (newBusinessName != existingSettings.businessName ||
                    newFooterMessage != existingSettings.footerMessage ||
                    newQrisMerchant != existingSettings.qrisMerchantName ||
                    newQrisPayload != existingSettings.qrisRawPayload
                ) {
                    settingsDao.insertOrUpdate(
                        existingSettings.copy(
                            businessName = newBusinessName,
                            footerMessage = newFooterMessage,
                            qrisMerchantName = newQrisMerchant,
                            qrisRawPayload = newQrisPayload
                        )
                    )
                }
                initPrefs.edit().putBoolean("v3_netplus_settings_rebrand_done", true).apply()
            }
        }

        private suspend fun ensureDefaultStaffAndSettings(db: AppDatabase, context: Context) {
            val staffDao = db.staffDao()
            val initPrefs = context.getSharedPreferences("go_billing_init_prefs", Context.MODE_PRIVATE)
            performNetplusRebrandPreferencesMigration(context, initPrefs)

            // Pembersihan sekali jalan untuk menghapus akun staf bawaan lama (kasir1/teknisi1)
            // agar daftar staf bawaan aplikasi kosong dan hanya menyisakan akun admin.
            if (!initPrefs.getBoolean("v2_empty_default_staff_done", false)) {
                staffDao.getStaffByUsername("kasir1")?.let { kasir ->
                    if (kasir.name.equals("Kasir 1", ignoreCase = true) &&
                        kasir.role.equals("KASIR", ignoreCase = true)
                    ) {
                        staffDao.deleteStaff(kasir)
                    }
                }
                staffDao.getStaffByUsername("teknisi1")?.let { teknisi ->
                    if (teknisi.name.equals("Teknisi 1", ignoreCase = true) &&
                        teknisi.role.equals("TEKNISI", ignoreCase = true)
                    ) {
                        staffDao.deleteStaff(teknisi)
                    }
                }
                initPrefs.edit().putBoolean("v2_empty_default_staff_done", true).apply()
            }

            if (staffDao.getActiveAdmins().isEmpty() && staffDao.getStaffByUsername("admin") == null) {
                staffDao.insertStaff(
                    StaffEntity(
                        username = "admin",
                        name = "Administrator",
                        role = "ADMIN",
                        phone = "",
                        pin = com.example.util.SecurityUtils.hashPin("1234")
                    )
                )
            }

            if (db.expenseCategoryDao().getAllCategoriesSync().isEmpty()) {
                val now = System.currentTimeMillis()
                db.expenseCategoryDao().insertCategories(
                    DEFAULT_EXPENSE_CATEGORIES.map { it.copy(updatedAt = now) }
                )
            }

            migrateLegacyBrandingSettings(db, context, initPrefs)
        }
    }
}
