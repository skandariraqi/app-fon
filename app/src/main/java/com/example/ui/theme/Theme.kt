package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private fun buildLightColorScheme(accentColor: String) = when (accentColor) {
    "gold" -> lightColorScheme(
        primary = RawGoldLightPrimary,
        onPrimary = Color.White,
        primaryContainer = RawGoldLightContainer,
        onPrimaryContainer = RawGoldLightOnContainer,
        secondary = RawEmeraldLightPrimary,
        onSecondary = Color.White,
        secondaryContainer = RawEmeraldLightContainer,
        onSecondaryContainer = RawEmeraldLightOnContainer,
        background = WarmBackgroundLight,
        onBackground = TextPrimaryLight,
        surface = WarmSurfaceLight,
        onSurface = TextPrimaryLight,
        surfaceVariant = WarmSurfaceVariantLight,
        onSurfaceVariant = TextSecondaryLight,
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F3EA),
        surfaceContainer = Color(0xFFF2ECE0),
        surfaceContainerHigh = Color(0xFFEBE4D5),
        surfaceContainerHighest = Color(0xFFE3DAC8),
        outline = BorderLightStatic,
        outlineVariant = Color(0xFFE8E2D5)
    )
    "navy" -> lightColorScheme(
        primary = RawNavyLightPrimary,
        onPrimary = Color.White,
        primaryContainer = RawNavyLightContainer,
        onPrimaryContainer = RawNavyLightOnContainer,
        secondary = RawAntiqueGoldLight,
        onSecondary = Color.White,
        secondaryContainer = RawAntiqueGoldLightContainer,
        onSecondaryContainer = RawAntiqueGoldLightOnContainer,
        background = Color(0xFFF7F9FC),
        onBackground = Color(0xFF101D33),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF101D33),
        surfaceVariant = Color(0xFFEBF0F7),
        onSurfaceVariant = Color(0xFF475773),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF2F5FA),
        surfaceContainer = Color(0xFFEBF0F7),
        surfaceContainerHigh = Color(0xFFE2E8F2),
        surfaceContainerHighest = Color(0xFFD8E0EC),
        outline = Color(0xFFCBD5E1),
        outlineVariant = Color(0xFFE2E8F0)
    )
    else -> lightColorScheme(
        primary = RawEmeraldLightPrimary,
        onPrimary = Color.White,
        primaryContainer = RawEmeraldLightContainer,
        onPrimaryContainer = RawEmeraldLightOnContainer,
        secondary = RawAntiqueGoldLight,
        onSecondary = Color.White,
        secondaryContainer = RawAntiqueGoldLightContainer,
        onSecondaryContainer = RawAntiqueGoldLightOnContainer,
        background = WarmBackgroundLight,
        onBackground = TextPrimaryLight,
        surface = WarmSurfaceLight,
        onSurface = TextPrimaryLight,
        surfaceVariant = WarmSurfaceVariantLight,
        onSurfaceVariant = TextSecondaryLight,
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF7F3EA),
        surfaceContainer = Color(0xFFF2ECE0),
        surfaceContainerHigh = Color(0xFFEBE4D5),
        surfaceContainerHighest = Color(0xFFE3DAC8),
        outline = BorderLightStatic,
        outlineVariant = Color(0xFFE8E2D5)
    )
}

