package com.saturne.cut.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Étoile « Walk of Fame » qui remplace la rareté écrite (cartes, filtres de la collection) : plus la carte est rare,
// plus l'étoile est grande, travaillée et lumineuse.

/** Rapport rayon intérieur / rayon extérieur d'une étoile régulière à cinq branches. */
private const val STAR_INNER_RATIO = 0.382f

/** Taille de l'étoile intérieure (liseré gravé), relative à l'étoile pleine. */
private const val INSET_STAR_SCALE = 0.58f

/** Nombre de contours de plus en plus larges et faibles qui forment le halo. */
private const val GLOW_LAYERS = 4

/**
 * Habillage de l'étoile pour une rareté : [fill] du haut vers le bas, [rim] (laiton sombre qui détache l'étoile du fond
 * de la carte), [inset] liseré gravé à l'intérieur (null : étoile lisse), [glow] halo (null : pas de halo).
 */
private class StarStyle(
    val size: Dp,
    val fill: List<Color>,
    val rim: Color,
    val rimWidth: Dp,
    val inset: Color? = null,
    val glow: Color? = null,
)

private fun CardRarity.starStyle(): StarStyle = when (this) {
    // Commune : discrète, une simple étoile grise
    CardRarity.COMMON -> StarStyle(
        size = 10.dp,
        fill = listOf(Color(0xFFD2D4DA), Color(0xFFA9ACB4)),
        rim = Color(0xFF45474D),
        rimWidth = 0.8.dp,
    )
    // Rare : saphir, relief léger
    CardRarity.RARE -> StarStyle(
        size = 11.dp,
        fill = listOf(Color(0xFFE6F0FB), Color(0xFF8FB3DD)),
        rim = Color(0xFF1F3A5C),
        rimWidth = 0.9.dp,
    )
    // Épique : améthyste gravée, faible lueur
    CardRarity.EPIC -> StarStyle(
        size = 12.dp,
        fill = listOf(Color(0xFFF1E8FC), Color(0xFFB89BE0)),
        rim = Color(0xFF3A2858),
        rimWidth = 1.dp,
        inset = Color(0xFF6E4FA0),
        glow = Color(0xFFE0D2F3),
    )
    // Légendaire : étoile d'or du Walk of Fame, cerclée de bronze, halo doré
    CardRarity.LEGENDARY -> StarStyle(
        size = 13.dp,
        fill = listOf(Color(0xFFFFF7DE), Color(0xFFF1D58A), Color(0xFFD9B25E)),
        rim = Color(0xFF5C4416),
        rimWidth = 1.1.dp,
        inset = Color(0xFF9C7A33),
        glow = Color(0xFFFFE7A8),
    )
    // Mythique : rubis incandescent, halo rouge le plus marqué
    CardRarity.MYTHIC -> StarStyle(
        size = 13.dp,
        fill = listOf(Color(0xFFFFE3DE), Color(0xFFF08A7E), Color(0xFFD8433A)),
        rim = Color(0xFF3A0B08),
        rimWidth = 1.1.dp,
        inset = Color(0xFF8E2C27),
        glow = Color(0xFFFF5245),
    )
}

/**
 * Étoile de rareté. La rareté reste lisible par les lecteurs d'écran.
 * [scale] agrandit toute l'étoile (liserés et halo compris) en gardant l'écart de taille entre raretés.
 */
@Composable
internal fun RarityStar(rarity: CardRarity, modifier: Modifier = Modifier, scale: Float = 1f) {
    val style = remember(rarity) { rarity.starStyle() }
    Canvas(
        modifier = modifier
            .size(style.size * scale)
            .semantics { contentDescription = rarity.label }
    ) {
        val star = starPath(center, size.minDimension / 2f)
        style.glow?.let { drawStarGlow(star, it, scale) }
        drawPath(star, Brush.verticalGradient(style.fill))
        style.inset?.let { inset ->
            drawPath(
                starPath(center, size.minDimension / 2f * INSET_STAR_SCALE),
                color = inset.copy(alpha = 0.6f),
                style = Stroke(width = (INSET_STROKE_DP * scale).dp.toPx(), join = StrokeJoin.Round),
            )
        }
        drawPath(star, color = style.rim, style = Stroke(width = (style.rimWidth * scale).toPx(), join = StrokeJoin.Round))
    }
}

/** Épaisseur du liseré gravé, à l'échelle 1. */
private const val INSET_STROKE_DP = 0.7f

/** Largeur ajoutée par chaque couche du halo, à l'échelle 1. */
private const val GLOW_STEP_DP = 1.5f

/** Halo : le contour de l'étoile repris en traits de plus en plus larges et transparents, qui débordent autour d'elle. */
private fun DrawScope.drawStarGlow(star: Path, color: Color, scale: Float) {
    for (k in 1..GLOW_LAYERS) {
        drawPath(
            star,
            color = color.copy(alpha = 0.22f / k),
            style = Stroke(width = (GLOW_STEP_DP * k * scale).dp.toPx(), join = StrokeJoin.Round),
        )
    }
}

/** Étoile régulière à cinq branches, pointe en haut, inscrite dans le cercle de rayon [radius]. */
private fun starPath(center: Offset, radius: Float): Path = Path().apply {
    val inner = radius * STAR_INNER_RATIO
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else inner
        val angle = -PI / 2 + i * PI / 5
        val point = Offset(center.x + r * cos(angle).toFloat(), center.y + r * sin(angle).toFloat())
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, name = "Étoiles de rareté")
@Composable
private fun RarityStarPreview() {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CardRarity.entries.forEach { rarity ->
            Box(Modifier.background(rarity.toPalette().background).padding(8.dp)) {
                RarityStar(rarity, scale = PREVIEW_SCALE)
            }
        }
    }
}

private const val PREVIEW_SCALE = 3f
