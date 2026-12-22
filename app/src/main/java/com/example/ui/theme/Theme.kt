package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.auth.AppThemeMode
import com.example.data.auth.AppThemeStyle

// =========================================================================
// 1. EDITORIAL EMERALD (DEFAULT) COLOR SCHEMES
// =========================================================================

val FintechLightColorScheme = lightColorScheme(
    primary = FintechBlue,
    onPrimary = Color.White,
    primaryContainer = FintechBlueLight,
    onPrimaryContainer = FintechBlueDark,
    secondary = FintechEmerald,
    onSecondary = Color.White,
    secondaryContainer = FintechEmeraldLight,
    onSecondaryContainer = FintechEmeraldDark,
    tertiary = FintechIndigo,
    onTertiary = Color.White,
    tertiaryContainer = FintechIndigoLight,
    onTertiaryContainer = FintechIndigo,
    background = CrispLightBg,
    onBackground = Slate900,
    surface = CrispLightSurface,
    onSurface = Slate900,
    surfaceVariant = CrispLightSurfaceVariant,
    onSurfaceVariant = Slate600,
    outline = CrispLightBorderStrong,
    outlineVariant = CrispLightBorder,
    surfaceContainer = CrispLightSurface,
    surfaceContainerLow = CrispLightBg,
    surfaceContainerHigh = CrispLightSurfaceVariant,
    surfaceContainerHighest = Slate200,
    error = FintechRose,
    errorContainer = FintechRoseLight,
    onError = Color.White,
    onErrorContainer = FintechRoseDark
)

val FintechDarkColorScheme = darkColorScheme(
    primary = FintechBlue80,
    onPrimary = Color(0xFF042420),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = FintechEmerald80,
    onSecondary = Color(0xFF042217),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = FintechIndigo80,
    onTertiary = Color(0xFF0F172A),
    tertiaryContainer = Color(0xFF1E293B),
    onTertiaryContainer = Color(0xFFE2E8F0),
    background = CrispDarkBg,
    onBackground = Slate50,
    surface = CrispDarkSurface,
    onSurface = Slate50,
    surfaceVariant = CrispDarkSurfaceVariant,
    onSurfaceVariant = Slate400,
    outline = CrispDarkBorderStrong,
    outlineVariant = CrispDarkBorder,
    surfaceContainer = CrispDarkSurface,
    surfaceContainerLow = CrispDarkBg,
    surfaceContainerHigh = CrispDarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF233044),
    error = FintechRose80,
    errorContainer = Color(0xFF4C1117),
    onError = Color(0xFF2B0609),
    onErrorContainer = Color(0xFFFECACA)
)

// =========================================================================
// 2. ARGON MODERN COLOR SCHEMES (Indigo-Cyan & Deep Navy)
// =========================================================================

val ArgonLightColorScheme = lightColorScheme(
    primary = Color(0xFF4E62D8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF2E3A8C),
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFF172B4D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDF2F7),
    onTertiaryContainer = Color(0xFF172B4D),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF172B4D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF172B4D),
    surfaceVariant = Color(0xFFEDF1F7),
    onSurfaceVariant = Color(0xFF525F7F),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F5F7),
    surfaceContainerHigh = Color(0xFFEDF1F7),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    error = Color(0xFFF5365C),
    errorContainer = Color(0xFFFFE4EA),
    onError = Color.White,
    onErrorContainer = Color(0xFF9F1239)
)

val ArgonDarkColorScheme = darkColorScheme(
    primary = Color(0xFF818CF8),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = Color(0xFFA5B4FC),
    onTertiary = Color(0xFF1E1B4B),
    tertiaryContainer = Color(0xFF1E293B),
    onTertiaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF172542),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E3256),
    onSurfaceVariant = Color(0xFFA3B3CC),
    outline = Color(0xFF3B5282),
    outlineVariant = Color(0xFF283C63),
    surfaceContainer = Color(0xFF172542),
    surfaceContainerLow = Color(0xFF0F172A),
    surfaceContainerHigh = Color(0xFF1F3154),
    surfaceContainerHighest = Color(0xFF293F69),
    error = Color(0xFFFB7185),
    errorContainer = Color(0xFF4C111D),
    onError = Color(0xFF2D060E),
    onErrorContainer = Color(0xFFFFE4E6)
)

// =========================================================================
// 3. LIQUID GLASS COLOR SCHEMES (Translucent Sky-Teal & Specular Glass)
// =========================================================================

val LiquidGlassLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFF6366F1),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF3730A3),
    background = Color(0xFFEEF6FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF8FBFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE3EEF8),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64A5E8),
    outlineVariant = Color(0xFFAECDF0),
    surfaceContainer = Color(0xFFF8FBFF),
    surfaceContainerLow = Color(0xFFEEF6FC),
    surfaceContainerHigh = Color(0xFFE3EEF8),
    surfaceContainerHighest = Color(0xFFD6E7F6),
    error = FintechRose,
    errorContainer = FintechRoseLight,
    onError = Color.White,
    onErrorContainer = FintechRoseDark
)

val LiquidGlassDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF042133),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042420),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF1E1B4B),
    tertiaryContainer = Color(0xFF2E1065),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF070F1D),
    onBackground = Color(0xFFF0F9FF),
    surface = Color(0xFF101D33),
    onSurface = Color(0xFFF0F9FF),
    surfaceVariant = Color(0xFF162844),
    onSurfaceVariant = Color(0xFF9CC2DE),
    outline = Color(0xFF38BDF8).copy(alpha = 0.48f),
    outlineVariant = Color(0xFF233B5E),
    surfaceContainer = Color(0xFF101D33),
    surfaceContainerLow = Color(0xFF070F1D),
    surfaceContainerHigh = Color(0xFF162844),
    surfaceContainerHighest = Color(0xFF1F3659),
    error = FintechRose80,
    errorContainer = Color(0xFF4C1117),
    onError = Color(0xFF2B0609),
    onErrorContainer = Color(0xFFFECACA)
)

