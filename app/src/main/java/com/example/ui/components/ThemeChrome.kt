package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.auth.AppThemeStyle
import com.example.ui.navigation.Screen
import com.example.ui.theme.*

val LocalTopBarOnColoredHeader = compositionLocalOf { false }

/**
 * Top Bar adaptif yang menyesuaikan struktur, bentuk, dan kontras tiap gaya tema:
 * - EDITORIAL_EMERALD: Datar presisi dengan garis pemisah 1.dp
 * - ARGON: Gradien navy-indigo dengan lengkungan lembut di tepi bawah
 * - LIQUID_GLASS: Permukaan kaca semi-transparan dengan garis kilau specular
 * - CARBON_VERMILION: Minimalis menyatu dengan kanvas warm-stone/obsidian tanpa garis pemisah
 * - SUNSET_AMBER: Permukaan hangat dengan pita gradien amber-emas di tepi bawah
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveThemeTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    hasOverlapHeaderBelow: Boolean = false
) {
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors
    val isDark = isAppDarkTheme()

    when (themeStyle) {
        AppThemeStyle.ARGON -> {
            val isSeamless = hasOverlapHeaderBelow && crispColors.useArgonOverlapHeader
            val argonHeaderShape = if (isSeamless) {
                androidx.compose.ui.graphics.RectangleShape
            } else {
                RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
            }
            val headerBrush = Brush.horizontalGradient(
                if (isDark) {
                    listOf(Color(0xFF162447), Color(0xFF1F3060), Color(0xFF312E81))
                } else {
                    listOf(Color(0xFF172B4D), Color(0xFF283C6E), Color(0xFF4353A8))
                }
            )
            val coloredScheme = MaterialTheme.colorScheme.copy(
                onSurface = Color.White,
                onSurfaceVariant = Color.White.copy(alpha = 0.80f),
                surfaceVariant = Color.White.copy(alpha = 0.16f),
                outlineVariant = Color.White.copy(alpha = 0.28f)
            )
            Surface(
                shape = argonHeaderShape,
                color = Color.Transparent,
                shadowElevation = 0.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .then(
                        if (!isSeamless) {
                            Modifier.shadow(
                                elevation = if (isDark) 8.dp else 10.dp,
                                shape = argonHeaderShape,
                                ambientColor = crispColors.shadowColor,
                                spotColor = crispColors.shadowColor
                            )
                        } else Modifier
                    )
                    .clip(argonHeaderShape)
                    .background(headerBrush)
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.055f),
                            radius = size.height * 1.1f,
                            center = Offset(size.width * 0.92f, size.height * 0.15f)
                        )
                        drawCircle(
                            color = Color(0xFF22D3EE).copy(alpha = 0.08f),
                            radius = size.height * 0.72f,
                            center = Offset(size.width * 0.08f, size.height * 0.92f)
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CompositionLocalProvider(LocalTopBarOnColoredHeader provides true) {
                        TopAppBar(
                            title = {
                                MaterialTheme(colorScheme = coloredScheme) {
                                    title()
                                }
                            },
                            navigationIcon = navigationIcon,
                            actions = actions,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent,
                                titleContentColor = Color.White,
                                navigationIconContentColor = Color.White,
                                actionIconContentColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        AppThemeStyle.LIQUID_GLASS -> {
            Box(modifier = modifier.fillMaxWidth()) {
                TopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        AppThemeStyle.CARBON_VERMILION -> {
            Box(modifier = modifier.fillMaxWidth()) {
                TopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        AppThemeStyle.SUNSET_AMBER -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                TopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        AppThemeStyle.EDITORIAL_EMERALD -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
            ) {
                TopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(
                    thickness = 0.65.dp,
                    color = crispColors.borderColor
                )
            }
        }
    }
}

/**
 * Bottom Navigation Bar adaptif dengan struktur berbeda untuk setiap tema:
 * - EDITORIAL_EMERALD: Docked M3 NavigationBar dengan garis atas & pill aktif
 * - ARGON: Floating dock bar membulat dengan bayangan lembut & indikator titik indigo-cyan
 * - LIQUID_GLASS: Floating glass capsule semi-transparan iOS-style dengan specular border & top sheen
 * - CARBON_VERMILION: Kapsul obsidian melayang dengan sorotan tombol oranye vermilion tegas
 * - SUNSET_AMBER: Docked bar dengan indikator squircle & aksen titik hangat
 */
