package com.aistudio.seamlessshare.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

// ============================================================================================
// Direction « Signal » : graphite presque noir, un seul accent (le vert du logo), Geist pour les
// titres, Inter pour le texte, Geist Mono pour ce qui se vérifie (codes, adresses, vitesses).
// Chaque couleur de texte a été mesurée sur toutes les surfaces de son thème (4,5:1 au moins).
// ============================================================================================

/** Le vert du logo : accent du thème sombre, fonds de sélection du thème clair. */
val SignalGreen = Color(0xFF34E39A)

/** Couleur « en ligne / réussi » pour les pastilles (non textuelles). */
val SuccessColor = SignalGreen

private val SignalDark = darkColorScheme(
    primary = SignalGreen,                       // 9,1:1 au pire sur les surfaces sombres
    onPrimary = Color(0xFF0B0C0F),               // 11,7:1 sur le vert
    primaryContainer = Color(0xFF13261D),
    onPrimaryContainer = Color(0xFFB9F6D8),
    inversePrimary = Color(0xFF05704A),
    secondary = Color(0xFFA3ABB8),
    onSecondary = Color(0xFF0B0C0F),
    secondaryContainer = Color(0xFF262A31),
    onSecondaryContainer = Color(0xFFF2F4F7),
    tertiary = SignalGreen,
    onTertiary = Color(0xFF0B0C0F),
    tertiaryContainer = Color(0xFF13261D),
    onTertiaryContainer = Color(0xFFB9F6D8),
    background = Color(0xFF0B0C0F),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF14161B),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF1B1E24),
    onSurfaceVariant = Color(0xFFA3ABB8),        // 6,6:1 au pire
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF0B0C0F),
    surfaceContainerLow = Color(0xFF101216),
    surfaceContainer = Color(0xFF14161B),
    surfaceContainerHigh = Color(0xFF1B1E24),
    surfaceContainerHighest = Color(0xFF22262D),
    surfaceBright = Color(0xFF22262D),
    surfaceDim = Color(0xFF0B0C0F),
    inverseSurface = Color(0xFFF2F4F7),
    inverseOnSurface = Color(0xFF0B0C0F),
    outline = Color(0xFF4A505A),
    outlineVariant = Color(0xFF262A31),
    error = Color(0xFFFF8A8A),                   // 6,7:1 au pire
    onError = Color(0xFF0B0C0F),
    errorContainer = Color(0xFF3A1414),
    onErrorContainer = Color(0xFFFFD5D5),
    scrim = Color.Black
)

private val SignalLight = lightColorScheme(
    primary = Color(0xFF05704A),                 // 5,0:1 au pire sur les surfaces claires
    onPrimary = Color.White,                     // 6,1:1
    primaryContainer = SignalGreen,
    onPrimaryContainer = Color(0xFF0B0C0F),      // 11,7:1
    inversePrimary = SignalGreen,
    secondary = Color(0xFF555E6B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E5EA),
    onSecondaryContainer = Color(0xFF0E1116),
    tertiary = Color(0xFF05704A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7F8E8),
    onTertiaryContainer = Color(0xFF0B3B27),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF0E1116),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E1116),
    surfaceVariant = Color(0xFFEEF0F3),
    onSurfaceVariant = Color(0xFF555E6B),        // 5,4:1 au pire
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F7F9),
    surfaceContainer = Color(0xFFF1F2F5),
    surfaceContainerHigh = Color(0xFFECEEF1),
    surfaceContainerHighest = Color(0xFFE6E9ED),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE6E9ED),
    inverseSurface = Color(0xFF0E1116),
    inverseOnSurface = Color(0xFFF2F4F7),
    outline = Color(0xFF8A93A0),
    outlineVariant = Color(0xFFE1E4E9),
    error = Color(0xFFB42318),                   // 5,4:1 au pire
    onError = Color.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A1A12),
    scrim = Color.Black
)

/** Rayons : 14 dp pour les boutons, 20 pour les blocs, 28 pour les grandes cartes. */
val SignalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Police à chasse fixe des données (code de vérification, adresse, vitesse). */
val LocalMonoFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Monospace }

/** Thème clair ou sombre résolu. */
val LocalIsDarkTheme = staticCompositionLocalOf { true }

/** Noms de thème proposés ; les anciens noms des versions précédentes restent compris. */
object ThemeNames {
    const val SYSTEM = "System"
    const val DARK = "Sombre"
    const val LIGHT = "Clair"
}

/** Ramène un nom de thème (y compris ceux des versions précédentes) à Système, Sombre ou Clair. */
fun normalizeThemeName(name: String): String = when (name) {
    ThemeNames.DARK, "Deep Ocean", "Sunset Glow" -> ThemeNames.DARK
    ThemeNames.LIGHT, "Pure Snow", "Warm Amber" -> ThemeNames.LIGHT
    else -> ThemeNames.SYSTEM
}

@Composable
expect fun PlatformThemeSetup(colorScheme: ColorScheme)

@Composable
fun MyApplicationTheme(
    themeName: String = ThemeNames.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (normalizeThemeName(themeName)) {
        ThemeNames.DARK -> true
        ThemeNames.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (dark) SignalDark else SignalLight

    PlatformThemeSetup(colorScheme)

    CompositionLocalProvider(
        LocalMonoFontFamily provides geistMonoFamily(),
        LocalIsDarkTheme provides dark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = signalTypography(),
            shapes = SignalShapes,
            content = content
        )
    }
}