// =========================================================================
// 4. CARBON VERMILION COLOR SCHEMES (Obsidian, Warm Stone & Vermilion)
// =========================================================================

val CarbonVermilionLightColorScheme = lightColorScheme(
    primary = Color(0xFFFF4D15),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDE6),
    onPrimaryContainer = Color(0xFFB32600),
    secondary = Color(0xFF141416),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E7E2),
    onSecondaryContainer = Color(0xFF141416),
    tertiary = Color(0xFF52525B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBEBE6),
    onTertiaryContainer = Color(0xFF27272A),
    background = Color(0xFFF2F2EF),
    onBackground = Color(0xFF111113),
    surface = Color.White,
    onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFE9E9E4),
    onSurfaceVariant = Color(0xFF6B6B70),
    outline = Color(0xFFC4C4BE),
    outlineVariant = Color(0xFFE2E2DC),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color(0xFFF2F2EF),
    surfaceContainerHigh = Color(0xFFE9E9E4),
    surfaceContainerHighest = Color(0xFFDEDED7),
    error = FintechRose,
    errorContainer = FintechRoseLight,
    onError = Color.White,
    onErrorContainer = FintechRoseDark
)

val CarbonVermilionDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF6333),
    onPrimary = Color(0xFF1F0700),
    primaryContainer = Color(0xFF471607),
    onPrimaryContainer = Color(0xFFFFD6C9),
    secondary = Color(0xFFE4E4E0),
    onSecondary = Color(0xFF141416),
    secondaryContainer = Color(0xFF26262B),
    onSecondaryContainer = Color(0xFFF4F4F0),
    tertiary = Color(0xFFA1A1AA),
    onTertiary = Color(0xFF18181B),
    tertiaryContainer = Color(0xFF232328),
    onTertiaryContainer = Color(0xFFE4E4E7),
    background = Color(0xFF0B0B0D),
    onBackground = Color(0xFFF5F5F2),
    surface = Color(0xFF151518),
    onSurface = Color(0xFFF5F5F2),
    surfaceVariant = Color(0xFF202025),
    onSurfaceVariant = Color(0xFFA0A0A6),
    outline = Color(0xFF3E3E46),
    outlineVariant = Color(0xFF2A2A30),
    surfaceContainer = Color(0xFF151518),
    surfaceContainerLow = Color(0xFF0B0B0D),
    surfaceContainerHigh = Color(0xFF1D1D21),
    surfaceContainerHighest = Color(0xFF28282E),
    error = FintechRose80,
    errorContainer = Color(0xFF4C1117),
    onError = Color(0xFF2B0609),
    onErrorContainer = Color(0xFFFECACA)
)

// =========================================================================
// 5. SUNSET GRAPHITE COLOR SCHEMES (Warm Amber & Obsidian Slate)
// =========================================================================

val SunsetLightColorScheme = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF115E59),
    tertiary = Color(0xFF57534E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5F5F4),
    onTertiaryContainer = Color(0xFF292524),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1C1917),
    surface = Color.White,
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFF4EFE8),
    onSurfaceVariant = Color(0xFF57534E),
    outline = Color(0xFFA89F91),
    outlineVariant = Color(0xFFD6CEC2),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color(0xFFFAF8F5),
    surfaceContainerHigh = Color(0xFFF4EFE8),
    surfaceContainerHighest = Color(0xFFE7E0D6),
    error = FintechRose,
    errorContainer = FintechRoseLight,
    onError = Color.White,
    onErrorContainer = FintechRoseDark
)

val SunsetDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF2E1900),
    primaryContainer = Color(0xFF5C2804),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042217),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFFA8A29E),
    onTertiary = Color(0xFF1C1917),
    tertiaryContainer = Color(0xFF292524),
    onTertiaryContainer = Color(0xFFF5F5F4),
    background = Color(0xFF0F0D0C),
    onBackground = Color(0xFFFAF8F5),
    surface = Color(0xFF1A1715),
    onSurface = Color(0xFFFAF8F5),
    surfaceVariant = Color(0xFF25201D),
    onSurfaceVariant = Color(0xFFB5ADA5),
    outline = Color(0xFF4A4038),
    outlineVariant = Color(0xFF362F29),
    surfaceContainer = Color(0xFF1A1715),
    surfaceContainerLow = Color(0xFF0F0D0C),
    surfaceContainerHigh = Color(0xFF26211D),
    surfaceContainerHighest = Color(0xFF332C27),
    error = FintechRose80,
    errorContainer = Color(0xFF4C1117),
    onError = Color(0xFF2B0609),
    onErrorContainer = Color(0xFFFECACA)
)

val FintechShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

fun resolveThemeShapes(style: AppThemeStyle): Shapes = when (style) {
    AppThemeStyle.EDITORIAL_EMERALD -> Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(22.dp)
    )
    AppThemeStyle.ARGON -> Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(26.dp)
    )
    AppThemeStyle.LIQUID_GLASS -> Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(30.dp)
    )
    AppThemeStyle.CARBON_VERMILION -> Shapes(
        extraSmall = RoundedCornerShape(5.dp),
        small = RoundedCornerShape(9.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(22.dp)
    )
    AppThemeStyle.SUNSET_AMBER -> Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(26.dp)
    )
}