@Composable
fun AdaptiveThemeBottomNavBar(
    items: List<Screen>,
    currentRoute: String?,
    unpaidKasirBillsCount: Int,
    onItemClick: (Screen, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeStyle = LocalThemeStyle.current
    val crispColors = FintechCrispTheme.colors
    val isDark = isAppDarkTheme()

    when (themeStyle) {
        AppThemeStyle.ARGON -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                val argonDockShape = RoundedCornerShape(24.dp)
                Surface(
                    shape = argonDockShape,
                    color = crispColors.dockFill,
                    border = BorderStroke(0.75.dp, crispColors.borderColor),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (isDark) 12.dp else 14.dp,
                            shape = argonDockShape,
                            ambientColor = crispColors.shadowColor,
                            spotColor = crispColors.shadowColor
                        )
                        .testTag("main_bottom_nav")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { screen ->
                            val isSelected = currentRoute?.startsWith(screen.route) == true
                            ArgonNavItem(
                                screen = screen,
                                isSelected = isSelected,
                                unpaidKasirBillsCount = unpaidKasirBillsCount,
                                onClick = { onItemClick(screen, isSelected) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        AppThemeStyle.LIQUID_GLASS -> {
            val capsuleShape = RoundedCornerShape(30.dp)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = capsuleShape,
                    color = crispColors.dockFill,
                    border = BorderStroke(
                        1.1.dp,
                        Brush.linearGradient(
                            listOf(
                                crispColors.specularBorderTop,
                                crispColors.specularBorderMid,
                                crispColors.specularBorderBottom
                            )
                        )
                    ),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (isDark) 12.dp else 10.dp,
                            shape = capsuleShape,
                            ambientColor = crispColors.shadowColor,
                            spotColor = crispColors.shadowColor
                        )
                        .testTag("main_bottom_nav")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    0.0f to crispColors.topSheen.copy(alpha = if (isDark) 0.12f else 0.34f),
                                    0.45f to Color.Transparent,
                                    1.0f to crispColors.ambientGlowSecondary.copy(alpha = 0.12f)
                                )
                            )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (crispColors.topSheen != Color.Transparent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    crispColors.topSheen,
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items.forEach { screen ->
                                    val isSelected = currentRoute?.startsWith(screen.route) == true
                                    LiquidGlassNavItem(
                                        screen = screen,
                                        isSelected = isSelected,
                                        unpaidKasirBillsCount = unpaidKasirBillsCount,
                                        onClick = { onItemClick(screen, isSelected) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AppThemeStyle.CARBON_VERMILION -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = crispColors.dockFill,
                    border = BorderStroke(
                        0.8.dp,
                        if (isDark) Color.White.copy(alpha = 0.11f) else Color(0xFF28282E)
                    ),
                    shadowElevation = if (isDark) 12.dp else 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("main_bottom_nav")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { screen ->
                            val isSelected = currentRoute?.startsWith(screen.route) == true
                            CarbonVermilionNavItem(
                                screen = screen,
                                isSelected = isSelected,
                                unpaidKasirBillsCount = unpaidKasirBillsCount,
                                onClick = { onItemClick(screen, isSelected) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        AppThemeStyle.SUNSET_AMBER -> {
            val sunsetDockShape = RoundedCornerShape(26.dp)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = sunsetDockShape,
                    color = crispColors.dockFill,
                    border = BorderStroke(0.75.dp, crispColors.borderColor),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (isDark) 10.dp else 12.dp,
                            shape = sunsetDockShape,
                            ambientColor = crispColors.shadowColor,
                            spotColor = crispColors.shadowColor
                        )
                        .testTag("main_bottom_nav")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { screen ->
                            val isSelected = currentRoute?.startsWith(screen.route) == true
                            SunsetNavItem(
                                screen = screen,
                                isSelected = isSelected,
                                unpaidKasirBillsCount = unpaidKasirBillsCount,
                                onClick = { onItemClick(screen, isSelected) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        AppThemeStyle.EDITORIAL_EMERALD -> {
            Column(modifier = modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 0.65.dp,
                    color = crispColors.borderColor
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    windowInsets = NavigationBarDefaults.windowInsets,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("main_bottom_nav")
                ) {
                    items.forEach { screen ->
                        val isSelected = currentRoute?.startsWith(screen.route) == true
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { onItemClick(screen, isSelected) },
                            icon = {
                                NavIconWithCashierBadge(
                                    screen = screen,
                                    isSelected = isSelected,
                                    unpaidKasirBillsCount = unpaidKasirBillsCount
                                )
                            },
                            label = {
                                Text(
                                    text = screen.title,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = crispColors.pillActiveBg,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_item_${screen.route}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArgonNavItem(
    screen: Screen,
    isSelected: Boolean,
    unpaidKasirBillsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crispColors = FintechCrispTheme.colors
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "argonNavColor"
    )
    val pillColor by animateColorAsState(
        targetValue = if (isSelected) crispColors.pillActiveBg else Color.Transparent,
        animationSpec = tween(220),
        label = "argonNavBg"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (isSelected) 18.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
        label = "argonIndicatorWidth"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
        label = "argonIconScale"
    )
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(pillColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(vertical = 7.dp, horizontal = 4.dp)
            .testTag("nav_item_${screen.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(modifier = Modifier.scale(iconScale)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                NavIconWithCashierBadge(
                    screen = screen,
                    isSelected = isSelected,
                    unpaidKasirBillsCount = unpaidKasirBillsCount
                )
            }
        }
        Text(
            text = screen.title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
        Box(
            modifier = Modifier
                .size(width = indicatorWidth, height = 2.5.dp)
                .clip(CircleShape)
                .background(if (isSelected) crispColors.secondaryAccent else Color.Transparent)
        )
    }
}

@Composable
private fun LiquidGlassNavItem(
    screen: Screen,
    isSelected: Boolean,
    unpaidKasirBillsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crispColors = FintechCrispTheme.colors
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(240),
        label = "glassNavColor"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) crispColors.pillActiveBg.copy(alpha = 0.88f) else Color.Transparent,
        animationSpec = tween(240),
        label = "glassNavBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.1f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 420f),
        label = "glassIconScale"
    )
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .then(
                if (isSelected) {
                    Modifier.border(0.9.dp, crispColors.pillActiveBorder, RoundedCornerShape(22.dp))
                } else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("nav_item_${screen.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(modifier = Modifier.scale(iconScale)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                NavIconWithCashierBadge(
                    screen = screen,
                    isSelected = isSelected,
                    unpaidKasirBillsCount = unpaidKasirBillsCount
                )
            }
        }
        Text(
            text = screen.title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
private fun CarbonVermilionNavItem(
    screen: Screen,
    isSelected: Boolean,
    unpaidKasirBillsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vermilion = MaterialTheme.colorScheme.primary
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else Color(0xFF8B8B94),
        animationSpec = tween(170),
        label = "carbonNavColor"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) Color.White.copy(alpha = 0.11f) else Color.Transparent,
        animationSpec = tween(170),
        label = "carbonNavPillBg"
    )
    val dotSize by animateDpAsState(
        targetValue = if (isSelected) 5.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 700f),
        label = "carbonDotSize"
    )
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White.copy(alpha = 0.16f)),
                onClick = onClick
            )
            .padding(vertical = 5.dp, horizontal = 4.dp)
            .testTag("nav_item_${screen.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            NavIconWithCashierBadge(
                screen = screen,
                isSelected = isSelected,
                unpaidKasirBillsCount = unpaidKasirBillsCount
            )
        }
        Text(
            text = screen.title,
            fontSize = 9.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(if (isSelected) vermilion else Color.Transparent)
        )
    }
}

@Composable
private fun SunsetNavItem(
    screen: Screen,
    isSelected: Boolean,
    unpaidKasirBillsCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crispColors = FintechCrispTheme.colors
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "sunsetNavColor"
    )
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) crispColors.pillActiveBg else Color.Transparent,
        animationSpec = tween(220),
        label = "sunsetNavBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
        label = "sunsetIconScale"
    )
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(pillBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(vertical = 7.dp, horizontal = 4.dp)
            .testTag("nav_item_${screen.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(modifier = Modifier.scale(iconScale)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                NavIconWithCashierBadge(
                    screen = screen,
                    isSelected = isSelected,
                    unpaidKasirBillsCount = unpaidKasirBillsCount
                )
            }
        }
        Text(
            text = screen.title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
private fun NavIconWithCashierBadge(
    screen: Screen,
    isSelected: Boolean,
    unpaidKasirBillsCount: Int
) {
    val iconVector = if (isSelected) screen.icon else screen.unselectedIcon
    if (screen == Screen.Cashier && unpaidKasirBillsCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = DangerRed,
                    contentColor = Color.White
                ) {
                    Text(
                        text = if (unpaidKasirBillsCount > 99) "99+" else "$unpaidKasirBillsCount",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = screen.title,
                modifier = Modifier.size(21.dp)
            )
        }
    } else {
        Icon(
            imageVector = iconVector,
            contentDescription = screen.title,
            modifier = Modifier.size(21.dp)
        )
    }
}
