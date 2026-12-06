package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF003824),
    primaryContainer = IslamicGreenPrimary,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF452B00),
    secondaryContainer = Color(0xFF6B4500),
    onSecondaryContainer = Color(0xFFFDE68A),
    background = DarkBackground,
    onBackground = TextPrimaryDark,
    surface = DarkSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark
)

private val LightColorScheme = lightColorScheme(
    primary = IslamicGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = IslamicGreenLight,
    onPrimaryContainer = IslamicGreenDark,
    secondary = IslamicGoldPrimary,
    onSecondary = Color.White,
    secondaryContainer = IslamicGoldLight,
    onSecondaryContainer = IslamicGoldDark,
    background = WarmBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = WarmSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = WarmSurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: String = "emerald",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val primaryColor = when (accentColor) {
        "gold" -> if (darkTheme) Color(0xFFFBBF24) else IslamicGoldPrimary
        "navy" -> if (darkTheme) Color(0xFF60A5FA) else Color(0xFF1E3A8A)
        else -> if (darkTheme) DarkPrimary else IslamicGreenPrimary
    }

    val baseLight = LightColorScheme.copy(primary = primaryColor)
    val baseDark = DarkColorScheme.copy(primary = primaryColor)

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> baseDark
        else -> baseLight
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
