package com.example.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import com.example.ui.theme.FintechCrispTheme

/**
 * Menyimpan status apakah navigasi utama memakai NavigationRail di sisi kiri
 * (tablet/foldable/landscape >= 600.dp) alih-alih bottom NavigationBar.
 */
val LocalUseNavigationRail = staticCompositionLocalOf { false }

/**
 * Menyimpan status apakah bottom NavigationBar sedang tampil di bawah NavHost
 * (bernilai false saat keyboard terbuka, mode teknisi, atau NavigationRail aktif).
 */
val LocalHasVisibleBottomNavBar = staticCompositionLocalOf { false }

/**
 * Menghitung ruang bawah aman untuk konten scrollable.
 * - Jika NavigationRail aktif: memberi ruang untuk system navigation bar + padding.
 * - Jika bottom navbar melayang aktif (Argon / Liquid Glass): memberi ruang agar item terbawah
 *   tetap bebas di atas kapsul navbar saat di-scroll sampai dasar.
 * - Jika bottom navbar docked aktif: layar di atas navbar cukup memakai padding bawah ringkas.
 */
@Composable
fun adaptiveBottomClearance(
    phoneExtra: Dp = 20.dp,
    railExtra: Dp = 24.dp
): Dp {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val useRail = LocalUseNavigationRail.current
    val hasBottomNav = LocalHasVisibleBottomNavBar.current
    val isFloatingNav = FintechCrispTheme.colors.isFloatingNav

    return when {
        useRail -> navBottom + railExtra
        hasBottomNav && isFloatingNav -> navBottom + 92.dp + phoneExtra
        !hasBottomNav -> navBottom + phoneExtra
        else -> phoneExtra
    }
}

/**
 * Menghitung offset bawah untuk elemen mengambang di dalam layar (seperti Floating Action Bar,
 * Toast feedback, dll) agar tidak bertabrakan dengan navbar melayang.
 */
@Composable
fun adaptiveFloatingOverlayBottomOffset(baseDockedBottom: Dp = 14.dp): Dp {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val useRail = LocalUseNavigationRail.current
    val hasBottomNav = LocalHasVisibleBottomNavBar.current
    val isFloatingNav = FintechCrispTheme.colors.isFloatingNav

    return when {
        !useRail && hasBottomNav && isFloatingNav -> navBottom + 86.dp + baseDockedBottom
        useRail || !hasBottomNav -> navBottom + baseDockedBottom
        else -> baseDockedBottom
    }
}
