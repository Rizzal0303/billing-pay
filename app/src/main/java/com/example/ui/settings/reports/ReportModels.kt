package com.example.ui.settings.reports

import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.TransactionEntity
import com.example.ui.settings.FinancialReportData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class ReportPeriodType(val label: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan"),
    YEARLY("Tahunan"),
    ALL_TIME("Semua")
}

data class PeriodFilterState(
    val type: ReportPeriodType = ReportPeriodType.MONTHLY,
    val offset: Int = 0 // 0 = current day/week/month/year, -1 = previous, etc.
) {
    fun getDisplayRangeTitle(nowMillis: Long = System.currentTimeMillis()): String {
        val localeId = Locale("id", "ID")
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
        }
        when (type) {
            ReportPeriodType.ALL_TIME -> return "Semua Riwayat Transaksi"
            ReportPeriodType.DAILY -> {
                cal.add(Calendar.DAY_OF_YEAR, offset)
                val fullDate = SimpleDateFormat("dd MMM yyyy", localeId).format(cal.time)
                return when (offset) {
                    0 -> "Hari Ini, $fullDate"
                    -1 -> "Kemarin, $fullDate"
                    1 -> "Besok, $fullDate"
                    else -> {
                        val dayName = SimpleDateFormat("EEE", localeId).format(cal.time).replace(".", "")
                        "$dayName, $fullDate"
                    }
                }
            }
            ReportPeriodType.WEEKLY -> {
                cal.add(Calendar.WEEK_OF_YEAR, offset)
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                val start = cal.time
                cal.add(Calendar.DAY_OF_WEEK, 6)
                val end = cal.time
                val sdf = SimpleDateFormat("dd MMM", localeId)
                val sdfYear = SimpleDateFormat("dd MMM yyyy", localeId)
                return "${sdf.format(start)} – ${sdfYear.format(end)}"
            }
            ReportPeriodType.MONTHLY -> {
                cal.add(Calendar.MONTH, offset)
                val sdf = SimpleDateFormat("MMMM yyyy", localeId)
                return sdf.format(cal.time).replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(localeId) else it.toString()
                }
            }
            ReportPeriodType.YEARLY -> {
                cal.add(Calendar.YEAR, offset)
                val sdf = SimpleDateFormat("yyyy", localeId)
                return "Tahun ${sdf.format(cal.time)}"
            }
        }
    }

    fun getCurrentBadgeLabel(): String = when (type) {
        ReportPeriodType.DAILY -> "Hari Ini"
        ReportPeriodType.WEEKLY -> "Minggu Ini"
        ReportPeriodType.MONTHLY -> "Bulan Ini"
        ReportPeriodType.YEARLY -> "Tahun Ini"
        ReportPeriodType.ALL_TIME -> "Semua Data"
    }

    fun isCurrentPeriod(): Boolean = offset == 0
}

data class DailyChartPoint(
    val label: String,       // e.g. "08-12", "Sen", "23", or "Jan"
    val subLabel: String,    // e.g. "08:00 - 11:59", "23/11", "23 Nov" or "2026"
    val amount: Long,
    val transactionCount: Int,
    val isPeak: Boolean = false,
    val timestamp: Long = 0L
)

data class DailyFinancialRow(
    val dateKey: String,       // yyyy-MM-dd
    val shortDate: String,     // "23 Nov"
    val dayName: String,       // "Hari Ini", "Kemarin", "Sen", etc.
    val fullDateLabel: String, // "Sen, 23 Nov 2026"
    val transactionCount: Int,
    val cashAmount: Long,
    val nonCashAmount: Long,
    val totalAmount: Long,
    val timestamp: Long
)

data class PackageRevenueBreakdown(
    val packageName: String,
    val transactionCount: Int,
    val totalAmount: Long
)

data class StaffRevenueBreakdown(
    val staffName: String,
    val transactionCount: Int,
    val cashAmount: Long,
    val nonCashAmount: Long,
    val totalAmount: Long
)

