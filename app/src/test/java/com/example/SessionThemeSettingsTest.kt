package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AppThemeMode
import com.example.data.auth.AppThemeStyle
import com.example.data.auth.SessionManager
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SessionThemeSettingsTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("billingku_auth_session", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `defaults to Editorial Emerald style and System brightness mode`() {
        val manager = SessionManager(context)
        assertEquals(AppThemeStyle.EDITORIAL_EMERALD, manager.themeStyle.value)
        assertEquals(AppThemeMode.SYSTEM, manager.themeMode.value)
    }

    @Test
    fun `persists selected theme style and brightness mode independently`() {
        val manager = SessionManager(context)
        manager.setThemeStyle(AppThemeStyle.LIQUID_GLASS)
        manager.setThemeMode(AppThemeMode.DARK)

        val reloaded = SessionManager(context)
        assertEquals(AppThemeStyle.LIQUID_GLASS, reloaded.themeStyle.value)
        assertEquals(AppThemeMode.DARK, reloaded.themeMode.value)

        reloaded.setThemeStyle(AppThemeStyle.ARGON)
        reloaded.setThemeMode(AppThemeMode.LIGHT)

        val reloadedAgain = SessionManager(context)
        assertEquals(AppThemeStyle.ARGON, reloadedAgain.themeStyle.value)
        assertEquals(AppThemeMode.LIGHT, reloadedAgain.themeMode.value)
    }

    @Test
    fun `migrates legacy Argon theme mode preference to Argon theme style`() {
        context.getSharedPreferences("billingku_auth_session", Context.MODE_PRIVATE)
            .edit()
            .putString("app_theme_mode", "ARGON_DARK")
            .commit()

        val manager = SessionManager(context)
        assertEquals(AppThemeStyle.ARGON, manager.themeStyle.value)
        assertEquals(AppThemeMode.DARK, manager.themeMode.value)
    }

    @Test
    fun `migrates legacy Royal Classic theme style preference to Carbon Vermilion`() {
        context.getSharedPreferences("billingku_auth_session", Context.MODE_PRIVATE)
            .edit()
            .putString("app_theme_style", "ROYAL_CLASSIC")
            .commit()

        val manager = SessionManager(context)
        assertEquals(AppThemeStyle.CARBON_VERMILION, manager.themeStyle.value)
    }
}