@Immutable
data class CrispSurfaceColors(
    val cardFill: Color,
    val containerFill: Color,
    val elevatedFill: Color,
    val dockFill: Color,
    val bottomFadeEdge: Color,
    val borderColor: Color,
    val borderSubtle: Color,
    val specularBorderTop: Color,
    val specularBorderMid: Color,
    val specularBorderBottom: Color,
    val topSheen: Color,
    val shadowColor: Color,
    val pillActiveBg: Color,
    val pillActiveBorder: Color,
    val accentContent: Color,
    val secondaryAccent: Color,
    val successText: Color,
    val warningText: Color,
    val dangerText: Color,
    val backdropBrush: Brush,
    val ambientGlowPrimary: Color,
    val ambientGlowSecondary: Color,
    val heroBrush: Brush,
    val heroBorderColor: Color,
    val heroAccentBrush: Brush,
    val heroDotColor: Color,
    val heroPillBg: Color,
    val heroPillText: Color,
    val cardElevation: Dp,
    val primaryButtonBrush: Brush,
    val primaryButtonText: Color,
    val isGlassStyle: Boolean,
    val cardCornerRadius: Dp,
    val isFloatingNav: Boolean = false,
    val useArgonOverlapHeader: Boolean = false,
    val sectionSpacing: Dp = 14.dp,
    val cardBorderWidth: Dp = 1.dp,
    val shimmerBase: Color = Color(0xFFE2E8F0),
    val shimmerHighlight: Color = Color(0xFFF1F5F9),
    val pressScaleDown: Float = 0.978f,
    val pressDamping: Float = 0.72f,
    val pressStiffness: Float = 520f,
    val transitionDurationMs: Int = 250
)

