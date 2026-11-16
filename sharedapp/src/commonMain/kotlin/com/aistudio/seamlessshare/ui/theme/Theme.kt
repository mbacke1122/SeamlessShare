package com.aistudio.seamlessshare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// --- THÈMES ---

// 1. Deep Ocean (Sombre - Bleu profond)
val DeepOceanBackground = Color(0xFF0F172A)
val DeepOceanSurface = Color(0xFF1E293B)
val DeepOceanPrimary = Color(0xFF3B82F6)
val DeepOceanSecondary = Color(0xFF60A5FA)
val DeepOceanOnSurface = Color(0xFFF1F5F9)

// 2. Sunset Glow (Sombre - Chaud)
val SunsetBackground = Color(0xFF1A1C1E)
val SunsetSurface = Color(0xFF2D2F31)
val SunsetPrimary = Color(0xFFF4511E)
val SunsetSecondary = Color(0xFFFF8A65)
val SunsetOnSurface = Color(0xFFECEFF1)

// 3. Pure Snow (Clair - Minimaliste)
val SnowBackground = Color(0xFFF8FAFC)
val SnowSurface = Color(0xFFFFFFFF)
val SnowPrimary = Color(0xFF64748B)
val SnowSecondary = Color(0xFF94A3B8)
val SnowOnSurface = Color(0xFF0F172A)

// 4. Warm Amber (Clair - Chaud)
val AmberBackground = Color(0xFFFFF8E1)
val AmberSurface = Color(0xFFFFFFFF)
val AmberPrimary = Color(0xFFFFB300)
val AmberSecondary = Color(0xFFFFD54F)
val AmberOnSurface = Color(0xFF5D4037)

private val DeepOceanColorScheme = darkColorScheme(
    primary = DeepOceanPrimary,
    secondary = DeepOceanSecondary,
    background = DeepOceanBackground,
    surface = DeepOceanSurface,
    onBackground = DeepOceanOnSurface,
    onSurface = DeepOceanOnSurface,
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFF94A3B8)
)

private val SunsetColorScheme = darkColorScheme(
    primary = SunsetPrimary,
    secondary = SunsetSecondary,
    background = SunsetBackground,
    surface = SunsetSurface,
    onBackground = SunsetOnSurface,
    onSurface = SunsetOnSurface,
    surfaceVariant = Color(0xFF3E4144),
    onSurfaceVariant = Color(0xFFC4C7C5)
)

private val PureSnowColorScheme = lightColorScheme(
    primary = SnowPrimary,
    secondary = SnowSecondary,
    background = SnowBackground,
    surface = SnowSurface,
    onBackground = SnowOnSurface,
    onSurface = SnowOnSurface,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569)
)

private val AmberColorScheme = lightColorScheme(
    primary = AmberPrimary,
    secondary = AmberSecondary,
    background = AmberBackground,
    surface = AmberSurface,
    onBackground = AmberOnSurface,
    onSurface = AmberOnSurface,
    surfaceVariant = Color(0xFFFFF3E0),
    onSurfaceVariant = Color(0xFF8D6E63)
)

@Composable
expect fun PlatformThemeSetup(colorScheme: androidx.compose.material3.ColorScheme)

@Composable
fun MyApplicationTheme(
    themeName: String = "Deep Ocean",
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeName) {
        "Sunset Glow" -> SunsetColorScheme
        "Pure Snow" -> PureSnowColorScheme
        "Warm Amber" -> AmberColorScheme
        "System" -> if (androidx.compose.foundation.isSystemInDarkTheme()) DeepOceanColorScheme else PureSnowColorScheme
        else -> DeepOceanColorScheme
    }

    PlatformThemeSetup(colorScheme)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
