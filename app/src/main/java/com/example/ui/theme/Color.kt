package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ==================== Static Raw Palette Tokens ====================
// Use these for fixed brand gradients (hero banners with white text) and theme definitions.

// Emerald Accent (Default)
val RawEmeraldLightPrimary = Color(0xFF0F5132)
val RawEmeraldLightSecondary = Color(0xFF198754)
val RawEmeraldLightContainer = Color(0xFFE6F4EC)
val RawEmeraldLightOnContainer = Color(0xFF072719)

val RawEmeraldDarkPrimary = Color(0xFF28A878)
val RawEmeraldDarkSecondary = Color(0xFF34D399)
val RawEmeraldDarkContainer = Color(0xFF133026)
val RawEmeraldDarkOnContainer = Color(0xFFA7F3D0)

// Gold Accent
val RawGoldLightPrimary = Color(0xFFB45309)
val RawGoldLightContainer = Color(0xFFFEF3C7)
val RawGoldLightOnContainer = Color(0xFF78350F)

val RawGoldDarkPrimary = Color(0xFFE8A938)
val RawGoldDarkContainer = Color(0xFF2E2311)
val RawGoldDarkOnContainer = Color(0xFFFDE68A)

// Navy Accent
val RawNavyLightPrimary = Color(0xFF1E3A8A)
val RawNavyLightContainer = Color(0xFFE0ECFF)
val RawNavyLightOnContainer = Color(0xFF0F2155)

val RawNavyDarkPrimary = Color(0xFF5B93F5)
val RawNavyDarkContainer = Color(0xFF162544)
val RawNavyDarkOnContainer = Color(0xFFBFDBFE)

// Shared Gold Accents (Dalil / Highlight / Ornamental)
val RawAntiqueGoldLight = Color(0xFFC67A08)
val RawAntiqueGoldLightContainer = Color(0xFFFEF3C7)
val RawAntiqueGoldLightOnContainer = Color(0xFF8A4B08)

val RawAntiqueGoldDark = Color(0xFFF0B43A)
val RawAntiqueGoldDarkContainer = Color(0xFF2C2313)
val RawAntiqueGoldDarkOnContainer = Color(0xFFF7D070)

// Light Neutrals (Warm Ivory Parchment)
val WarmBackgroundLight = Color(0xFFFAF7F0)
val WarmSurfaceLight = Color(0xFFFFFFFF)
val WarmSurfaceVariantLight = Color(0xFFF2ECE0)
val TextPrimaryLight = Color(0xFF162620)
val TextSecondaryLight = Color(0xFF4D645B)
val BorderLightStatic = Color(0xFFDDD6C7)

// Dark Neutrals (Layered Midnight Emerald Slate)
val DarkBackground = Color(0xFF091310)
val DarkSurface = Color(0xFF101E19)
val DarkSurfaceVariant = Color(0xFF182B24)
val DarkPrimary = RawEmeraldDarkPrimary
val DarkSecondary = RawAntiqueGoldDark
val TextPrimaryDark = Color(0xFFEFF7F3)
val TextSecondaryDark = Color(0xFF9FB8AE)
val BorderDarkStatic = Color(0xFF254036)

// ==================== Adaptive Semantic Color System ====================

@Immutable
data class SadafColors(
    val isDark: Boolean,
    val brandPrimary: Color,
    val brandSecondary: Color,
    val brandSoftContainer: Color,
    val brandOnSoft: Color,
    val goldPrimary: Color,
    val goldSoftContainer: Color,
    val goldOnSoft: Color,
    val errorSoftContainer: Color,
    val errorOnSoft: Color,
    val infoSoftContainer: Color,
    val infoOnSoft: Color,
    val border: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val compassDialBg: Color,
    val compassDialAlignedBg: Color
)

val LightSadafColors = SadafColors(
    isDark = false,
    brandPrimary = RawEmeraldLightPrimary,
    brandSecondary = RawEmeraldLightSecondary,
    brandSoftContainer = RawEmeraldLightContainer,
    brandOnSoft = RawEmeraldLightOnContainer,
    goldPrimary = RawAntiqueGoldLight,
    goldSoftContainer = RawAntiqueGoldLightContainer,
    goldOnSoft = RawAntiqueGoldLightOnContainer,
    errorSoftContainer = Color(0xFFFEE2E2),
    errorOnSoft = Color(0xFFB91C1C),
    infoSoftContainer = Color(0xFFE0F2FE),
    infoOnSoft = Color(0xFF0369A1),
    border = BorderLightStatic,
    heroGradientStart = Color(0xFF0A3A25),
    heroGradientEnd = Color(0xFF16653E),
    compassDialBg = Color(0xFFF6F2E9),
    compassDialAlignedBg = Color(0xFFECFDF5)
)

val DarkSadafColors = SadafColors(
    isDark = true,
    brandPrimary = RawEmeraldDarkPrimary,
    brandSecondary = RawEmeraldDarkSecondary,
    brandSoftContainer = RawEmeraldDarkContainer,
    brandOnSoft = RawEmeraldDarkOnContainer,
    goldPrimary = RawAntiqueGoldDark,
    goldSoftContainer = RawAntiqueGoldDarkContainer,
    goldOnSoft = RawAntiqueGoldDarkOnContainer,
    errorSoftContainer = Color(0xFF3A181D),
    errorOnSoft = Color(0xFFFCA5A5),
    infoSoftContainer = Color(0xFF132A3E),
    infoOnSoft = Color(0xFF7DD3FC),
    border = BorderDarkStatic,
    heroGradientStart = Color(0xFF0C2A1E),
    heroGradientEnd = Color(0xFF154533),
    compassDialBg = Color(0xFF142620),
    compassDialAlignedBg = Color(0xFF133628)
)

val LocalSadafColors = staticCompositionLocalOf { LightSadafColors }

object SadafTheme {
    val colors: SadafColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSadafColors.current
}

// ==================== Adaptive Legacy Token Aliases ====================
// Automatically adapt to Light/Dark mode and selected accent across all screens!

val IslamicGreenPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.brandPrimary

val IslamicGreenSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.brandSecondary

val IslamicGreenLight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.brandSoftContainer

val IslamicGreenDark: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.brandOnSoft

val IslamicGoldPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.goldPrimary

val IslamicGoldLight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.goldSoftContainer

val IslamicGoldDark: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.goldOnSoft

val BorderLight: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.border

val SadafErrorContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.errorSoftContainer

val SadafOnErrorContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.errorOnSoft

val SadafInfoContainer: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalSadafColors.current.infoSoftContainer
