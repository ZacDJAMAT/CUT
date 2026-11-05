package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Texte sur une seule ligne dont la taille s'adapte à la largeur disponible : la plus grande entre [maxDp] et [minDp]
 * qui tient entièrement. Les tailles sont en dp puis converties en sp, pour ignorer la police agrandie (comme [fixedSp]).
 */
@Composable
fun FitText(
    text: String,
    color: Color,
    maxDp: Float,
    minDp: Float,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val fontSize = remember(text, maxWidthPx, measurer, density, maxDp, minDp, fontWeight, letterSpacing) {
            fitTextSize(measurer, text, maxWidthPx, maxDp, minDp, density, fontWeight, letterSpacing)
        }
        Text(
            text,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Plus grande taille (entre [minDp] et [maxDp]) pour que [text] tienne en [maxWidthPx]. */
private fun fitTextSize(
    measurer: TextMeasurer,
    text: String,
    maxWidthPx: Int,
    maxDp: Float,
    minDp: Float,
    density: Density,
    fontWeight: FontWeight,
    letterSpacing: TextUnit,
): TextUnit = with(density) {
    val max = maxDp.dp.toSp()
    val style = TextStyle(fontWeight = fontWeight, letterSpacing = letterSpacing, fontSize = max)
    val natural = measurer.measure(text, style, maxLines = 1, softWrap = false).size.width
    if (natural <= maxWidthPx) max else (maxDp * maxWidthPx / natural).coerceAtLeast(minDp).dp.toSp()
}