private fun buildSurfaceColors(style: AppThemeStyle, isDark: Boolean): CrispSurfaceColors {
    return when (style) {
        AppThemeStyle.EDITORIAL_EMERALD -> if (!isDark) {
            CrispSurfaceColors(
                cardFill = CrispLightSurface,
                containerFill = Color(0xFFEEF2F4),
                elevatedFill = CrispLightSurface,
                dockFill = CrispLightSurface.copy(alpha = 0.96f),
                bottomFadeEdge = CrispLightBg,
                borderColor = Color(0xFFDCE3E8),
                borderSubtle = Color(0xFFE7ECF0),
                specularBorderTop = Color(0xFFE4EBEF),
                specularBorderMid = Color(0xFFDCE3E8),
                specularBorderBottom = Color(0xFFCAD5DC),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF0F766E).copy(alpha = 0.08f),
                pillActiveBg = Color(0xFFCCFBF1),
                pillActiveBorder = FintechBlue.copy(alpha = 0.30f),
                accentContent = FintechBlue,
                secondaryAccent = FintechEmerald,
                successText = FintechEmeraldDark,
                warningText = FintechAmberDark,
                dangerText = FintechRoseDark,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFFEDF6F4), Color(0xFFF5F8F9), CrispLightBg)
                ),
                ambientGlowPrimary = FintechTeal.copy(alpha = 0.11f),
                ambientGlowSecondary = FintechEmerald.copy(alpha = 0.07f),
                heroBrush = FintechGradientHeroLight,
                heroBorderColor = Color(0xFF14B8A6).copy(alpha = 0.28f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFF14B8A6), Color(0xFF10B981), Color.Transparent)),
                heroDotColor = Color(0xFF34D399),
                heroPillBg = Color(0xFF14B8A6).copy(alpha = 0.20f),
                heroPillText = Color(0xFF99F6E4),
                cardElevation = 1.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(FintechBlue, FintechEmerald)),
                primaryButtonText = Color.White,
                isGlassStyle = false,
                cardCornerRadius = 16.dp,
                isFloatingNav = false,
                useArgonOverlapHeader = false,
                sectionSpacing = 14.dp,
                cardBorderWidth = 0.8.dp,
                shimmerBase = Color(0xFFDCE6E6),
                shimmerHighlight = Color(0xFFF0F6F5),
                pressScaleDown = 0.982f,
                pressDamping = 0.80f,
                pressStiffness = 480f,
                transitionDurationMs = 260
            )
        } else {
            CrispSurfaceColors(
                cardFill = CrispDarkSurface,
                containerFill = CrispDarkSurfaceVariant,
                elevatedFill = CrispDarkSurfaceHigh,
                dockFill = CrispDarkSurface.copy(alpha = 0.96f),
                bottomFadeEdge = CrispDarkBg,
                borderColor = Color(0xFF1F303F),
                borderSubtle = Color(0xFF182633),
                specularBorderTop = Color(0xFF2B4154),
                specularBorderMid = Color(0xFF1F303F),
                specularBorderBottom = Color(0xFF182633),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF042420).copy(alpha = 0.44f),
                pillActiveBg = Color(0xFF134E4A),
                pillActiveBorder = FintechBlue80.copy(alpha = 0.36f),
                accentContent = FintechBlue80,
                secondaryAccent = FintechEmerald80,
                successText = FintechEmerald80,
                warningText = FintechAmber80,
                dangerText = FintechRose80,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFF09141C), CrispDarkBg, Color(0xFF0A0F1A))
                ),
                ambientGlowPrimary = FintechBlue80.copy(alpha = 0.14f),
                ambientGlowSecondary = FintechEmerald80.copy(alpha = 0.09f),
                heroBrush = FintechGradientHeroDark,
                heroBorderColor = Color(0xFF2DD4BF).copy(alpha = 0.24f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFF2DD4BF), Color(0xFF34D399), Color.Transparent)),
                heroDotColor = Color(0xFF34D399),
                heroPillBg = Color(0xFF14B8A6).copy(alpha = 0.22f),
                heroPillText = Color(0xFF99F6E4),
                cardElevation = 0.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(FintechBlue80, FintechEmerald80)),
                primaryButtonText = Color(0xFF042420),
                isGlassStyle = false,
                cardCornerRadius = 16.dp,
                isFloatingNav = false,
                useArgonOverlapHeader = false,
                sectionSpacing = 14.dp,
                cardBorderWidth = 0.75.dp,
                shimmerBase = Color(0xFF162432),
                shimmerHighlight = Color(0xFF1F3446),
                pressScaleDown = 0.982f,
                pressDamping = 0.80f,
                pressStiffness = 480f,
                transitionDurationMs = 260
            )
        }

        AppThemeStyle.ARGON -> if (!isDark) {
            CrispSurfaceColors(
                cardFill = Color.White,
                containerFill = Color(0xFFEDF1F8),
                elevatedFill = Color.White,
                dockFill = Color.White.copy(alpha = 0.95f),
                bottomFadeEdge = Color(0xFFF3F5FA),
                borderColor = Color(0xFFE3E8F2),
                borderSubtle = Color(0xFFEDF1F7),
                specularBorderTop = Color.White,
                specularBorderMid = Color(0xFFE3E8F2),
                specularBorderBottom = Color(0xFFCBD5E1),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF3F51B5).copy(alpha = 0.14f),
                pillActiveBg = Color(0xFFE0E7FF),
                pillActiveBorder = Color(0xFF5E72E4).copy(alpha = 0.34f),
                accentContent = Color(0xFF4E62D8),
                secondaryAccent = Color(0xFF0EA5E9),
                successText = FintechEmeraldDark,
                warningText = FintechAmberDark,
                dangerText = Color(0xFFBE123C),
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFFEEF2FC), Color(0xFFF4F6FB), Color(0xFFF6F7FB))
                ),
                ambientGlowPrimary = Color(0xFF5E72E4).copy(alpha = 0.13f),
                ambientGlowSecondary = Color(0xFF11CDEF).copy(alpha = 0.09f),
                heroBrush = Brush.linearGradient(listOf(Color(0xFF172B4D), Color(0xFF283C6E), Color(0xFF4353A8))),
                heroBorderColor = Color(0xFF93C5FD).copy(alpha = 0.42f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFF5E72E4), Color(0xFF11CDEF), Color.Transparent)),
                heroDotColor = Color(0xFF22D3EE),
                heroPillBg = Color(0xFF11CDEF).copy(alpha = 0.22f),
                heroPillText = Color(0xFFCFFAFE),
                cardElevation = 6.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFF4E62D8), Color(0xFF0EA5E9))),
                primaryButtonText = Color.White,
                isGlassStyle = false,
                cardCornerRadius = 20.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = true,
                sectionSpacing = 16.dp,
                cardBorderWidth = 0.6.dp,
                shimmerBase = Color(0xFFDFE5F2),
                shimmerHighlight = Color(0xFFF1F4FB),
                pressScaleDown = 0.972f,
                pressDamping = 0.68f,
                pressStiffness = 500f,
                transitionDurationMs = 240
            )
        } else {
            CrispSurfaceColors(
                cardFill = Color(0xFF172542),
                containerFill = Color(0xFF1E3256),
                elevatedFill = Color(0xFF22375E),
                dockFill = Color(0xFF152340).copy(alpha = 0.94f),
                bottomFadeEdge = Color(0xFF0F172A),
                borderColor = Color(0xFF283F68),
                borderSubtle = Color(0xFF203356),
                specularBorderTop = Color(0xFF3E5B94),
                specularBorderMid = Color(0xFF283F68),
                specularBorderBottom = Color(0xFF1E3052),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF1E1B4B).copy(alpha = 0.45f),
                pillActiveBg = Color(0xFF312E81),
                pillActiveBorder = Color(0xFF818CF8).copy(alpha = 0.42f),
                accentContent = Color(0xFF818CF8),
                secondaryAccent = Color(0xFF22D3EE),
                successText = FintechEmerald80,
                warningText = FintechAmber80,
                dangerText = Color(0xFFFB7185),
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFF0E1730), Color(0xFF0F172A), Color(0xFF0C1426))
                ),
                ambientGlowPrimary = Color(0xFF818CF8).copy(alpha = 0.16f),
                ambientGlowSecondary = Color(0xFF22D3EE).copy(alpha = 0.11f),
                heroBrush = Brush.linearGradient(listOf(Color(0xFF162447), Color(0xFF1F3060), Color(0xFF312E81))),
                heroBorderColor = Color(0xFF818CF8).copy(alpha = 0.42f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFF818CF8), Color(0xFF22D3EE), Color.Transparent)),
                heroDotColor = Color(0xFF22D3EE),
                heroPillBg = Color(0xFF22D3EE).copy(alpha = 0.20f),
                heroPillText = Color(0xFFCFFAFE),
                cardElevation = 4.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFF818CF8), Color(0xFF22D3EE))),
                primaryButtonText = Color(0xFF091224),
                isGlassStyle = false,
                cardCornerRadius = 20.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = true,
                sectionSpacing = 16.dp,
                cardBorderWidth = 0.7.dp,
                shimmerBase = Color(0xFF1B2B4A),
                shimmerHighlight = Color(0xFF273E68),
                pressScaleDown = 0.972f,
                pressDamping = 0.68f,
                pressStiffness = 500f,
                transitionDurationMs = 240
            )
        }

        AppThemeStyle.LIQUID_GLASS -> if (!isDark) {
            CrispSurfaceColors(
                cardFill = Color.White.copy(alpha = 0.68f),
                containerFill = Color(0xFFDCEEFB).copy(alpha = 0.56f),
                elevatedFill = Color.White.copy(alpha = 0.88f),
                dockFill = Color.White.copy(alpha = 0.74f),
                bottomFadeEdge = Color(0xFFDCEEFB),
                borderColor = Color(0xFF7DD3FC).copy(alpha = 0.50f),
                borderSubtle = Color(0xFFBAE6FD).copy(alpha = 0.62f),
                specularBorderTop = Color.White.copy(alpha = 0.98f),
                specularBorderMid = Color(0xFFBAE6FD).copy(alpha = 0.68f),
                specularBorderBottom = Color(0xFF7DD3FC).copy(alpha = 0.42f),
                topSheen = Color.White.copy(alpha = 0.92f),
                shadowColor = Color(0xFF0284C7).copy(alpha = 0.14f),
                pillActiveBg = Color(0xFFE0F2FE).copy(alpha = 0.90f),
                pillActiveBorder = Color(0xFF0284C7).copy(alpha = 0.42f),
                accentContent = Color(0xFF0284C7),
                secondaryAccent = Color(0xFF0D9488),
                successText = FintechEmeraldDark,
                warningText = FintechAmberDark,
                dangerText = FintechRoseDark,
                backdropBrush = Brush.linearGradient(
                    listOf(Color(0xFFD0ECFE), Color(0xFFDFF7F9), Color(0xFFE6EAFF))
                ),
                ambientGlowPrimary = Color(0xFF38BDF8).copy(alpha = 0.28f),
                ambientGlowSecondary = Color(0xFF2DD4BF).copy(alpha = 0.22f),
                heroBrush = Brush.linearGradient(
                    listOf(
                        Color(0xFF0A4D80).copy(alpha = 0.90f),
                        Color(0xFF0B6894).copy(alpha = 0.86f),
                        Color(0xFF0D7E8C).copy(alpha = 0.84f)
                    )
                ),
                heroBorderColor = Color.White.copy(alpha = 0.78f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFFBAE6FD), Color(0xFF99F6E4), Color.Transparent)),
                heroDotColor = Color(0xFF7DD3FC),
                heroPillBg = Color.White.copy(alpha = 0.22f),
                heroPillText = Color.White,
                cardElevation = 0.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF0D9488))),
                primaryButtonText = Color.White,
                isGlassStyle = true,
                cardCornerRadius = 24.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 18.dp,
                cardBorderWidth = 1.dp,
                shimmerBase = Color(0xFFD4E9F7),
                shimmerHighlight = Color(0xFFF0F9FF),
                pressScaleDown = 0.964f,
                pressDamping = 0.58f,
                pressStiffness = 430f,
                transitionDurationMs = 300
            )
        } else {
            CrispSurfaceColors(
                cardFill = Color(0xFF10203A).copy(alpha = 0.64f),
                containerFill = Color(0xFF162B4B).copy(alpha = 0.62f),
                elevatedFill = Color(0xFF193053).copy(alpha = 0.82f),
                dockFill = Color(0xFF0D1B32).copy(alpha = 0.76f),
                bottomFadeEdge = Color(0xFF070F1D),
                borderColor = Color(0xFF38BDF8).copy(alpha = 0.28f),
                borderSubtle = Color(0xFF38BDF8).copy(alpha = 0.18f),
                specularBorderTop = Color.White.copy(alpha = 0.36f),
                specularBorderMid = Color(0xFF38BDF8).copy(alpha = 0.24f),
                specularBorderBottom = Color(0xFF2DD4BF).copy(alpha = 0.14f),
                topSheen = Color.White.copy(alpha = 0.20f),
                shadowColor = Color(0xFF0284C7).copy(alpha = 0.28f),
                pillActiveBg = Color(0xFF0C4A6E).copy(alpha = 0.86f),
                pillActiveBorder = Color(0xFF38BDF8).copy(alpha = 0.48f),
                accentContent = Color(0xFF38BDF8),
                secondaryAccent = Color(0xFF2DD4BF),
                successText = FintechEmerald80,
                warningText = FintechAmber80,
                dangerText = FintechRose80,
                backdropBrush = Brush.linearGradient(
                    listOf(Color(0xFF050D1A), Color(0xFF08172B), Color(0xFF0B2032))
                ),
                ambientGlowPrimary = Color(0xFF38BDF8).copy(alpha = 0.26f),
                ambientGlowSecondary = Color(0xFF2DD4BF).copy(alpha = 0.19f),
                heroBrush = Brush.linearGradient(
                    listOf(
                        Color(0xFF0E325C).copy(alpha = 0.88f),
                        Color(0xFF104973).copy(alpha = 0.84f),
                        Color(0xFF0E5E70).copy(alpha = 0.82f)
                    )
                ),
                heroBorderColor = Color(0xFF7DD3FC).copy(alpha = 0.50f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFF7DD3FC), Color(0xFF5EEAD4), Color.Transparent)),
                heroDotColor = Color(0xFF38BDF8),
                heroPillBg = Color(0xFF38BDF8).copy(alpha = 0.24f),
                heroPillText = Color(0xFFE0F2FE),
                cardElevation = 0.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF2DD4BF))),
                primaryButtonText = Color(0xFF042133),
                isGlassStyle = true,
                cardCornerRadius = 24.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 18.dp,
                cardBorderWidth = 1.dp,
                shimmerBase = Color(0xFF112640),
                shimmerHighlight = Color(0xFF1B3A5E),
                pressScaleDown = 0.964f,
                pressDamping = 0.58f,
                pressStiffness = 430f,
                transitionDurationMs = 300
            )
        }

        AppThemeStyle.CARBON_VERMILION -> if (!isDark) {
            CrispSurfaceColors(
                cardFill = Color.White,
                containerFill = Color(0xFFE9E9E3),
                elevatedFill = Color.White,
                dockFill = Color(0xFF121215),
                bottomFadeEdge = Color(0xFFF2F2EF),
                borderColor = Color(0xFFE6E6DF),
                borderSubtle = Color(0xFFECECE7),
                specularBorderTop = Color.White,
                specularBorderMid = Color(0xFFE6E6DF),
                specularBorderBottom = Color(0xFFDADAD3),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF111113).copy(alpha = 0.08f),
                pillActiveBg = Color(0xFF121215),
                pillActiveBorder = Color(0xFF121215),
                accentContent = Color(0xFFFF4D15),
                secondaryAccent = Color(0xFF141416),
                successText = FintechEmeraldDark,
                warningText = FintechAmberDark,
                dangerText = FintechRoseDark,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFFEFEEEA), Color(0xFFF3F3F0), Color(0xFFEFEFEA))
                ),
                ambientGlowPrimary = Color(0xFFFF4D15).copy(alpha = 0.06f),
                ambientGlowSecondary = Color(0xFF18181B).copy(alpha = 0.04f),
                heroBrush = Brush.linearGradient(
                    listOf(Color(0xFF0D0D0F), Color(0xFF151519), Color(0xFF1D1A1A))
                ),
                heroBorderColor = Color(0xFF2B2B31),
                heroAccentBrush = Brush.horizontalGradient(
                    listOf(Color(0xFFFF4D15), Color(0xFFFF7A45), Color.Transparent)
                ),
                heroDotColor = Color(0xFFFF4D15),
                heroPillBg = Color(0xFFFF4D15).copy(alpha = 0.22f),
                heroPillText = Color(0xFFFFB89E),
                cardElevation = 1.5.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFFFF4D15), Color(0xFFFF6B35))),
                primaryButtonText = Color.White,
                isGlassStyle = false,
                cardCornerRadius = 16.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 14.dp,
                cardBorderWidth = 0.dp,
                shimmerBase = Color(0xFFE4E4DD),
                shimmerHighlight = Color(0xFFF5F5F1),
                pressScaleDown = 0.976f,
                pressDamping = 0.88f,
                pressStiffness = 700f,
                transitionDurationMs = 190
            )
        } else {
            CrispSurfaceColors(
                cardFill = Color(0xFF16161A),
                containerFill = Color(0xFF202026),
                elevatedFill = Color(0xFF1F1F25),
                dockFill = Color(0xFF19191E),
                bottomFadeEdge = Color(0xFF0B0B0D),
                borderColor = Color(0xFF27272E),
                borderSubtle = Color(0xFF1F1F24),
                specularBorderTop = Color(0xFF34343C),
                specularBorderMid = Color(0xFF27272E),
                specularBorderBottom = Color(0xFF1F1F24),
                topSheen = Color.Transparent,
                shadowColor = Color.Black.copy(alpha = 0.45f),
                pillActiveBg = Color(0xFFFF6333),
                pillActiveBorder = Color(0xFFFF6333).copy(alpha = 0.46f),
                accentContent = Color(0xFFFF6333),
                secondaryAccent = Color(0xFFE4E4E0),
                successText = FintechEmerald80,
                warningText = FintechAmber80,
                dangerText = FintechRose80,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFF100F12), Color(0xFF0B0B0D), Color(0xFF09090B))
                ),
                ambientGlowPrimary = Color(0xFFFF6333).copy(alpha = 0.10f),
                ambientGlowSecondary = Color(0xFFFFFFFF).copy(alpha = 0.03f),
                heroBrush = Brush.linearGradient(
                    listOf(Color(0xFF15151A), Color(0xFF1C1C22), Color(0xFF251E1D))
                ),
                heroBorderColor = Color(0xFFFF6333).copy(alpha = 0.30f),
                heroAccentBrush = Brush.horizontalGradient(
                    listOf(Color(0xFFFF6333), Color(0xFFFF8F66), Color.Transparent)
                ),
                heroDotColor = Color(0xFFFF6333),
                heroPillBg = Color(0xFFFF6333).copy(alpha = 0.22f),
                heroPillText = Color(0xFFFFD0BF),
                cardElevation = 0.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFFFF6333), Color(0xFFFF7F50))),
                primaryButtonText = Color(0xFF1F0700),
                isGlassStyle = false,
                cardCornerRadius = 16.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 14.dp,
                cardBorderWidth = 0.6.dp,
                shimmerBase = Color(0xFF1C1C21),
                shimmerHighlight = Color(0xFF2A2A32),
                pressScaleDown = 0.976f,
                pressDamping = 0.88f,
                pressStiffness = 700f,
                transitionDurationMs = 190
            )
        }

        AppThemeStyle.SUNSET_AMBER -> if (!isDark) {
            CrispSurfaceColors(
                cardFill = Color(0xFFFFFEFC),
                containerFill = Color(0xFFF5EEE5),
                elevatedFill = Color.White,
                dockFill = Color(0xFFFFFEFC).copy(alpha = 0.95f),
                bottomFadeEdge = Color(0xFFFAF6F0),
                borderColor = Color(0xFFEDE4D7),
                borderSubtle = Color(0xFFF3ECE2),
                specularBorderTop = Color.White,
                specularBorderMid = Color(0xFFEDE4D7),
                specularBorderBottom = Color(0xFFDFD3C3),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFFB45309).copy(alpha = 0.11f),
                pillActiveBg = Color(0xFFFEF3C7),
                pillActiveBorder = Color(0xFFB45309).copy(alpha = 0.30f),
                accentContent = Color(0xFFB45309),
                secondaryAccent = Color(0xFF0F766E),
                successText = FintechEmeraldDark,
                warningText = Color(0xFFB45309),
                dangerText = FintechRoseDark,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFFFCF2E4), Color(0xFFFAF6F0), Color(0xFFF8F4EE))
                ),
                ambientGlowPrimary = Color(0xFFF59E0B).copy(alpha = 0.16f),
                ambientGlowSecondary = Color(0xFFFB923C).copy(alpha = 0.12f),
                heroBrush = Brush.linearGradient(listOf(Color(0xFF1F1A17), Color(0xFF33261C), Color(0xFF4D2308))),
                heroBorderColor = Color(0xFFF59E0B).copy(alpha = 0.32f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFFB923C), Color.Transparent)),
                heroDotColor = Color(0xFFFBBF24),
                heroPillBg = Color(0xFFF59E0B).copy(alpha = 0.24f),
                heroPillText = Color(0xFFFEF3C7),
                cardElevation = 3.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFFB45309), Color(0xFFD97706))),
                primaryButtonText = Color.White,
                isGlassStyle = false,
                cardCornerRadius = 21.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 16.dp,
                cardBorderWidth = 0.6.dp,
                shimmerBase = Color(0xFFEDE3D4),
                shimmerHighlight = Color(0xFFFAF5EC),
                pressScaleDown = 0.974f,
                pressDamping = 0.70f,
                pressStiffness = 460f,
                transitionDurationMs = 270
            )
        } else {
            CrispSurfaceColors(
                cardFill = Color(0xFF1B1714),
                containerFill = Color(0xFF26201B),
                elevatedFill = Color(0xFF28211C),
                dockFill = Color(0xFF1D1814).copy(alpha = 0.94f),
                bottomFadeEdge = Color(0xFF0F0D0B),
                borderColor = Color(0xFF352D26),
                borderSubtle = Color(0xFF29221C),
                specularBorderTop = Color(0xFF4A3E33),
                specularBorderMid = Color(0xFF352D26),
                specularBorderBottom = Color(0xFF29221C),
                topSheen = Color.Transparent,
                shadowColor = Color(0xFF451A03).copy(alpha = 0.42f),
                pillActiveBg = Color(0xFF5C2804),
                pillActiveBorder = Color(0xFFFBBF24).copy(alpha = 0.40f),
                accentContent = Color(0xFFFBBF24),
                secondaryAccent = Color(0xFF34D399),
                successText = FintechEmerald80,
                warningText = Color(0xFFFBBF24),
                dangerText = FintechRose80,
                backdropBrush = Brush.verticalGradient(
                    listOf(Color(0xFF17110C), Color(0xFF0F0D0B), Color(0xFF0C0A09))
                ),
                ambientGlowPrimary = Color(0xFFFBBF24).copy(alpha = 0.14f),
                ambientGlowSecondary = Color(0xFFFB923C).copy(alpha = 0.10f),
                heroBrush = Brush.linearGradient(listOf(Color(0xFF1F1A17), Color(0xFF332418), Color(0xFF502307))),
                heroBorderColor = Color(0xFFFBBF24).copy(alpha = 0.28f),
                heroAccentBrush = Brush.horizontalGradient(listOf(Color(0xFFFBBF24), Color(0xFFFB923C), Color.Transparent)),
                heroDotColor = Color(0xFFFBBF24),
                heroPillBg = Color(0xFFFBBF24).copy(alpha = 0.22f),
                heroPillText = Color(0xFFFEF3C7),
                cardElevation = 2.dp,
                primaryButtonBrush = Brush.horizontalGradient(listOf(Color(0xFFFBBF24), Color(0xFFFB923C))),
                primaryButtonText = Color(0xFF2E1900),
                isGlassStyle = false,
                cardCornerRadius = 21.dp,
                isFloatingNav = true,
                useArgonOverlapHeader = false,
                sectionSpacing = 16.dp,
                cardBorderWidth = 0.65.dp,
                shimmerBase = Color(0xFF241E1A),
                shimmerHighlight = Color(0xFF362D26),
                pressScaleDown = 0.974f,
                pressDamping = 0.70f,
                pressStiffness = 460f,
                transitionDurationMs = 270
            )
        }
    }
}