object ReportCalculator {

    private val localeId = Locale("id", "ID")

    fun calculate(
        allTransactions: List<TransactionEntity>,
        unpaidBills: List<BillEntity>,
        filter: PeriodFilterState,
        nowMillis: Long = System.currentTimeMillis(),
        allExpenses: List<ExpenseEntity> = emptyList()
    ): FinancialReportData {
        val (currentStart, currentEnd) = getPeriodBounds(filter.type, filter.offset, nowMillis)
        val filteredTransactions = if (filter.type == ReportPeriodType.ALL_TIME) {
            allTransactions.sortedByDescending { it.paidAt }
        } else {
            allTransactions.filter { it.paidAt in currentStart..currentEnd }
                .sortedByDescending { it.paidAt }
        }
        val filteredExpenses = if (filter.type == ReportPeriodType.ALL_TIME) {
            allExpenses
        } else {
            allExpenses.filter { it.expenseDate in currentStart..currentEnd }
        }

        // Previous period comparison (for DAILY, WEEKLY, MONTHLY, YEARLY)
        var previousPeriodRevenue = 0L
        var periodDeltaPercent: Int? = null
        if (filter.type != ReportPeriodType.ALL_TIME) {
            val (prevStart, prevEnd) = getPeriodBounds(filter.type, filter.offset - 1, nowMillis)
            previousPeriodRevenue = allTransactions
                .filter { it.paidAt in prevStart..prevEnd }
                .sumOf { it.totalAmount }
            if (previousPeriodRevenue > 0L) {
                val currTotal = filteredTransactions.sumOf { it.totalAmount }
                periodDeltaPercent = (((currTotal - previousPeriodRevenue).toDouble() / previousPeriodRevenue) * 100.0).roundToInt()
            }
        }

        // Today & Yesterday independent daily snapshot (so Today's run-rate is always visible)
        val (todayStart, todayEnd) = getPeriodBounds(ReportPeriodType.DAILY, 0, nowMillis)
        val (yesterdayStart, yesterdayEnd) = getPeriodBounds(ReportPeriodType.DAILY, -1, nowMillis)
        val todayTrx = allTransactions.filter { it.paidAt in todayStart..todayEnd }
        val todayRevenue = todayTrx.sumOf { it.totalAmount }
        val yesterdayRevenue = allTransactions.filter { it.paidAt in yesterdayStart..yesterdayEnd }.sumOf { it.totalAmount }
        val dailyDeltaPercent = if (yesterdayRevenue > 0L) {
            (((todayRevenue - yesterdayRevenue).toDouble() / yesterdayRevenue) * 100.0).roundToInt()
        } else null

        // Totals for selected period
        val totalRevenue = filteredTransactions.sumOf { it.totalAmount }
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val expenseCount = filteredExpenses.size
        val todayExpenses = allExpenses.filter { it.expenseDate in todayStart..todayEnd }.sumOf { it.amount }
        val netProfit = totalRevenue - totalExpenses
        val profitMarginPercent = if (totalRevenue > 0L) {
            ((netProfit.toDouble() / totalRevenue.toDouble()) * 100.0).roundToInt()
        } else null
        val cashTotal = filteredTransactions.filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }.sumOf { it.totalAmount }
        val transferTotal = filteredTransactions.filter { it.paymentMethod.equals("TRANSFER", ignoreCase = true) }.sumOf { it.totalAmount }
        val qrisTotal = filteredTransactions.filter { it.paymentMethod.equals("QRIS", ignoreCase = true) }.sumOf { it.totalAmount }
        val nonCashTotal = (totalRevenue - cashTotal).coerceAtLeast(0L)

        val basePackageTotal = filteredTransactions.sumOf { it.monthlyFee }
        val adminFeeTotal = filteredTransactions.sumOf { it.adminFee }
        val discountTotal = filteredTransactions.sumOf { it.discount }

