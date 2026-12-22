package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.auth.AppThemeStyle

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal)
)

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal)
)

val SoraFontFamily = FontFamily(
    Font(R.font.sora, FontWeight.Normal)
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

fun themeDisplayFontFamily(style: AppThemeStyle): FontFamily = when (style) {
    AppThemeStyle.EDITORIAL_EMERALD -> PlusJakartaFontFamily
    AppThemeStyle.ARGON -> OutfitFontFamily
    AppThemeStyle.LIQUID_GLASS -> InterFontFamily
    AppThemeStyle.CARBON_VERMILION -> SpaceGroteskFontFamily
    AppThemeStyle.SUNSET_AMBER -> SoraFontFamily
}

fun themeBodyFontFamily(style: AppThemeStyle): FontFamily = when (style) {
    AppThemeStyle.EDITORIAL_EMERALD -> PlusJakartaFontFamily
    AppThemeStyle.ARGON -> PlusJakartaFontFamily
    AppThemeStyle.LIQUID_GLASS -> InterFontFamily
    AppThemeStyle.CARBON_VERMILION -> InterFontFamily
    AppThemeStyle.SUNSET_AMBER -> PlusJakartaFontFamily
}

fun themeLabelFontFamily(style: AppThemeStyle): FontFamily = when (style) {
    AppThemeStyle.EDITORIAL_EMERALD -> MonoFontFamily
    AppThemeStyle.ARGON -> OutfitFontFamily
    AppThemeStyle.LIQUID_GLASS -> InterFontFamily
    AppThemeStyle.CARBON_VERMILION -> MonoFontFamily
    AppThemeStyle.SUNSET_AMBER -> SoraFontFamily
}

val Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.45).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.25.sp
    )
)

fun resolveThemeTypography(style: AppThemeStyle): Typography {
    val display = themeDisplayFontFamily(style)
    val body = themeBodyFontFamily(style)
    val label = themeLabelFontFamily(style)

    return when (style) {
        AppThemeStyle.EDITORIAL_EMERALD -> Typography.copy(
            displaySmall = Typography.displaySmall.copy(fontFamily = display, letterSpacing = (-0.9).sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = display, letterSpacing = (-0.6).sp),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = display, letterSpacing = (-0.4).sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
            titleMedium = Typography.titleMedium.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = body, lineHeight = 23.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = body, lineHeight = 20.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.55.sp)
        )

        AppThemeStyle.ARGON -> Typography.copy(
            displaySmall = Typography.displaySmall.copy(fontFamily = display, letterSpacing = (-0.7).sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
            headlineSmall = Typography.headlineSmall.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = display, fontWeight = FontWeight.Bold),
            titleMedium = Typography.titleMedium.copy(fontFamily = display, fontWeight = FontWeight.SemiBold),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = body, lineHeight = 22.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = body, lineHeight = 19.sp),
            labelLarge = Typography.labelLarge.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.1.sp),
            labelMedium = Typography.labelMedium.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.65.sp)
        )

        AppThemeStyle.LIQUID_GLASS -> Typography.copy(
            displaySmall = Typography.displaySmall.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
            headlineSmall = Typography.headlineSmall.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.15).sp),
            titleMedium = Typography.titleMedium.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).sp),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = body, lineHeight = 24.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = body, lineHeight = 21.sp),
            labelLarge = Typography.labelLarge.copy(fontFamily = label, fontWeight = FontWeight.SemiBold),
            labelMedium = Typography.labelMedium.copy(fontFamily = label, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = label, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp)
        )

        AppThemeStyle.CARBON_VERMILION -> Typography.copy(
            displaySmall = Typography.displaySmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.0).sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.7).sp),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            headlineSmall = Typography.headlineSmall.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
            titleMedium = Typography.titleMedium.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.15).sp),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = body, lineHeight = 22.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = body, lineHeight = 19.sp),
            labelLarge = Typography.labelLarge.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp),
            labelMedium = Typography.labelMedium.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = label, fontWeight = FontWeight.Bold, letterSpacing = 0.55.sp)
        )

        AppThemeStyle.SUNSET_AMBER -> Typography.copy(
            displaySmall = Typography.displaySmall.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
            headlineLarge = Typography.headlineLarge.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.45).sp),
            headlineMedium = Typography.headlineMedium.copy(fontFamily = display, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            headlineSmall = Typography.headlineSmall.copy(fontFamily = display, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
            titleLarge = Typography.titleLarge.copy(fontFamily = display, fontWeight = FontWeight.Bold),
            titleMedium = Typography.titleMedium.copy(fontFamily = display, fontWeight = FontWeight.SemiBold),
            bodyLarge = Typography.bodyLarge.copy(fontFamily = body, lineHeight = 23.sp),
            bodyMedium = Typography.bodyMedium.copy(fontFamily = body, lineHeight = 20.sp),
            labelLarge = Typography.labelLarge.copy(fontFamily = label, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
            labelMedium = Typography.labelMedium.copy(fontFamily = label, fontWeight = FontWeight.SemiBold, letterSpacing = 0.25.sp),
            labelSmall = Typography.labelSmall.copy(fontFamily = label, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
        )
    }
}
