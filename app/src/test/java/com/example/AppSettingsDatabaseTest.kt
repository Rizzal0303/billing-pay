package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.repository.BillingRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppSettingsDatabaseTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BillingRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(db)
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun testInitialAppSettingsDefaultInDatabase() = runBlocking {
        val settings = repository.getAppSettingsSync()
        assertNotNull(settings)
        assertEquals("GLOBAL_CONFIG", settings.id)
        assertTrue(settings.businessName.isNotBlank())
        assertTrue(settings.qrisRawPayload.startsWith("000201"))
    }

    @Test
    fun testSaveAndRetrievePrinterSettingsInDatabase() = runBlocking {
        repository.savePrinterSettings(
            businessName = "CAKRA NET FIBER",
            businessAddress = "Jl. Diponegoro No. 88",
            businessPhone = "081999888777",
            footerMessage = "Struk sah pembayaran wifi bulanan",
            receiptTemplate = "COMPACT",
            feedLines = 2,
            isAutoCut = true,
            printerMac = "00:11:22:33:44:55",
            printerName = "RPP02N-Thermal"
        )

        val updated = repository.getAppSettingsSync()
        assertEquals("CAKRA NET FIBER", updated.businessName)
        assertEquals("Jl. Diponegoro No. 88", updated.businessAddress)
        assertEquals("081999888777", updated.businessPhone)
        assertEquals("Struk sah pembayaran wifi bulanan", updated.footerMessage)
        assertEquals("COMPACT", updated.receiptTemplate)
        assertEquals(2, updated.feedLines)
        assertTrue(updated.isAutoCutEnabled)
        assertEquals("00:11:22:33:44:55", updated.printerMacAddress)
        assertEquals("RPP02N-Thermal", updated.printerName)
    }

    @Test
    fun testSaveAndRetrieveQrisSettingsInDatabase() = runBlocking {
        val customPayload = "00020101021126670016ID.CO.GOPAY.WWW01189360000000000000005915WARUNG WIFI JOSS6007JOMBANG63041234"
        repository.saveQrisSettings(
            rawPayload = customPayload,
            merchantName = "WARUNG WIFI JOSS",
            merchantCity = "JOMBANG",
            nmid = "ID1020009999999",
            isCustom = true,
            imagePath = "/data/user/0/app/files/qris.png"
        )

        val updated = repository.getAppSettingsSync()
        assertEquals(customPayload, updated.qrisRawPayload)
        assertEquals("WARUNG WIFI JOSS", updated.qrisMerchantName)
        assertEquals("JOMBANG", updated.qrisMerchantCity)
        assertEquals("ID1020009999999", updated.qrisNmid)
        assertTrue(updated.qrisIsCustom)
        assertEquals("/data/user/0/app/files/qris.png", updated.qrisImagePath)
    }
}
