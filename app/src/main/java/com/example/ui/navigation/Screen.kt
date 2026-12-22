package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val unselectedIcon: ImageVector = icon
) {
    object Dashboard : Screen(
        route = "dashboard",
        title = "Dashboard",
        icon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    )
    object Cashier : Screen(
        route = "cashier",
        title = "Kasir POS",
        icon = Icons.Filled.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale
    )
    object Settlement : Screen(
        route = "settlement",
        title = "Setoran",
        icon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet
    )
    object History : Screen(
        route = "history",
        title = "Riwayat",
        icon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    )
    object Customers : Screen(
        route = "customers",
        title = "Pelanggan",
        icon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People
    )
    object Settings : Screen(
        route = "settings",
        title = "Pengaturan",
        icon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
}
