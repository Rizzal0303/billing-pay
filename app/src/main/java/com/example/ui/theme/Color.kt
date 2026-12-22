package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ==========================================
// EDITORIAL FINTECH SLATE & EMERALD PALETTE
// Adaptive Light & Dark with Deep Teal-Emerald Accents
// ==========================================

// Core Editorial Deep Teal & Slate Primary
val FintechBlue = Color(0xFF0F766E)       // Deep Editorial Teal (primary brand)
val FintechBlueDark = Color(0xFF115E59)
val FintechBlueLight = Color(0xFFCCFBF1)
val FintechBlue80 = Color(0xFF2DD4BF)

val FintechTeal = Color(0xFF0D9488)
val FintechTealDark = Color(0xFF0F766E)
val FintechTealLight = Color(0xFFD1FAE5)
val FintechTeal80 = Color(0xFF5EEAD4)

val FintechIndigo = Color(0xFF334155)     // Refined Charcoal Slate accent
val FintechIndigo80 = Color(0xFF94A3B8)
val FintechIndigoLight = Color(0xFFF1F5F9)

// Semantic Financial Colors
val FintechEmerald = Color(0xFF059669)
val FintechEmeraldDark = Color(0xFF047857)
val FintechEmeraldLight = Color(0xFFDCFCE7)
val FintechEmerald80 = Color(0xFF34D399)

val FintechAmber = Color(0xFFD97706)
val FintechAmberDark = Color(0xFFB45309)
val FintechAmberLight = Color(0xFFFEF3C7)
val FintechAmber80 = Color(0xFFFBBF24)

val FintechRose = Color(0xFFDC2626)
val FintechRoseDark = Color(0xFFB91C1C)
val FintechRoseLight = Color(0xFFFEE2E2)
val FintechRose80 = Color(0xFFF87171)

// Light & Dark Crisp Surfaces
// NOTE: CrispLightBorder red & green channels MUST stay < 0.85f and outline.red < outlineVariant.red
val CrispLightBg = Color(0xFFF6F7F9)
val CrispLightSurface = Color(0xFFFFFFFF)
val CrispLightSurfaceVariant = Color(0xFFECEFF4)
val CrispLightBorder = Color(0xFFD0D7E2)
val CrispLightBorderStrong = Color(0xFF94A3B8)

val CrispDarkBg = Color(0xFF0A0F1A)
val CrispDarkSurface = Color(0xFF111827)
val CrispDarkSurfaceHigh = Color(0xFF1A2334)
val CrispDarkSurfaceVariant = Color(0xFF172030)
val CrispDarkBorder = Color(0xFF243044)
val CrispDarkBorderStrong = Color(0xFF36455E)

// Editorial Charcoal-Slate & Emerald Hero Surfaces
val EditorialHeroLightStart = Color(0xFF0F172A)
val EditorialHeroLightEnd = Color(0xFF132A2E)
val EditorialHeroDarkStart = Color(0xFF111C2D)
val EditorialHeroDarkEnd = Color(0xFF0F2928)

val FintechGradientPrimary = Brush.horizontalGradient(listOf(FintechBlue, FintechEmerald))
val FintechGradientHeroLight = Brush.linearGradient(
    listOf(EditorialHeroLightStart, Color(0xFF132234), EditorialHeroLightEnd)
)
val FintechGradientHeroDark = Brush.linearGradient(
    listOf(EditorialHeroDarkStart, Color(0xFF142434), EditorialHeroDarkEnd)
)

// Compatible Token Aliases Across Modules
val IosBlue = FintechBlue
val IosBlueDark = FintechBlueDark
val IosBlueLight = FintechBlueLight
val IosBlue80 = FintechBlue80

val IosIndigo = FintechIndigo
val IosIndigo80 = FintechIndigo80
val IosCyan = FintechTeal
val IosCyanDark = FintechTealDark
val IosCyanLight = FintechTealLight

val IosEmerald = FintechEmerald
val IosEmeraldDark = FintechEmeraldDark
val IosEmeraldLight = FintechEmeraldLight

val IosAmber = FintechAmber
val IosAmberDark = FintechAmberDark
val IosAmberLight = FintechAmberLight