private fun buildDarkColorScheme(accentColor: String) = when (accentColor) {
    "gold" -> darkColorScheme(
        primary = RawGoldDarkPrimary,
        onPrimary = Color(0xFF281900),
        primaryContainer = RawGoldDarkContainer,
        onPrimaryContainer = RawGoldDarkOnContainer,
        secondary = RawEmeraldDarkPrimary,
        onSecondary = Color(0xFF00291A),
        secondaryContainer = RawEmeraldDarkContainer,
        onSecondaryContainer = RawEmeraldDarkOnContainer,
        background = Color(0xFF12100C),
        onBackground = Color(0xFFF6F1E7),
        surface = Color(0xFF1B1711),
        onSurface = Color(0xFFF6F1E7),
        surfaceVariant = Color(0xFF272118),
        onSurfaceVariant = Color(0xFFC0B49E),
        surfaceContainerLowest = Color(0xFF0D0B08),
        surfaceContainerLow = Color(0xFF17140F),
        surfaceContainer = Color(0xFF1F1B14),
        surfaceContainerHigh = Color(0xFF29231A),
        surfaceContainerHighest = Color(0xFF332C21),
        outline = Color(0xFF453B2C),
        outlineVariant = Color(0xFF2F281E)
    )
    "navy" -> darkColorScheme(
        primary = RawNavyDarkPrimary,
        onPrimary = Color(0xFF081B3D),
        primaryContainer = RawNavyDarkContainer,
        onPrimaryContainer = RawNavyDarkOnContainer,
        secondary = RawAntiqueGoldDark,
        onSecondary = Color(0xFF2B1C00),
        secondaryContainer = RawAntiqueGoldDarkContainer,
        onSecondaryContainer = RawAntiqueGoldDarkOnContainer,
        background = Color(0xFF0A101D),
        onBackground = Color(0xFFEEF4FC),
        surface = Color(0xFF111A2C),
        onSurface = Color(0xFFEEF4FC),
        surfaceVariant = Color(0xFF1A2740),
        onSurfaceVariant = Color(0xFF9FB0CC),
        surfaceContainerLowest = Color(0xFF070C16),
        surfaceContainerLow = Color(0xFF0F1727),
        surfaceContainer = Color(0xFF152035),
        surfaceContainerHigh = Color(0xFF1D2B46),
        surfaceContainerHighest = Color(0xFF263656),
        outline = Color(0xFF304468),
        outlineVariant = Color(0xFF1F2F4C)
    )
    else -> darkColorScheme(
        primary = RawEmeraldDarkPrimary,
        onPrimary = Color(0xFF002618),
        primaryContainer = RawEmeraldDarkContainer,
        onPrimaryContainer = RawEmeraldDarkOnContainer,
        secondary = RawAntiqueGoldDark,
        onSecondary = Color(0xFF2B1C00),
        secondaryContainer = RawAntiqueGoldDarkContainer,
        onSecondaryContainer = RawAntiqueGoldDarkOnContainer,
        background = DarkBackground,
        onBackground = TextPrimaryDark,
        surface = DarkSurface,
        onSurface = TextPrimaryDark,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLowest = Color(0xFF060E0B),
        surfaceContainerLow = Color(0xFF0E1A16),
        surfaceContainer = Color(0xFF13231D),
        surfaceContainerHigh = Color(0xFF1A2F27),
        surfaceContainerHighest = Color(0xFF223C32),
        outline = BorderDarkStatic,
        outlineVariant = Color(0xFF1B3028)
    )
}

private fun buildSadafColors(darkTheme: Boolean, accentColor: String): SadafColors {
    return if (darkTheme) {
        when (accentColor) {
            "gold" -> DarkSadafColors.copy(
                brandPrimary = RawGoldDarkPrimary,
                brandSecondary = Color(0xFFF6C866),
                brandSoftContainer = RawGoldDarkContainer,
                brandOnSoft = RawGoldDarkOnContainer,
                border = Color(0xFF453B2C),
                heroGradientStart = Color(0xFF2C1E0B),
                heroGradientEnd = Color(0xFF4A3312)
            )
            "navy" -> DarkSadafColors.copy(
                brandPrimary = RawNavyDarkPrimary,
                brandSecondary = Color(0xFF93C5FD),
                brandSoftContainer = RawNavyDarkContainer,
                brandOnSoft = RawNavyDarkOnContainer,
                border = Color(0xFF304468),
                heroGradientStart = Color(0xFF0E1D3B),
                heroGradientEnd = Color(0xFF1A3566)
            )
            else -> DarkSadafColors
        }
    } else {
        when (accentColor) {
            "gold" -> LightSadafColors.copy(
                brandPrimary = RawGoldLightPrimary,
                brandSecondary = Color(0xFFD97706),
                brandSoftContainer = RawGoldLightContainer,
                brandOnSoft = RawGoldLightOnContainer,
                heroGradientStart = Color(0xFF78350F),
                heroGradientEnd = Color(0xFFB45309)
            )
            "navy" -> LightSadafColors.copy(
                brandPrimary = RawNavyLightPrimary,
                brandSecondary = Color(0xFF2563EB),
                brandSoftContainer = RawNavyLightContainer,
                brandOnSoft = RawNavyLightOnContainer,
                border = Color(0xFFCBD5E1),
                heroGradientStart = Color(0xFF0F2155),
                heroGradientEnd = Color(0xFF1E3A8A)
            )
            else -> LightSadafColors
        }
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: String = "emerald",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val sadafColors = buildSadafColors(darkTheme = darkTheme, accentColor = accentColor)
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> buildDarkColorScheme(accentColor)
        else -> buildLightColorScheme(accentColor)
    }

    CompositionLocalProvider(LocalSadafColors provides sadafColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
