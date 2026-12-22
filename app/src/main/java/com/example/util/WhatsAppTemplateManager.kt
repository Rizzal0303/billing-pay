package com.example.util

import android.content.Context
import com.example.printer.EscPosHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WhatsAppTemplateConfig(
    val dueReminderTemplate: String = WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE,
    val paymentReceiptTemplate: String = WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE
) {
    val isDueTemplateCustom: Boolean
        get() = dueReminderTemplate.trim() != WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE.trim()

    val isReceiptTemplateCustom: Boolean
        get() = paymentReceiptTemplate.trim() != WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE.trim()

    val hasAnyCustomTemplate: Boolean
        get() = isDueTemplateCustom || isReceiptTemplateCustom
}

data class WhatsAppTemplateVariable(
    val token: String,
    val label: String
)

object WhatsAppTemplateManager {

    private const val PREFS_NAME = "gobilling_wa_templates"
    private const val KEY_DUE_TEMPLATE = "due_reminder_template"
    private const val KEY_RECEIPT_TEMPLATE = "payment_receipt_template"

    val DEFAULT_DUE_REMINDER_TEMPLATE = """
        Halo Bpk/Ibu *{nama}* ({kode}),

        Kami dari *{usaha}* menginfokan bahwa terdapat tagihan internet {periode} sebesar *{nominal}* yang telah jatuh tempo (Tgl {jatuh_tempo}).
        {status_isolir}
        Mohon lakukan pembayaran agar koneksi internet tetap aktif. Terima kasih!
    """.trimIndent()

    val DEFAULT_PAYMENT_RECEIPT_TEMPLATE = """
        *BUKTI PEMBAYARAN INTERNET WIFI (LUNAS)*
        =============================
        *{usaha}*
        {alamat_usaha}
        WA: {wa_usaha}
        -----------------------------
        No. Faktur  : {faktur}
        Waktu Bayar : {waktu}
        Pelanggan   : *{nama}* ({kode})
        Periode     : {periode}
        Paket WiFi  : {paket}
        ODP/Port    : {odp}
        -----------------------------
        Biaya Paket : {subtotal}
        Biaya Admin : {admin}
        Diskon      : {diskon}
        -----------------------------
        *TOTAL BAYAR: {total}*
        Metode      : {metode}
        Petugas     : {petugas}
        Status      : *LUNAS [VERIFIED]*
        =============================
        {footer}
    """.trimIndent()

    val DUE_TEMPLATE_VARIABLES = listOf(
        WhatsAppTemplateVariable("{nama}", "Nama"),
        WhatsAppTemplateVariable("{kode}", "ID Pelanggan"),
        WhatsAppTemplateVariable("{periode}", "Periode"),
        WhatsAppTemplateVariable("{nominal}", "Nominal"),
        WhatsAppTemplateVariable("{paket}", "Paket"),
        WhatsAppTemplateVariable("{jatuh_tempo}", "Tgl Tempo"),
        WhatsAppTemplateVariable("{usaha}", "Nama Usaha"),
        WhatsAppTemplateVariable("{status_isolir}", "Status Isolir")
    )

    val RECEIPT_TEMPLATE_VARIABLES = listOf(
        WhatsAppTemplateVariable("{usaha}", "Nama Usaha"),
        WhatsAppTemplateVariable("{alamat_usaha}", "Alamat Usaha"),
        WhatsAppTemplateVariable("{wa_usaha}", "WA Usaha"),
        WhatsAppTemplateVariable("{faktur}", "No. Faktur"),
        WhatsAppTemplateVariable("{waktu}", "Waktu Bayar"),
        WhatsAppTemplateVariable("{nama}", "Nama"),
        WhatsAppTemplateVariable("{kode}", "ID Pelanggan"),
        WhatsAppTemplateVariable("{periode}", "Periode"),
        WhatsAppTemplateVariable("{paket}", "Paket"),
        WhatsAppTemplateVariable("{odp}", "ODP/Port"),
        WhatsAppTemplateVariable("{subtotal}", "Biaya Paket"),
        WhatsAppTemplateVariable("{admin}", "Biaya Admin"),
        WhatsAppTemplateVariable("{diskon}", "Diskon"),
        WhatsAppTemplateVariable("{total}", "Total Bayar"),
        WhatsAppTemplateVariable("{metode}", "Metode"),
        WhatsAppTemplateVariable("{petugas}", "Petugas"),
        WhatsAppTemplateVariable("{footer}", "Catatan Struk")
    )

    private val _configFlow = MutableStateFlow(WhatsAppTemplateConfig())
    val configFlow: StateFlow<WhatsAppTemplateConfig> = _configFlow.asStateFlow()

    @Volatile
    private var loadedForPackage: Boolean = false

