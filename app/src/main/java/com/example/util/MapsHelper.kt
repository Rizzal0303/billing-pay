package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object MapsHelper {

    private val URL_REGEX = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)
    private val COORDINATES_REGEX = Regex("""^-?\d{1,2}\.\d+,\s*-?\d{1,3}\.\d+$""")

    /**
     * Memeriksa apakah teks berisi URL Google Maps atau format koordinat GPS.
     */
    fun isMapsUrl(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val trimmed = text.trim()
        if (COORDINATES_REGEX.matches(trimmed)) return true
        if (trimmed.startsWith("geo:", ignoreCase = true)) return true
        if (trimmed.contains("maps.google", ignoreCase = true)) return true
        if (trimmed.contains("goo.gl/maps", ignoreCase = true)) return true
        if (trimmed.contains("maps.app.goo.gl", ignoreCase = true)) return true
        if (trimmed.contains("google.com/maps", ignoreCase = true)) return true
        return false
    }

    /**
     * Mengekstrak tautan URL Maps yang valid dari teks alamat.
     */
    fun extractMapsUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val trimmed = text.trim()

        // 1. Format koordinat numerik murni: "-7.12345, 110.12345"
        if (COORDINATES_REGEX.matches(trimmed)) {
            val cleanCoords = trimmed.replace(" ", "")
            return "https://www.google.com/maps/search/?api=1&query=$cleanCoords"
        }

        // 2. Format geo:
        if (trimmed.startsWith("geo:", ignoreCase = true)) {
            val query = trimmed.substringAfter("geo:")
            return "https://www.google.com/maps/search/?api=1&query=$query"
        }

        // 3. Tautan URL di dalam teks
        val match = URL_REGEX.find(trimmed)
        if (match != null) {
            val url = match.value
            if (isMapsUrl(url)) {
                return url
            }
        }

        // 4. Jika teks diawali http/https maps
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            if (isMapsUrl(trimmed)) return trimmed
        }

        return null
    }

    /**
     * Mengambil teks deskripsi alamat tanpa link maps jika ada.
     * Contoh: "Dusun Krajan RT 02 https://maps.app.goo.gl/xyz" -> "Dusun Krajan RT 02"
     * Jika hanya berupa link maps -> mengembalikan string kosong agar digantikan badge/tombol.
     */
    fun cleanAddressText(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val trimmed = text.trim()
        val mapsUrl = extractMapsUrl(trimmed) ?: return trimmed
        val withoutUrl = trimmed.replace(mapsUrl, "").trim()
        return withoutUrl.trim(',', '-', ' ')
    }

    /**
     * Membuka aplikasi Google Maps atau browser rute dengan penanganan error lengkap.
     */
    fun openMaps(context: Context, mapsUrlOrAddress: String?): Boolean {
        if (mapsUrlOrAddress.isNullOrBlank()) return false
        val extractedUrl = extractMapsUrl(mapsUrlOrAddress) ?: mapsUrlOrAddress.trim()

        val uri = if (extractedUrl.startsWith("http://") || extractedUrl.startsWith("https://")) {
            Uri.parse(extractedUrl)
        } else {
            Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(extractedUrl))
        }

        // 1. Coba aplikasi Google Maps resmi
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(mapsIntent)
            return true
        } catch (_: Exception) {
            // 2. Fallback: Buka dengan Browser atau aplikasi navigasi lain yang tersedia
            try {
                val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
                return true
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    "Tidak dapat membuka aplikasi Google Maps atau Browser.",
                    Toast.LENGTH_SHORT
                ).show()
                return false
            }
        }
    }
}
