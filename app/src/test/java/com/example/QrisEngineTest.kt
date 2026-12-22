package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.qris.QrisManager
import com.example.util.QrisEngine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrisEngineTest {

    // Contoh payload QRIS merchant ala DANA Bisnis / Bank dengan Tag 51 NMID & Tag 62.07 Terminal Label
    private val sampleDanaMerchantPayload: String by lazy {
        val bodyWithoutCrc =
            "000201" +
            "010211" +
            "26660014ID.DANA.ID.WWW011893600915300000000102150000000000000010303UMI" +
            "51440014ID.CO.QRIS.WWW0215ID10232998877660303UMI" +
            "52045999" +
            "5303360" +
            "5802ID" +
            "5911TOKO DANA01" +
            "6007JAKARTA" +
            "610510110" +
            "62070703A01" +
            "6304"
        bodyWithoutCrc + QrisEngine.calculateCrc16(bodyWithoutCrc)
    }

    @Test
    fun testParseQrisInfo_extractsMerchantAndNmid() {
        val payload = QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
        val parsed = QrisEngine.parseQrisInfo(payload)

        assertTrue(parsed.isValidQris)
        assertEquals("NETPLUS BILLING", parsed.merchantName)
        assertEquals("INDONESIA", parsed.merchantCity)
        assertEquals("ID", parsed.countryCode)
        assertEquals("360", parsed.currencyCode)
    }

    @Test
    fun testParseQrisInfo_extractsTag51NationalNmidForDanaMerchant() {
        val parsed = QrisEngine.parseQrisInfo(sampleDanaMerchantPayload)

        assertTrue(parsed.isValidQris)
        assertEquals("TOKO DANA01", parsed.merchantName)
        assertEquals("JAKARTA", parsed.merchantCity)
        assertEquals("ID1023299887766", parsed.nmid)
        assertFalse(parsed.isDynamic)
    }

    @Test
    fun testMakeDynamicQris_preservesTag62SubTagsIncludingTerminalLabel() {
        val dynamicPayload = QrisEngine.makeDynamicQris(
            staticPayload = sampleDanaMerchantPayload,
            amount = 150000L,
            invoiceNumber = "INV-202612-001"
        )

        val tlv = QrisEngine.parseTlv(dynamicPayload)
        assertEquals("12", tlv["01"])
        assertEquals("150000", tlv["54"])

        // Pastikan Tag 62 masih menyimpan sub-tag 07 ("A01") sekaligus menyisipkan 01 (invoice)
        val tag62Raw = tlv["62"]
        assertNotNull(tag62Raw)
        val sub62 = QrisEngine.parseTlv(tag62Raw!!)
        assertEquals("INV-202612-001", sub62["01"])
        assertEquals("A01", sub62["07"])

        // Verifikasi checksum CRC-16 valid terhadap seluruh string sebelum 4 digit terakhir
        val bodyBeforeCrc = dynamicPayload.dropLast(4)
        val expectedCrc = QrisEngine.calculateCrc16(bodyBeforeCrc)
        assertEquals(expectedCrc, dynamicPayload.takeLast(4))
    }

    @Test
    fun testMakeDynamicQris_injectsAmountAndChangesToDynamic() {
        val payload = QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
        val testAmount = 175000L
        val invoiceNo = "INV-202610-099"

        val dynamicPayload = QrisEngine.makeDynamicQris(
            staticPayload = payload,
            amount = testAmount,
            invoiceNumber = invoiceNo
        )

        // Harus diawali dengan format standar
        assertTrue(dynamicPayload.startsWith("000201"))

        // Parse TLV dari hasil dynamic
        val tlv = QrisEngine.parseTlv(dynamicPayload)

        // Tag 01 harus "12" (Dynamic QR)
        assertEquals("12", tlv["01"])

        // Tag 54 harus tepat sesuai nominal "175000"
        assertEquals("175000", tlv["54"])

        // Tag 62 harus memuat nomor faktur
        val additionalData = tlv["62"]
        assertNotNull(additionalData)
        assertTrue(additionalData!!.contains("INV-202610-099"))

        // Tag 63 (CRC) harus 4 karakter hex valid
        val crc = tlv["63"]
        assertNotNull(crc)
        assertEquals(4, crc!!.length)
    }

    @Test
    fun testQrisManager_generatesDynamicQrisAndDetectsDanaMerchant() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = QrisManager(context)

        assertTrue(QrisEngine.isDanaMerchant(sampleDanaMerchantPayload))
        assertFalse(QrisEngine.isDanaMerchant(QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD))

        val parsedResult = manager.saveManualPayload(sampleDanaMerchantPayload)
        assertTrue(parsedResult.isSuccess)
        assertTrue(parsedResult.getOrThrow().isDanaMerchant)

        val dynamicResult = manager.generateDynamicQris(amount = 125000L, invoiceNumber = "INV-DANA-01")
        assertNotEquals(sampleDanaMerchantPayload, dynamicResult.dynamicPayload)
        val dynTlv = QrisEngine.parseTlv(dynamicResult.dynamicPayload)
        assertEquals("12", dynTlv["01"])
        assertEquals("125000", dynTlv["54"])
        val sub62 = QrisEngine.parseTlv(dynTlv["62"]!!)
        assertEquals("INV-DANA-01", sub62["01"])
        assertEquals("A01", sub62["07"])
    }

    @Test
    fun testGenerateQrBitmapAndDecode_preservesPayload() {
        val payload = QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
        val dynamicPayload = QrisEngine.makeDynamicQris(payload, 150000L, "INV-TEST")

        val bitmap = QrisEngine.generateQrBitmap(dynamicPayload, sizePx = 300)
        assertNotNull(bitmap)
        assertEquals(300, bitmap.width)
        assertEquals(300, bitmap.height)

        val decoded = QrisEngine.decodeQrFromBitmap(bitmap)
        assertEquals(dynamicPayload, decoded)
    }

    @Test
    fun testCrc16Calculation() {
        // Test kalkulasi CRC standar
        val input = "0002010102116304"
        val crc = QrisEngine.calculateCrc16(input)
        assertEquals(4, crc.length)
        assertTrue(crc.matches(Regex("[0-9A-F]{4}")))
    }
}