    fun getConfig(context: Context): WhatsAppTemplateConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val due = prefs.getString(KEY_DUE_TEMPLATE, null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_DUE_REMINDER_TEMPLATE
        val receipt = prefs.getString(KEY_RECEIPT_TEMPLATE, null)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PAYMENT_RECEIPT_TEMPLATE
        val config = WhatsAppTemplateConfig(
            dueReminderTemplate = due,
            paymentReceiptTemplate = receipt
        )
        loadedForPackage = true
        _configFlow.value = config
        return config
    }

    fun observeConfig(context: Context): StateFlow<WhatsAppTemplateConfig> {
        if (!loadedForPackage) {
            getConfig(context)
        }
        return configFlow
    }

    fun saveDueTemplate(context: Context, templateText: String): WhatsAppTemplateConfig {
        val sanitized = templateText.trimEnd().ifBlank { DEFAULT_DUE_REMINDER_TEMPLATE }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DUE_TEMPLATE, sanitized).apply()
        return getConfig(context)
    }

    fun saveReceiptTemplate(context: Context, templateText: String): WhatsAppTemplateConfig {
        val sanitized = templateText.trimEnd().ifBlank { DEFAULT_PAYMENT_RECEIPT_TEMPLATE }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_RECEIPT_TEMPLATE, sanitized).apply()
        return getConfig(context)
    }

    fun saveTemplates(
        context: Context,
        dueTemplate: String?,
        receiptTemplate: String?
    ): WhatsAppTemplateConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        if (dueTemplate != null) {
            val cleaned = dueTemplate.trimEnd()
            if (cleaned.isBlank()) editor.remove(KEY_DUE_TEMPLATE) else editor.putString(KEY_DUE_TEMPLATE, cleaned)
        }
        if (receiptTemplate != null) {
            val cleaned = receiptTemplate.trimEnd()
            if (cleaned.isBlank()) editor.remove(KEY_RECEIPT_TEMPLATE) else editor.putString(KEY_RECEIPT_TEMPLATE, cleaned)
        }
        editor.apply()
        return getConfig(context)
    }

    data class BusinessSnapshot(
        val name: String,
        val address: String,
        val phone: String,
        val footer: String
    )

    fun resolveBusinessInfo(context: Context): BusinessSnapshot {
        val prefs = context.applicationContext.getSharedPreferences("billingku_printer_prefs", Context.MODE_PRIVATE)
        return BusinessSnapshot(
            name = prefs.getString("business_name", "Netplus Billing")?.trim().orEmpty().ifBlank { "Netplus Billing" },
            address = prefs.getString("business_address", "")?.trim().orEmpty(),
            phone = prefs.getString("business_phone", "")?.trim().orEmpty(),
            footer = prefs.getString("footer_message", "Terima kasih telah menggunakan layanan Netplus Billing.")
                ?.trim().orEmpty().ifBlank { "Terima kasih telah menggunakan layanan Netplus Billing." }
        )
    }

    fun resetDueTemplate(context: Context): WhatsAppTemplateConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_DUE_TEMPLATE).apply()
        return getConfig(context)
    }

    fun resetReceiptTemplate(context: Context): WhatsAppTemplateConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_RECEIPT_TEMPLATE).apply()
        return getConfig(context)
    }

    fun renderDueReminder(
        template: String,
        customerName: String,
        customerCode: String,
        periodLabel: String,
        totalDueAmount: Long,
        packageName: String,
        dueDay: Int,
        businessName: String,
        isIsolated: Boolean
    ): String {
        val resolvedTemplate = template.ifBlank { DEFAULT_DUE_REMINDER_TEMPLATE }
        val safeBusinessName = businessName.trim().ifBlank { "Netplus Billing" }
        val isolatedText = if (isIsolated) "Status layanan Anda saat ini TERISOLIR." else ""
        val values = mapOf(
            "{nama}" to customerName,
            "{kode}" to customerCode,
            "{periode}" to periodLabel,
            "{nominal}" to EscPosHelper.formatRupiah(totalDueAmount),
            "{paket}" to packageName.ifBlank { "-" },
            "{jatuh_tempo}" to dueDay.toString(),
            "{usaha}" to safeBusinessName,
            "{status_isolir}" to isolatedText
        )
        return renderTemplateLines(
            template = resolvedTemplate,
            values = values,
            optionalTokens = setOf("{status_isolir}")
        )
    }

    fun renderPaymentReceipt(
        template: String,
        businessName: String,
        businessAddress: String,
        businessPhone: String,
        invoiceNo: String,
        paidAtMillis: Long,
        customerName: String,
        customerCode: String,
        period: String,
        packageName: String,
        odpLocation: String,
        monthlyFee: Long,
        adminFee: Long,
        discount: Long,
        totalAmount: Long,
        paymentMethod: String,
        cashierName: String,
        footerMessage: String
    ): String {
        val resolvedTemplate = template.ifBlank { DEFAULT_PAYMENT_RECEIPT_TEMPLATE }
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
        val formattedTime = "${sdf.format(Date(paidAtMillis))} WIB"

        val cleanAddress = businessAddress.trim().takeUnless {
            it.isBlank() || it.equals("Alamat Usaha Belum Diatur", ignoreCase = true)
        }.orEmpty()
        val cleanPhone = businessPhone.trim().takeUnless { it.isBlank() || it == "-" }.orEmpty()
        val cleanOdp = odpLocation.trim()
        val cleanAdmin = if (adminFee > 0L) EscPosHelper.formatRupiah(adminFee) else ""
        val cleanDiscount = if (discount > 0L) "-${EscPosHelper.formatRupiah(discount)}" else ""
        val cleanFooter = footerMessage.trim().ifBlank { "Terima kasih telah menggunakan layanan Netplus Billing." }

        val values = mapOf(
            "{usaha}" to businessName.trim().ifBlank { "NETPLUS BILLING" },
            "{alamat_usaha}" to cleanAddress,
            "{wa_usaha}" to cleanPhone,
            "{faktur}" to invoiceNo,
            "{waktu}" to formattedTime,
            "{nama}" to customerName,
            "{kode}" to customerCode,
            "{periode}" to period,
            "{paket}" to packageName,
            "{odp}" to cleanOdp,
            "{subtotal}" to EscPosHelper.formatRupiah(monthlyFee),
            "{admin}" to cleanAdmin,
            "{diskon}" to cleanDiscount,
            "{total}" to EscPosHelper.formatRupiah(totalAmount),
            "{metode}" to paymentMethod,
            "{petugas}" to cashierName.trim().ifBlank { "Kasir" },
            "{footer}" to cleanFooter
        )

        return renderTemplateLines(
            template = resolvedTemplate,
            values = values,
            optionalTokens = setOf("{alamat_usaha}", "{wa_usaha}", "{odp}", "{admin}", "{diskon}")
        )
    }

    fun renderDueReminderSample(
        template: String,
        businessName: String
    ): String = renderDueReminder(
        template = template,
        customerName = "Budi Santoso",
        customerCode = "NET-001",
        periodLabel = "periode *Oktober 2026*",
        totalDueAmount = 150_000L,
        packageName = "Home 20 Mbps",
        dueDay = 10,
        businessName = businessName,
        isIsolated = false
    )

    fun renderPaymentReceiptSample(
        template: String,
        businessName: String,
        businessAddress: String,
        businessPhone: String,
        footerMessage: String
    ): String = renderPaymentReceipt(
        template = template,
        businessName = businessName,
        businessAddress = businessAddress,
        businessPhone = businessPhone,
        invoiceNo = "INV-202610-001",
        paidAtMillis = System.currentTimeMillis(),
        customerName = "Budi Santoso",
        customerCode = "NET-001",
        period = "Oktober 2026",
        packageName = "Home 20 Mbps",
        odpLocation = "ODP-02 Port 4",
        monthlyFee = 150_000L,
        adminFee = 0L,
        discount = 0L,
        totalAmount = 150_000L,
        paymentMethod = "TUNAI",
        cashierName = "Admin",
        footerMessage = footerMessage
    )

    private fun renderTemplateLines(
        template: String,
        values: Map<String, String>,
        optionalTokens: Set<String>
    ): String {
        val normalized = template.replace("\r\n", "\n")
        val outputLines = mutableListOf<String>()

        for (rawLine in normalized.split("\n")) {
            val emptyOptionalPresent = optionalTokens.any { token ->
                rawLine.contains(token) && values[token].isNullOrBlank()
            }
            var line = rawLine
            for ((token, replacement) in values) {
                if (line.contains(token)) {
                    line = line.replace(token, replacement)
                }
            }
            // If this line was meant to display an optional field that happens to be empty/0,
            // omit the line cleanly so it doesn't leave stray labels like "Biaya Admin :" or "WA: ".
            if (emptyOptionalPresent) {
                val strippedOfPunctuation = rawLine.let { orig ->
                    var onlyOptional = orig
                    for (token in optionalTokens) {
                        if (values[token].isNullOrBlank()) {
                            onlyOptional = onlyOptional.replace(token, "")
                        }
                    }
                    onlyOptional
                }
                // Check if all remaining tokens were optional labels (e.g. "WA: ", "ODP/Port :", "Diskon :")
                // Only drop if the line actually had no non-empty substituted token on it
                val hasNonEmptyToken = values.any { (tok, v) -> rawLine.contains(tok) && v.isNotBlank() }
                if (!hasNonEmptyToken) {
                    continue
                } else if (strippedOfPunctuation.isBlank()) {
                    continue
                }
            }
            outputLines.add(line)
        }

        return outputLines.joinToString("\n").trim()
    }
}
