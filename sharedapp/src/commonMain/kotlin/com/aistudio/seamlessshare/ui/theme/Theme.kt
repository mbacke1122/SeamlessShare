package com.aistudio.seamlessshare.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// --- THÈMES ---
// Chaque thème définit TOUTES les couleurs « on… » (texte et icônes posés sur une couleur).
// Sans elles, Material retombe sur ses valeurs par défaut (violet), d'où des libellés
// violet foncé sur des boutons bleus.

/** Couleur sémantique « réussite / en ligne », identique dans tous les thèmes. */
val SuccessColor = Color(0xFF10B981)

// 1. Deep Ocean (Sombre - Bleu profond)
val DeepOceanBackground = Color(0xFF0F172A)
val DeepOceanSurface = Color(0xFF1E293B)
// Bleu clair : texte et boutons restent au-dessus de 4,5:1 sur toutes les surfaces sombres
// (4,83:1 au pire), avec un texte foncé sur les boutons (8,33:1).
val DeepOceanPrimary = Color(0xFF7DB4FB)
val DeepOceanSecondary = Color(0xFF60A5FA)
val DeepOceanOnSurface = Color(0xFFF1F5F9)

private val DeepOceanColorScheme = darkColorScheme(
    primary = DeepOceanPrimary,
    onPrimary = DeepOceanBackground,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = DeepOceanSecondary,
    onSecondary = DeepOceanBackground,
    secondaryContainer = Color(0xFF1E3A5F),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = SuccessColor,
    onTertiary = Color(0xFF052E1F),
    background = DeepOceanBackground,
    onBackground = DeepOceanOnSurface,
    surface = DeepOceanSurface,
    onSurface = DeepOceanOnSurface,
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    surfaceContainerLowest = Color(0xFF0B1222),
    surfaceContainerLow = Color(0xFF162032),
    surfaceContainer = DeepOceanSurface,
    surfaceContainerHigh = Color(0xFF263449),
    surfaceContainerHighest = Color(0xFF2E3C52),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

// 2. Sunset Glow (Sombre - Chaud)
val SunsetBackground = Color(0xFF1A1C1E)
val SunsetSurface = Color(0xFF2D2F31)
// Orange clair : 4,87:1 au pire sur les surfaces sombres, texte foncé sur les boutons (8,51:1).
val SunsetPrimary = Color(0xFFFF9E80)
val SunsetSecondary = Color(0xFFFF8A65)
val SunsetOnSurface = Color(0xFFECEFF1)

private val SunsetColorScheme = darkColorScheme(
    primary = SunsetPrimary,
    onPrimary = SunsetBackground,
    primaryContainer = Color(0xFF7A2810),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = SunsetSecondary,
    onSecondary = Color(0xFF3E1206),
    secondaryContainer = Color(0xFF5C2A1C),
    onSecondaryContainer = Color(0xFFFFDBCF),
    tertiary = SuccessColor,
    onTertiary = Color(0xFF052E1F),
    background = SunsetBackground,
    onBackground = SunsetOnSurface,
    surface = SunsetSurface,
    onSurface = SunsetOnSurface,
    surfaceVariant = Color(0xFF3E4144),
    onSurfaceVariant = Color(0xFFC4C7C5),
    surfaceContainerLowest = Color(0xFF141517),
    surfaceContainerLow = Color(0xFF222426),
    surfaceContainer = SunsetSurface,
    surfaceContainerHigh = Color(0xFF37393B),
    surfaceContainerHighest = Color(0xFF424446),
    outline = Color(0xFF8E9192),
    outlineVariant = Color(0xFF3E4144),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

// 3. Pure Snow (Clair - Minimaliste)
val SnowBackground = Color(0xFFF8FAFC)
val SnowSurface = Color(0xFFFFFFFF)
// Bleu foncé : 5,44:1 au pire sur les surfaces claires (dialogues compris), 6,7:1 avec le blanc.
val SnowPrimary = Color(0xFF1D4ED8)
val SnowSecondary = Color(0xFF64748B)
val SnowOnSurface = Color(0xFF0F172A)

private val PureSnowColorScheme = lightColorScheme(
    primary = SnowPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = SnowSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    background = SnowBackground,
    onBackground = SnowOnSurface,
    surface = SnowSurface,
    onSurface = SnowOnSurface,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFEEF2F6),
    surfaceContainerHigh = Color(0xFFE8EDF3),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

// 4. Warm Amber (Clair - Chaud)
val AmberBackground = Color(0xFFFFF8E1)
val AmberSurface = Color(0xFFFFFFFF)
// L'ambre vif (#FFB300) ne servait pas de couleur de texte (1,5 à 1,8:1). Il reste la couleur des
// fonds (primaryContainer) ; le texte et les boutons prennent un ambre foncé : 5,39:1 au pire.
val AmberAccent = Color(0xFFFFB300)
val AmberPrimary = Color(0xFF8A5300)
val AmberSecondary = Color(0xFFFFD54F)
val AmberOnSurface = Color(0xFF3E2723)

private val AmberColorScheme = lightColorScheme(
    primary = AmberPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFECB3),
    onPrimaryContainer = Color(0xFF3E2723),
    secondary = AmberSecondary,
    onSecondary = Color(0xFF3E2723),
    secondaryContainer = Color(0xFFFFF3E0),
    onSecondaryContainer = Color(0xFF3E2723),
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    background = AmberBackground,
    onBackground = AmberOnSurface,
    surface = AmberSurface,
    onSurface = AmberOnSurface,
    surfaceVariant = Color(0xFFFFF3E0),
    onSurfaceVariant = Color(0xFF6D4C41),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFAEB),
    surfaceContainer = Color(0xFFFFF5DB),
    surfaceContainerHigh = Color(0xFFFFF0CC),
    surfaceContainerHighest = Color(0xFFFFEBBD),
    outline = Color(0xFFBCAAA4),
    outlineVariant = Color(0xFFFFE0B2),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFFEBEE),
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
expect fun PlatformThemeSetup(colorScheme: ColorScheme)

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
