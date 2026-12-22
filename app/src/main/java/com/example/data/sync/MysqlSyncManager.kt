package com.example.data.sync

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.PackagePlanEntity
import com.example.data.local.entity.SettlementBatchEntity
import com.example.data.local.entity.StaffEntity
import com.example.data.local.entity.SyncConflictEntity
import com.example.data.local.entity.SyncQueueEntity
import com.example.data.local.entity.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class MysqlSyncManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("mysql_sync_prefs", Context.MODE_PRIVATE)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncStatus = MutableStateFlow(getLastSyncStatus())
    val lastSyncStatusState: StateFlow<String> = _lastSyncStatus.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(getLastSyncTimestamp())
    val lastSyncTimeState: StateFlow<Long> = _lastSyncTime.asStateFlow()

    private val _lastSyncMode = MutableStateFlow(getLastSyncMode())
    val lastSyncModeState: StateFlow<String> = _lastSyncMode.asStateFlow()

    private val _transportMode = MutableStateFlow(SyncTransportMode.IDLE)
    val transportModeState: StateFlow<SyncTransportMode> = _transportMode.asStateFlow()

    fun setTransportMode(mode: SyncTransportMode) {
        if (_transportMode.value != mode) {
            _transportMode.value = mode
        }
    }

    private fun refreshBackgroundSchedule() {
        val hasConfig = getApiUrl().isNotBlank() && getApiKey().isNotBlank()
        SyncWorkScheduler.syncScheduleWithConfig(context, isAutoSyncEnabled(), hasConfig)
    }

    private val hybridProcessor = HybridSyncProcessor(db) { settingsObj, force ->
        applyServerSettings(settingsObj, force)
    }

    val pendingQueueCount: Flow<Int> = db.syncQueueDao().getPendingCount()
    val pendingQueueFlow: Flow<List<SyncQueueEntity>> = db.syncQueueDao().getAllPendingFlow()
    val syncConflictsFlow: Flow<List<SyncConflictEntity>> = db.syncConflictDao().getAllConflictsFlow()
    val syncConflictCount: Flow<Int> = db.syncConflictDao().getConflictCount()

    companion object {
        const val DEFAULT_EMBEDDED_API_KEY = ""
        const val DEFAULT_EMBEDDED_PUBLIC_URL = ""
        const val DEFAULT_EMBEDDED_LOCAL_URL = ""

        const val DEFAULT_API_KEY = ""
        const val DEFAULT_PUBLIC_URL = ""
        const val DEFAULT_LOCAL_URL = ""

        const val MODE_AUTO = "AUTO"
        const val MODE_LOCAL = "LOCAL"
        const val MODE_PUBLIC = "PUBLIC"
        const val MODE_FASTEST = "FASTEST"

        const val FULL_SYNC_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 jam sekali full reconciliation
        const val DELTA_SAFETY_OVERLAP_MS = 2_000L // 2 detik overlap mencegah miss di batas milidetik

        private const val KEY_DELTA_CURSOR = "mysql_delta_cursor"
        private const val KEY_LAST_FULL_SYNC_TIME = "mysql_last_full_sync_time"
        private const val KEY_LAST_SYNC_MODE = "mysql_last_sync_mode"

        private val ipv4Regex = Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""")

        fun humanizeNetworkError(e: Throwable, isOnline: Boolean = true): String {
            val raw = (e.message ?: e.localizedMessage ?: "").trim()
            val cause = e.cause
            val lower = raw.lowercase(Locale.ROOT)

            val isDnsOrUnreachable = e is UnknownHostException ||
                cause is UnknownHostException ||
                lower.contains("unable to resolve host") ||
                lower.contains("no address associated with hostname") ||
                lower.contains("nodename nor servname") ||
                lower.contains("network is unreachable") ||
                lower.contains("enetunreach") ||
                lower.contains("ehostunreach")

            if (isDnsOrUnreachable) {
                return if (!isOnline) {
                    "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda, lalu coba lagi."
                } else {
                    "Server sedang tidak dapat dijangkau. Periksa koneksi internet Anda atau coba beberapa saat lagi."
                }
            }

            val isTimeout = e is SocketTimeoutException ||
                cause is SocketTimeoutException ||
                lower.contains("timed out") ||
                lower.contains("timeout")

            if (isTimeout) {
                return "Koneksi terlalu lambat (waktu habis). Pastikan jaringan stabil lalu coba lagi."
            }

            val isConnectFailure = e is ConnectException ||
                cause is ConnectException ||
                e is NoRouteToHostException ||
                cause is NoRouteToHostException ||
                lower.contains("failed to connect") ||
                lower.contains("connection refused") ||
                lower.contains("econnrefused") ||
                lower.contains("connection reset") ||
                lower.contains("software caused connection abort") ||
                lower.contains("broken pipe") ||
                lower.contains("unexpected end of stream")

            if (isConnectFailure) {
                return if (!isOnline) {
                    "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda, lalu coba lagi."
                } else {
                    "Belum bisa terhubung ke server saat ini. Coba beberapa saat lagi."
                }
            }

            val isSsl = e is SSLException ||
                cause is SSLException ||
                lower.contains("ssl") ||
                lower.contains("handshake") ||
                lower.contains("certificate")

            if (isSsl) {
                return "Koneksi aman ke server terganggu. Periksa waktu perangkat atau jaringan Anda."
            }

            val looksTechnical = e is IOException ||
                lower.contains("http://") ||
                lower.contains("https://") ||
                lower.contains("java.") ||
                lower.contains("okhttp") ||
                lower.contains("resolve host") ||
                ipv4Regex.containsMatchIn(raw)

            if (looksTechnical || raw.isBlank()) {
                return if (!isOnline) {
                    "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda, lalu coba lagi."
                } else {
                    "Terjadi kendala jaringan saat menyambung ke server. Coba lagi nanti."
                }
            }

            return raw
        }
    }

    private fun hasActiveNetwork(): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    private fun hasInternetCapability(): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    data class ActiveEndpointInfo(
        val activeUrl: String = "",
        val activeType: String = MODE_AUTO,
        val latencyMs: Long = -1L,
        val statusDescription: String = "Siap"
    )

    data class ProbeResult(
        val url: String,
        val isSuccess: Boolean,
        val latencyMs: Long,
        val message: String
    )

    data class DualEndpointTestResult(
        val localResult: ProbeResult?,
        val publicResult: ProbeResult?,
        val fastestUrl: String,
        val fastestType: String,
        val summary: String
    )

    private var _cachedActiveUrl: String? = null
    private var _lastProbeTime: Long = 0L

    private val _activeEndpointInfo = MutableStateFlow(ActiveEndpointInfo())
    val activeEndpointInfoState: StateFlow<ActiveEndpointInfo> = _activeEndpointInfo.asStateFlow()

    // ------------------------------------------------------------------------
    // SETTINGS GETTERS & SETTERS (DUAL ENDPOINT + EMBEDDED PRESETS)
    // ------------------------------------------------------------------------
    fun normalizeUrl(rawUrl: String): String {
        var u = rawUrl.trim()
        if (u.isBlank()) return ""
        if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
            u = "http://$u"
        }
        return u.trimEnd('/')
    }

    fun buildUrl(action: String, customUrl: String? = null, customKey: String? = null): String {
        val baseUrl = normalizeUrl(customUrl ?: getApiUrl())
        if (baseUrl.isBlank()) return ""
        val key = (customKey ?: getApiKey()).trim()
        val separator = if (baseUrl.contains("?")) "&" else "?"
        val encodedAction = java.net.URLEncoder.encode(action, "UTF-8")
        val encodedKey = java.net.URLEncoder.encode(key, "UTF-8")
        return "$baseUrl${separator}action=$encodedAction&api_key=$encodedKey"
    }

    fun getPublicApiUrl(): String {
        val saved = prefs.getString("mysql_public_api_url", null)
        if (!saved.isNullOrBlank()) return saved
        val legacy = prefs.getString("mysql_api_url", null)
        if (!legacy.isNullOrBlank()) return legacy
        return ""
    }

    fun setPublicApiUrl(url: String) {
        val clean = normalizeUrl(url)
        val previous = getApiUrl()
        val editor = prefs.edit().putString("mysql_public_api_url", clean).putString("mysql_api_url", clean)
        if (previous != clean) {
            editor.remove(KEY_DELTA_CURSOR).remove(KEY_LAST_FULL_SYNC_TIME).remove(KEY_LAST_SYNC_MODE)
            _lastSyncMode.value = ""
        }
        editor.commit()
        refreshBackgroundSchedule()
    }

    // Deprecated compatibility methods for local URL
    fun getLocalApiUrl(): String = ""
    fun setLocalApiUrl(url: String) { /* No-op */ }
    fun getEndpointMode(): String = MODE_PUBLIC
    fun setEndpointMode(mode: String) { /* No-op */ }

    fun getApiUrl(): String {
        val saved = prefs.getString("mysql_api_url", null)
        if (!saved.isNullOrBlank()) return saved
        val pub = prefs.getString("mysql_public_api_url", null)
        if (!pub.isNullOrBlank()) return pub
        return ""
    }

    fun setApiUrl(url: String) {
        val clean = normalizeUrl(url)
        val previous = getApiUrl()
        val editor = prefs.edit().putString("mysql_api_url", clean).putString("mysql_public_api_url", clean)
        if (previous != clean) {
            editor.remove(KEY_DELTA_CURSOR).remove(KEY_LAST_FULL_SYNC_TIME).remove(KEY_LAST_SYNC_MODE)
            _lastSyncMode.value = ""
        }
        editor.commit()
        refreshBackgroundSchedule()
    }

    fun getApiKey(): String {
        val saved = prefs.getString("mysql_api_key", null)
        return saved?.takeIf { it.isNotBlank() } ?: ""
    }
    fun setApiKey(key: String) {
        prefs.edit().putString("mysql_api_key", key.trim()).commit()
        refreshBackgroundSchedule()
    }

    fun resetToEmbeddedDefaults() {
        prefs.edit()
            .remove("mysql_public_api_url")
            .remove("mysql_api_url")
            .remove("mysql_api_key")
            .remove("mysql_local_api_url")
            .remove("mysql_endpoint_mode")
            .remove(KEY_DELTA_CURSOR)
            .remove(KEY_LAST_FULL_SYNC_TIME)
            .remove(KEY_LAST_SYNC_MODE)
            .putString("mysql_last_sync_status", "Belum dikonfigurasi")
            .remove("mysql_last_sync_time")
            .commit()
        _cachedActiveUrl = null
        _lastSyncTime.value = 0L
        _lastSyncStatus.value = "Belum dikonfigurasi"
        _lastSyncMode.value = ""
        _activeEndpointInfo.value = ActiveEndpointInfo(
            activeUrl = "",
            activeType = MODE_PUBLIC,
            latencyMs = -1L,
            statusDescription = "REST API & Secret Key dikosongkan"
        )
        _transportMode.value = SyncTransportMode.IDLE
        SyncWorkScheduler.cancelAll(context)
    }

    fun isUsingEmbeddedDefaults(): Boolean = false

    fun isAutoSyncEnabled(): Boolean = prefs.getBoolean("mysql_auto_sync", true)
    fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("mysql_auto_sync", enabled).commit()
        refreshBackgroundSchedule()
    }

    fun getLastSyncTimestamp(): Long = prefs.getLong("mysql_last_sync_time", 0L)
    fun setLastSyncTimestamp(time: Long) {
        prefs.edit().putLong("mysql_last_sync_time", time).apply()
        _lastSyncTime.value = time
    }

    fun getLastSyncStatus(): String = prefs.getString("mysql_last_sync_status", "Belum pernah sinkronisasi") ?: "Belum pernah sinkronisasi"
    fun setLastSyncStatus(status: String) {
        prefs.edit().putString("mysql_last_sync_status", status).apply()
        _lastSyncStatus.value = status
    }

    fun getDeltaCursor(): Long = prefs.getLong(KEY_DELTA_CURSOR, 0L)
    fun setDeltaCursor(cursor: Long) {
        if (cursor > 0L) {
            prefs.edit().putLong(KEY_DELTA_CURSOR, cursor).apply()
        }
    }

    fun resetDeltaCursor() {
        prefs.edit()
            .remove(KEY_DELTA_CURSOR)
            .remove(KEY_LAST_FULL_SYNC_TIME)
            .remove(KEY_LAST_SYNC_MODE)
            .apply()
        _lastSyncMode.value = ""
    }

    fun getLastFullSyncTimestamp(): Long = prefs.getLong(KEY_LAST_FULL_SYNC_TIME, 0L)
    fun setLastFullSyncTimestamp(time: Long) {
        prefs.edit().putLong(KEY_LAST_FULL_SYNC_TIME, time).apply()
    }

    fun getLastSyncMode(): String = prefs.getString(KEY_LAST_SYNC_MODE, "") ?: ""
    fun setLastSyncMode(mode: String) {
        prefs.edit().putString(KEY_LAST_SYNC_MODE, mode).apply()
        _lastSyncMode.value = mode
    }

    suspend fun shouldUseFullSync(
        forceFullReconcile: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        if (forceFullReconcile) return@withContext true
        val cursor = getDeltaCursor()
        if (cursor <= 0L) return@withContext true
        val lastFull = getLastFullSyncTimestamp()
        if (lastFull <= 0L || (nowMs - lastFull) >= FULL_SYNC_INTERVAL_MS) return@withContext true

        val isDbEmpty = db.customerDao().getTotalCustomerCountSync() == 0 &&
            db.packagePlanDao().getPlanCountSync() == 0 &&
            db.transactionDao().getTransactionCountSync() == 0
        isDbEmpty
    }

    fun getLastSyncFormatted(): String {
        val ts = getLastSyncTimestamp()
        if (ts == 0L) return "Belum pernah sinkronisasi"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
        return sdf.format(Date(ts))
    }

    // ------------------------------------------------------------------------
    // SPEED PROBE & RESOLUTION ENGINE
    // ------------------------------------------------------------------------
    suspend fun probeEndpoint(url: String, key: String = getApiKey(), timeoutMs: Long = 3000): ProbeResult = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeUrl(url)
        if (cleanUrl.isBlank()) {
            return@withContext ProbeResult(url = "", isSuccess = false, latencyMs = -1L, message = "URL kosong")
        }
        val start = System.currentTimeMillis()
        val fastClient = httpClient.newBuilder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
        try {
            var pingUrl = buildUrl("test_connection", cleanUrl, key)
            var request = Request.Builder()
                .url(pingUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            var resp = fastClient.newCall(request).execute()
            if (!resp.isSuccessful && resp.code == 400) {
                resp.close()
                pingUrl = buildUrl("ping", cleanUrl, key)
                request = Request.Builder()
                    .url(pingUrl)
                    .addHeader("X-API-Key", key)
                    .addHeader("Authorization", "Bearer $key")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                resp = fastClient.newCall(request).execute()
            }

            resp.use { r ->
                val duration = System.currentTimeMillis() - start
                val body = r.body?.string() ?: ""
                val json = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                val status = json.optString("status", "")
                val isOk = r.isSuccessful && (status == "success" || status.isNotBlank())
                ProbeResult(
                    url = cleanUrl,
                    isSuccess = isOk,
                    latencyMs = duration,
                    message = if (isOk) "✓ Terhubung (${duration}ms)" else "HTTP ${r.code}: ${r.message}"
                )
            }
        } catch (e: Exception) {
            val duration = System.currentTimeMillis() - start
            ProbeResult(
                url = cleanUrl,
                isSuccess = false,
                latencyMs = duration,
                message = "Gagal (${duration}ms): ${humanizeNetworkError(e, hasInternetCapability())}"
            )
        }
    }

    suspend fun testDualEndpoints(
        localUrlInput: String? = null,
        publicUrlInput: String? = null,
        keyInput: String? = null
    ): DualEndpointTestResult = withContext(Dispatchers.IO) {
        val local = normalizeUrl(localUrlInput ?: getLocalApiUrl())
        val public = normalizeUrl(publicUrlInput ?: getPublicApiUrl())
        val key = (keyInput ?: getApiKey()).trim()
        val mode = getEndpointMode()

        val localJob = if (local.isNotBlank()) async { probeEndpoint(local, key, timeoutMs = 2500) } else null
        val publicJob = if (public.isNotBlank()) async { probeEndpoint(public, key, timeoutMs = 4500) } else null

        val localRes = localJob?.await()
        val publicRes = publicJob?.await()

        val fastestType: String
        val fastestUrl: String
        val summary: String

        when (mode) {
            MODE_LOCAL -> {
                if (localRes != null && localRes.isSuccess) {
                    fastestType = MODE_LOCAL
                    fastestUrl = local
                    summary = "🏠 Jaringan Lokal aktif: ${localRes.latencyMs}ms (Mode Khusus LAN)"
                    _cachedActiveUrl = local
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(local, MODE_LOCAL, localRes.latencyMs, summary)
                } else {
                    fastestType = "NONE"
                    fastestUrl = local
                    summary = "⚠️ Jaringan Lokal gagal terhubung (${localRes?.message ?: "Offline"})"
                    _activeEndpointInfo.value = ActiveEndpointInfo(fastestUrl, "NONE", -1L, summary)
                }
            }
            MODE_PUBLIC -> {
                if (publicRes != null && publicRes.isSuccess) {
                    fastestType = MODE_PUBLIC
                    fastestUrl = public
                    summary = "🌐 Cloud Publik aktif: ${publicRes.latencyMs}ms (Mode Khusus Cloud)"
                    _cachedActiveUrl = public
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(public, MODE_PUBLIC, publicRes.latencyMs, summary)
                } else {
                    fastestType = "NONE"
                    fastestUrl = public
                    summary = "⚠️ Cloud Publik gagal terhubung (${publicRes?.message ?: "Offline"})"
                    _activeEndpointInfo.value = ActiveEndpointInfo(fastestUrl, "NONE", -1L, summary)
                }
            }
            MODE_FASTEST -> {
                if (localRes != null && localRes.isSuccess && (publicRes == null || !publicRes.isSuccess || localRes.latencyMs <= publicRes.latencyMs)) {
                    fastestType = MODE_LOCAL
                    fastestUrl = local
                    summary = "⚡ Jaringan Lokal aktif: ${localRes.latencyMs}ms (Tercepat)"
                    _cachedActiveUrl = local
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(local, MODE_LOCAL, localRes.latencyMs, summary)
                } else if (publicRes != null && publicRes.isSuccess) {
                    fastestType = MODE_PUBLIC
                    fastestUrl = public
                    summary = "🌐 Server Publik aktif: ${publicRes.latencyMs}ms (Tercepat)"
                    _cachedActiveUrl = public
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(public, MODE_PUBLIC, publicRes.latencyMs, summary)
                } else {
                    fastestType = "NONE"
                    fastestUrl = getApiUrl()
                    summary = "⚠️ Kedua jalur gagal terhubung"
                    _activeEndpointInfo.value = ActiveEndpointInfo(fastestUrl, "NONE", -1L, summary)
                }
            }
            else -> {
                // Default: MODE_AUTO (Prioritas Jaringan Lokal -> Failover Cloud Publik)
                if (localRes != null && localRes.isSuccess) {
                    fastestType = MODE_LOCAL
                    fastestUrl = local
                    summary = "🏠 Jaringan Lokal aktif: ${localRes.latencyMs}ms (Prioritas Utama LAN)"
                    _cachedActiveUrl = local
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(local, MODE_LOCAL, localRes.latencyMs, summary)
                } else if (publicRes != null && publicRes.isSuccess) {
                    fastestType = MODE_PUBLIC
                    fastestUrl = public
                    summary = "🌐 Lokal offline, failover otomatis ke Cloud Publik: ${publicRes.latencyMs}ms"
                    _cachedActiveUrl = public
                    _lastProbeTime = System.currentTimeMillis()
                    _activeEndpointInfo.value = ActiveEndpointInfo(public, MODE_PUBLIC, publicRes.latencyMs, summary)
                } else {
                    fastestType = "NONE"
                    fastestUrl = getApiUrl()
                    summary = "⚠️ Kedua jalur (Lokal & Cloud) tidak dapat dihubungi"
                    _activeEndpointInfo.value = ActiveEndpointInfo(fastestUrl, "NONE", -1L, summary)
                }
            }
        }

        DualEndpointTestResult(
            localResult = localRes,
            publicResult = publicRes,
            fastestUrl = fastestUrl,
            fastestType = fastestType,
            summary = summary
        )
    }

    suspend fun resolveActiveUrl(): String = withContext(Dispatchers.IO) {
        val url = getApiUrl()
        _cachedActiveUrl = url
        url
    }

    // Single helper to execute POST against a specific URL
    private fun doSingleSyncPost(
        targetUrl: String,
        action: String,
        payload: JSONObject,
        key: String,
        successMessage: String,
        entityType: String = "",
        entityId: Long = 0L
    ): Result<Boolean> {
        return try {
            val endpointUrl = buildUrl(action, customUrl = targetUrl, customKey = key)
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = payload.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(endpointUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .post(requestBody)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                val json = try { JSONObject(bodyStr) } catch (_: Exception) { JSONObject() }

                // Check edit_conflict BEFORE generic HTTP 409 duplicate-payment branch
                if (json.optString("status") == "edit_conflict") {
                    val serverObj = json.optJSONObject("server_record")
                        ?: json.optJSONObject("server_data")
                        ?: JSONObject()
                    val serverUpdatedAt = json.optLong("server_updated_at", 0L)
                        .takeIf { it > 0L }
                        ?: serverObj.optLong("syncUpdatedAt", 0L).takeIf { it > 0L }
                        ?: serverObj.optLong("updatedAt", 0L)
                    val msg = json.optString("message", "Data ini telah diubah di perangkat lain.")
                    setLastSyncStatus("Konflik edit terdeteksi: $msg")
                    return Result.failure(
                        EditConflictException(
                            entityType = entityType,
                            entityId = entityId,
                            serverJson = serverObj.toString(),
                            serverUpdatedAt = serverUpdatedAt,
                            message = msg
                        )
                    )
                }

                if (resp.code == 409 || json.optString("status") == "duplicate_rejected") {
                    val existingInv = json.optString("existing_invoice", "")
                    val msg = json.optString("message", "Tagihan pelanggan ini sudah dibayar sebelumnya oleh kasir lain (No. Faktur: $existingInv).")
                    setLastSyncStatus("Pencegahan: Invoice ganda ditolak ($existingInv)")
                    return Result.failure(com.example.util.DuplicatePaymentException(existingInv, msg))
                }

                if (!resp.isSuccessful) {
                    val errMsg = "HTTP ${resp.code}: ${bodyStr.ifBlank { resp.message }}"
                    setLastSyncStatus("Sinkronisasi gagal: $errMsg")
                    return Result.failure(Exception(errMsg))
                }

                if (json.optString("status") == "success") {
                    val now = System.currentTimeMillis()
                    setLastSyncTimestamp(now)
                    setLastSyncStatus(successMessage)
                    Result.success(true)
                } else {
                    val msg = json.optString("message", "Gagal memperbarui ke MySQL: $bodyStr")
                    setLastSyncStatus("Sinkronisasi gagal: $msg")
                    Result.failure(Exception(msg))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    // Centralized Helper to execute sync POST directly
    fun executeSyncPost(
        action: String,
        payload: JSONObject,
        successMessage: String,
        entityType: String = "",
        entityId: Long = 0L
    ): Result<Boolean> {
        val primaryUrl = getApiUrl()
        val key = getApiKey()
        if (primaryUrl.isBlank()) return Result.failure(Exception("URL API belum dikonfigurasi"))
        return doSingleSyncPost(primaryUrl, action, payload, key, successMessage, entityType, entityId)
    }

    // ------------------------------------------------------------------------
    // ACTION 1: TEST CONNECTION (PING)
    // ------------------------------------------------------------------------
    suspend fun testConnection(targetUrl: String? = null, targetKey: String? = null): Result<String> = withContext(Dispatchers.IO) {
        val url = normalizeUrl(targetUrl ?: getApiUrl())
        val key = (targetKey ?: getApiKey()).trim()

        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL API / Server MySQL belum diisi"))
        }

        val start = System.currentTimeMillis()
        try {
            var pingUrl = buildUrl("test_connection", url, key)
            var request = Request.Builder()
                .url(pingUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            var response = httpClient.newCall(request).execute()
            if (!response.isSuccessful && response.code == 400) {
                response.close()
                pingUrl = buildUrl("ping", url, key)
                request = Request.Builder()
                    .url(pingUrl)
                    .addHeader("X-API-Key", key)
                    .addHeader("Authorization", "Bearer $key")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                response = httpClient.newCall(request).execute()
            }

            val elapsedMs = System.currentTimeMillis() - start
            response.use { resp ->
                val code = resp.code
                val body = resp.body?.string() ?: ""

                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("HTTP $code: ${resp.message.ifBlank { "Gagal terhubung ke server" }} (${elapsedMs}ms)")
                    )
                }

                val json = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
                val status = json.optString("status", "")
                val message = json.optString("message", "Berhasil")
                val dbName = json.optString("database", "MySQL")
                val keyValid = json.optBoolean("api_key_valid", true)

                if (status == "success") {
                    if (!keyValid) {
                        Result.failure(Exception("Terkoneksi ke server (${elapsedMs}ms), tetapi API Secret Key tidak cocok dengan server!"))
                    } else {
                        Result.success("✓ $message (${elapsedMs}ms - Database: $dbName)")
                    }
                } else {
                    Result.failure(Exception(json.optString("message", "Respon server gagal: $body (${elapsedMs}ms)")))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    // ------------------------------------------------------------------------
    // ACTION 2: UPLOAD SEMUA DATA LOKAL KE MYSQL (SYNC ALL)
    // ------------------------------------------------------------------------
    suspend fun uploadAllToMysql(): Result<String> = withContext(Dispatchers.IO) {
        val url = resolveActiveUrl().ifBlank { getApiUrl().trim() }
        val key = getApiKey().trim()

        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL API belum diatur di menu Pengaturan"))
        }

        try {
            // Ambil semua data lokal Room
            val customers = db.customerDao().getAllCustomersSync()
            val packages = db.packagePlanDao().getAllPlansSync()
            val transactions = db.transactionDao().getAllTransactionsSync()
            val settlements = db.settlementDao().getAllSettlementBatchesSync()
            val staff = db.staffDao().getAllStaffSync()
            val expenseCategories = db.expenseCategoryDao().getAllCategoriesSync()
            val expenses = db.expenseDao().getAllExpensesSync()

            // Susun JSON Payload
            val rootJson = JSONObject()
            rootJson.put("action", "sync_all")
            rootJson.put("api_key", key)

            val dataJson = JSONObject()

            // 1. Customers
            val customersArray = JSONArray()
            for (c in customers) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("customerCode", c.customerCode)
                obj.put("name", c.name)
                obj.put("phone", c.phone)
                obj.put("address", c.address)
                obj.put("odpLocation", c.odpLocation)
                obj.put("packageId", c.packageId)
                obj.put("packageName", c.packageName)
                obj.put("monthlyFee", c.monthlyFee)
                obj.put("dueDay", c.dueDay)
                obj.put("ipOrPppoe", c.ipOrPppoe)
                obj.put("status", c.status)
                obj.put("createdAt", c.createdAt)
                customersArray.put(obj)
            }
            dataJson.put("customers", customersArray)

            // 2. Packages
            val packagesArray = JSONArray()
            for (p in packages) {
                val obj = JSONObject()
                obj.put("id", p.id)
                obj.put("name", p.name)
                obj.put("speedMbps", p.speedMbps)
                obj.put("price", p.price)
                obj.put("description", p.description)
                obj.put("isActive", p.isActive)
                packagesArray.put(obj)
            }
            dataJson.put("packages", packagesArray)

            // 3. Transactions
            val transactionsArray = JSONArray()
            for (t in transactions) {
                val obj = JSONObject()
                obj.put("id", t.id)
                obj.put("invoiceNumber", t.invoiceNumber)
                obj.put("customerId", t.customerId)
                obj.put("customerName", t.customerName)
                obj.put("customerCode", t.customerCode)
                obj.put("packageName", t.packageName)
                obj.put("monthlyFee", t.monthlyFee)
                obj.put("adminFee", t.adminFee)
                obj.put("discount", t.discount)
                obj.put("totalAmount", t.totalAmount)
                obj.put("periodMonth", t.periodMonth)
                obj.put("paymentMethod", t.paymentMethod)
                obj.put("cashierName", t.cashierName)
                obj.put("cashierRole", t.cashierRole)
                obj.put("notes", t.notes)
                obj.put("paidAt", t.paidAt)
                obj.put("isPrinted", t.isPrinted)
                obj.put("isDeposited", t.isDeposited)
                if (t.settlementBatchId != null) obj.put("settlementBatchId", t.settlementBatchId)
                if (t.settlementBatchNumber != null) obj.put("settlementBatchNumber", t.settlementBatchNumber)
                if (t.depositedAt != null) obj.put("depositedAt", t.depositedAt)
                transactionsArray.put(obj)
            }
            dataJson.put("transactions", transactionsArray)

            // 4. Settlements
            val settlementsArray = JSONArray()
            for (sb in settlements) {
                val obj = JSONObject()
                obj.put("id", sb.id)
                obj.put("batchNumber", sb.batchNumber)
                obj.put("periodMonth", sb.periodMonth)
                obj.put("cashierName", sb.cashierName)
                obj.put("recipientName", sb.recipientName)
                obj.put("totalAmount", sb.totalAmount)
                obj.put("totalCashAmount", sb.totalCashAmount)
                obj.put("totalNonCashAmount", sb.totalNonCashAmount)
                obj.put("customerCount", sb.customerCount)
                obj.put("notes", sb.notes)
                obj.put("createdAt", sb.createdAt)
                settlementsArray.put(obj)
            }
            dataJson.put("settlements", settlementsArray)
            dataJson.put("settlement_batches", settlementsArray)

            // 5. Staff
            val staffArray = JSONArray()
            for (s in staff) {
                val obj = JSONObject()
                obj.put("id", s.id)
                obj.put("username", s.username)
                obj.put("name", s.name)
                obj.put("role", s.role)
                obj.put("phone", s.phone)
                obj.put("pin", s.pin)
                obj.put("isActive", s.isActive)
                staffArray.put(obj)
            }
            dataJson.put("staff", staffArray)

            // 5b. Expense Categories
            val expenseCategoriesArray = JSONArray()
            for (ec in expenseCategories) {
                val obj = JSONObject()
                obj.put("id", ec.id)
                obj.put("name", ec.name)
                obj.put("iconKey", ec.iconKey)
                obj.put("colorHex", ec.colorHex)
                obj.put("isDefault", ec.isDefault)
                expenseCategoriesArray.put(obj)
            }
            dataJson.put("expense_categories", expenseCategoriesArray)

            // 5c. Expenses
            val expensesArray = JSONArray()
            for (ex in expenses) {
                val obj = JSONObject()
                obj.put("id", ex.id)
                obj.put("title", ex.title)
                obj.put("categoryId", ex.categoryId)
                obj.put("categoryName", ex.categoryName)
                obj.put("categoryColorHex", ex.categoryColorHex)
                obj.put("amount", ex.amount)
                obj.put("paymentMethod", ex.paymentMethod)
                obj.put("expenseDate", ex.expenseDate)
                obj.put("notes", ex.notes)
                obj.put("recordedBy", ex.recordedBy)
                obj.put("createdAt", ex.createdAt)
                expensesArray.put(obj)
            }
            dataJson.put("expenses", expensesArray)

            // 6. Settings (Format Struk & QRIS GoPay Merchant)
            val settings = db.appSettingsDao().getSettingsSync()
            if (settings != null) {
                val stObj = JSONObject().apply {
                    put("id", settings.id)
                    put("businessName", settings.businessName)
                    put("businessAddress", settings.businessAddress)
                    put("businessPhone", settings.businessPhone)
                    put("footerMessage", settings.footerMessage)
                    put("receiptTemplate", settings.receiptTemplate)
                    put("feedLines", settings.feedLines)
                    put("isAutoCutEnabled", settings.isAutoCutEnabled)
                    put("printerMacAddress", settings.printerMacAddress ?: JSONObject.NULL)
                    put("printerName", settings.printerName ?: JSONObject.NULL)
                    put("qrisRawPayload", settings.qrisRawPayload)
                    put("qrisMerchantName", settings.qrisMerchantName)
                    put("qrisMerchantCity", settings.qrisMerchantCity)
                    put("qrisNmid", settings.qrisNmid)
                    put("qrisIsCustom", settings.qrisIsCustom)
                    put("qrisImagePath", settings.qrisImagePath ?: JSONObject.NULL)
                    put("updatedAt", settings.updatedAt)
                }
                dataJson.put("settings", stObj)
            }

            rootJson.put("data", dataJson)

            val syncUrl = buildUrl("sync_all")
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = rootJson.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(syncUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .post(requestBody)
                .build()

            val (code, isSuccessful, responseText) = httpClient.newCall(request).execute().use { response ->
                Triple(response.code, response.isSuccessful, response.body?.string() ?: "")
            }

            if (!isSuccessful) {
                return@withContext Result.failure(Exception("HTTP $code: Gagal upload ($responseText)"))
            }

            val resJson = JSONObject(responseText)
            if (resJson.optString("status") == "success") {
                val now = System.currentTimeMillis()
                val summary = "Sukses upload: ${customers.size} Pelanggan, ${packages.size} Paket, ${transactions.size} Transaksi, ${settlements.size} Setoran"
                setLastSyncTimestamp(now)
                setLastSyncStatus(summary)
                Result.success(summary)
            } else {
                val errMsg = resJson.optString("message", "Gagal upload data ke MySQL: $responseText")
                Result.failure(Exception(errMsg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    // ------------------------------------------------------------------------
    // ACTION 3: DOWNLOAD SEMUA DATA DARI MYSQL KE APLIKASI ANDROID (RESTORE)
    // ------------------------------------------------------------------------
    suspend fun downloadAllFromMysql(): Result<String> = withContext(Dispatchers.IO) {
        val url = resolveActiveUrl().ifBlank { getApiUrl().trim() }
        val key = getApiKey().trim()

        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL API belum diatur di menu Pengaturan"))
        }

        try {
            var downloadUrl = buildUrl("get_all_data", customUrl = url, customKey = key)
            var request = Request.Builder()
                .url(downloadUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            var (code, isSuccessful, body) = httpClient.newCall(request).execute().use { resp ->
                Triple(resp.code, resp.isSuccessful, resp.body?.string() ?: "")
            }
            if (!isSuccessful && code == 400) {
                downloadUrl = buildUrl("download_all", customUrl = url, customKey = key)
                request = Request.Builder()
                    .url(downloadUrl)
                    .addHeader("X-API-Key", key)
                    .addHeader("Authorization", "Bearer $key")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                val retryRes = httpClient.newCall(request).execute().use { resp ->
                    Triple(resp.code, resp.isSuccessful, resp.body?.string() ?: "")
                }
                code = retryRes.first
                isSuccessful = retryRes.second
                body = retryRes.third
            }

            if (!isSuccessful) {
                return@withContext Result.failure(Exception("HTTP $code: Gagal download data ($body)"))
            }

            val json = JSONObject(body)
            if (json.optString("status") != "success") {
                return@withContext Result.failure(Exception(json.optString("message", "Gagal mengunduh data")))
            }

            val outcome = hybridProcessor.applyFullReconcile(
                json = json,
                forceSettings = true,
                clearOnEmptyServer = true
            )

            val now = System.currentTimeMillis()
            if (outcome.serverTime > 0L) {
                setDeltaCursor(outcome.serverTime)
            }
            setLastFullSyncTimestamp(now)
            setLastSyncMode(HybridSyncProcessor.SYNC_MODE_FULL)
            setLastSyncTimestamp(now)
            setLastSyncStatus(outcome.summary)

            Result.success(outcome.summary)
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    // ------------------------------------------------------------------------
    // ACTION 4: PUSH TRANSAKSI TUNGGAL KE MYSQL (INSTANT SYNC)
    // ------------------------------------------------------------------------
    suspend fun pushTransaction(t: TransactionEntity): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_transaction")
            put("api_key", getApiKey())
            put("transaction", JSONObject().apply {
                put("id", t.id)
                put("invoiceNumber", t.invoiceNumber)
                put("customerId", t.customerId)
                put("customerName", t.customerName)
                put("customerCode", t.customerCode)
                put("packageName", t.packageName)
                put("monthlyFee", t.monthlyFee)
                put("adminFee", t.adminFee)
                put("discount", t.discount)
                put("totalAmount", t.totalAmount)
                put("periodMonth", t.periodMonth)
                put("paymentMethod", t.paymentMethod)
                put("cashierName", t.cashierName)
                put("cashierRole", t.cashierRole)
                put("notes", t.notes)
                put("paidAt", t.paidAt)
                put("isPrinted", t.isPrinted)
                put("isDeposited", t.isDeposited)
                if (t.settlementBatchId != null) put("settlementBatchId", t.settlementBatchId)
                if (t.settlementBatchNumber != null) put("settlementBatchNumber", t.settlementBatchNumber)
                if (t.depositedAt != null) put("depositedAt", t.depositedAt)
            })
        }
        executeSyncPost("push_transaction", rootJson, "✓ Transaksi ${t.invoiceNumber} langsung tersimpan ke MySQL")
    }

    suspend fun deleteTransaction(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_transaction")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_transaction", rootJson, "✓ Transaksi (ID $id) dihapus dari MySQL")
    }

    suspend fun checkPaymentStatusOnServer(customerId: Long, periodMonth: String): ServerPaymentCheckResult? = withContext(Dispatchers.IO) {
        val url = getApiUrl().trim()
        val key = getApiKey().trim()
        if (url.isBlank()) return@withContext null

        try {
            val endpointUrl = buildUrl("check_payment_status") + "&customerId=$customerId&periodMonth=" + java.net.URLEncoder.encode(periodMonth, "UTF-8")
            val request = Request.Builder()
                .url(endpointUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                if (!resp.isSuccessful) return@withContext null
                val json = try { JSONObject(bodyStr) } catch (_: Exception) { JSONObject() }
                val isPaid = json.optBoolean("is_paid", false)
                val invoiceNumber = json.optString("existing_invoice", "")
                val trxObj = json.optJSONObject("existing_transaction")
                val entity = if (trxObj != null) {
                    TransactionEntity(
                        id = trxObj.optLong("id"),
                        invoiceNumber = trxObj.optString("invoiceNumber"),
                        customerId = trxObj.optLong("customerId"),
                        customerName = trxObj.optString("customerName"),
                        customerCode = trxObj.optString("customerCode"),
                        packageName = trxObj.optString("packageName"),
                        monthlyFee = trxObj.optLong("monthlyFee"),
                        adminFee = trxObj.optLong("adminFee", 0L),
                        discount = trxObj.optLong("discount", 0L),
                        totalAmount = trxObj.optLong("totalAmount"),
                        periodMonth = trxObj.optString("periodMonth"),
                        paymentMethod = trxObj.optString("paymentMethod", "TUNAI"),
                        cashierName = trxObj.optString("cashierName", "Kasir Utama"),
                        cashierRole = trxObj.optString("cashierRole", "KASIR"),
                        notes = trxObj.optString("notes", ""),
                        paidAt = trxObj.optLong("paidAt", System.currentTimeMillis()),
                        isPrinted = trxObj.optBoolean("isPrinted", false),
                        isDeposited = trxObj.optBoolean("isDeposited", false)
                    )
                } else null

                ServerPaymentCheckResult(
                    isPaid = isPaid,
                    invoiceNumber = if (invoiceNumber.isNotBlank()) invoiceNumber else entity?.invoiceNumber,
                    cashierName = entity?.cashierName,
                    existingTransaction = entity,
                    message = json.optString("message", "")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun pushCustomer(
        c: com.example.data.local.entity.CustomerEntity,
        expectedUpdatedAt: Long = 0L,
        forceOverwrite: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_customer")
            put("api_key", getApiKey())
            put("expectedUpdatedAt", expectedUpdatedAt)
            put("forceOverwrite", forceOverwrite)
            put("customer", JSONObject().apply {
                put("id", c.id)
                put("customerCode", c.customerCode)
                put("name", c.name)
                put("phone", c.phone)
                put("address", c.address)
                put("odpLocation", c.odpLocation)
                put("packageId", c.packageId)
                put("packageName", c.packageName)
                put("monthlyFee", c.monthlyFee)
                put("dueDay", c.dueDay)
                put("ipOrPppoe", c.ipOrPppoe)
                put("status", c.status)
                put("createdAt", c.createdAt)
                put("updatedAt", c.updatedAt)
            })
        }
        executeSyncPost(
            action = "push_customer",
            payload = rootJson,
            successMessage = "✓ Pelanggan '${c.name}' langsung tersimpan ke MySQL",
            entityType = "CUSTOMER",
            entityId = c.id
        )
    }

    suspend fun deleteCustomer(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_customer")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_customer", rootJson, "✓ Pelanggan (ID $id) dihapus dari MySQL")
    }

    suspend fun pushPackagePlan(
        p: com.example.data.local.entity.PackagePlanEntity,
        expectedUpdatedAt: Long = 0L,
        forceOverwrite: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_package")
            put("api_key", getApiKey())
            put("expectedUpdatedAt", expectedUpdatedAt)
            put("forceOverwrite", forceOverwrite)
            put("package", JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("speedMbps", p.speedMbps)
                put("price", p.price)
                put("description", p.description)
                put("isActive", p.isActive)
                put("updatedAt", p.updatedAt)
            })
        }
        executeSyncPost(
            action = "push_package",
            payload = rootJson,
            successMessage = "✓ Paket '${p.name}' langsung tersimpan ke MySQL",
            entityType = "PACKAGE",
            entityId = p.id
        )
    }

    suspend fun deletePackagePlan(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_package")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_package", rootJson, "✓ Paket (ID $id) dihapus dari MySQL")
    }

    suspend fun pushStaff(
        s: com.example.data.local.entity.StaffEntity,
        expectedUpdatedAt: Long = 0L,
        forceOverwrite: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_staff")
            put("api_key", getApiKey())
            put("expectedUpdatedAt", expectedUpdatedAt)
            put("forceOverwrite", forceOverwrite)
            put("staff", JSONObject().apply {
                put("id", s.id)
                put("username", s.username)
                put("name", s.name)
                put("role", s.role)
                put("phone", s.phone)
                put("pin", s.pin)
                put("isActive", s.isActive)
                put("updatedAt", s.updatedAt)
            })
        }
        executeSyncPost(
            action = "push_staff",
            payload = rootJson,
            successMessage = "✓ Staf '${s.name}' langsung tersimpan ke MySQL",
            entityType = "STAFF",
            entityId = s.id
        )
    }

    suspend fun deleteStaff(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_staff")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_staff", rootJson, "✓ Staf (ID $id) dihapus dari MySQL")
    }

    suspend fun pushSettlementBatch(sb: SettlementBatchEntity): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_settlement")
            put("api_key", getApiKey())
            put("settlement_batch", JSONObject().apply {
                put("id", sb.id)
                put("batchNumber", sb.batchNumber)
                put("periodMonth", sb.periodMonth)
                put("cashierName", sb.cashierName)
                put("recipientName", sb.recipientName)
                put("totalAmount", sb.totalAmount)
                put("totalCashAmount", sb.totalCashAmount)
                put("totalNonCashAmount", sb.totalNonCashAmount)
                put("customerCount", sb.customerCount)
                put("notes", sb.notes)
                put("createdAt", sb.createdAt)
            })
        }
        executeSyncPost("push_settlement", rootJson, "✓ Setoran ${sb.batchNumber} langsung tersimpan ke MySQL")
    }

    suspend fun deleteSettlementBatch(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_settlement")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_settlement", rootJson, "✓ Setoran (ID $id) dihapus dari MySQL")
    }

    suspend fun pushExpenseCategory(
        ec: com.example.data.local.entity.ExpenseCategoryEntity,
        expectedUpdatedAt: Long = 0L,
        forceOverwrite: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_expense_category")
            put("api_key", getApiKey())
            put("expectedUpdatedAt", expectedUpdatedAt)
            put("forceOverwrite", forceOverwrite)
            put("expense_category", JSONObject().apply {
                put("id", ec.id)
                put("name", ec.name)
                put("iconKey", ec.iconKey)
                put("colorHex", ec.colorHex)
                put("isDefault", ec.isDefault)
                put("updatedAt", ec.updatedAt)
            })
        }
        executeSyncPost(
            action = "push_expense_category",
            payload = rootJson,
            successMessage = "✓ Kategori ${ec.name} tersimpan ke MySQL",
            entityType = "EXPENSE_CATEGORY",
            entityId = ec.id
        )
    }

    suspend fun deleteExpenseCategory(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_expense_category")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_expense_category", rootJson, "✓ Kategori (ID $id) dihapus dari MySQL")
    }

    suspend fun pushExpense(
        ex: com.example.data.local.entity.ExpenseEntity,
        expectedUpdatedAt: Long = 0L,
        forceOverwrite: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_expense")
            put("api_key", getApiKey())
            put("expectedUpdatedAt", expectedUpdatedAt)
            put("forceOverwrite", forceOverwrite)
            put("expense", JSONObject().apply {
                put("id", ex.id)
                put("title", ex.title)
                put("categoryId", ex.categoryId)
                put("categoryName", ex.categoryName)
                put("categoryColorHex", ex.categoryColorHex)
                put("amount", ex.amount)
                put("paymentMethod", ex.paymentMethod)
                put("expenseDate", ex.expenseDate)
                put("notes", ex.notes)
                put("recordedBy", ex.recordedBy)
                put("createdAt", ex.createdAt)
                put("updatedAt", ex.updatedAt)
            })
        }
        executeSyncPost(
            action = "push_expense",
            payload = rootJson,
            successMessage = "✓ Pengeluaran ${ex.title} tersimpan ke MySQL",
            entityType = "EXPENSE",
            entityId = ex.id
        )
    }

    suspend fun deleteExpense(id: Long): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "delete_expense")
            put("api_key", getApiKey())
            put("id", id)
        }
        executeSyncPost("delete_expense", rootJson, "✓ Pengeluaran (ID $id) dihapus dari MySQL")
    }

    suspend fun pushAppSettings(settings: AppSettingsEntity): Result<Boolean> = withContext(Dispatchers.IO) {
        val rootJson = JSONObject().apply {
            put("action", "push_settings")
            put("api_key", getApiKey())
            put("settings", JSONObject().apply {
                put("id", settings.id)
                put("businessName", settings.businessName)
                put("businessAddress", settings.businessAddress)
                put("businessPhone", settings.businessPhone)
                put("footerMessage", settings.footerMessage)
                put("receiptTemplate", settings.receiptTemplate)
                put("feedLines", settings.feedLines)
                put("isAutoCutEnabled", settings.isAutoCutEnabled)
                put("printerMacAddress", settings.printerMacAddress ?: JSONObject.NULL)
                put("printerName", settings.printerName ?: JSONObject.NULL)
                put("qrisRawPayload", settings.qrisRawPayload ?: JSONObject.NULL)
                put("qrisMerchantName", settings.qrisMerchantName)
                put("qrisMerchantCity", settings.qrisMerchantCity)
                put("qrisNmid", settings.qrisNmid)
                put("qrisIsCustom", settings.qrisIsCustom)
                put("qrisImagePath", settings.qrisImagePath ?: JSONObject.NULL)
                put("updatedAt", settings.updatedAt)
            })
        }
        executeSyncPost("push_settings", rootJson, "✓ Pengaturan printer & QRIS tersimpan ke MySQL")
    }

    suspend fun applyServerSettings(settingsObj: JSONObject, force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val serverUpdatedAt = settingsObj.optLong("updatedAt", 0L)
        val local = db.appSettingsDao().getSettingsSync()

        val serverRawPayload = if (!settingsObj.isNull("qrisRawPayload")) settingsObj.optString("qrisRawPayload", "") else ""
        val serverMerchant = if (!settingsObj.isNull("qrisMerchantName")) settingsObj.optString("qrisMerchantName", "") else ""
        val serverHasCustomQris = settingsObj.optBoolean("qrisIsCustom", false) || 
            (serverRawPayload.isNotBlank() && serverRawPayload != com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)

        // Rule to apply server settings:
        // 1. Force is true (e.g. manual download or explicit fetch)
        // 2. Local is null or local has default unconfigured state (updatedAt == 0L)
        // 3. Server timestamp is newer or equal (serverUpdatedAt >= local.updatedAt)
        // 4. Server has custom QRIS but local does not
        // 5. Local still has default business name and server has configured name
        val localIsDefault = local == null || local.updatedAt == 0L || (!local.qrisIsCustom && (local.businessName == "NETPLUS BILLING" || local.businessName == "GO BILLING" || local.businessName == "BILLINGKU WIFI NETWORK"))
        val shouldApply = force || localIsDefault || (serverUpdatedAt >= (local?.updatedAt ?: 0L)) || (local != null && !local.qrisIsCustom && serverHasCustomQris)

        if (shouldApply) {
            val finalBusinessName = settingsObj.optString("businessName", "").ifBlank { local?.businessName ?: "NETPLUS BILLING" }
            val finalBusinessAddress = settingsObj.optString("businessAddress", "").ifBlank { local?.businessAddress ?: "" }
            val finalBusinessPhone = settingsObj.optString("businessPhone", "").ifBlank { local?.businessPhone ?: "" }
            val finalFooterMessage = settingsObj.optString("footerMessage", "").ifBlank { local?.footerMessage ?: "" }
            val finalReceiptTemplate = settingsObj.optString("receiptTemplate", "").ifBlank { local?.receiptTemplate ?: "MODERN" }
            val finalFeedLines = if (settingsObj.has("feedLines")) settingsObj.optInt("feedLines", 1) else (local?.feedLines ?: 1)
            val finalAutoCut = if (settingsObj.has("isAutoCutEnabled")) settingsObj.optBoolean("isAutoCutEnabled", false) else (local?.isAutoCutEnabled ?: false)
            val finalPrinterMac = if (!settingsObj.isNull("printerMacAddress") && settingsObj.optString("printerMacAddress").isNotBlank()) {
                settingsObj.optString("printerMacAddress")
            } else {
                local?.printerMacAddress
            }
            val finalPrinterName = if (!settingsObj.isNull("printerName") && settingsObj.optString("printerName").isNotBlank()) {
                settingsObj.optString("printerName")
            } else {
                local?.printerName
            }

            val finalQrisPayload = if (serverRawPayload.isNotBlank()) serverRawPayload else (local?.qrisRawPayload ?: com.example.util.QrisEngine.DEFAULT_GOPAY_QRIS_PAYLOAD)
            val finalMerchantName = if (serverMerchant.isNotBlank()) serverMerchant else (local?.qrisMerchantName ?: "NETPLUS BILLING")
            val finalMerchantCity = settingsObj.optString("qrisMerchantCity", "").ifBlank { local?.qrisMerchantCity ?: "INDONESIA" }
            val finalNmid = settingsObj.optString("qrisNmid", "").ifBlank { local?.qrisNmid ?: "ID0000000000000" }
            val finalQrisIsCustom = serverHasCustomQris || (local?.qrisIsCustom ?: false)
            val finalImagePath = if (!settingsObj.isNull("qrisImagePath") && settingsObj.optString("qrisImagePath").isNotBlank()) {
                settingsObj.optString("qrisImagePath")
            } else {
                local?.qrisImagePath
            }

            val mergedSettings = AppSettingsEntity(
                id = settingsObj.optString("id", "GLOBAL_CONFIG"),
                businessName = finalBusinessName,
                businessAddress = finalBusinessAddress,
                businessPhone = finalBusinessPhone,
                footerMessage = finalFooterMessage,
                receiptTemplate = finalReceiptTemplate,
                feedLines = finalFeedLines,
                isAutoCutEnabled = finalAutoCut,
                printerMacAddress = finalPrinterMac,
                printerName = finalPrinterName,
                qrisRawPayload = finalQrisPayload,
                qrisMerchantName = finalMerchantName,
                qrisMerchantCity = finalMerchantCity,
                qrisNmid = finalNmid,
                qrisIsCustom = finalQrisIsCustom,
                qrisImagePath = finalImagePath,
                updatedAt = if (serverUpdatedAt > 0L) serverUpdatedAt else System.currentTimeMillis()
            )
            db.appSettingsDao().insertOrUpdate(mergedSettings)
            try {
                com.example.printer.BluetoothPrinterManager(context).syncWithSettings(mergedSettings)
                com.example.data.qris.QrisManager.getInstance(context).syncWithSettings(mergedSettings)
            } catch (_: Exception) {}
            true
        } else {
            false
        }
    }

    suspend fun fetchAppSettingsFromMysql(): Result<AppSettingsEntity> = withContext(Dispatchers.IO) {
        val url = resolveActiveUrl().ifBlank { getApiUrl().trim() }
        val key = getApiKey().trim()
        if (url.isBlank()) return@withContext Result.failure(Exception("URL API belum diatur"))

        try {
            val reqUrl = buildUrl("get_settings", customUrl = url, customKey = key)
            val request = Request.Builder()
                .url(reqUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            val (code, isSuccessful, body) = httpClient.newCall(request).execute().use { resp ->
                Triple(resp.code, resp.isSuccessful, resp.body?.string() ?: "")
            }
            if (!isSuccessful) return@withContext Result.failure(Exception("HTTP $code: $body"))

            val json = JSONObject(body)
            if (json.optString("status") != "success") {
                return@withContext Result.failure(Exception(json.optString("message", "Gagal memuat pengaturan")))
            }

            val dataObj = json.optJSONObject("data")
            if (dataObj != null) {
                applyServerSettings(dataObj, force = true)
                val current = db.appSettingsDao().getSettingsSync() ?: AppSettingsEntity()
                Result.success(current)
            } else {
                Result.failure(Exception("Data pengaturan di MySQL masih kosong"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    suspend fun pushBill(b: BillEntity): Result<Boolean> = Result.success(true)

    suspend fun deleteBill(id: Long): Result<Boolean> = Result.success(true)

    // ------------------------------------------------------------------------
    // OFFLINE SYNC QUEUE MANAGEMENT
    // ------------------------------------------------------------------------
    suspend fun enqueuePending(
        entityType: String,
        entityId: Long,
        action: String,
        payloadJson: String = "",
        baseUpdatedAt: Long = 0L
    ) = withContext(Dispatchers.IO) {
        val existing = db.syncQueueDao().getByEntity(entityType, entityId)
        // Pertahankan baseUpdatedAt paling awal ketika pengguna mengedit berulang kali saat offline
        val effectiveBase = if (action == "UPSERT" && existing != null && existing.action == "UPSERT" && existing.baseUpdatedAt > 0L) {
            existing.baseUpdatedAt
        } else {
            baseUpdatedAt
        }
        db.syncQueueDao().deleteByEntity(entityType, entityId)
        db.syncQueueDao().insertSyncItem(
            SyncQueueEntity(
                entityType = entityType,
                entityId = entityId,
                action = action,
                payloadJson = payloadJson,
                baseUpdatedAt = effectiveBase,
                createdAt = System.currentTimeMillis()
            )
        )
        if (isAutoSyncEnabled() && getApiUrl().isNotBlank() && getApiKey().isNotBlank()) {
            SyncWorkScheduler.enqueueImmediateQueueFlush(context)
        }
    }

    suspend fun recordConflictFromServerException(
        ex: EditConflictException,
        baseUpdatedAt: Long
    ) = withContext(Dispatchers.IO) {
        if (ex.entityType.isBlank() || ex.entityId <= 0L) return@withContext
        val (title, localUpdatedAt, localJson) = when (ex.entityType) {
            "CUSTOMER" -> {
                val c = db.customerDao().getCustomerById(ex.entityId) ?: return@withContext
                Triple(c.name, c.updatedAt, SyncConflictHelper.customerToJson(c).toString())
            }
            "PACKAGE" -> {
                val p = db.packagePlanDao().getPlanById(ex.entityId) ?: return@withContext
                Triple(p.name, p.updatedAt, SyncConflictHelper.packageToJson(p).toString())
            }
            "STAFF" -> {
                val s = db.staffDao().getStaffById(ex.entityId) ?: return@withContext
                Triple(s.name, s.updatedAt, SyncConflictHelper.staffToJson(s).toString())
            }
            "EXPENSE_CATEGORY" -> {
                val ec = db.expenseCategoryDao().getCategoryById(ex.entityId) ?: return@withContext
                Triple(ec.name, ec.updatedAt, SyncConflictHelper.expenseCategoryToJson(ec).toString())
            }
            "EXPENSE" -> {
                val e = db.expenseDao().getExpenseById(ex.entityId) ?: return@withContext
                Triple(e.title, e.updatedAt, SyncConflictHelper.expenseToJson(e).toString())
            }
            else -> return@withContext
        }

        if (ex.serverJson.isBlank() || ex.serverJson == "{}") return@withContext
        if (SyncConflictHelper.hasMeaningfulDiff(ex.entityType, localJson, ex.serverJson)) {
            db.syncConflictDao().upsertConflict(
                SyncConflictEntity(
                    entityType = ex.entityType,
                    entityId = ex.entityId,
                    displayTitle = title,
                    localUpdatedAt = localUpdatedAt,
                    serverUpdatedAt = ex.serverUpdatedAt,
                    baseUpdatedAt = baseUpdatedAt,
                    localJson = localJson,
                    serverJson = ex.serverJson,
                    detectedAt = System.currentTimeMillis()
                )
            )
        } else {
            db.syncConflictDao().deleteByEntity(ex.entityType, ex.entityId)
        }
    }

    suspend fun resolveConflict(
        conflict: SyncConflictEntity,
        resolution: ConflictResolution
    ): Result<String> = withContext(Dispatchers.IO) {
        val label = SyncConflictHelper.entityLabel(conflict.entityType)
        try {
            when (resolution) {
                ConflictResolution.KEEP_SERVER -> {
                    val serverJson = JSONObject(conflict.serverJson)
                    val fallbackNow = conflict.serverUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                    when (conflict.entityType) {
                        "CUSTOMER" -> {
                            val server = SyncConflictHelper.customerFromJson(serverJson, fallbackNow)
                            db.customerDao().insertCustomer(server)
                            db.billDao().updateUnpaidBillsForCustomer(
                                customerId = server.id,
                                newAmount = server.monthlyFee,
                                packageName = server.packageName
                            )
                        }
                        "PACKAGE" -> {
                            val server = SyncConflictHelper.packageFromJson(serverJson, fallbackNow)
                            db.packagePlanDao().insertPlan(server)
                        }
                        "STAFF" -> {
                            val server = SyncConflictHelper.staffFromJson(serverJson, fallbackNow)
                            db.staffDao().insertStaff(server)
                        }
                        "EXPENSE_CATEGORY" -> {
                            val server = SyncConflictHelper.expenseCategoryFromJson(serverJson, fallbackNow)
                            db.expenseCategoryDao().insertCategory(server)
                        }
                        "EXPENSE" -> {
                            val server = SyncConflictHelper.expenseFromJson(serverJson, fallbackNow)
                            db.expenseDao().insertExpense(server)
                        }
                    }
                    db.syncQueueDao().deleteByEntity(conflict.entityType, conflict.entityId)
                    db.syncConflictDao().deleteByEntity(conflict.entityType, conflict.entityId)
                    val msg = "$label diperbarui mengikuti data server"
                    setLastSyncStatus(msg)
                    _lastSyncStatus.value = msg
                    Result.success(msg)
                }

                ConflictResolution.KEEP_LOCAL -> {
                    val localJson = JSONObject(conflict.localJson)
                    val bumpedUpdatedAt = maxOf(System.currentTimeMillis(), conflict.serverUpdatedAt + 1L)
                    val pushResult: Result<Boolean>? = when (conflict.entityType) {
                        "CUSTOMER" -> {
                            val entity = SyncConflictHelper.customerFromJson(localJson, bumpedUpdatedAt)
                                .copy(updatedAt = bumpedUpdatedAt)
                            db.customerDao().insertCustomer(entity)
                            db.billDao().updateUnpaidBillsForCustomer(
                                customerId = entity.id,
                                newAmount = entity.monthlyFee,
                                packageName = entity.packageName
                            )
                            if (getApiUrl().isNotBlank() && hasActiveNetwork()) {
                                pushCustomer(entity, expectedUpdatedAt = conflict.serverUpdatedAt, forceOverwrite = true)
                            } else null
                        }
                        "PACKAGE" -> {
                            val entity = SyncConflictHelper.packageFromJson(localJson, bumpedUpdatedAt)
                                .copy(updatedAt = bumpedUpdatedAt)
                            db.packagePlanDao().insertPlan(entity)
                            if (getApiUrl().isNotBlank() && hasActiveNetwork()) {
                                pushPackagePlan(entity, expectedUpdatedAt = conflict.serverUpdatedAt, forceOverwrite = true)
                            } else null
                        }
                        "STAFF" -> {
                            val entity = SyncConflictHelper.staffFromJson(localJson, bumpedUpdatedAt)
                                .copy(updatedAt = bumpedUpdatedAt)
                            db.staffDao().insertStaff(entity)
                            if (getApiUrl().isNotBlank() && hasActiveNetwork()) {
                                pushStaff(entity, expectedUpdatedAt = conflict.serverUpdatedAt, forceOverwrite = true)
                            } else null
                        }
                        "EXPENSE_CATEGORY" -> {
                            val entity = SyncConflictHelper.expenseCategoryFromJson(localJson, bumpedUpdatedAt)
                                .copy(updatedAt = bumpedUpdatedAt)
                            db.expenseCategoryDao().insertCategory(entity)
                            if (getApiUrl().isNotBlank() && hasActiveNetwork()) {
                                pushExpenseCategory(entity, expectedUpdatedAt = conflict.serverUpdatedAt, forceOverwrite = true)
                            } else null
                        }
                        "EXPENSE" -> {
                            val entity = SyncConflictHelper.expenseFromJson(localJson, bumpedUpdatedAt)
                                .copy(updatedAt = bumpedUpdatedAt)
                            db.expenseDao().insertExpense(entity)
                            if (getApiUrl().isNotBlank() && hasActiveNetwork()) {
                                pushExpense(entity, expectedUpdatedAt = conflict.serverUpdatedAt, forceOverwrite = true)
                            } else null
                        }
                        else -> null
                    }

                    db.syncConflictDao().deleteByEntity(conflict.entityType, conflict.entityId)
                    if (pushResult?.isSuccess == true) {
                        db.syncQueueDao().deleteByEntity(conflict.entityType, conflict.entityId)
                        val msg = "Perubahan Anda pada $label berhasil dikirim ke server"
                        setLastSyncStatus(msg)
                        _lastSyncStatus.value = msg
                        Result.success(msg)
                    } else {
                        db.syncQueueDao().deleteByEntity(conflict.entityType, conflict.entityId)
                        db.syncQueueDao().insertSyncItem(
                            SyncQueueEntity(
                                entityType = conflict.entityType,
                                entityId = conflict.entityId,
                                action = "UPSERT",
                                baseUpdatedAt = conflict.serverUpdatedAt,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        val msg = "Perubahan Anda pada $label disimpan & menunggu sinkronisasi"
                        setLastSyncStatus(msg)
                        _lastSyncStatus.value = msg
                        Result.success(msg)
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception("Gagal menyelesaikan konflik $label: ${e.message ?: "kesalahan tidak diketahui"}"))
        }
    }

    private suspend fun handlePushWithConflict(
        item: SyncQueueEntity,
        pushRes: Result<Boolean>
    ): Boolean {
        if (pushRes.isSuccess) return true
        val err = pushRes.exceptionOrNull()
        if (err is EditConflictException) {
            recordConflictFromServerException(err, item.baseUpdatedAt)
        }
        return false
    }

    suspend fun processSyncQueue(): Result<Int> = withContext(Dispatchers.IO) {
        val pendingItems = db.syncQueueDao().getAllPending()
        if (pendingItems.isEmpty()) return@withContext Result.success(0)

        // Lewati item yang sedang berkonflik agar perubahan offline lama tidak menimpa data server
        val conflictKeys = db.syncConflictDao().getAllConflictsSync()
            .map { it.entityType to it.entityId }
            .toSet()

        var syncedCount = 0
        for (item in pendingItems) {
            if ((item.entityType to item.entityId) in conflictKeys) {
                continue
            }
            try {
                val success = when (item.entityType) {
                    "CUSTOMER" -> {
                        if (item.action == "UPSERT") {
                            val c = db.customerDao().getCustomerById(item.entityId)
                            if (c != null) {
                                handlePushWithConflict(item, pushCustomer(c, expectedUpdatedAt = item.baseUpdatedAt))
                            } else {
                                deleteCustomer(item.entityId).isSuccess
                            }
                        } else {
                            deleteCustomer(item.entityId).isSuccess
                        }
                    }
                    "PACKAGE" -> {
                        if (item.action == "UPSERT") {
                            val p = db.packagePlanDao().getPlanById(item.entityId)
                            if (p != null) {
                                handlePushWithConflict(item, pushPackagePlan(p, expectedUpdatedAt = item.baseUpdatedAt))
                            } else {
                                deletePackagePlan(item.entityId).isSuccess
                            }
                        } else {
                            deletePackagePlan(item.entityId).isSuccess
                        }
                    }
                    "TRANSACTION" -> {
                        if (item.action == "UPSERT") {
                            val t = db.transactionDao().getTransactionById(item.entityId)
                            if (t != null) {
                                val pushRes = pushTransaction(t)
                                if (pushRes.isSuccess) {
                                    true
                                } else if (pushRes.exceptionOrNull() is com.example.util.DuplicatePaymentException) {
                                    // Periode ini sudah dibayar di perangkat lain: hapus duplikat lokal agar reconcile mengadopsi transaksi resmi server
                                    db.transactionDao().deleteTransactionById(t.id)
                                    true
                                } else {
                                    false
                                }
                            } else {
                                deleteTransaction(item.entityId).isSuccess
                            }
                        } else {
                            deleteTransaction(item.entityId).isSuccess
                        }
                    }
                    "SETTLEMENT" -> {
                        if (item.action == "UPSERT") {
                            val sb = db.settlementDao().getSettlementBatchById(item.entityId)
                            if (sb != null) pushSettlementBatch(sb).isSuccess else deleteSettlementBatch(item.entityId).isSuccess
                        } else {
                            deleteSettlementBatch(item.entityId).isSuccess
                        }
                    }
                    "STAFF" -> {
                        if (item.action == "UPSERT") {
                            val s = db.staffDao().getStaffById(item.entityId)
                            if (s != null) {
                                handlePushWithConflict(item, pushStaff(s, expectedUpdatedAt = item.baseUpdatedAt))
                            } else {
                                deleteStaff(item.entityId).isSuccess
                            }
                        } else {
                            deleteStaff(item.entityId).isSuccess
                        }
                    }
                    "EXPENSE_CATEGORY" -> {
                        if (item.action == "UPSERT") {
                            val ec = db.expenseCategoryDao().getCategoryById(item.entityId)
                            if (ec != null) {
                                handlePushWithConflict(item, pushExpenseCategory(ec, expectedUpdatedAt = item.baseUpdatedAt))
                            } else {
                                deleteExpenseCategory(item.entityId).isSuccess
                            }
                        } else {
                            deleteExpenseCategory(item.entityId).isSuccess
                        }
                    }
                    "EXPENSE" -> {
                        if (item.action == "UPSERT") {
                            val ex = db.expenseDao().getExpenseById(item.entityId)
                            if (ex != null) {
                                handlePushWithConflict(item, pushExpense(ex, expectedUpdatedAt = item.baseUpdatedAt))
                            } else {
                                deleteExpense(item.entityId).isSuccess
                            }
                        } else {
                            deleteExpense(item.entityId).isSuccess
                        }
                    }
                    "SETTINGS" -> {
                        if (item.action == "UPSERT") {
                            val settings = db.appSettingsDao().getSettingsSync()
                            if (settings != null) pushAppSettings(settings).isSuccess else true
                        } else {
                            true
                        }
                    }
                    "BILL" -> true
                    else -> true
                }

                if (success) {
                    db.syncQueueDao().deleteById(item.id)
                    syncedCount++
                } else {
                    db.syncQueueDao().recordRetry(item.id, "Gagal terkirim ke server MySQL")
                }
            } catch (e: Exception) {
                db.syncQueueDao().recordRetry(item.id, humanizeNetworkError(e, hasInternetCapability()))
            }
        }

        Result.success(syncedCount)
    }

    // ------------------------------------------------------------------------
    // HYBRID DELTA SYNC + FULL RECONCILIATION ENGINE
    // ------------------------------------------------------------------------
    suspend fun applyDeltaPayload(json: JSONObject): HybridSyncProcessor.DeltaSyncOutcome = withContext(Dispatchers.IO) {
        val outcome = hybridProcessor.applyDeltaPayload(json)
        if (outcome.serverTime > 0L) {
            setDeltaCursor(outcome.serverTime)
        }
        setLastSyncMode(HybridSyncProcessor.SYNC_MODE_DELTA)
        outcome
    }

    suspend fun deltaSyncFromMysql(sinceOverride: Long? = null): Result<HybridSyncProcessor.DeltaSyncOutcome> = withContext(Dispatchers.IO) {
        val url = getApiUrl().trim()
        val key = getApiKey().trim()

        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL API belum diatur"))
        }

        try {
            val rawCursor = sinceOverride ?: getDeltaCursor()
            val effectiveSince = (rawCursor - DELTA_SAFETY_OVERLAP_MS).coerceAtLeast(0L)
            val deltaUrl = buildUrl("get_delta") + "&since=$effectiveSince"
            val request = Request.Builder()
                .url(deltaUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            val (code, isSuccessful, body) = httpClient.newCall(request).execute().use { response ->
                Triple(response.code, response.isSuccessful, response.body?.string() ?: "")
            }

            if (!isSuccessful) {
                if (code == 400 || code == 404) {
                    return@withContext Result.failure(
                        DeltaSyncUnsupportedException("Endpoint get_delta belum tersedia di server (HTTP $code)")
                    )
                }
                return@withContext Result.failure(Exception("HTTP $code: Gagal delta sync ($body)"))
            }

            val json = JSONObject(body)
            if (json.optString("status") != "success") {
                val msg = json.optString("message", "Gagal delta sync")
                val lower = msg.lowercase(Locale.ROOT)
                if (lower.contains("aksi") || lower.contains("action") || lower.contains("unknown")) {
                    return@withContext Result.failure(DeltaSyncUnsupportedException(msg))
                }
                return@withContext Result.failure(Exception(msg))
            }

            val serverTime = json.optLong("server_time", 0L)
            if (serverTime <= 0L) {
                return@withContext Result.failure(
                    DeltaSyncUnsupportedException("Server belum menyertakan server_time untuk delta sync")
                )
            }

            val outcome = applyDeltaPayload(json)
            Result.success(outcome)
        } catch (e: DeltaSyncUnsupportedException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    suspend fun reconcileAndMergeFromMysql(): Result<String> = withContext(Dispatchers.IO) {
        val url = getApiUrl().trim()
        val key = getApiKey().trim()

        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL API belum diatur"))
        }

        try {
            val downloadUrl = buildUrl("download_all")
            val request = Request.Builder()
                .url(downloadUrl)
                .addHeader("X-API-Key", key)
                .addHeader("Authorization", "Bearer $key")
                .addHeader("Accept", "application/json")
                .get()
                .build()

            val (code, isSuccessful, body) = httpClient.newCall(request).execute().use { response ->
                Triple(response.code, response.isSuccessful, response.body?.string() ?: "")
            }

            if (!isSuccessful) {
                return@withContext Result.failure(Exception("HTTP $code: Gagal download ($body)"))
            }

            val json = JSONObject(body)
            if (json.optString("status") != "success") {
                return@withContext Result.failure(Exception(json.optString("message", "Gagal mengunduh data")))
            }

            val outcome = hybridProcessor.applyFullReconcile(
                json = json,
                forceSettings = false,
                clearOnEmptyServer = false
            )

            val now = System.currentTimeMillis()
            if (outcome.serverTime > 0L) {
                setDeltaCursor(outcome.serverTime)
            }
            setLastFullSyncTimestamp(now)
            setLastSyncMode(HybridSyncProcessor.SYNC_MODE_FULL)

            Result.success(outcome.summary)
        } catch (e: Exception) {
            Result.failure(Exception(humanizeNetworkError(e, hasInternetCapability())))
        }
    }

    suspend fun watchServerChanges(
        sinceMs: Long,
        timeoutSeconds: Int = SyncWatchPolicy.WATCH_TIMEOUT_SECONDS
    ): WatchChangesResult = withContext(Dispatchers.IO) {
        val baseUrl = getApiUrl().trim()
        val key = getApiKey().trim()
        if (baseUrl.isBlank() || key.isBlank()) {
            return@withContext WatchChangesResult.Error("Konfigurasi server belum lengkap", isQuickFailure = true)
        }
        if (!hasActiveNetwork()) {
            return@withContext WatchChangesResult.Error("Tidak ada koneksi internet", isQuickFailure = true)
        }

        val clampedTimeout = timeoutSeconds.coerceIn(5, 25)
        val watchUrl = "${buildUrl("watch_changes", baseUrl, key)}&since=$sinceMs&timeout=$clampedTimeout"
        val watchClient = httpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout((clampedTimeout + 10).toLong(), TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        val request = Request.Builder()
            .url(watchUrl)
            .addHeader("X-API-Key", key)
            .addHeader("Authorization", "Bearer $key")
            .addHeader("Accept", "application/json")
            .get()
            .build()

        val startedAt = System.currentTimeMillis()
        suspendCancellableCoroutine<WatchChangesResult> { cont ->
            val call = watchClient.newCall(request)
            cont.invokeOnCancellation {
                try {
                    call.cancel()
                } catch (_: Exception) {
                }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isActive) return
                    val elapsed = System.currentTimeMillis() - startedAt
                    cont.resume(
                        WatchChangesResult.Error(
                            message = humanizeNetworkError(e, hasInternetCapability()),
                            isQuickFailure = elapsed < SyncWatchPolicy.RAPID_FAILURE_THRESHOLD_MS
                        )
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    if (!cont.isActive) {
                        response.close()
                        return
                    }
                    try {
                        response.use { resp ->
                            val body = resp.body?.string() ?: ""
                            cont.resume(SyncWatchPolicy.parseWatchResponse(resp.code, body))
                        }
                    } catch (e: Exception) {
                        if (!cont.isActive) return
                        val elapsed = System.currentTimeMillis() - startedAt
                        cont.resume(
                            WatchChangesResult.Error(
                                message = humanizeNetworkError(e, hasInternetCapability()),
                                isQuickFailure = elapsed < SyncWatchPolicy.RAPID_FAILURE_THRESHOLD_MS
                            )
                        )
                    }
                }
            })
        }
    }

    suspend fun performFullAutoSync(
        force: Boolean = false,
        forceFullReconcile: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        resolveActiveUrl()
        val url = getApiUrl().trim()
        if (url.isBlank()) {
            return@withContext Result.failure(Exception("URL MySQL belum diatur di Pengaturan"))
        }
        if (!hasActiveNetwork()) {
            val offlineMsg = "Tidak ada koneksi internet. Aktifkan Wi-Fi atau data seluler Anda untuk menyegarkan data."
            setLastSyncStatus("Menunggu koneksi internet")
            _lastSyncStatus.value = "Menunggu koneksi internet"
            return@withContext Result.failure(Exception(offlineMsg))
        }
        if (!force && !isAutoSyncEnabled()) {
            return@withContext Result.success("Auto-sync dilewati (fitur nonaktif)")
        }

        if (_isSyncing.value) {
            return@withContext Result.success("Sedang proses sinkronisasi...")
        }

        _isSyncing.value = true
        try {
            // 1. PULL TERLEBIH DAHULU (deteksi konflik edit terhadap antrean lokal sebelum push)
            //    Hybrid Sync Engine: gunakan Delta Sync bila cursor & Full Sync berkala valid,
            //    atau Full Reconciliation bila DB kosong / cursor belum ada / interval 6 jam terlewati / server PHP lama.
            var usedDeltaMode = false
            var deltaOutcome: HybridSyncProcessor.DeltaSyncOutcome? = null

            val mergeResult: Result<String> = if (shouldUseFullSync(forceFullReconcile)) {
                reconcileAndMergeFromMysql()
            } else {
                val deltaRes = deltaSyncFromMysql()
                if (deltaRes.isSuccess) {
                    usedDeltaMode = true
                    val outcome = deltaRes.getOrNull()!!
                    deltaOutcome = outcome
                    Result.success(outcome.summary)
                } else {
                    val err = deltaRes.exceptionOrNull()
                    if (err is DeltaSyncUnsupportedException) {
                        reconcileAndMergeFromMysql()
                    } else {
                        Result.failure(err ?: Exception("Gagal delta sync"))
                    }
                }
            }

            // 2. Setelah pull berhasil, dorong perubahan lokal yang TIDAK berkonflik
            val flushedCount = if (mergeResult.isSuccess) {
                processSyncQueue().getOrDefault(0)
            } else {
                0
            }

            val now = System.currentTimeMillis()
            val remainingQueue = db.syncQueueDao().getPendingCountSync()
            val conflictCount = db.syncConflictDao().getConflictCountSync()

            if (mergeResult.isSuccess) {
                val statusText = if (conflictCount > 0) {
                    "Ditemukan $conflictCount konflik edit"
                } else if (usedDeltaMode && deltaOutcome != null) {
                    val d = deltaOutcome
                    when {
                        remainingQueue > 0 -> "Sinkron cepat ($remainingQueue tertunda)"
                        flushedCount > 0 || d.upsertedCount > 0 || d.deletedCount > 0 ->
                            "Sinkron cepat (Delta): $flushedCount kirim, ${d.upsertedCount} ubah, ${d.deletedCount} hapus"
                        else -> "Sinkron cepat (Delta): Data sudah terbaru"
                    }
                } else {
                    when {
                        remainingQueue > 0 -> "Tersinkronisasi penuh ($remainingQueue tertunda)"
                        flushedCount > 0 -> "Sukses sinkron penuh ($flushedCount data terkirim, data seragam)"
                        else -> "Sinkron penuh sukses (Data seragam)"
                    }
                }
                setLastSyncTimestamp(now)
                setLastSyncStatus(statusText)
                _lastSyncTime.value = now
                _lastSyncStatus.value = statusText
                SyncAlertNotifier.onSyncSuccess(context)
                if (conflictCount == 0) {
                    SyncAlertNotifier.clearConflictAlert(context)
                }
                Result.success(statusText)
            } else {
                val rawErr = mergeResult.exceptionOrNull()
                val err = if (rawErr != null) {
                    humanizeNetworkError(rawErr, hasInternetCapability())
                } else {
                    "Gagal menyinkronkan data dengan server"
                }
                val statusText = "Sinkronisasi gagal: $err"
                setLastSyncStatus(statusText)
                _lastSyncStatus.value = statusText
                Result.failure(Exception(err))
            }
        } catch (e: Exception) {
            val err = humanizeNetworkError(e, hasInternetCapability())
            setLastSyncStatus("Sinkronisasi tertunda: $err")
            _lastSyncStatus.value = "Sinkronisasi tertunda: $err"
            Result.failure(Exception(err))
        } finally {
            _isSyncing.value = false
        }
    }
}

class DeltaSyncUnsupportedException(message: String) : Exception(message)

data class ServerPaymentCheckResult(
    val isPaid: Boolean,
    val invoiceNumber: String? = null,
    val cashierName: String? = null,
    val existingTransaction: TransactionEntity? = null,
    val message: String = ""
)
