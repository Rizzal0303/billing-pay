package com.example.data.sync

import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.StaffEntity
import com.example.printer.EscPosHelper
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ConflictResolution {
    KEEP_LOCAL,
    KEEP_SERVER
}

data class ConflictFieldDiff(
    val label: String,
    val localValue: String,
    val serverValue: String
)

class EditConflictException(
    val entityType: String,
    val entityId: Long,
    val serverJson: String,
    val serverUpdatedAt: Long,
    override val message: String
) : Exception(message)

object SyncConflictHelper {

    fun entityLabel(entityType: String): String = when (entityType) {
        "CUSTOMER" -> "Pelanggan"
        "PACKAGE" -> "Paket WiFi"
        "STAFF" -> "Staf & Kasir"
        "EXPENSE" -> "Pengeluaran"
        "EXPENSE_CATEGORY" -> "Kategori Pengeluaran"
        "TRANSACTION" -> "Transaksi"
        "SETTLEMENT" -> "Setoran"
        else -> entityType
    }

    fun customerToJson(c: CustomerEntity): JSONObject = JSONObject().apply {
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
        put("updatedAt", c.updatedAt)
    }

    fun customerFromJson(obj: JSONObject, fallbackNow: Long = System.currentTimeMillis()): CustomerEntity {
        val updated = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
            ?: obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
            ?: fallbackNow
        return CustomerEntity(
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
            updatedAt = updated
        )
    }

