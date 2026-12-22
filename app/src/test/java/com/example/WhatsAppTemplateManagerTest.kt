package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.WhatsAppTemplateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WhatsAppTemplateManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("gobilling_wa_templates", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `initial config returns defaults with no custom flags`() {
        val cfg = WhatsAppTemplateManager.getConfig(context)
        assertEquals(WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE, cfg.dueReminderTemplate)
        assertEquals(WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE, cfg.paymentReceiptTemplate)
        assertFalse(cfg.isDueTemplateCustom)
        assertFalse(cfg.isReceiptTemplateCustom)
        assertFalse(cfg.hasAnyCustomTemplate)
    }

    @Test
    fun `saving and resetting templates persists properly`() {
        val customDue = "Tagihan {nama} ({kode}) periode {periode}: {nominal}"
        val customReceipt = "Nota {faktur} lunas {total} via {metode} oleh {petugas}"

        WhatsAppTemplateManager.saveDueTemplate(context, customDue)
        WhatsAppTemplateManager.saveReceiptTemplate(context, customReceipt)

        val reloaded = WhatsAppTemplateManager.getConfig(context)
        assertEquals(customDue, reloaded.dueReminderTemplate)
        assertEquals(customReceipt, reloaded.paymentReceiptTemplate)
        assertTrue(reloaded.isDueTemplateCustom)
        assertTrue(reloaded.isReceiptTemplateCustom)
        assertTrue(reloaded.hasAnyCustomTemplate)

        val afterResetDue = WhatsAppTemplateManager.resetDueTemplate(context)
        assertFalse(afterResetDue.isDueTemplateCustom)
        assertTrue(afterResetDue.isReceiptTemplateCustom)

        val afterResetReceipt = WhatsAppTemplateManager.resetReceiptTemplate(context)
        assertFalse(afterResetReceipt.isReceiptTemplateCustom)
        assertFalse(afterResetReceipt.hasAnyCustomTemplate)
    }

    @Test
    fun `renderDueReminder omits isolated line when active and shows it when isolated`() {
        val activeMsg = WhatsAppTemplateManager.renderDueReminder(
            template = WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE,
            customerName = "Siti Aminah",
            customerCode = "NET-010",
            periodLabel = "periode *Oktober 2026*",
            totalDueAmount = 175_000L,
            packageName = "Home 30 Mbps",
            dueDay = 15,
            businessName = "Cakra Net",
            isIsolated = false
        )
        assertTrue(activeMsg.contains("Siti Aminah"))
        assertTrue(activeMsg.contains("NET-010"))
        assertTrue(activeMsg.contains("Cakra Net"))
        assertTrue(activeMsg.contains("175.000"))
        assertFalse(activeMsg.contains("TERISOLIR"))
        assertFalse(activeMsg.contains("{status_isolir}"))

        val isolatedMsg = WhatsAppTemplateManager.renderDueReminder(
            template = WhatsAppTemplateManager.DEFAULT_DUE_REMINDER_TEMPLATE,
            customerName = "Siti Aminah",
            customerCode = "NET-010",
            periodLabel = "periode *Oktober 2026*",
            totalDueAmount = 175_000L,
            packageName = "Home 30 Mbps",
            dueDay = 15,
            businessName = "Cakra Net",
            isIsolated = true
        )
        assertTrue(isolatedMsg.contains("TERISOLIR"))
    }

    @Test
    fun `renderPaymentReceipt collapses empty optional lines and preserves populated ones`() {
        val minimalMsg = WhatsAppTemplateManager.renderPaymentReceipt(
            template = WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE,
            businessName = "CAKRA NET",
            businessAddress = "Alamat Usaha Belum Diatur",
            businessPhone = "-",
            invoiceNo = "INV-202610-008",
            paidAtMillis = 1_760_000_000_000L,
            customerName = "Andi Wijaya",
            customerCode = "NET-008",
            period = "Oktober 2026",
            packageName = "Family 20 Mbps",
            odpLocation = "",
            monthlyFee = 150_000L,
            adminFee = 0L,
            discount = 0L,
            totalAmount = 150_000L,
            paymentMethod = "TRANSFER",
            cashierName = "Admin",
            footerMessage = "Terima kasih telah bayar tepat waktu."
        )
        assertTrue(minimalMsg.contains("INV-202610-008"))
        assertTrue(minimalMsg.contains("TRANSFER"))
        assertTrue(minimalMsg.contains("Terima kasih telah bayar tepat waktu."))
        assertFalse(minimalMsg.contains("Biaya Admin :"))
        assertFalse(minimalMsg.contains("Diskon      :"))
        assertFalse(minimalMsg.contains("ODP/Port    :"))
        assertFalse(minimalMsg.contains("WA: -"))

        val fullMsg = WhatsAppTemplateManager.renderPaymentReceipt(
            template = WhatsAppTemplateManager.DEFAULT_PAYMENT_RECEIPT_TEMPLATE,
            businessName = "CAKRA NET",
            businessAddress = "Jl. Pahlawan No. 12",
            businessPhone = "08123456789",
            invoiceNo = "INV-202610-009",
            paidAtMillis = 1_760_000_000_000L,
            customerName = "Andi Wijaya",
            customerCode = "NET-008",
            period = "Oktober 2026",
            packageName = "Family 20 Mbps",
            odpLocation = "ODP-04 Port 2",
            monthlyFee = 150_000L,
            adminFee = 2_500L,
            discount = 5_000L,
            totalAmount = 147_500L,
            paymentMethod = "QRIS",
            cashierName = "Rizal",
            footerMessage = "Layanan aktif."
        )
        assertTrue(fullMsg.contains("Jl. Pahlawan No. 12"))
        assertTrue(fullMsg.contains("WA: 08123456789"))
        assertTrue(fullMsg.contains("ODP-04 Port 2"))
        assertTrue(fullMsg.contains("Biaya Admin :"))
        assertTrue(fullMsg.contains("Diskon      :"))
        assertTrue(fullMsg.contains("QRIS"))
        assertTrue(fullMsg.contains("Rizal"))
    }
}