fun resolveCrispSurfaceColors(style: AppThemeStyle, isDark: Boolean): CrispSurfaceColors =
    buildSurfaceColors(style, isDark)

fun resolveColorScheme(style: AppThemeStyle, isDark: Boolean): ColorScheme {
    return when (style) {
        AppThemeStyle.EDITORIAL_EMERALD -> if (isDark) FintechDarkColorScheme else FintechLightColorScheme
        AppThemeStyle.ARGON -> if (isDark) ArgonDarkColorScheme else ArgonLightColorScheme
        AppThemeStyle.LIQUID_GLASS -> if (isDark) LiquidGlassDarkColorScheme else LiquidGlassLightColorScheme
        AppThemeStyle.CARBON_VERMILION -> if (isDark) CarbonVermilionDarkColorScheme else CarbonVermilionLightColorScheme
        AppThemeStyle.SUNSET_AMBER -> if (isDark) SunsetDarkColorScheme else SunsetLightColorScheme
    }
}

// Backwards-compatible aliases
typealias LiquidGlassColors = CrispSurfaceColors

val LocalThemeMode = staticCompositionLocalOf { AppThemeMode.SYSTEM }
val LocalThemeStyle = staticCompositionLocalOf { AppThemeStyle.EDITORIAL_EMERALD }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalCrispSurfaceColors = staticCompositionLocalOf {
    buildSurfaceColors(AppThemeStyle.EDITORIAL_EMERALD, false)
}
val LocalLiquidGlassColors = LocalCrispSurfaceColors

