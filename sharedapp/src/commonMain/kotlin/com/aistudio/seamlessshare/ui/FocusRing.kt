package com.aistudio.seamlessshare.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Anneau de focus clavier : 2 dp, en couleur d'accent, à 3 dp à l'extérieur de l'élément.
 *
 * Le voile Material par défaut ne change l'élément que de 1,1 à 1,3:1, trop peu pour être vu
 * (WCAG 2.4.7). Dessiné à l'extérieur, l'anneau reste visible même sur un bouton plein de la
 * même couleur. À placer en tête de la chaîne de modificateurs du contrôle.
 */
fun Modifier.focusRing(cornerRadius: Dp = 50.dp): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .drawWithContent {
            drawContent()
            if (focused) {
                val gap = 3.dp.toPx()
                val stroke = 2.dp.toPx()
                val inset = gap + stroke / 2
                val radius = (cornerRadius.toPx() + inset).coerceAtMost((size.minDimension / 2) + inset)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(-inset, -inset),
                    size = Size(size.width + inset * 2, size.height + inset * 2),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = stroke)
                )
            }
        }
}
