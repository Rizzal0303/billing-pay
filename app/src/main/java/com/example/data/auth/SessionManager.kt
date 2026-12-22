package com.example.data.auth

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.entity.StaffEntity
import com.example.data.repository.BillingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val title: String, val subtitle: String) {
    SYSTEM("Adaptif Otomatis", "Menyesuaikan Terang & Gelap mengikuti perangkat"),
    LIGHT("Mode Terang", "Tampilan cerah dengan kontras tajam"),
    DARK("Mode Gelap", "Tampilan gelap nyaman di mata")
}

enum class AppThemeStyle(
    val title: String,
    val subtitle: String,
    val isDefault: Boolean = false
) {
    EDITORIAL_EMERALD(
        title = "Editorial Emerald",
        subtitle = "Panel buku besar presisi dengan sudut tegas & pemisah rapi",
        isDefault = true
    ),
    ARGON(
        title = "Argon Modern",
        subtitle = "Header overlap indigo-cyan dengan kartu melayang berbayangan"
    ),
    LIQUID_GLASS(
        title = "Liquid Glass",
        subtitle = "Latar pendar lembut dengan kartu kaca semi-transparan lega"
    ),
    CARBON_VERMILION(
        title = "Carbon Vermilion",
        subtitle = "Kartu telemetri kontras tinggi dengan strip aksen oranye"
    ),
    SUNSET_AMBER(
        title = "Sunset Graphite",
        subtitle = "Kanvas hangat berpita emas dengan sudut & ikon squircle lembut"
    )
}

class SessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("billingku_auth_session", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow<StaffEntity?>(null)
    val currentUser: StateFlow<StaffEntity?> = _currentUser.asStateFlow()

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _themeStyle = MutableStateFlow(loadThemeStyle())
    val themeStyle: StateFlow<AppThemeStyle> = _themeStyle.asStateFlow()

    init {
        loadSession()
    }

    private fun loadSession() {
        val id = prefs.getLong(KEY_ID, -1L)
        if (id != -1L) {
            val username = prefs.getString(KEY_USERNAME, "") ?: ""
            val name = prefs.getString(KEY_NAME, "") ?: ""
            val role = prefs.getString(KEY_ROLE, "KASIR") ?: "KASIR"
            val phone = prefs.getString(KEY_PHONE, "") ?: ""
            val pin = prefs.getString(KEY_PIN, "") ?: ""
            val isActive = prefs.getBoolean(KEY_ACTIVE, true)

            _currentUser.value = StaffEntity(
                id = id,
                username = username,
                name = name,
                role = role,
                phone = phone,
                pin = pin,
                isActive = isActive
            )
        }
    }

    fun saveSession(staff: StaffEntity) {
        val editor = prefs.edit()
            .putLong(KEY_ID, staff.id)
            .putString(KEY_USERNAME, staff.username)
            .putString(KEY_NAME, staff.name)
            .putString(KEY_ROLE, staff.role)
            .putString(KEY_PHONE, staff.phone)
            .putString(KEY_PIN, staff.pin)
            .putBoolean(KEY_ACTIVE, staff.isActive)

        if (staff.role.equals("ADMIN", ignoreCase = true)) {
            val hash = if (com.example.util.SecurityUtils.isHashed(staff.pin)) {
                staff.pin
            } else {
                com.example.util.SecurityUtils.hashPin(staff.pin)
            }
            editor.putString(KEY_CACHED_ADMIN_PIN_HASH, hash)
            editor.putStringSet(KEY_CACHED_ADMIN_PIN_HASHES, setOf(hash))
        }

        editor.apply()
        _currentUser.value = staff
    }

    fun updateCachedAdminPin(newPin: String) {
        val hash = if (com.example.util.SecurityUtils.isHashed(newPin)) {
            newPin
        } else {
            com.example.util.SecurityUtils.hashPin(newPin)
        }
        prefs.edit()
            .putString(KEY_CACHED_ADMIN_PIN_HASH, hash)
            .putStringSet(KEY_CACHED_ADMIN_PIN_HASHES, setOf(hash))
            .apply()
    }

    fun syncCachedAdminPins(pins: List<String>) {
        if (pins.isEmpty()) return
        val hashes = pins.filter { it.isNotBlank() }.map { pin ->
            if (com.example.util.SecurityUtils.isHashed(pin)) {
                pin
            } else {
                com.example.util.SecurityUtils.hashPin(pin)
            }
        }.toSet()
        if (hashes.isNotEmpty()) {
            prefs.edit()
                .putString(KEY_CACHED_ADMIN_PIN_HASH, hashes.first())
                .putStringSet(KEY_CACHED_ADMIN_PIN_HASHES, hashes)
                .apply()
        }
    }

    fun verifyAdminPin(enteredPin: String): Boolean {
        if (isAdmin) {
            val current = _currentUser.value ?: return true
            return com.example.util.SecurityUtils.verifyPin(enteredPin, current.pin)
        }
        val cachedHashes = prefs.getStringSet(KEY_CACHED_ADMIN_PIN_HASHES, null)
        if (!cachedHashes.isNullOrEmpty()) {
            return cachedHashes.any { hash ->
                com.example.util.SecurityUtils.verifyPin(enteredPin, hash)
            }
        }
        val cachedHash = prefs.getString(KEY_CACHED_ADMIN_PIN_HASH, null)
        if (!cachedHash.isNullOrBlank()) {
            return com.example.util.SecurityUtils.verifyPin(enteredPin, cachedHash)
        }
        // Fallback default bootstrap hanya jika sama sekali belum ada hash admin tersimpan
        return com.example.util.SecurityUtils.verifyPin(enteredPin, "1234")
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_NAME)
            .remove(KEY_ROLE)
            .remove(KEY_PHONE)
            .remove(KEY_PIN)
            .remove(KEY_ACTIVE)
            .apply()
        _currentUser.value = null
    }

    suspend fun refreshWithDb(repository: BillingRepository) {
        val adminPins = repository.getActiveAdminPins()
        syncCachedAdminPins(adminPins)

        val current = _currentUser.value ?: return
        val fresh = repository.getStaffById(current.id)
        if (fresh != null && fresh.isActive) {
            saveSession(fresh)
        } else if (fresh != null && !fresh.isActive) {
            // User deactivated by admin
            clearSession()
        }
    }

    val isLoggedIn: Boolean
        get() = _currentUser.value != null

    val isAdmin: Boolean
        get() = _currentUser.value?.role?.equals("ADMIN", ignoreCase = true) == true

    val isCashier: Boolean
        get() = _currentUser.value?.role?.equals("KASIR", ignoreCase = true) == true

    val isTechnician: Boolean
        get() = _currentUser.value?.role?.equals("TEKNISI", ignoreCase = true) == true

    private fun loadThemeMode(): AppThemeMode {
        val saved = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        return when (saved) {
            "ARGON" -> AppThemeMode.LIGHT
            "ARGON_DARK" -> AppThemeMode.DARK
            else -> try {
                AppThemeMode.valueOf(saved)
            } catch (e: Exception) {
                AppThemeMode.SYSTEM
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    private fun loadThemeStyle(): AppThemeStyle {
        val savedStyle = prefs.getString(KEY_THEME_STYLE, null)
        if (!savedStyle.isNullOrBlank()) {
            if (savedStyle == "ROYAL_CLASSIC") {
                return AppThemeStyle.CARBON_VERMILION
            }
            return try {
                AppThemeStyle.valueOf(savedStyle)
            } catch (_: Exception) {
                AppThemeStyle.EDITORIAL_EMERALD
            }
        }
        val legacyMode = prefs.getString(KEY_THEME_MODE, null)
        return when (legacyMode) {
            "ARGON", "ARGON_DARK" -> AppThemeStyle.ARGON
            "LIQUID_GLASS" -> AppThemeStyle.LIQUID_GLASS
            else -> AppThemeStyle.EDITORIAL_EMERALD
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.edit().putString(KEY_THEME_STYLE, style.name).apply()
        _themeStyle.value = style
    }

    companion object {
        private const val KEY_ID = "staff_id"
        private const val KEY_USERNAME = "staff_username"
        private const val KEY_NAME = "staff_name"
        private const val KEY_ROLE = "staff_role"
        private const val KEY_PHONE = "staff_phone"
        private const val KEY_PIN = "staff_pin"
        private const val KEY_ACTIVE = "staff_is_active"
        private const val KEY_CACHED_ADMIN_PIN_HASH = "cached_admin_pin_hash"
        private const val KEY_CACHED_ADMIN_PIN_HASHES = "cached_admin_pin_hashes"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_THEME_STYLE = "app_theme_style"
    }
}
