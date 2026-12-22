package com.example

import com.example.util.PeriodUtils
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ArrearsBillingTest {

    @Test
    fun testPeriodFormattingAndCandidateGeneration() {
        val current = PeriodUtils.getCurrentPeriod()
        assertNotNull(current)
        assertTrue(current.isNotBlank())

        val candidates = PeriodUtils.getCandidatePeriods(pastMonths = 4, futureMonths = 2)
        assertEquals(7, candidates.size)
        // Ensure current month is in candidates
        assertTrue(candidates.contains(current))
    }

    @Test
    fun testFormatMultiplePeriods() {
        assertEquals("September 2026", PeriodUtils.formatMultiplePeriods(listOf("September 2026")))
        assertEquals(
            "Agustus 2026 & September 2026 (2 Bulan)",
            PeriodUtils.formatMultiplePeriods(listOf("Agustus 2026", "September 2026"))
        )
        assertEquals(
            "Juli 2026 s/d September 2026 (3 Bulan)",
            PeriodUtils.formatMultiplePeriods(listOf("Juli 2026", "Agustus 2026", "September 2026"))
        )
    }

    @Test
    fun testPastAndFuturePeriodDetection() {
        val pastPeriod = PeriodUtils.getPeriodWithOffset(-2)
        val futurePeriod = PeriodUtils.getPeriodWithOffset(2)
        val currentPeriod = PeriodUtils.getCurrentPeriod()

        assertTrue(PeriodUtils.isPastPeriod(pastPeriod))
        assertFalse(PeriodUtils.isFuturePeriod(pastPeriod))

        assertTrue(PeriodUtils.isFuturePeriod(futurePeriod))
        assertFalse(PeriodUtils.isPastPeriod(futurePeriod))

        assertFalse(PeriodUtils.isPastPeriod(currentPeriod))
        assertFalse(PeriodUtils.isFuturePeriod(currentPeriod))

        val lastMonth = PeriodUtils.getPeriodWithOffset(-1)
        assertTrue(PeriodUtils.isLastMonth(lastMonth))
        assertFalse(PeriodUtils.isLastMonth(currentPeriod))
    }

    @Test
    fun testCustomerEligiblePeriodsFromCreatedAt() {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, -3)
        }
        val eligible = PeriodUtils.getEligiblePeriodsForCustomer(cal.timeInMillis, maxPastMonths = 6)
        // Should include at least 4 periods (month -3, -2, -1, 0)
        assertTrue(eligible.size >= 4)
        assertTrue(eligible.contains(PeriodUtils.getCurrentPeriod()))
    }

    @Test
    fun testNewCustomerRegisteredTodayOnlyGetsCurrentMonthByDefault() {
        // Customer registered today should only be billed starting from current month
        val today = System.currentTimeMillis()
        val eligible = PeriodUtils.getEligiblePeriodsForCustomer(today, maxPastMonths = 6)
        val currentMonth = PeriodUtils.getCurrentPeriod()

        assertEquals(listOf(currentMonth), eligible)
    }

    @Test
    fun testCustomerEligiblePeriodsWhenExplicitlyRequestedPreviousMonth() {
        // When includeAtLeastPreviousMonth is explicitly set to true
        val today = System.currentTimeMillis()
        val eligible = PeriodUtils.getEligiblePeriodsForCustomer(today, maxPastMonths = 6, includeAtLeastPreviousMonth = true)
        val lastMonth = PeriodUtils.getPeriodWithOffset(-1)
        val currentMonth = PeriodUtils.getCurrentPeriod()

        // Must include both last month and current month
        assertTrue("Eligible periods must include last month", eligible.contains(lastMonth))
        assertTrue("Eligible periods must include current month", eligible.contains(currentMonth))
        assertEquals(2, eligible.size)
    }

    @Test
    fun testCustomerDetailBillingSummaryAndRecentTransactionsCap() {
        val threeMonthsAgo = Calendar.getInstance().apply {
            add(Calendar.MONTH, -3)
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis

        val customer = com.example.data.local.entity.CustomerEntity(
            id = 42L,
            customerCode = "NET-042",
            name = "Budi Detail",
            phone = "081200000042",
            address = "Jl. Kenanga",
            packageId = 1L,
            packageName = "Home 20M",
            monthlyFee = 150_000L,
            dueDay = 10,
            status = "ACTIVE",
            createdAt = threeMonthsAgo
        )

        val p3 = PeriodUtils.getPeriodWithOffset(-3)
        val p2 = PeriodUtils.getPeriodWithOffset(-2)
        val p1 = PeriodUtils.getPeriodWithOffset(-1)
        val p0 = PeriodUtils.getCurrentPeriod()
        val now = System.currentTimeMillis()

        val trxList = listOf(
            com.example.data.local.entity.TransactionEntity(
                id = 1L,
                invoiceNumber = "INV-1",
                customerId = 42L,
                customerName = "Budi Detail",
                customerCode = "NET-042",
                packageName = "Home 20M",
                monthlyFee = 150_000L,
                totalAmount = 150_000L,
                periodMonth = p3,
                paymentMethod = "TUNAI",
                paidAt = now - 40_000L
            ),
            com.example.data.local.entity.TransactionEntity(
                id = 2L,
                invoiceNumber = "INV-2",
                customerId = 42L,
                customerName = "Budi Detail",
                customerCode = "NET-042",
                packageName = "Home 20M",
                monthlyFee = 150_000L,
                totalAmount = 150_000L,
                periodMonth = p2,
                paymentMethod = "QRIS",
                paidAt = now - 30_000L
            )
        )

        val arrearsSummary = com.example.ui.customers.CustomerViewModel.buildBillingSummary(
            customer = customer,
            transactions = trxList,
            currentPeriod = p0,
            currentDay = 15
        )
        assertTrue(arrearsSummary.isBillable)
        assertFalse(arrearsSummary.isCurrentMonthPaid)
        assertTrue(arrearsSummary.isCurrentMonthOverdue)
        assertEquals(1, arrearsSummary.unpaidPastCount)
        assertEquals(2, arrearsSummary.totalUnpaidMonths)
        assertEquals(300_000L, arrearsSummary.totalArrearsAmount)
        assertEquals(listOf(p2, p3), arrearsSummary.recentTransactions.map { it.periodMonth })

        val allPaidList = trxList + listOf(
            com.example.data.local.entity.TransactionEntity(
                id = 3L,
                invoiceNumber = "INV-3",
                customerId = 42L,
                customerName = "Budi Detail",
                customerCode = "NET-042",
                packageName = "Home 20M",
                monthlyFee = 150_000L,
                totalAmount = 150_000L,
                periodMonth = p1,
                paymentMethod = "TRANSFER",
                paidAt = now - 20_000L
            ),
            com.example.data.local.entity.TransactionEntity(
                id = 4L,
                invoiceNumber = "INV-4",
                customerId = 42L,
                customerName = "Budi Detail",
                customerCode = "NET-042",
                packageName = "Home 20M",
                monthlyFee = 150_000L,
                totalAmount = 150_000L,
                periodMonth = p0,
                paymentMethod = "TUNAI",
                paidAt = now - 10_000L
            )
        )

        val paidSummary = com.example.ui.customers.CustomerViewModel.buildBillingSummary(
            customer = customer,
            transactions = allPaidList,
            currentPeriod = p0,
            currentDay = 15
        )
        assertTrue(paidSummary.isCurrentMonthPaid)
        assertEquals(0, paidSummary.unpaidPastCount)
        assertEquals(0, paidSummary.totalUnpaidMonths)
        assertEquals(0L, paidSummary.totalArrearsAmount)
        assertEquals(listOf(p0, p1, p2), paidSummary.recentTransactions.map { it.periodMonth })

        val inactiveSummary = com.example.ui.customers.CustomerViewModel.buildBillingSummary(
            customer = customer.copy(status = "INACTIVE"),
            transactions = allPaidList,
            currentPeriod = p0,
            currentDay = 15
        )
        assertFalse(inactiveSummary.isBillable)
        assertEquals(0L, inactiveSummary.totalArrearsAmount)
        assertEquals(3, inactiveSummary.recentTransactions.size)
    }

    @Test
    fun testCashierFilterOrderHelperSanitizeMoveAndPersistence() {
        val defaultOrder = com.example.ui.cashier.CashierFilterOrderHelper.DEFAULT_ORDER
        assertEquals(
            listOf("ALL", "ARREARS", "CURRENT_MONTH", "TODAY_OVERDUE", "ISOLATED"),
            defaultOrder
        )

        // Parsing blank returns default
        assertEquals(
            defaultOrder,
            com.example.ui.cashier.CashierFilterOrderHelper.parseSavedOrder(null)
        )
        assertEquals(
            defaultOrder,
            com.example.ui.cashier.CashierFilterOrderHelper.parseSavedOrder("   ")
        )

        // Sanitizing removes unknown/duplicate keys and appends missing defaults
        val sanitized = com.example.ui.cashier.CashierFilterOrderHelper.sanitizeOrder(
            listOf("TODAY_OVERDUE", "UNKNOWN", "ALL", "TODAY_OVERDUE")
        )
        assertEquals(
            listOf("TODAY_OVERDUE", "ALL", "ARREARS", "CURRENT_MONTH", "ISOLATED"),
            sanitized
        )

        // Moving reorders cleanly and ignores out-of-bounds
        val moved = com.example.ui.cashier.CashierFilterOrderHelper.moveItem(defaultOrder, 3, 0)
        assertEquals(
            listOf("TODAY_OVERDUE", "ALL", "ARREARS", "CURRENT_MONTH", "ISOLATED"),
            moved
        )
        assertEquals(
            moved,
            com.example.ui.cashier.CashierFilterOrderHelper.moveItem(moved, -1, 2)
        )

        // Serialize & parse roundtrip preserves custom order
        val serialized = com.example.ui.cashier.CashierFilterOrderHelper.serializeOrder(moved)
        assertEquals(
            moved,
            com.example.ui.cashier.CashierFilterOrderHelper.parseSavedOrder(serialized)
        )
    }
}
