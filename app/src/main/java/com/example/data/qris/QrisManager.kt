package com.example.data.qris

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.util.QrisEngine
import com.example.util.QrisParsedData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.FileOutputStream

data class QrisConfig(
    val rawPayload: String = QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD,
    val merchantName: String = "NETPLUS BILLING",
    val merchantCity: String = "INDONESIA",
    val nmid: String = "ID0000000000000",
    val isCustomUploaded: Boolean = false,
    val imagePath: String? = null
)

data class DynamicQrisResult(
    val dynamicPayload: String,
    val amount: Long,
    val invoiceNumber: String,
    val merchantName: String,
    val merchantCity: String,
    val qrBitmap: Bitmap
)

class QrisManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("billingku_qris_config", Context.MODE_PRIVATE)

    private val _configState = MutableStateFlow(loadConfig())
    val configState: StateFlow<QrisConfig> = _configState.asStateFlow()

    init {
        // Inisialisasi awal
        _configState.value = loadConfig()
    }

    fun loadConfig(): QrisConfig {
        val payload = prefs.getString(KEY_RAW_PAYLOAD, null) ?: QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
        val isCustom = prefs.getBoolean(KEY_IS_CUSTOM, false)
        val imagePath = prefs.getString(KEY_IMAGE_PATH, null)
        val parsed = QrisEngine.parseQrisInfo(payload)

        return QrisConfig(
            rawPayload = payload,
            merchantName = parsed.merchantName,
            merchantCity = parsed.merchantCity,
            nmid = parsed.nmid,
            isCustomUploaded = isCustom,
            imagePath = imagePath
        )
    }

    /**
     * Memproses gambar yang diupload pengguna:
     * 1. Decode gambar menjadi Bitmap
     * 2. Pindai payload QRIS string dari gambar
     * 3. Simpan salinan file gambar ke penyimpanan internal aplikasi
     * 4. Simpan payload QRIS ke SharedPreferences
     */
    fun processUploadedQrisImage(uri: Uri): Result<QrisParsedData> {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(Exception("Gagal membaca file gambar yang dipilih"))

            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            if (bitmap == null) {
                return Result.failure(Exception("Format gambar tidak dikenali atau rusak"))
            }

            // Pindai string QRIS dari bitmap
            val decodedString = QrisEngine.decodeQrFromBitmap(bitmap)?.trim()
            if (decodedString == null || !decodedString.startsWith("000201")) {
                return Result.failure(Exception("Tidak ditemukan barcode QRIS yang valid pada gambar tersebut. Pastikan foto QRIS Merchant (DANA Bisnis, GoPay, Bank, dll.) terlihat jelas dan tidak buram."))
            }

            // Simpan file gambar ke internal storage
            val localFile = File(context.filesDir, "qris_merchant_uploaded.png")
            FileOutputStream(localFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val parsed = QrisEngine.parseQrisInfo(decodedString)

            // Simpan konfigurasi
            prefs.edit()
                .putString(KEY_RAW_PAYLOAD, decodedString)
                .putBoolean(KEY_IS_CUSTOM, true)
                .putString(KEY_IMAGE_PATH, localFile.absolutePath)
                .apply()

            _configState.update {
                it.copy(
                    rawPayload = decodedString,
                    merchantName = parsed.merchantName,
                    merchantCity = parsed.merchantCity,
                    nmid = parsed.nmid,
                    isCustomUploaded = true,
                    imagePath = localFile.absolutePath
                )
            }

            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Simpan teks payload QRIS secara manual jika pengguna menempelkan string QRIS
     */
    fun saveManualPayload(rawPayload: String): Result<QrisParsedData> {
        val trimmed = rawPayload.trim()
        if (!trimmed.startsWith("000201")) {
            return Result.failure(Exception("String payload tidak valid. Format QRIS standar harus diawali dengan '000201...'"))
        }

        val parsed = QrisEngine.parseQrisInfo(trimmed)

        prefs.edit()
            .putString(KEY_RAW_PAYLOAD, trimmed)
            .putBoolean(KEY_IS_CUSTOM, true)
            .apply()

        _configState.update {
            it.copy(
                rawPayload = trimmed,
                merchantName = parsed.merchantName,
                merchantCity = parsed.merchantCity,
                nmid = parsed.nmid,
                isCustomUploaded = true
            )
        }
        return Result.success(parsed)
    }

    /**
     * Reset ke QRIS Bawaan (Default GoPay Merchant Template)
     */
    fun resetToDefault() {
        val oldFile = File(context.filesDir, "qris_merchant_uploaded.png")
        if (oldFile.exists()) oldFile.delete()

        prefs.edit()
            .putString(KEY_RAW_PAYLOAD, QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)
            .putBoolean(KEY_IS_CUSTOM, false)
            .remove(KEY_IMAGE_PATH)
            .apply()

        val parsed = QrisEngine.parseQrisInfo(QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)
        _configState.update {
            it.copy(
                rawPayload = QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD,
                merchantName = parsed.merchantName,
                merchantCity = parsed.merchantCity,
                nmid = parsed.nmid,
                isCustomUploaded = false,
                imagePath = null
            )
        }
    }

    /**
     * Sinkronkan konfigurasi QRIS dari Database Room ke QrisManager
     */
    fun syncWithSettings(settings: com.example.data.local.entity.AppSettingsEntity) {
        val payload = if (settings.qrisRawPayload.isNotBlank()) settings.qrisRawPayload.trim() else QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD
        val isCustom = settings.qrisIsCustom || (payload != QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)

        prefs.edit()
            .putString(KEY_RAW_PAYLOAD, payload)
            .putBoolean(KEY_IS_CUSTOM, isCustom)
            .putString(KEY_IMAGE_PATH, settings.qrisImagePath)
            .apply()

        val parsed = QrisEngine.parseQrisInfo(payload)
        _configState.update {
            it.copy(
                rawPayload = payload,
                merchantName = if (settings.qrisMerchantName.isNotBlank()) settings.qrisMerchantName else parsed.merchantName,
                merchantCity = if (settings.qrisMerchantCity.isNotBlank()) settings.qrisMerchantCity else parsed.merchantCity,
                nmid = if (settings.qrisNmid.isNotBlank()) settings.qrisNmid else parsed.nmid,
                isCustomUploaded = isCustom,
                imagePath = settings.qrisImagePath
            )
        }
    }

    /**
     * Generate Dynamic QRIS dengan nominal tagihan & invoice tertentu
     */
    fun generateDynamicQris(
        amount: Long,
        invoiceNumber: String
    ): DynamicQrisResult {
        val current = _configState.value
        val finalPayload = QrisEngine.makeDynamicQris(
            staticPayload = current.rawPayload,
            amount = amount,
            invoiceNumber = invoiceNumber
        )
        val bitmap = QrisEngine.generateQrBitmap(
            content = finalPayload,
            sizePx = 600
        )
        return DynamicQrisResult(
            dynamicPayload = finalPayload,
            amount = amount,
            invoiceNumber = invoiceNumber,
            merchantName = current.merchantName,
            merchantCity = current.merchantCity,
            qrBitmap = bitmap
        )
    }

    companion object {
        private const val KEY_RAW_PAYLOAD = "qris_raw_payload"
        private const val KEY_IS_CUSTOM = "qris_is_custom"
        private const val KEY_IMAGE_PATH = "qris_image_path"

        @Volatile
        private var instance: QrisManager? = null

        fun getInstance(context: Context): QrisManager {
            return instance ?: synchronized(this) {
                instance ?: QrisManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