        val depositedCashTotal = filteredTransactions
            .filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) && it.isDeposited }
            .sumOf { it.totalAmount }
        val undepositedCashTotal = filteredTransactions
            .filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) && !it.isDeposited }
            .sumOf { it.totalAmount }

        val averagePerTransaction = if (filteredTransactions.isNotEmpty()) {
            totalRevenue / filteredTransactions.size
        } else 0L

        // Daily breakdown rows inside selected period
        val dailyBreakdown = buildDailyBreakdown(filteredTransactions, nowMillis)
        val activeDaysCount = dailyBreakdown.size
        val periodDaysSpan = calculateElapsedDaysInPeriod(filter, filteredTransactions, nowMillis)
        val dailyAverageRevenue = if (totalRevenue > 0L && periodDaysSpan > 0) {
            totalRevenue / periodDaysSpan
        } else 0L
        val bestDay = dailyBreakdown.maxByOrNull { it.totalAmount }

        // Staff breakdown
        val staffDetails = filteredTransactions
            .groupBy { it.cashierName.ifBlank { "Petugas" } }
            .map { (name, list) ->
                val cash = list.filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }.sumOf { it.totalAmount }
                val total = list.sumOf { it.totalAmount }
                StaffRevenueBreakdown(
                    staffName = name,
                    transactionCount = list.size,
                    cashAmount = cash,
                    nonCashAmount = (total - cash).coerceAtLeast(0L),
                    totalAmount = total
                )
            }
            .sortedByDescending { it.totalAmount }

        val staffMap = staffDetails.associate { it.staffName to it.totalAmount }

        // Package breakdown
        val packageDetails = filteredTransactions
            .groupBy { it.packageName.ifBlank { "Paket Lainnya" } }
            .map { (pkg, list) ->
                PackageRevenueBreakdown(
                    packageName = pkg,
                    transactionCount = list.size,
                    totalAmount = list.sumOf { it.totalAmount }
                )
            }
            .sortedByDescending { it.totalAmount }

        // Outstanding unpaid bills
        val activeUnpaid = unpaidBills.filter { it.status.equals("UNPAID", ignoreCase = true) }
        val unpaidBillCount = activeUnpaid.size
        val unpaidBillTotal = activeUnpaid.sumOf { it.totalAmount }

        // Chart Points
        val chartPoints = generateChartPoints(filter, filteredTransactions, nowMillis)
        val maxAmount = chartPoints.maxOfOrNull { it.amount } ?: 0L
        val peak = if (maxAmount > 0L) chartPoints.firstOrNull { it.amount == maxAmount } else null

        return FinancialReportData(
            totalRevenue = totalRevenue,
            totalExpenses = totalExpenses,
            expenseCount = expenseCount,
            todayExpenses = todayExpenses,
            netProfit = netProfit,
            profitMarginPercent = profitMarginPercent,
            transactionCount = filteredTransactions.size,
            cashTotal = cashTotal,
            transferTotal = transferTotal,
            qrisTotal = qrisTotal,
            basePackageTotal = basePackageTotal,
            adminFeeTotal = adminFeeTotal,
            discountTotal = discountTotal,
            depositedCashTotal = depositedCashTotal,
            undepositedCashTotal = undepositedCashTotal,
            nonCashTotal = nonCashTotal,
            averagePerTransaction = averagePerTransaction,
            dailyAverageRevenue = dailyAverageRevenue,
            activeDaysCount = activeDaysCount,
            periodDaysSpan = periodDaysSpan,
            todayRevenue = todayRevenue,
            todayTransactionCount = todayTrx.size,
            yesterdayRevenue = yesterdayRevenue,
            dailyDeltaPercent = dailyDeltaPercent,
            previousPeriodRevenue = previousPeriodRevenue,
            periodDeltaPercent = periodDeltaPercent,
            unpaidBillCount = unpaidBillCount,
            unpaidBillTotal = unpaidBillTotal,
            staffBreakdown = staffMap,
            staffDetails = staffDetails,
            packageDetails = packageDetails,
            dailyBreakdown = dailyBreakdown,
            bestDay = bestDay,
            transactions = filteredTransactions,
            chartPoints = chartPoints,
            peakPoint = peak
        )
    }

    fun calculateDayOffsetFromNow(targetTimestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val targetCal = Calendar.getInstance().apply {
            timeInMillis = targetTimestampMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMillis = targetCal.timeInMillis - nowCal.timeInMillis
        val oneDayMillis = 86_400_000L
        return (diffMillis.toDouble() / oneDayMillis.toDouble()).roundToInt()
    }

    internal fun getPeriodBounds(
        type: ReportPeriodType,
        offset: Int,
        nowMillis: Long
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
        }
        return when (type) {
            ReportPeriodType.ALL_TIME -> 0L to Long.MAX_VALUE
            ReportPeriodType.DAILY -> {
                cal.add(Calendar.DAY_OF_YEAR, offset)
                setStartOfDay(cal)
                val start = cal.timeInMillis
                setEndOfDay(cal)
                start to cal.timeInMillis
            }
            ReportPeriodType.WEEKLY -> {
                cal.add(Calendar.WEEK_OF_YEAR, offset)
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                setStartOfDay(cal)
                val start = cal.timeInMillis
                cal.add(Calendar.DAY_OF_WEEK, 6)
                setEndOfDay(cal)
                start to cal.timeInMillis
            }
            ReportPeriodType.MONTHLY -> {
                cal.add(Calendar.MONTH, offset)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                setStartOfDay(cal)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                setEndOfDay(cal)
                start to cal.timeInMillis
            }
            ReportPeriodType.YEARLY -> {
                cal.add(Calendar.YEAR, offset)
                cal.set(Calendar.DAY_OF_YEAR, 1)
                setStartOfDay(cal)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_YEAR, cal.getActualMaximum(Calendar.DAY_OF_YEAR))
                setEndOfDay(cal)
                start to cal.timeInMillis
            }
        }
    }

    private fun calculateElapsedDaysInPeriod(
        filter: PeriodFilterState,
        transactions: List<TransactionEntity>,
        nowMillis: Long
    ): Int {
        val nowCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
        }
        return when (filter.type) {
            ReportPeriodType.DAILY -> 1
            ReportPeriodType.WEEKLY -> {
                if (filter.offset == 0) {
                    val dow = nowCal.get(Calendar.DAY_OF_WEEK)
                    val mondayBased = if (dow == Calendar.SUNDAY) 7 else (dow - Calendar.MONDAY + 1)
                    mondayBased.coerceIn(1, 7)
                } else 7
            }
            ReportPeriodType.MONTHLY -> {
                val targetCal = (nowCal.clone() as Calendar).apply { add(Calendar.MONTH, filter.offset) }
                val maxDay = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                if (filter.offset == 0) nowCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, maxDay) else maxDay
            }
            ReportPeriodType.YEARLY -> {
                val targetCal = (nowCal.clone() as Calendar).apply { add(Calendar.YEAR, filter.offset) }
                val maxDay = targetCal.getActualMaximum(Calendar.DAY_OF_YEAR)
                if (filter.offset == 0) nowCal.get(Calendar.DAY_OF_YEAR).coerceIn(1, maxDay) else maxDay
            }
            ReportPeriodType.ALL_TIME -> {
                if (transactions.isEmpty()) 1 else {
                    val earliest = transactions.minOf { it.paidAt }
                    val diffDays = ((nowMillis - earliest) / 86_400_000L).toInt() + 1
                    diffDays.coerceAtLeast(transactions.map {
                        SimpleDateFormat("yyyy-MM-dd", localeId).format(Date(it.paidAt))
                    }.distinct().size).coerceAtLeast(1)
                }
            }
        }
    }

    private fun buildDailyBreakdown(
        transactions: List<TransactionEntity>,
        nowMillis: Long
    ): List<DailyFinancialRow> {
        if (transactions.isEmpty()) return emptyList()
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", localeId)
        val shortDateFormat = SimpleDateFormat("dd MMM", localeId)
        val fullDateFormat = SimpleDateFormat("EEE, dd MMM yyyy", localeId)
        val dayShortFormat = SimpleDateFormat("EEE", localeId)

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = keyFormat.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = keyFormat.format(cal.time)

        return transactions
            .groupBy { keyFormat.format(Date(it.paidAt)) }
            .map { (dateKey, dayList) ->
                val sampleTime = dayList.maxOf { it.paidAt }
                val dateObj = Date(sampleTime)
                val cash = dayList.filter { it.paymentMethod.equals("TUNAI", ignoreCase = true) }.sumOf { it.totalAmount }
                val total = dayList.sumOf { it.totalAmount }
                val rawDay = dayShortFormat.format(dateObj).replace(".", "")
                val dayLabel = when (dateKey) {
                    todayKey -> "Hari Ini"
                    yesterdayKey -> "Kemarin"
                    else -> rawDay.replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeId) else it.toString() }
                }
                DailyFinancialRow(
                    dateKey = dateKey,
                    shortDate = shortDateFormat.format(dateObj),
                    dayName = dayLabel,
                    fullDateLabel = fullDateFormat.format(dateObj).replace(".", ""),
                    transactionCount = dayList.size,
                    cashAmount = cash,
                    nonCashAmount = (total - cash).coerceAtLeast(0L),
                    totalAmount = total,
                    timestamp = sampleTime
                )
            }
            .sortedByDescending { it.dateKey }
    }

    private fun generateChartPoints(
        filter: PeriodFilterState,
        transactions: List<TransactionEntity>,
        nowMillis: Long
    ): List<DailyChartPoint> {
        val points = mutableListOf<DailyChartPoint>()
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
        }

        when (filter.type) {
            ReportPeriodType.DAILY -> {
                // 6 intervals of 4 hours across the selected day
                cal.add(Calendar.DAY_OF_YEAR, filter.offset)
                val slots = listOf(
                    Triple(0, 3, "00-04"),
                    Triple(4, 7, "04-08"),
                    Triple(8, 11, "08-12"),
                    Triple(12, 15, "12-16"),
                    Triple(16, 19, "16-20"),
                    Triple(20, 23, "20-24")
                )
                for ((startHr, endHr, label) in slots) {
                    cal.set(Calendar.HOUR_OF_DAY, startHr)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val start = cal.timeInMillis

                    cal.set(Calendar.HOUR_OF_DAY, endHr)
                    cal.set(Calendar.MINUTE, 59)
                    cal.set(Calendar.SECOND, 59)
                    cal.set(Calendar.MILLISECOND, 999)
                    val end = cal.timeInMillis

                    val slotTrx = transactions.filter { it.paidAt in start..end }
                    points.add(
                        DailyChartPoint(
                            label = label,
                            subLabel = String.format(localeId, "%02d:00 - %02d:59", startHr, endHr),
                            amount = slotTrx.sumOf { it.totalAmount },
                            transactionCount = slotTrx.size,
                            timestamp = start
                        )
                    )
                }
            }
            ReportPeriodType.WEEKLY -> {
                cal.add(Calendar.WEEK_OF_YEAR, filter.offset)
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

                val dayNames = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
                val dayFormat = SimpleDateFormat("dd/MM", localeId)

                for (i in 0..6) {
                    setStartOfDay(cal)
                    val startDay = cal.timeInMillis
                    setEndOfDay(cal)
                    val endDay = cal.timeInMillis

                    val dayTrx = transactions.filter { it.paidAt in startDay..endDay }
                    points.add(
                        DailyChartPoint(
                            label = dayNames[i],
                            subLabel = dayFormat.format(cal.time),
                            amount = dayTrx.sumOf { it.totalAmount },
                            transactionCount = dayTrx.size,
                            timestamp = startDay
                        )
                    )
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            ReportPeriodType.MONTHLY -> {
                // Full daily breakdown per calendar date (1..maxDay)
                cal.add(Calendar.MONTH, filter.offset)
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val dateFormat = SimpleDateFormat("dd MMM", localeId)

                for (d in 1..maxDay) {
                    cal.set(Calendar.DAY_OF_MONTH, d)
                    setStartOfDay(cal)
                    val start = cal.timeInMillis
                    setEndOfDay(cal)
                    val end = cal.timeInMillis

                    val dTrx = transactions.filter { it.paidAt in start..end }
                    points.add(
                        DailyChartPoint(
                            label = "$d",
                            subLabel = dateFormat.format(cal.time),
                            amount = dTrx.sumOf { it.totalAmount },
                            transactionCount = dTrx.size,
                            timestamp = start
                        )
                    )
                }
            }
            ReportPeriodType.YEARLY -> {
                cal.add(Calendar.YEAR, filter.offset)
                val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
                val yearStr = cal.get(Calendar.YEAR).toString()

                for (m in 0..11) {
                    cal.set(Calendar.MONTH, m)
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    setStartOfDay(cal)
                    val start = cal.timeInMillis

                    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                    setEndOfDay(cal)
                    val end = cal.timeInMillis

                    val mTrx = transactions.filter { it.paidAt in start..end }
                    points.add(
                        DailyChartPoint(
                            label = monthNames[m],
                            subLabel = yearStr,
                            amount = mTrx.sumOf { it.totalAmount },
                            transactionCount = mTrx.size,
                            timestamp = start
                        )
                    )
                }
            }
            ReportPeriodType.ALL_TIME -> {
                val sorted = transactions.sortedBy { it.paidAt }
                if (sorted.isEmpty()) return emptyList()

                val firstYear = Calendar.getInstance().apply { timeInMillis = sorted.first().paidAt }.get(Calendar.YEAR)
                val lastYear = Calendar.getInstance().apply { timeInMillis = sorted.last().paidAt }.get(Calendar.YEAR)

                if (firstYear == lastYear) {
                    // Single year data: show monthly trend for that year up to last active month / current month
                    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
                    cal.set(Calendar.YEAR, firstYear)
                    for (m in 0..11) {
                        cal.set(Calendar.MONTH, m)
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        setStartOfDay(cal)
                        val start = cal.timeInMillis

                        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                        setEndOfDay(cal)
                        val end = cal.timeInMillis

                        val mTrx = transactions.filter { it.paidAt in start..end }
                        points.add(
                            DailyChartPoint(
                                label = monthNames[m],
                                subLabel = "$firstYear",
                                amount = mTrx.sumOf { it.totalAmount },
                                transactionCount = mTrx.size,
                                timestamp = start
                            )
                        )
                    }
                } else {
                    for (y in firstYear..lastYear) {
                        cal.set(Calendar.YEAR, y)
                        cal.set(Calendar.DAY_OF_YEAR, 1)
                        setStartOfDay(cal)
                        val start = cal.timeInMillis

                        cal.set(Calendar.DAY_OF_YEAR, cal.getActualMaximum(Calendar.DAY_OF_YEAR))
                        setEndOfDay(cal)
                        val end = cal.timeInMillis

                        val yTrx = transactions.filter { it.paidAt in start..end }
                        points.add(
                            DailyChartPoint(
                                label = "$y",
                                subLabel = "Tahun $y",
                                amount = yTrx.sumOf { it.totalAmount },
                                transactionCount = yTrx.size,
                                timestamp = start
                            )
                        )
                    }
                }
            }
        }

        val maxVal = points.maxOfOrNull { it.amount } ?: 0L
        return points.map { pt ->
            pt.copy(isPeak = maxVal > 0L && pt.amount == maxVal)
        }
    }

    private fun setStartOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }

    private fun setEndOfDay(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
    }
}
