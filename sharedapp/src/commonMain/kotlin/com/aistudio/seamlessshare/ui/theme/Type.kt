package com.aistudio.seamlessshare.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.aistudio.seamlessshare.resources.Res
import com.aistudio.seamlessshare.resources.geist
import com.aistudio.seamlessshare.resources.geist_mono
import com.aistudio.seamlessshare.resources.inter
import org.jetbrains.compose.resources.Font

// Hauteur de ligne complète, texte centré : sans rognage, les jambages ne débordent pas de la boîte.
private val FullLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

// Polices variables embarquées (Google Fonts, licence OFL, voir licenses/). Trois graisses
// seulement : 400 pour le texte, 600 pour les libellés et sous-titres, 700 pour les titres.

@Composable
private fun geistFamily() = FontFamily(
    Font(Res.font.geist, FontWeight.SemiBold),
    Font(Res.font.geist, FontWeight.Bold)
)

@Composable
private fun interFamily() = FontFamily(
    Font(Res.font.inter, FontWeight.Normal),
    Font(Res.font.inter, FontWeight.SemiBold),
    Font(Res.font.inter, FontWeight.Bold)
)

@Composable
fun geistMonoFamily() = FontFamily(
    Font(Res.font.geist_mono, FontWeight.Normal),
    Font(Res.font.geist_mono, FontWeight.SemiBold)
)

/** Grands titres serrés en Geist, texte courant calme en Inter. */
@Composable
fun signalTypography(): Typography {
    val display = geistFamily()
    val text = interFamily()
    fun d(size: Int, line: Int, weight: FontWeight = FontWeight.Bold, tracking: Double = -0.03) =
        TextStyle(fontFamily = display, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em, lineHeightStyle = FullLine)
    fun t(size: Double, line: Int, weight: FontWeight = FontWeight.Normal, tracking: Double = 0.0) =
        TextStyle(fontFamily = text, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em, lineHeightStyle = FullLine)
    return Typography(
        displayLarge = d(56, 60, tracking = -0.035),
        displayMedium = d(44, 48, tracking = -0.035),
        displaySmall = d(36, 40, tracking = -0.03),
        headlineLarge = d(32, 38),
        headlineMedium = d(28, 34),
        headlineSmall = d(24, 30, FontWeight.SemiBold, -0.02),
        titleLarge = d(20, 26, FontWeight.SemiBold, -0.015),
        titleMedium = t(16.0, 22, FontWeight.SemiBold),
        titleSmall = t(14.0, 20, FontWeight.SemiBold),
        bodyLarge = t(16.0, 24),
        bodyMedium = t(14.0, 21),
        bodySmall = t(12.5, 18),
        labelLarge = t(14.0, 20, FontWeight.SemiBold),
        labelMedium = t(12.0, 16, FontWeight.SemiBold),
        labelSmall = t(11.0, 16, FontWeight.SemiBold, 0.01)
    )
}
