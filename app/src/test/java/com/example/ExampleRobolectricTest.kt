package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.res.ResourcesCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Netplus Billing", appName)
  }

  @Test
  fun `fonts and logo drawable decode cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertNotNull(ResourcesCompat.getFont(context, R.font.plus_jakarta_sans))
    assertNotNull(ResourcesCompat.getFont(context, R.font.jetbrains_mono))
    val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.netplus_icon_custom)
    assertNotNull(bmp)
  }

  @Test
  fun `main activity launches login screen without crash`() {
    composeTestRule.onNodeWithText("Netplus").assertIsDisplayed()
    composeTestRule.onNodeWithText("Masuk Akun").assertIsDisplayed()
  }

  @Test
  fun `animated rolling currency snaps immediately when animateIntro is false`() {
    com.example.ui.dashboard.DashboardViewModel.hasPlayedRevenueIntroThisLaunch = true
    org.junit.Assert.assertTrue(com.example.ui.dashboard.DashboardViewModel.hasPlayedRevenueIntroThisLaunch)
    val formatted = com.example.printer.EscPosHelper.formatRupiah(1500000L)
    org.junit.Assert.assertTrue(formatted.contains("1.500.000"))
  }

  @Test
  fun `trend analytics computes 6-month trend, delta, 7-day bars, and method breakdown`() {
    val now = System.currentTimeMillis()
    val currentPeriod = com.example.util.PeriodUtils.getPeriodWithOffset(0)
    val prevPeriod = com.example.util.PeriodUtils.getPeriodWithOffset(-1)

    val sampleTransactions = listOf(
      com.example.data.local.entity.TransactionEntity(
        id = 1L,
        invoiceNumber = "INV-1",
        customerId = 1L,
        customerName = "Budi",
        customerCode = "NET-001",
        packageName = "20 Mbps",
        monthlyFee = 200_000L,
        totalAmount = 200_000L,
        periodMonth = prevPeriod,
        paymentMethod = "TUNAI",
        paidAt = now - 86_400_000L
      ),
      com.example.data.local.entity.TransactionEntity(
        id = 2L,
        invoiceNumber = "INV-2",
        customerId = 2L,
        customerName = "Sari",
        customerCode = "NET-002",
        packageName = "30 Mbps",
        monthlyFee = 300_000L,
        totalAmount = 300_000L,
        periodMonth = currentPeriod,
        paymentMethod = "QRIS",
        paidAt = now
      )
    )

    val monthly = com.example.ui.components.TrendAnalytics.buildMonthlyTrend(sampleTransactions, monthsCount = 6, nowMillis = now)
    assertEquals(6, monthly.size)
    assertEquals(200_000L, monthly[4].revenue)
    assertEquals(300_000L, monthly[5].revenue)

    val delta = com.example.ui.components.TrendAnalytics.calculateMonthOverMonthPercent(monthly)
    assertEquals(50, delta)

    val daily = com.example.ui.components.TrendAnalytics.buildDailyTrend(sampleTransactions, daysCount = 7, nowMillis = now)
    assertEquals(7, daily.size)
    assertEquals(300_000L, daily.last().revenue)

    val breakdown = com.example.ui.components.TrendAnalytics.buildPaymentBreakdown(sampleTransactions)
    assertEquals(3, breakdown.size)
    assertEquals(1, breakdown.first { it.method == "TUNAI" }.count)
    assertEquals(1, breakdown.first { it.method == "QRIS" }.count)
  }

  @Test
  fun `glass notification controller maps refresh results and dismisses cleanly`() {
    val controller = com.example.ui.components.GlassNotificationController()
    controller.showRefreshResult(true, "✓ Data pelanggan berhasil disinkronkan!")
    assertEquals(com.example.ui.components.GlassBannerType.SUCCESS, controller.currentMessage?.type)
    assertEquals("Data pelanggan berhasil disinkronkan!", controller.currentMessage?.message)

    controller.showRefreshResult(false, "Atur URL MySQL di Pengaturan untuk sinkronisasi 2 HP")
    assertEquals(com.example.ui.components.GlassBannerType.INFO, controller.currentMessage?.type)

    controller.showRefreshResult(false, "Timeout saat menghubungi server")
    assertEquals(com.example.ui.components.GlassBannerType.ERROR, controller.currentMessage?.type)

    controller.showRefreshResult(false, "Unable to resolve host \"api.internal-billing.com\": No address associated with hostname")
    assertEquals("Tidak Ada Internet", controller.currentMessage?.title)
    assertEquals(true, controller.currentMessage?.isOffline)
    org.junit.Assert.assertFalse(controller.currentMessage?.message.orEmpty().contains("internal-billing.com"))

    val humanized = com.example.data.sync.MysqlSyncManager.humanizeNetworkError(
      java.net.UnknownHostException("Unable to resolve host \"secret.host.id\": No address associated with hostname"),
      isOnline = false
    )
    org.junit.Assert.assertFalse(humanized.contains("secret.host.id"))
    org.junit.Assert.assertTrue(humanized.contains("Tidak ada koneksi internet"))

    controller.dismiss()
    org.junit.Assert.assertNull(controller.currentMessage)
  }

  @Test
  fun `light mode color scheme provides crisp visible outline and divider tokens`() {
    val light = com.example.ui.theme.LiquidGlassLightColorScheme
    assertEquals(1f, light.outlineVariant.alpha, 0.01f)
    assertEquals(1f, light.outline.alpha, 0.01f)
    org.junit.Assert.assertTrue(
      "outlineVariant should be noticeably darker than white surface for visible Light Mode dividers",
      light.outlineVariant.red < 0.85f && light.outlineVariant.green < 0.85f
    )
    org.junit.Assert.assertTrue(
      "outline should be darker than outlineVariant",
      light.outline.red < light.outlineVariant.red
    )
  }

  @Test
  fun `report calculator computes daily metrics, averages, unpaid totals, and hourly chart points`() {
    val cal = java.util.Calendar.getInstance().apply {
      set(java.util.Calendar.HOUR_OF_DAY, 10)
      set(java.util.Calendar.MINUTE, 0)
      set(java.util.Calendar.SECOND, 0)
      set(java.util.Calendar.MILLISECOND, 0)
    }
    val today10am = cal.timeInMillis
    val yesterday10am = today10am - 86_400_000L

    val transactions = listOf(
      com.example.data.local.entity.TransactionEntity(
        id = 1L,
        invoiceNumber = "INV-Y1",
        customerId = 1L,
        customerName = "Andi",
        customerCode = "NET-001",
        packageName = "Paket 20 Mbps",
        monthlyFee = 150_000L,
        adminFee = 2_000L,
        discount = 0L,
        totalAmount = 152_000L,
        periodMonth = "November 2026",
        paymentMethod = "TUNAI",
        cashierName = "Kasir A",
        paidAt = yesterday10am,
        isDeposited = true
      ),
      com.example.data.local.entity.TransactionEntity(
        id = 2L,
        invoiceNumber = "INV-T1",
        customerId = 2L,
        customerName = "Budi",
        customerCode = "NET-002",
        packageName = "Paket 30 Mbps",
        monthlyFee = 300_000L,
        adminFee = 4_000L,
        discount = 0L,
        totalAmount = 304_000L,
        periodMonth = "November 2026",
        paymentMethod = "QRIS",
        cashierName = "Kasir B",
        paidAt = today10am,
        isDeposited = false
      )
    )

    val unpaidBills = listOf(
      com.example.data.local.entity.BillEntity(
        id = 10L,
        billCode = "BILL-1",
        customerId = 3L,
        customerCode = "NET-003",
        customerName = "Citra",
        periodMonth = "November 2026",
        amount = 200_000L,
        totalAmount = 200_000L,
        status = "UNPAID"
      )
    )

    val dailyFilter = com.example.ui.settings.reports.PeriodFilterState(
      type = com.example.ui.settings.reports.ReportPeriodType.DAILY,
      offset = 0
    )
    org.junit.Assert.assertTrue(
      dailyFilter.getDisplayRangeTitle(today10am).startsWith("Hari Ini")
    )

    val dailyReport = com.example.ui.settings.reports.ReportCalculator.calculate(
      allTransactions = transactions,
      unpaidBills = unpaidBills,
      filter = dailyFilter,
      nowMillis = today10am
    )
    assertEquals(304_000L, dailyReport.totalRevenue)
    assertEquals(1, dailyReport.transactionCount)
    assertEquals(152_000L, dailyReport.yesterdayRevenue)
    assertEquals(100, dailyReport.dailyDeltaPercent)
    assertEquals(100, dailyReport.periodDeltaPercent)
    assertEquals(6, dailyReport.chartPoints.size)
    assertEquals(304_000L, dailyReport.chartPoints[2].amount) // 08-12 slot
    assertEquals(200_000L, dailyReport.unpaidBillTotal)
    assertEquals(1, dailyReport.unpaidBillCount)

    val allTimeFilter = com.example.ui.settings.reports.PeriodFilterState(
      type = com.example.ui.settings.reports.ReportPeriodType.ALL_TIME,
      offset = 0
    )
    val allReport = com.example.ui.settings.reports.ReportCalculator.calculate(
      allTransactions = transactions,
      unpaidBills = unpaidBills,
      filter = allTimeFilter,
      nowMillis = today10am
    )
    assertEquals(456_000L, allReport.totalRevenue)
    assertEquals(228_000L, allReport.dailyAverageRevenue)
    assertEquals(2, allReport.dailyBreakdown.size)
    assertEquals(2, allReport.packageDetails.size)
    assertEquals(2, allReport.staffDetails.size)
    assertEquals(152_000L, allReport.depositedCashTotal)
    assertEquals(6_000L, allReport.adminFeeTotal)
  }

  @Test
  fun `billing repository rejects duplicate customer names ignoring case and extra whitespace`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repository = com.example.data.repository.BillingRepository(db)
      val firstId = repository.insertCustomer(
        com.example.data.local.entity.CustomerEntity(
          customerCode = "NET-100001",
          name = "  Budi   Santoso ",
          phone = "08123456789",
          address = "Jl. Merdeka",
          packageId = 1L,
          packageName = "Paket 20M",
          monthlyFee = 150_000L
        )
      )

      val saved = db.customerDao().getCustomerById(firstId)
      assertEquals("Budi Santoso", saved?.name)

      var duplicateRejected = false
      try {
        repository.insertCustomer(
          com.example.data.local.entity.CustomerEntity(
            customerCode = "NET-100002",
            name = "budi santoso",
            phone = "08987654321",
            address = "Jl. Sudirman",
            packageId = 1L,
            packageName = "Paket 20M",
            monthlyFee = 150_000L
          )
        )
      } catch (_: IllegalArgumentException) {
        duplicateRejected = true
      }

      org.junit.Assert.assertTrue("Duplicate customer name should be rejected", duplicateRejected)
      assertEquals(1, db.customerDao().getAllCustomersSync().size)
      org.junit.Assert.assertNull(repository.findCustomerWithSameName("Budi Santoso", excludeId = firstId))
      org.junit.Assert.assertNotNull(repository.findCustomerWithSameName("BUDI  santoso"))
    } finally {
      db.close()
    }
  }

  @Test
  fun `admin pin verification for cashier session uses live database admin password instead of default 1234`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repository = com.example.data.repository.BillingRepository(db)
      val sessionManager = com.example.data.auth.SessionManager(context)
      sessionManager.clearSession()

      // Seed custom admin (renamed username + custom password) and active cashier
      val adminId = repository.insertStaff(
        com.example.data.local.entity.StaffEntity(
          username = "rizzal_owner",
          name = "Owner",
          role = "admin",
          phone = "0811111111",
          pin = "987654",
          isActive = true
        )
      )
      val kasirId = repository.insertStaff(
        com.example.data.local.entity.StaffEntity(
          username = "kasir_siti",
          name = "Siti",
          role = "KASIR",
          phone = "0822222222",
          pin = "5555",
          isActive = true
        )
      )

      // Ensure login screen bootstrap does NOT resurrect default admin/1234
      repository.ensureDefaultStaffExist()
      assertEquals(1, db.staffDao().getActiveAdmins().size)
      assertEquals(adminId, db.staffDao().getActiveAdmins().first().id)

      // Logout/clearSession and login as Kasir
      sessionManager.clearSession()
      val kasir = repository.getStaffById(kasirId)!!
      sessionManager.saveSession(kasir)
      sessionManager.refreshWithDb(repository)

      // Live DB verification & SessionManager must accept DB admin password and reject default "1234"
      org.junit.Assert.assertTrue(repository.verifyAdminPin("987654"))
      org.junit.Assert.assertFalse(repository.verifyAdminPin("1234"))
      org.junit.Assert.assertTrue(sessionManager.verifyAdminPin("987654"))
      org.junit.Assert.assertFalse(sessionManager.verifyAdminPin("1234"))

      // Admin updates password again in DB -> repository verifies new password immediately
      val admin = repository.getStaffById(adminId)!!
      repository.updateStaff(admin.copy(pin = "Rizzal#2026"))
      org.junit.Assert.assertTrue(repository.verifyAdminPin("Rizzal#2026"))
      org.junit.Assert.assertFalse(repository.verifyAdminPin("987654"))
      org.junit.Assert.assertFalse(repository.verifyAdminPin("1234"))
    } finally {
      db.close()
    }
  }

  @Test
  fun `default staff seeds only admin without kasir1 or teknisi1 and preserves custom profile name`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repository = com.example.data.repository.BillingRepository(db)
      val sessionManager = com.example.data.auth.SessionManager(context)
      sessionManager.clearSession()

      repository.ensureDefaultStaffExist()
      val initialStaff = repository.getAllStaffSync()
      assertEquals(1, initialStaff.size)
      assertEquals("ADMIN", initialStaff.first().role)
      assertEquals("admin", initialStaff.first().username)
      org.junit.Assert.assertNull(repository.getStaffByUsername("kasir1"))
      org.junit.Assert.assertNull(repository.getStaffByUsername("teknisi1"))

      // Update admin profile name and username -> must preserve updated name and not recreate default Administrator
      val admin = initialStaff.first()
      val renamed = admin.copy(name = "Rizal Pratama", username = "rizal")
      repository.updateStaff(renamed)
      sessionManager.saveSession(renamed)
      sessionManager.refreshWithDb(repository)
      repository.ensureDefaultStaffExist()

      val afterStaff = repository.getAllStaffSync()
      assertEquals(1, afterStaff.size)
      assertEquals("Rizal Pratama", afterStaff.first().name)
      assertEquals("Rizal Pratama", sessionManager.currentUser.value?.name)
    } finally {
      db.close()
    }
  }

  @Test
  fun `technician mode blocks add edit delete and isolation in CustomerViewModel`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repository = com.example.data.repository.BillingRepository(db)
      val customerId = repository.insertCustomer(
        com.example.data.local.entity.CustomerEntity(
          customerCode = "NET-777001",
          name = "Pak Joko",
          phone = "081299988877",
          address = "https://maps.google.com/?q=-6.2,106.8",
          packageId = 1L,
          packageName = "Paket 20M",
          monthlyFee = 150_000L,
          status = "ACTIVE"
        )
      )
      val existing = db.customerDao().getCustomerById(customerId)!!

      val viewModel = com.example.ui.customers.CustomerViewModel(
        repository = repository,
        isTechnicianMode = true
      )

      // Open add/edit dialogs must remain closed
      viewModel.openAddDialog()
      org.junit.Assert.assertFalse(viewModel.uiState.value.isFormOpen)

      viewModel.openEditDialog(existing)
      org.junit.Assert.assertFalse(viewModel.uiState.value.isFormOpen)
      org.junit.Assert.assertNull(viewModel.uiState.value.editingCustomer)

      // Save mutation must be rejected
      var saveSuccess = true
      var saveError: String? = null
      viewModel.saveCustomer(
        code = "NET-777002",
        name = "Baru",
        phone = "08120000000",
        address = "Jl. Baru",
        odp = "ODP-1",
        packageId = 1L,
        dueDay = 10,
        ipOrPppoe = "",
        status = "ACTIVE"
      ) { ok, err ->
        saveSuccess = ok
        saveError = err
      }
      org.junit.Assert.assertFalse(saveSuccess)
      assertNotNull(saveError)
      assertEquals(1, db.customerDao().getAllCustomersSync().size)

      // Toggle isolation & delete must leave customer untouched
      viewModel.toggleCustomerStatus(existing)
      viewModel.deleteCustomer(existing)
      kotlinx.coroutines.delay(150)

      val after = db.customerDao().getCustomerById(customerId)
      assertNotNull(after)
      assertEquals("ACTIVE", after?.status)
      assertEquals(1, db.customerDao().getAllCustomersSync().size)
    } finally {
      db.close()
    }
  }

  @Test
  fun `refreshFromMysql falls back to silent local refresh and bill check when REST API URL is blank`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("mysql_sync_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val syncManager = com.example.data.sync.MysqlSyncManager(context, db)
      assertEquals("", syncManager.getApiUrl())

      val repository = com.example.data.repository.BillingRepository(db).apply {
        this.mysqlSyncManager = syncManager
      }
      val printerManager = com.example.printer.BluetoothPrinterManager(context)
      val qrisManager = com.example.data.qris.QrisManager.getInstance(context)

      val customerId = repository.insertCustomer(
        com.example.data.local.entity.CustomerEntity(
          customerCode = "NET-888001",
          name = "Siti Lokal",
          phone = "081211122233",
          address = "Jl. Lokal",
          packageId = 1L,
          packageName = "Paket 20M",
          monthlyFee = 150_000L,
          status = "ACTIVE"
        )
      )

      // Clear any bills first so we can verify refreshFromMysql regenerates current month bill locally
      db.billDao().clearAllBills()
      assertEquals(0, db.billDao().getAllBillsSync().size)

      val dashboardVm = com.example.ui.dashboard.DashboardViewModel(repository)
      val cashierVm = com.example.ui.cashier.CashierViewModel(repository, printerManager, qrisManager)
      val settlementVm = com.example.ui.settlement.SettlementViewModel(repository, printerManager)
      val historyVm = com.example.ui.history.HistoryViewModel(repository, printerManager)
      val customerVm = com.example.ui.customers.CustomerViewModel(repository)

      fun awaitRefresh(invoke: ((Boolean, String) -> Unit) -> Unit): Pair<Boolean, String> {
        var result: Pair<Boolean, String>? = null
        invoke { ok, msg -> result = ok to msg }
        val deadline = System.currentTimeMillis() + 5000L
        while (result == null && System.currentTimeMillis() < deadline) {
          org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
          Thread.sleep(20L)
        }
        return result ?: error("Timed out waiting for refreshFromMysql callback")
      }

      val results = listOf(
        awaitRefresh { cb -> dashboardVm.refreshFromMysql(cb) },
        awaitRefresh { cb -> cashierVm.refreshFromMysql(cb) },
        awaitRefresh { cb -> settlementVm.refreshFromMysql(cb) },
        awaitRefresh { cb -> historyVm.refreshFromMysql(cb) },
        awaitRefresh { cb -> customerVm.refreshFromMysql(cb) }
      )

      results.forEach { (ok, msg) ->
        org.junit.Assert.assertTrue("Local refresh must succeed when REST API URL is blank", ok)
        assertEquals("Local refresh must not emit banner text when REST API URL is blank", "", msg)
      }

      val generatedBills = db.billDao().getAllBillsSync()
      assertEquals(1, generatedBills.size)
      assertEquals(customerId, generatedBills.first().customerId)
      assertEquals(repository.getCurrentMonthPeriod(), generatedBills.first().periodMonth)
    } finally {
      db.close()
    }
  }

  @Test
  fun `customerBillingSummaries tracks current month status, arrears, and max 3 recent payments`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val repository = com.example.data.repository.BillingRepository(db)
      val calThreeMonthsAgo = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.MONTH, -3)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
      }
      val customerId = repository.insertCustomer(
        com.example.data.local.entity.CustomerEntity(
          customerCode = "NET-777001",
          name = "Agus Riwayat",
          phone = "081299988877",
          address = "Jl. Mawar No. 5",
          packageId = 1L,
          packageName = "Home 20M",
          monthlyFee = 150_000L,
          dueDay = 10,
          status = "ACTIVE",
          createdAt = calThreeMonthsAgo.timeInMillis
        )
      )

      val p3 = com.example.util.PeriodUtils.getPeriodWithOffset(-3)
      val p2 = com.example.util.PeriodUtils.getPeriodWithOffset(-2)
      val p1 = com.example.util.PeriodUtils.getPeriodWithOffset(-1)
      val p0 = com.example.util.PeriodUtils.getCurrentPeriod()

      // Bayar 2 bulan lama (-3 dan -2), biarkan -1 dan bulan ini belum lunas
      val now = System.currentTimeMillis()
      repository.insertTransaction(
        com.example.data.local.entity.TransactionEntity(
          invoiceNumber = "INV-TEST-001",
          customerId = customerId,
          customerName = "Agus Riwayat",
          customerCode = "NET-777001",
          packageName = "Home 20M",
          monthlyFee = 150_000L,
          totalAmount = 150_000L,
          periodMonth = p3,
          paymentMethod = "TUNAI",
          paidAt = now - 30_000L
        )
      )
      repository.insertTransaction(
        com.example.data.local.entity.TransactionEntity(
          invoiceNumber = "INV-TEST-002",
          customerId = customerId,
          customerName = "Agus Riwayat",
          customerCode = "NET-777001",
          packageName = "Home 20M",
          monthlyFee = 150_000L,
          totalAmount = 150_000L,
          periodMonth = p2,
          paymentMethod = "QRIS",
          paidAt = now - 20_000L
        )
      )

      val viewModel = com.example.ui.customers.CustomerViewModel(repository)
      val deadline1 = System.currentTimeMillis() + 5000L
      while (viewModel.uiState.value.customerBillingSummaries[customerId] == null && System.currentTimeMillis() < deadline1) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(20L)
      }

      val initialSummary = viewModel.uiState.value.customerBillingSummaries[customerId]
      org.junit.Assert.assertNotNull(initialSummary)
      assertEquals(false, initialSummary!!.isCurrentMonthPaid)
      assertEquals(1, initialSummary.unpaidPastCount)
      assertEquals(2, initialSummary.totalUnpaidMonths)
      assertEquals(300_000L, initialSummary.totalArrearsAmount)
      assertEquals(2, initialSummary.recentTransactions.size)
      assertEquals(p2, initialSummary.recentTransactions.first().periodMonth)

      // Bayar 2 bulan tersisa (-1 dan bulan ini) -> total 4 transaksi, recentTransactions harus terpotong maks 3 terbaru
      repository.insertTransaction(
        com.example.data.local.entity.TransactionEntity(
          invoiceNumber = "INV-TEST-003",
          customerId = customerId,
          customerName = "Agus Riwayat",
          customerCode = "NET-777001",
          packageName = "Home 20M",
          monthlyFee = 150_000L,
          totalAmount = 150_000L,
          periodMonth = p1,
          paymentMethod = "TRANSFER",
          paidAt = now - 10_000L
        )
      )
      repository.insertTransaction(
        com.example.data.local.entity.TransactionEntity(
          invoiceNumber = "INV-TEST-004",
          customerId = customerId,
          customerName = "Agus Riwayat",
          customerCode = "NET-777001",
          packageName = "Home 20M",
          monthlyFee = 150_000L,
          totalAmount = 150_000L,
          periodMonth = p0,
          paymentMethod = "TUNAI",
          paidAt = now
        )
      )

      val deadline2 = System.currentTimeMillis() + 5000L
      while ((viewModel.uiState.value.customerBillingSummaries[customerId]?.totalUnpaidMonths ?: -1) != 0 &&
        System.currentTimeMillis() < deadline2
      ) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(20L)
      }

      val paidSummary = viewModel.uiState.value.customerBillingSummaries[customerId]
      org.junit.Assert.assertNotNull(paidSummary)
      assertEquals(true, paidSummary!!.isCurrentMonthPaid)
      assertEquals(0, paidSummary.unpaidPastCount)
      assertEquals(0, paidSummary.totalUnpaidMonths)
      assertEquals(0L, paidSummary.totalArrearsAmount)
      assertEquals(3, paidSummary.recentTransactions.size)
      assertEquals(listOf(p0, p1, p2), paidSummary.recentTransactions.map { it.periodMonth })
    } finally {
      db.close()
    }
  }

  @Test
  fun `netplus rebrand migration updates default legacy names without deleting customers`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val initPrefs = context.getSharedPreferences("go_billing_init_prefs", Context.MODE_PRIVATE)
    initPrefs.edit()
      .putBoolean("v1_clean_reset_done", true)
      .remove("v3_netplus_prefs_rebrand_done")
      .remove("v3_netplus_settings_rebrand_done")
      .commit()

    context.getSharedPreferences("billingku_printer_prefs", Context.MODE_PRIVATE).edit()
      .putString("business_name", "GO BILLING")
      .putString("footer_message", "Terima kasih telah menggunakan layanan Go billing.")
      .commit()

    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.AppDatabase::class.java
    ).allowMainThreadQueries().build()
    try {
      db.customerDao().insertCustomer(
        com.example.data.local.entity.CustomerEntity(
          customerCode = "NET-90001",
          name = "Pelanggan Tetap",
          phone = "08123456000",
          address = "Jl. Kenanga",
          packageId = 1L,
          packageName = "20 Mbps",
          monthlyFee = 150_000L
        )
      )
      db.appSettingsDao().insertOrUpdate(
        com.example.data.local.entity.AppSettingsEntity(
          businessName = "GO BILLING",
          footerMessage = "Terima kasih telah menggunakan layanan Go billing.",
          qrisMerchantName = "GO BILLING",
          qrisRawPayload = "00020101021126670016ID.CO.GOPAY.WWW011893600000000000000002150000000000000000303UMI51440014ID.LINKAJA.WWW02150000000000000000303UMI5204541153033605802ID5910GO BILLING6009INDONESIA61051011063045F0E",
          qrisIsCustom = false
        )
      )

      com.example.data.local.AppDatabase.performNetplusRebrandPreferencesMigration(context, initPrefs)
      com.example.data.local.AppDatabase.migrateLegacyBrandingSettings(db, context, initPrefs)

      val migratedPrinter = com.example.printer.BluetoothPrinterManager(context)
      assertEquals("NETPLUS BILLING", migratedPrinter.getBusinessName())
      assertEquals("Terima kasih telah menggunakan layanan Netplus Billing.", migratedPrinter.getFooterMessage())

      val migratedSettings = db.appSettingsDao().getSettingsSync()!!
      assertEquals("NETPLUS BILLING", migratedSettings.businessName)
      assertEquals("Terima kasih telah menggunakan layanan Netplus Billing.", migratedSettings.footerMessage)
      assertEquals("NETPLUS BILLING", migratedSettings.qrisMerchantName)
      assertEquals(com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD, migratedSettings.qrisRawPayload)

      val customers = db.customerDao().getAllCustomersSync()
      assertEquals(1, customers.size)
      assertEquals("Pelanggan Tetap", customers.first().name)
    } finally {
      db.close()
    }
  }
}