object FintechCrispTheme {
    val colors: CrispSurfaceColors
        @Composable get() = LocalCrispSurfaceColors.current
}

object LiquidGlassTheme {
    val colors: CrispSurfaceColors
        @Composable get() = LocalCrispSurfaceColors.current
}

@Composable
fun isAppDarkTheme(): Boolean = LocalIsDarkTheme.current

@Composable
fun isAppInDarkTheme(): Boolean = LocalIsDarkTheme.current

@Composable
fun MyApplicationTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    themeStyle: AppThemeStyle = AppThemeStyle.EDITORIAL_EMERALD,
    darkTheme: Boolean? = null,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = darkTheme ?: when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val targetColorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            else -> resolveColorScheme(themeStyle, isDark)
        }

    val targetCrispColors = buildSurfaceColors(themeStyle, isDark)
    val animSpec = tween<Color>(durationMillis = targetCrispColors.transitionDurationMs)

    val animPrimary by animateColorAsState(targetColorScheme.primary, animSpec, label = "themePrimary")
    val animOnPrimary by animateColorAsState(targetColorScheme.onPrimary, animSpec, label = "themeOnPrimary")
    val animPrimaryContainer by animateColorAsState(targetColorScheme.primaryContainer, animSpec, label = "themePrimaryContainer")
    val animOnPrimaryContainer by animateColorAsState(targetColorScheme.onPrimaryContainer, animSpec, label = "themeOnPrimaryContainer")
    val animSecondary by animateColorAsState(targetColorScheme.secondary, animSpec, label = "themeSecondary")
    val animBackground by animateColorAsState(targetColorScheme.background, animSpec, label = "themeBg")
    val animOnBackground by animateColorAsState(targetColorScheme.onBackground, animSpec, label = "themeOnBg")
    val animSurface by animateColorAsState(targetColorScheme.surface, animSpec, label = "themeSurface")
    val animOnSurface by animateColorAsState(targetColorScheme.onSurface, animSpec, label = "themeOnSurface")
    val animSurfaceVariant by animateColorAsState(targetColorScheme.surfaceVariant, animSpec, label = "themeSurfaceVariant")
    val animOnSurfaceVariant by animateColorAsState(targetColorScheme.onSurfaceVariant, animSpec, label = "themeOnSurfaceVariant")
    val animOutline by animateColorAsState(targetColorScheme.outline, animSpec, label = "themeOutline")
    val animOutlineVariant by animateColorAsState(targetColorScheme.outlineVariant, animSpec, label = "themeOutlineVariant")

    val colorScheme = targetColorScheme.copy(
        primary = animPrimary,
        onPrimary = animOnPrimary,
        primaryContainer = animPrimaryContainer,
        onPrimaryContainer = animOnPrimaryContainer,
        secondary = animSecondary,
        background = animBackground,
        onBackground = animOnBackground,
        surface = animSurface,
        onSurface = animOnSurface,
        surfaceVariant = animSurfaceVariant,
        onSurfaceVariant = animOnSurfaceVariant,
        outline = animOutline,
        outlineVariant = animOutlineVariant
    )

    val animCardFill by animateColorAsState(targetCrispColors.cardFill, animSpec, label = "crispCardFill")
    val animContainerFill by animateColorAsState(targetCrispColors.containerFill, animSpec, label = "crispContainerFill")
    val animDockFill by animateColorAsState(targetCrispColors.dockFill, animSpec, label = "crispDockFill")
    val animBorderColor by animateColorAsState(targetCrispColors.borderColor, animSpec, label = "crispBorder")
    val animGlowPrimary by animateColorAsState(targetCrispColors.ambientGlowPrimary, animSpec, label = "crispGlow1")
    val animGlowSecondary by animateColorAsState(targetCrispColors.ambientGlowSecondary, animSpec, label = "crispGlow2")

    val crispColors = targetCrispColors.copy(
        cardFill = animCardFill,
        containerFill = animContainerFill,
        dockFill = animDockFill,
        borderColor = animBorderColor,
        ambientGlowPrimary = animGlowPrimary,
        ambientGlowSecondary = animGlowSecondary
    )

    CompositionLocalProvider(
        LocalThemeMode provides themeMode,
        LocalThemeStyle provides themeStyle,
        LocalIsDarkTheme provides isDark,
        LocalCrispSurfaceColors provides crispColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = resolveThemeTypography(themeStyle),
            shapes = resolveThemeShapes(themeStyle),
            content = content
        )
    }
}
