package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap
import java.util.Locale

data class QrisParsedData(
    val rawPayload: String,
    val merchantName: String,
    val merchantCity: String,
    val nmid: String,
    val isDynamic: Boolean,
    val originalAmount: Long?,
    val currencyCode: String,
    val countryCode: String,
    val isValidQris: Boolean,
    val isDanaMerchant: Boolean = false
)

object QrisEngine {

    // Default template payload QRIS Merchant jika belum diupload oleh pengguna
    const val DEFAULT_GOPAY_QRIS_PAYLOAD =
        "00020101021126670016ID.CO.GOPAY.WWW011893600000000000000002150000000000000000303UMI51440014ID.LINKAJA.WWW02150000000000000000303UMI5204541153033605802ID5915NETPLUS BILLING6009INDONESIA6105101106304738B"

    /**
     * Parse TLV elements from a raw QRIS string (EMVCo Tag-Length-Value standard)
     */
    fun parseTlv(raw: String): Map<String, String> {
        val tlvMap = linkedMapOf<String, String>()
        var index = 0
        val length = raw.length

        while (index + 4 <= length) {
            val tag = raw.substring(index, index + 2)
            val lenStr = raw.substring(index + 2, index + 4)
            val valLen = lenStr.toIntOrNull() ?: break
            val valStart = index + 4
            val valEnd = valStart + valLen
            if (valEnd > length) break

            val value = raw.substring(valStart, valEnd)
            tlvMap[tag] = value
            index = valEnd
        }
        return tlvMap
    }