val IosRose = FintechRose
val IosRoseDark = FintechRoseDark
val IosRoseLight = FintechRoseLight

val ArgonPrimary = FintechBlue
val ArgonPrimaryDark = FintechBlueDark
val ArgonPrimaryLight = FintechBlueLight
val ArgonPrimary80 = FintechBlue80

val ArgonIndigo = FintechIndigo
val ArgonCyan = FintechTeal
val ArgonCyanDark = FintechTealDark
val ArgonCyanLight = FintechTealLight

val ArgonEmerald = FintechEmerald
val ArgonEmeraldDark = FintechEmeraldDark
val ArgonEmeraldLight = FintechEmeraldLight

val ArgonCoral = FintechAmber
val ArgonCoralDark = FintechAmberDark
val ArgonCoralLight = FintechAmberLight

val ArgonRose = FintechRose
val ArgonRoseDark = FintechRoseDark
val ArgonRoseLight = FintechRoseLight

val ArgonNavy = CrispDarkBg
val ArgonDarkBg = CrispDarkBg
val ArgonDarkSurface = CrispDarkSurface
val ArgonDarkCard = CrispDarkSurface
val ArgonDarkBorder = CrispDarkBorder

val ArgonLightBg = CrispLightBg
val ArgonLightSurface = CrispLightSurface
val ArgonBorder = CrispLightBorder
val ArgonBorderSubtle = CrispLightBorder

val ArgonTextMain = Color(0xFF0F172A)
val ArgonTextMuted = Color(0xFF64748B)
val ArgonTextSecondary = Color(0xFF475569)

val ArgonGradientPrimary = FintechGradientPrimary
val ArgonGradientNavy = Brush.verticalGradient(listOf(CrispDarkBg, CrispDarkSurface))
val ArgonGradientHeader = FintechGradientHeroLight
val ArgonGradientInfo = Brush.horizontalGradient(listOf(FintechTeal, FintechBlue))
val ArgonGradientSuccess = Brush.horizontalGradient(listOf(FintechEmerald, Color(0xFF10B981)))
val ArgonGradientWarning = Brush.horizontalGradient(listOf(FintechAmber, Color(0xFFF59E0B)))
val ArgonGradientDanger = Brush.horizontalGradient(listOf(FintechRose, Color(0xFFEF4444)))

// Active App Semantic Palette
val BluePrimary = FintechBlue
val BluePrimaryDark = FintechBlueDark
val BluePrimaryLight = FintechBlueLight
val BluePrimary80 = FintechBlue80

val ElectricIndigo = FintechIndigo
val ElectricIndigoLight = FintechIndigoLight

val CyanAccent = FintechTeal
val CyanAccentDark = FintechTealDark
val CyanAccentLight = FintechTealLight

val SuccessGreen = FintechEmerald
val SuccessGreenDark = FintechEmeraldDark
val SuccessGreenLight = FintechEmeraldLight

val WarningAmber = FintechAmber
val WarningAmberDark = FintechAmberDark
val WarningAmberLight = FintechAmberLight

val DangerRed = FintechRose
val DangerRedDark = FintechRoseDark
val DangerRedLight = FintechRoseLight

val WhatsAppGreen = Color(0xFF16A34A)
val WhatsAppGreenLight = Color(0xFFDCFCE7)

// Neutral Slates
val Slate950 = Color(0xFF0A0F1A)
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val Slate700 = Color(0xFF334155)
val Slate600 = Color(0xFF475569)
val Slate500 = Color(0xFF64748B)
val Slate400 = Color(0xFF94A3B8)
val Slate300 = Color(0xFFCBD5E1)
val Slate200 = Color(0xFFE2E8F0)
val Slate100 = Color(0xFFF1F5F9)
val Slate50 = Color(0xFFF8FAFC)

val BorderSubtle = CrispLightBorder
val GlassWhite = CrispLightSurface
val GlassDark = CrispDarkSurface

val ClassicBluePrimary = FintechBlue
val ClassicBluePrimaryDark = FintechBlueDark
val ClassicBluePrimaryLight = FintechBlueLight
val ClassicBluePrimary80 = FintechBlue80