    fun packageToJson(p: PackagePlanEntity): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("speedMbps", p.speedMbps)
        put("price", p.price)
        put("description", p.description)
        put("isActive", p.isActive)
        put("updatedAt", p.updatedAt)
    }

    fun packageFromJson(obj: JSONObject, fallbackNow: Long = System.currentTimeMillis()): PackagePlanEntity {
        val updated = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
            ?: obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
            ?: fallbackNow
        return PackagePlanEntity(
            id = obj.optLong("id"),
            name = obj.optString("name"),
            speedMbps = obj.optInt("speedMbps"),
            price = obj.optLong("price"),
            description = obj.optString("description", ""),
            isActive = obj.optBoolean("isActive", true),
            updatedAt = updated
        )
    }

    fun staffToJson(s: StaffEntity): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("username", s.username)
        put("name", s.name)
        put("role", s.role)
        put("phone", s.phone)
        put("pin", s.pin)
        put("isActive", s.isActive)
        put("updatedAt", s.updatedAt)
    }

    fun staffFromJson(obj: JSONObject, fallbackNow: Long = System.currentTimeMillis()): StaffEntity {
        val updated = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
            ?: obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
            ?: fallbackNow
        return StaffEntity(
            id = obj.optLong("id"),
            username = obj.optString("username"),
            name = obj.optString("name"),
            role = obj.optString("role", "KASIR"),
            phone = obj.optString("phone", ""),
            pin = obj.optString("pin", "1234"),
            isActive = obj.optBoolean("isActive", true),
            updatedAt = updated
        )
    }

    fun expenseCategoryToJson(ec: ExpenseCategoryEntity): JSONObject = JSONObject().apply {
        put("id", ec.id)
        put("name", ec.name)
        put("iconKey", ec.iconKey)
        put("colorHex", ec.colorHex)
        put("isDefault", ec.isDefault)
        put("updatedAt", ec.updatedAt)
    }

    fun expenseCategoryFromJson(obj: JSONObject, fallbackNow: Long = System.currentTimeMillis()): ExpenseCategoryEntity {
        val updated = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
            ?: obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
            ?: fallbackNow
        return ExpenseCategoryEntity(
            id = obj.optLong("id"),
            name = obj.optString("name"),
            iconKey = obj.optString("iconKey", "OTHER"),
            colorHex = obj.optString("colorHex", "#64748B"),
            isDefault = obj.optBoolean("isDefault", false),
            updatedAt = updated
        )
    }

    fun expenseToJson(ex: ExpenseEntity): JSONObject = JSONObject().apply {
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
        put("updatedAt", ex.updatedAt)
    }

    fun expenseFromJson(obj: JSONObject, fallbackNow: Long = System.currentTimeMillis()): ExpenseEntity {
        val updated = obj.optLong("updatedAt", 0L).takeIf { it > 0L }
            ?: obj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
            ?: fallbackNow
        return ExpenseEntity(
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
            updatedAt = updated
        )
    }

    fun hasMeaningfulDiff(entityType: String, localJson: String, serverJson: String): Boolean =
        computeDiffs(entityType, localJson, serverJson).isNotEmpty()

    fun computeDiffs(entityType: String, localJson: String, serverJson: String): List<ConflictFieldDiff> {
        val local = runCatching { JSONObject(localJson) }.getOrNull() ?: return emptyList()
        val server = runCatching { JSONObject(serverJson) }.getOrNull() ?: return emptyList()
        val diffs = mutableListOf<ConflictFieldDiff>()

        fun addIfChanged(label: String, localVal: String, serverVal: String) {
            if (localVal != serverVal) {
                diffs.add(
                    ConflictFieldDiff(
                        label = label,
                        localValue = localVal.ifBlank { "-" },
                        serverValue = serverVal.ifBlank { "-" }
                    )
                )
            }
        }

        when (entityType) {
            "CUSTOMER" -> {
                addIfChanged("Nama", local.optString("name"), server.optString("name"))
                addIfChanged("Kode", local.optString("customerCode"), server.optString("customerCode"))
                addIfChanged("No. HP / WA", local.optString("phone"), server.optString("phone"))
                addIfChanged("Alamat", local.optString("address"), server.optString("address"))
                addIfChanged("Lokasi ODP", local.optString("odpLocation"), server.optString("odpLocation"))
                addIfChanged("Paket", local.optString("packageName"), server.optString("packageName"))
                addIfChanged(
                    "Tarif Bulanan",
                    EscPosHelper.formatRupiah(local.optLong("monthlyFee")),
                    EscPosHelper.formatRupiah(server.optLong("monthlyFee"))
                )
                addIfChanged(
                    "Jatuh Tempo",
                    "Tgl ${local.optInt("dueDay", 10)}",
                    "Tgl ${server.optInt("dueDay", 10)}"
                )
                addIfChanged("IP / PPPoE", local.optString("ipOrPppoe"), server.optString("ipOrPppoe"))
                addIfChanged("Status", local.optString("status"), server.optString("status"))
            }
            "PACKAGE" -> {
                addIfChanged("Nama Paket", local.optString("name"), server.optString("name"))
                addIfChanged(
                    "Kecepatan",
                    "${local.optInt("speedMbps")} Mbps",
                    "${server.optInt("speedMbps")} Mbps"
                )
                addIfChanged(
                    "Harga",
                    EscPosHelper.formatRupiah(local.optLong("price")),
                    EscPosHelper.formatRupiah(server.optLong("price"))
                )
                addIfChanged("Deskripsi", local.optString("description"), server.optString("description"))
                addIfChanged(
                    "Status",
                    if (local.optBoolean("isActive", true)) "Aktif" else "Nonaktif",
                    if (server.optBoolean("isActive", true)) "Aktif" else "Nonaktif"
                )
            }
            "STAFF" -> {
                addIfChanged("Nama", local.optString("name"), server.optString("name"))
                addIfChanged("Username", local.optString("username"), server.optString("username"))
                addIfChanged("Peran", local.optString("role"), server.optString("role"))
                addIfChanged("No. HP", local.optString("phone"), server.optString("phone"))
                if (local.optString("pin") != server.optString("pin")) {
                    diffs.add(
                        ConflictFieldDiff(
                            label = "PIN Login",
                            localValue = "PIN diubah di HP ini",
                            serverValue = "PIN diubah di perangkat lain"
                        )
                    )
                }
                addIfChanged(
                    "Status",
                    if (local.optBoolean("isActive", true)) "Aktif" else "Nonaktif",
                    if (server.optBoolean("isActive", true)) "Aktif" else "Nonaktif"
                )
            }
            "EXPENSE" -> {
                val fmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
                addIfChanged("Judul", local.optString("title"), server.optString("title"))
                addIfChanged("Kategori", local.optString("categoryName"), server.optString("categoryName"))
                addIfChanged(
                    "Nominal",
                    EscPosHelper.formatRupiah(local.optLong("amount")),
                    EscPosHelper.formatRupiah(server.optLong("amount"))
                )
                addIfChanged("Metode Bayar", local.optString("paymentMethod"), server.optString("paymentMethod"))
                val lDate = local.optLong("expenseDate", 0L)
                val sDate = server.optLong("expenseDate", 0L)
                if (lDate != sDate) {
                    addIfChanged(
                        "Tanggal",
                        if (lDate > 0L) fmt.format(Date(lDate)) else "-",
                        if (sDate > 0L) fmt.format(Date(sDate)) else "-"
                    )
                }
                addIfChanged("Catatan", local.optString("notes"), server.optString("notes"))
                addIfChanged("Pencatat", local.optString("recordedBy"), server.optString("recordedBy"))
            }
            "EXPENSE_CATEGORY" -> {
                addIfChanged("Nama Kategori", local.optString("name"), server.optString("name"))
                addIfChanged("Ikon", local.optString("iconKey"), server.optString("iconKey"))
                addIfChanged("Warna", local.optString("colorHex"), server.optString("colorHex"))
            }
        }
        return diffs
    }
}