    /**
     * Mendeteksi apakah payload QRIS diterbitkan oleh DANA Bisnis / DANA Merchant
     * (domain ID.DANA / COM.DANA atau prefix NNS 93600915 pada Tag 26..45).
     */
    fun isDanaMerchant(raw: String): Boolean {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("000201")) return false
        val map = parseTlv(trimmed)
        for (i in 26..45) {
            val tagStr = i.toString().padStart(2, '0')
            val accInfo = map[tagStr] ?: continue
            val subMap = parseTlv(accInfo)
            val guid = subMap["00"].orEmpty()
            val pan = subMap["01"].orEmpty()
            if (guid.contains("DANA", ignoreCase = true) || pan.startsWith("93600915")) {
                return true
            }
        }
        return false
    }

    /**
     * Mengekstrak informasi penting dari payload QRIS GoPay / EMVCo
     */
    fun parseQrisInfo(raw: String): QrisParsedData {
        val trimmed = raw.trim()
        val isValid = trimmed.startsWith("000201") && trimmed.length > 20
        if (!isValid) {
            return QrisParsedData(
                rawPayload = trimmed,
                merchantName = "NETPLUS BILLING",
                merchantCity = "INDONESIA",
                nmid = "ID0000000000000",
                isDynamic = false,
                originalAmount = null,
                currencyCode = "360",
                countryCode = "ID",
                isValidQris = false,
                isDanaMerchant = false
            )
        }

        val map = parseTlv(trimmed)
        val merchantName = map["59"] ?: "NETPLUS BILLING"
        val merchantCity = map["60"] ?: "INDONESIA"
        val pointOfInitiation = map["01"]
        val isDynamic = pointOfInitiation == "12"
        val amount = map["54"]?.toDoubleOrNull()?.toLong()
        val currency = map["53"] ?: "360"
        val country = map["58"] ?: "ID"

        // Ekstraksi NMID: cek Tag 51 (NMID Nasional QRIS Indonesia) terlebih dahulu, lalu fallback ke Tag 26..45
        var nmid = "ID" + merchantName.take(10).filter { it.isLetterOrDigit() }.uppercase(Locale.US)
        val tag51 = map["51"]
        val tag51Nmid = tag51?.let { parseTlv(it)["02"] }
        if (!tag51Nmid.isNullOrBlank() && tag51Nmid.length >= 8) {
            nmid = tag51Nmid
        } else {
            for (i in 26..45) {
                val tagStr = i.toString().padStart(2, '0')
                val accInfo = map[tagStr]
                if (accInfo != null && accInfo.contains("ID", ignoreCase = true)) {
                    val subMap = parseTlv(accInfo)
                    val possibleNmid = subMap["02"] ?: subMap["01"]
                    if (!possibleNmid.isNullOrBlank() && possibleNmid.length >= 8) {
                        nmid = possibleNmid
                        break
                    }
                }
            }
        }

        return QrisParsedData(
            rawPayload = trimmed,
            merchantName = merchantName,
            merchantCity = merchantCity,
            nmid = nmid,
            isDynamic = isDynamic,
            originalAmount = amount,
            currencyCode = currency,
            countryCode = country,
            isValidQris = true,
            isDanaMerchant = isDanaMerchant(trimmed)
        )
    }

    /**
     * Konversi QRIS Statis menjadi QRIS Dinamis dengan menyuntikkan nominal tagihan
     * dan mempertahankan sub-tag asli (termasuk Terminal Label 62.07) sesuai standar EMVCo BI.
     */
    fun makeDynamicQris(
        staticPayload: String,
        amount: Long,
        invoiceNumber: String? = null
    ): String {
        val trimmed = staticPayload.trim()
        if (!trimmed.startsWith("000201")) {
            return trimmed
        }

        val tlvMap = parseTlv(trimmed).toMutableMap()

        // 1. Ubah Tag 01 (Point of Initiation Method) jadi "12" (Dynamic QR)
        tlvMap["01"] = "12"

        // 2. Suntikkan Tag 54 (Transaction Amount) jika nominal > 0
        if (amount > 0L) {
            tlvMap["54"] = amount.toString()
        }

        // 3. Pastikan Tag 53 (Currency IDR = 360) dan Tag 58 (Country = ID)
        if (!tlvMap.containsKey("53")) tlvMap["53"] = "360"
        if (!tlvMap.containsKey("58")) tlvMap["58"] = "ID"

        // 4. Gabungkan Tag 62 tanpa menghapus sub-tag bawaan merchant (mis. 07 = Terminal Label DANA/Bank)
        if (!invoiceNumber.isNullOrBlank()) {
            val cleanInv = invoiceNumber.take(25).filter { it.isLetterOrDigit() || it == '-' }
            if (cleanInv.isNotEmpty()) {
                val existing62 = tlvMap["62"]
                val subMap62 = if (!existing62.isNullOrBlank()) {
                    parseTlv(existing62).toMutableMap()
                } else {
                    linkedMapOf()
                }
                subMap62["01"] = cleanInv
                val rebuilt62 = StringBuilder()
                val sortedSubKeys = subMap62.keys.sortedWith { a, b ->
                    (a.toIntOrNull() ?: 999).compareTo(b.toIntOrNull() ?: 999)
                }
                for (subKey in sortedSubKeys) {
                    val subVal = subMap62[subKey] ?: continue
                    val subLen = subVal.toByteArray(Charsets.UTF_8).size
                        .toString().padStart(2, '0')
                    rebuilt62.append(subKey).append(subLen).append(subVal)
                }
                tlvMap["62"] = rebuilt62.toString()
            }
        }

        // Hapus Tag 63 yang lama untuk dihitung ulang
        tlvMap.remove("63")

        // 5. Susun ulang seluruh TLV
        val sb = StringBuilder()
        val sortedKeys = tlvMap.keys.sortedWith { a, b ->
            val numA = a.toIntOrNull() ?: 999
            val numB = b.toIntOrNull() ?: 999
            numA.compareTo(numB)
        }

        for (tag in sortedKeys) {
            val value = tlvMap[tag] ?: ""
            val byteLen = value.toByteArray(Charsets.UTF_8).size
            val lenStr = byteLen.toString().padStart(2, '0')
            sb.append(tag).append(lenStr).append(value)
        }

        // 6. Tambahkan prefix Tag 63 (CRC) dengan panjang "04"
        sb.append("6304")

        // 7. Hitung CRC-16 CCITT
        val crc = calculateCrc16(sb.toString())
        sb.append(crc)

        return sb.toString()
    }

    /**
     * Hitung CRC-16 CCITT (0xFFFF, Poly 0x1021) standar EMVCo ASPI / Bank Indonesia
     */
    fun calculateCrc16(str: String): String {
        var crc = 0xFFFF
        val polynomial = 0x1021
        val bytes = str.toByteArray(Charsets.UTF_8)

        for (b in bytes) {
            for (i in 0 until 8) {
                val bit = ((b.toInt() shr (7 - i)) and 1) == 1
                val c15 = ((crc shr 15) and 1) == 1
                crc = crc shl 1
                if (c15 xor bit) {
                    crc = crc xor polynomial
                }
            }
        }
        crc = crc and 0xFFFF
        return String.format(Locale.US, "%04X", crc)
    }

    // Cache in-memory (8 MB dalam satuan KB) agar bitmap QR tidak ter-evict instan dan membebani UI thread / GC
    private val qrBitmapCache = object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    /**
     * Render string QRIS menjadi Bitmap Android menggunakan ZXing
     * Dilengkapi dengan LRU memory caching dan Config.RGB_565 untuk performa ultra-smooth
     */
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE
    ): Bitmap {
        val cacheKey = "${content.hashCode()}_${sizePx}_${foregroundColor}_${backgroundColor}"
        synchronized(qrBitmapCache) {
            val cached = qrBitmapCache.get(cacheKey)
            if (cached != null && !cached.isRecycled) {
                return cached
            }
        }

        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.MARGIN, 1)
            put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
        }

        val writer = QRCodeWriter()
        val bitMatrix: BitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)

        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)

        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) foregroundColor else backgroundColor
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        synchronized(qrBitmapCache) {
            qrBitmapCache.put(cacheKey, bitmap)
        }
        return bitmap
    }

    /**
     * Decode payload QR Code dari objek Bitmap yang diunggah pengguna
     */
    private fun tryDecodeBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, java.lang.Boolean.TRUE)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
        }
        val reader = QRCodeReader()
        val source = RGBLuminanceSource(width, height, pixels)

        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        } catch (_: Exception) {
            try {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Decode payload QR Code dari objek Bitmap yang diunggah pengguna (termasuk poster/screenshot QRIS)
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        // 1. Coba decode langsung (atau downscale jika resolusi terlalu besar)
        val maxDim = maxOf(bitmap.width, bitmap.height)
        val working = if (maxDim > 1400) {
            val scale = 1400f / maxDim.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        tryDecodeBitmap(working)?.let { return it }

        // 2. Fallback: crop area tengah/bawah yang umum berisi kotak QR pada poster QRIS (DANA, Bank, dll.)
        val w = working.width
        val h = working.height
        val crops = listOf(
            RectCrop(0.10f, 0.18f, 0.90f, 0.85f),
            RectCrop(0.12f, 0.25f, 0.88f, 0.92f)
        )
        for (c in crops) {
            val left = (w * c.left).toInt().coerceIn(0, w - 1)
            val top = (h * c.top).toInt().coerceIn(0, h - 1)
            val cropW = ((w * c.right).toInt() - left).coerceAtLeast(1).coerceAtMost(w - left)
            val cropH = ((h * c.bottom).toInt() - top).coerceAtLeast(1).coerceAtMost(h - top)
            if (cropW >= 60 && cropH >= 60) {
                val cropped = Bitmap.createBitmap(working, left, top, cropW, cropH)
                tryDecodeBitmap(cropped)?.let { return it }
            }
        }
        return null
    }

    private data class RectCrop(val left: Float, val top: Float, val right: Float, val bottom: Float)
}
