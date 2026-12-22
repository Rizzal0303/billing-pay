package com.example.ui.settings.reports

import android.content.Context
import android.content.Intent
import com.example.printer.BluetoothPrinterManager
import com.example.printer.EscPosHelper.ALIGN_CENTER
import com.example.printer.EscPosHelper.ALIGN_LEFT
import com.example.printer.EscPosHelper.BOLD_OFF
import com.example.printer.EscPosHelper.BOLD_ON
import com.example.printer.EscPosHelper.CMD_INIT
import com.example.printer.EscPosHelper.DOUBLE_HEIGHT_ON
import com.example.printer.EscPosHelper.FEED_1_LINE
import com.example.printer.EscPosHelper.FEED_2_LINES
import com.example.printer.EscPosHelper.LINE_WIDTH_58MM
import com.example.printer.EscPosHelper.PAPER_CUT
import com.example.printer.EscPosHelper.TEXT_NORMAL
import com.example.printer.EscPosHelper.formatRupiah
import com.example.printer.EscPosHelper.formatTwoColumns
import com.example.ui.settings.FinancialReportData
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExportHelper {

    fun generateWhatsAppText(
        businessName: String,
        periodTitle: String,
        periodType: ReportPeriodType,
        reportData: FinancialReportData,
        undepositedCash: Long = reportData.undepositedCashTotal
    ): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID"))
        val now = sdf.format(Date())

        return buildString {
            appendLine("📊 *REKAP LAPORAN KEUANGAN*")
            appendLine("🏢 *${businessName.ifBlank { "Netplus Billing" }.uppercase()}*")
            appendLine("━━━━━━━━━━━━━━━━━━━━━")
            appendLine("📅 *Periode:* $periodTitle (${periodType.label})")
            appendLine("⏰ *Dibuat:* $now")
            appendLine("━━━━━━━━━━━━━━━━━━━━━")
            appendLine("💰 *TOTAL OMZET:* ${formatRupiah(reportData.totalRevenue)}")
            appendLine("💸 *TOTAL PENGELUARAN:* -${formatRupiah(reportData.totalExpenses)} (${reportData.expenseCount} catatan)")
            val netLabel = if (reportData.netProfit >= 0L) formatRupiah(reportData.netProfit) else "-${formatRupiah(-reportData.netProfit)}"
            val marginText = reportData.profitMarginPercent?.let { " (Margin $it%)" } ?: ""
            appendLine("📈 *LABA BERSIH:* $netLabel$marginText")
            appendLine("📦 *Transaksi:* ${reportData.transactionCount} Trx (Rata² ${formatRupiah(reportData.averagePerTransaction)})")
            if (periodType != ReportPeriodType.DAILY) {
                appendLine("📈 *Rata-rata Harian:* ${formatRupiah(reportData.dailyAverageRevenue)}/hari (${reportData.activeDaysCount} hari aktif)")
                reportData.bestDay?.let { best ->
                    appendLine("🏆 *Hari Tertinggi:* ${best.shortDate} (${formatRupiah(best.totalAmount)} • ${best.transactionCount} trx)")
                }
            }
            if (reportData.adminFeeTotal > 0 || reportData.discountTotal > 0) {
                appendLine("")
                appendLine("🧾 *Rincian Nominal:*")
                appendLine("• Paket Pokok: ${formatRupiah(reportData.basePackageTotal)}")
                if (reportData.adminFeeTotal > 0) appendLine("• Biaya Admin: +${formatRupiah(reportData.adminFeeTotal)}")
                if (reportData.discountTotal > 0) appendLine("• Diskon: -${formatRupiah(reportData.discountTotal)}")
            }
            appendLine("")
            appendLine("💳 *Metode Pembayaran:*")
            appendLine("• Tunai: ${formatRupiah(reportData.cashTotal)}")
            appendLine("• Transfer Bank: ${formatRupiah(reportData.transferTotal)}")
            appendLine("• QRIS: ${formatRupiah(reportData.qrisTotal)}")
            if (reportData.depositedCashTotal > 0 || undepositedCash > 0) {
                appendLine("• Tunai Sudah Disetor: ${formatRupiah(reportData.depositedCashTotal)}")
            }
            if (undepositedCash > 0) {
                appendLine("⚠️ *Tunai Belum Disetor:* ${formatRupiah(undepositedCash)}")
            }
            if (reportData.unpaidBillCount > 0) {
                appendLine("📌 *Tagihan Belum Lunas:* ${reportData.unpaidBillCount} lbr (${formatRupiah(reportData.unpaidBillTotal)})")
            }
            if (periodType != ReportPeriodType.DAILY && reportData.dailyBreakdown.isNotEmpty()) {
                appendLine("")
                appendLine("🗓️ *Rekap Harian (Terbaru):*")
                reportData.dailyBreakdown.take(7).forEach { day ->
                    appendLine("• ${day.shortDate} (${day.dayName}): ${formatRupiah(day.totalAmount)} [${day.transactionCount} trx]")
                }
            }
            if (reportData.staffBreakdown.isNotEmpty()) {
                appendLine("")
                appendLine("👥 *Per Kasir / Kolektor:*")
                reportData.staffBreakdown.forEach { (staff, amount) ->
                    appendLine("• $staff: ${formatRupiah(amount)}")
                }
            }
            appendLine("━━━━━━━━━━━━━━━━━━━━━")
            appendLine("Generated by Netplus Billing POS")
        }
    }

    fun shareReportViaWhatsApp(
        context: Context,
        text: String
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallbackIntent, "Bagikan Rekap Laporan"))
        }
    }

    suspend fun printThermalReport(
        printerManager: BluetoothPrinterManager,
        businessName: String,
        periodTitle: String,
        periodType: ReportPeriodType,
        reportData: FinancialReportData,
        printedBy: String = "Admin"
    ): Result<String> {
        val stream = ByteArrayOutputStream()
        try {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID"))
            val now = sdf.format(Date())

            stream.write(CMD_INIT)

            // Header
            stream.write(ALIGN_CENTER)
            stream.write(BOLD_ON)
            stream.write(DOUBLE_HEIGHT_ON)
            stream.write("${businessName.ifBlank { "Netplus Billing" }.take(LINE_WIDTH_58MM)}\n".toByteArray(Charsets.ISO_8859_1))
            stream.write(TEXT_NORMAL)
            stream.write("REKAP KEUANGAN ${periodType.label.uppercase()}\n".toByteArray(Charsets.ISO_8859_1))
            stream.write(BOLD_OFF)
            stream.write("Periode: $periodTitle\n".toByteArray(Charsets.ISO_8859_1))
            stream.write("Waktu: $now\n".toByteArray(Charsets.ISO_8859_1))
            stream.write("Petugas: $printedBy\n".toByteArray(Charsets.ISO_8859_1))
            stream.write("--------------------------------\n".toByteArray(Charsets.ISO_8859_1))

            // Revenue Summary
            stream.write(ALIGN_LEFT)
            stream.write(BOLD_ON)
            stream.write(formatTwoColumns("TOTAL OMZET", formatRupiah(reportData.totalRevenue)).toByteArray(Charsets.ISO_8859_1))
            stream.write(BOLD_OFF)
            stream.write(formatTwoColumns("Pengeluaran (${reportData.expenseCount})", "-${formatRupiah(reportData.totalExpenses)}").toByteArray(Charsets.ISO_8859_1))
            stream.write(BOLD_ON)
            val netPrint = if (reportData.netProfit >= 0L) formatRupiah(reportData.netProfit) else "-${formatRupiah(-reportData.netProfit)}"
            stream.write(formatTwoColumns("LABA BERSIH", netPrint).toByteArray(Charsets.ISO_8859_1))
            stream.write(BOLD_OFF)
            reportData.profitMarginPercent?.let { m ->
                stream.write(formatTwoColumns("Margin Laba", "$m%").toByteArray(Charsets.ISO_8859_1))
            }
            stream.write(formatTwoColumns("Transaksi", "${reportData.transactionCount} Trx").toByteArray(Charsets.ISO_8859_1))
            stream.write(formatTwoColumns("Rata2/Trx", formatRupiah(reportData.averagePerTransaction)).toByteArray(Charsets.ISO_8859_1))
            if (periodType != ReportPeriodType.DAILY) {
                stream.write(formatTwoColumns("Rata2/Hari", formatRupiah(reportData.dailyAverageRevenue)).toByteArray(Charsets.ISO_8859_1))
            }
            if (reportData.adminFeeTotal > 0 || reportData.discountTotal > 0) {
                stream.write(formatTwoColumns("Paket Pokok", formatRupiah(reportData.basePackageTotal)).toByteArray(Charsets.ISO_8859_1))
                if (reportData.adminFeeTotal > 0) {
                    stream.write(formatTwoColumns("Biaya Admin", formatRupiah(reportData.adminFeeTotal)).toByteArray(Charsets.ISO_8859_1))
                }
                if (reportData.discountTotal > 0) {
                    stream.write(formatTwoColumns("Diskon", "-${formatRupiah(reportData.discountTotal)}").toByteArray(Charsets.ISO_8859_1))
                }
            }
            stream.write("--------------------------------\n".toByteArray(Charsets.ISO_8859_1))

            // Method Breakdown
            stream.write(BOLD_ON)
            stream.write("METODE & SETORAN KAS:\n".toByteArray(Charsets.ISO_8859_1))
            stream.write(BOLD_OFF)
            stream.write(formatTwoColumns("Tunai (Cash)", formatRupiah(reportData.cashTotal)).toByteArray(Charsets.ISO_8859_1))
            stream.write(formatTwoColumns("Transfer Bank", formatRupiah(reportData.transferTotal)).toByteArray(Charsets.ISO_8859_1))
            stream.write(formatTwoColumns("QRIS / Digital", formatRupiah(reportData.qrisTotal)).toByteArray(Charsets.ISO_8859_1))
            if (reportData.undepositedCashTotal > 0) {
                stream.write(formatTwoColumns("Belum Disetor", formatRupiah(reportData.undepositedCashTotal)).toByteArray(Charsets.ISO_8859_1))
            }
            stream.write("--------------------------------\n".toByteArray(Charsets.ISO_8859_1))

            // Daily Summary (up to 7 recent days)
            if (periodType != ReportPeriodType.DAILY && reportData.dailyBreakdown.isNotEmpty()) {
                stream.write(BOLD_ON)
                stream.write("REKAP HARIAN TERBARU:\n".toByteArray(Charsets.ISO_8859_1))
                stream.write(BOLD_OFF)
                reportData.dailyBreakdown.take(7).forEach { day ->
                    stream.write(formatTwoColumns("${day.shortDate} (${day.transactionCount})", formatRupiah(day.totalAmount)).toByteArray(Charsets.ISO_8859_1))
                }
                stream.write("--------------------------------\n".toByteArray(Charsets.ISO_8859_1))
            }

            // Staff Breakdown
            if (reportData.staffBreakdown.isNotEmpty()) {
                stream.write(BOLD_ON)
                stream.write("REKAP PER KASIR / KOLEKTOR:\n".toByteArray(Charsets.ISO_8859_1))
                stream.write(BOLD_OFF)
                reportData.staffBreakdown.forEach { (staff, amount) ->
                    stream.write(formatTwoColumns(staff, formatRupiah(amount)).toByteArray(Charsets.ISO_8859_1))
                }
                stream.write("--------------------------------\n".toByteArray(Charsets.ISO_8859_1))
            }

            // Footer
            stream.write(ALIGN_CENTER)
            stream.write("Netplus Billing System\n".toByteArray(Charsets.ISO_8859_1))
            stream.write("Simpan rekap ini sbg arsip\n".toByteArray(Charsets.ISO_8859_1))
            stream.write(FEED_2_LINES)

            if (printerManager.isAutoCutEnabled()) {
                stream.write(PAPER_CUT)
            } else {
                stream.write(FEED_2_LINES)
            }

            val feed = printerManager.getFeedLines()
            for (i in 0 until feed) {
                stream.write(FEED_1_LINE)
            }

            return printerManager.printRawBytes(stream.toByteArray())
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            stream.close()
        }
    }
}
