package com.saturne.cut.ui.screens.battle.endgame

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.screens.battle.GameResult

/** Palette d'un résultat de fin de partie : partagée par l'annonce et le panneau pour qu'ils se répondent. */
@Immutable
internal class EndGameTheme(
    val accent: Color,
    /** Contour sombre du titre. */
    val outline: Color,
    /** Dégradé vertical du titre métal : haut, milieu haut, milieu bas (la ligne d'horizon), bas. */
    val chrome: List<Color>,
)

internal fun endGameTheme(result: GameResult): EndGameTheme = when (result) {
    GameResult.VICTORY -> EndGameTheme(
        accent = BattleColors.Gold,
        outline = Color(0xFF0A2468),
        chrome = listOf(Color(0xFFFFFFFF), Color(0xFFFFF3C4), Color(0xFFFFD25A), Color(0xFFFFB020)),
    )
    GameResult.DEFEAT -> EndGameTheme(
        accent = BattleColors.Theirs,
        outline = Color(0xFF2A0707),
        chrome = listOf(Color(0xFFF2DAD5), Color(0xFFD9A59C), Color(0xFFA8453B), Color(0xFF7A2A24)),
    )
    GameResult.DRAW -> EndGameTheme(
        accent = BattleColors.OnDark,
        outline = Color(0xFF1B2030),
        chrome = listOf(Color(0xFFFFFFFF), Color(0xFFE0E4EE), Color(0xFFA5ADC2), Color(0xFF7C849A)),
    )
}

/** Transition lisse de 0 à 1 entre [from] et [to]. */
internal fun endSmooth(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Décélération douce de 0 à 1 : part vite, se pose sans dépassement ni rebond. */
internal fun endEaseOutCubic(t: Float): Float {
    val u = 1f - t.coerceIn(0f, 1f)
    return 1f - u * u * u
}

/**
 * Titre métal : contour épais et remplissage en dégradé avec ligne d'horizon. Pas de halo, pas de reflet ni de calque
 * hors écran : deux textes simples, dessinés à chaque image sans coût supplémentaire. La taille est en dp : elle ne suit
 * pas l'échelle de police, un titre d'annonce ne doit jamais déborder de son bandeau.
 */
@Composable
internal fun ChromeText(
    text: String,
    sizeDp: Float,
    theme: EndGameTheme,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fontSize = with(density) { sizeDp.dp.toSp() }
    val px = with(density) { sizeDp.dp.toPx() }
    val chromeBrush = remember(theme, px) {
        Brush.verticalGradient(
            colorStops = arrayOf(0f to theme.chrome[0], 0.5f to theme.chrome[1], 0.53f to theme.chrome[2], 1f to theme.chrome[3]),
            startY = px * 0.2f,
            endY = px * 1.0f,
        )
    }
    val base = TextStyle(
        fontSize = fontSize, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        letterSpacing = 1.sp, textAlign = TextAlign.Center,
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        // Contour épais
        Text(text, style = base.copy(color = theme.outline, drawStyle = Stroke(width = px * 0.24f, join = StrokeJoin.Round)), maxLines = 1, softWrap = false)
        // Remplissage métal
        Text(text, style = base.copy(brush = chromeBrush), maxLines = 1, softWrap = false)
    }
}
