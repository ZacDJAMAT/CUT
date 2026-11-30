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
// plus l'étoile est grande, vive, cerclée et lumineuse. La commune est volontairement mate et plate.

/** Rapport rayon intérieur / rayon extérieur d'une étoile régulière à cinq branches. */
private const val STAR_INNER_RATIO = 0.382f

/** Taille de l'étoile intérieure (liseré gravé), relative à l'étoile pleine. */
private const val INSET_STAR_SCALE = 0.58f

/** Nombre de contours de plus en plus larges et faibles qui forment le halo. */
private const val GLOW_LAYERS = 4

/**
 * Contour de l'étoile : un trait [outer] (sombre, il détache l'étoile du fond de la carte, qui a la couleur de la rareté),
 * et pour les raretés hautes un filet clair [highlight] posé au milieu, qui fait briller l'arête comme du métal.
 */
private class StarRim(val outer: Color, val outerWidth: Dp, val highlight: Color? = null, val highlightWidth: Dp = 0.dp)

/**
 * Habillage de l'étoile pour une rareté : [fill] du haut vers le bas, [rim] contour, [inset] liseré gravé à l'intérieur
 * (null : étoile lisse), [glow] halo et [glowStrength] son intensité (null : pas de halo).
 */
private class StarStyle(
    val size: Dp,
    val fill: List<Color>,
    val rim: StarRim,
    val inset: Color? = null,
    val glow: Color? = null,
    val glowStrength: Float = 0f,
)

private fun CardRarity.starStyle(): StarStyle = when (this) {
    // Commune : grise, mate et plate (aucun dégradé, aucun reflet), simple trait fin
    CardRarity.COMMON -> StarStyle(
        size = 10.dp,
        fill = listOf(Color(0xFF9EA1A8), Color(0xFF9EA1A8)),
        rim = StarRim(outer = Color(0xFF4A4C52), outerWidth = 0.8.dp),
    )
    // Rare : premier éclat, saphir saturé, cerclé d'un bleu clair fin (discret : le blanc franc est réservé aux hautes raretés)
    CardRarity.RARE -> StarStyle(
        size = 11.dp,
        fill = listOf(Color(0xFFB8D8FF), Color(0xFF4E92E8), Color(0xFF1F5CB0)),
        rim = StarRim(outer = Color(0xFF8DB6E8), outerWidth = 0.7.dp),
    )
    // Épique : améthyste vive, double contour (sombre + filet clair), gravée, faible halo
    CardRarity.EPIC -> StarStyle(
        size = 12.dp,
        fill = listOf(Color(0xFFE6D2FF), Color(0xFFA872F0), Color(0xFF6E33C4)),
        rim = StarRim(outer = Color(0xFF1E0F38), outerWidth = 1.6.dp, highlight = Color(0xFFF3E9FF), highlightWidth = 0.6.dp),
        inset = Color(0xFF4A2290),
        glow = Color(0xFFD9C2FF),
        glowStrength = 0.16f,
    )
    // Légendaire : étoile d'or du Walk of Fame, bronze sombre et arête dorée, halo doré
    CardRarity.LEGENDARY -> StarStyle(
        size = 13.dp,
        fill = listOf(Color(0xFFFFF8E0), Color(0xFFF5D47A), Color(0xFFD6A53A)),
        rim = StarRim(outer = Color(0xFF3D2A08), outerWidth = 1.8.dp, highlight = Color(0xFFFFF0B8), highlightWidth = 0.7.dp),
        inset = Color(0xFF8A6420),
        glow = Color(0xFFFFE08A),
        glowStrength = 0.26f,
    )
    // Mythique : rubis incandescent, contour le plus épais (noir rougi + arête rose vif), halo rouge le plus marqué
    CardRarity.MYTHIC -> StarStyle(
        size = 14.dp,
        fill = listOf(Color(0xFFFFE1DB), Color(0xFFFF6E5E), Color(0xFFD42820)),
        rim = StarRim(outer = Color(0xFF240403), outerWidth = 2.dp, highlight = Color(0xFFFFB3A8), highlightWidth = 0.8.dp),
        inset = Color(0xFF7A1410),
        glow = Color(0xFFFF4636),
        glowStrength = 0.36f,
    )
}

/**
 * Étoile de rareté. La rareté reste lisible par les lecteurs d'écran.
 * [scale] agrandit toute l'étoile (contours et halo compris) en gardant l'écart de taille entre raretés.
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
        style.glow?.let { drawStarGlow(star, it, style.glowStrength, scale) }
        drawPath(star, Brush.verticalGradient(style.fill))
        style.inset?.let { inset ->
            drawPath(
                starPath(center, size.minDimension / 2f * INSET_STAR_SCALE),
                color = inset.copy(alpha = 0.7f),
                style = Stroke(width = (INSET_STROKE_DP * scale).dp.toPx(), join = StrokeJoin.Round),
            )
        }
        drawStarRim(star, style.rim, scale)
    }
}

/** Épaisseur du liseré gravé, à l'échelle 1. */
private const val INSET_STROKE_DP = 0.7f

/** Largeur ajoutée par chaque couche du halo, à l'échelle 1. */
private const val GLOW_STEP_DP = 1.5f

/** Contour : le trait principal, puis le filet clair centré dessus. */
private fun DrawScope.drawStarRim(star: Path, rim: StarRim, scale: Float) {
    drawPath(star, color = rim.outer, style = Stroke(width = (rim.outerWidth * scale).toPx(), join = StrokeJoin.Round))
    rim.highlight?.let { highlight ->
        drawPath(star, color = highlight, style = Stroke(width = (rim.highlightWidth * scale).toPx(), join = StrokeJoin.Round))
    }
}

/** Halo : le contour de l'étoile repris en traits de plus en plus larges et transparents, qui débordent autour d'elle. */
private fun DrawScope.drawStarGlow(star: Path, color: Color, strength: Float, scale: Float) {
    for (k in 1..GLOW_LAYERS) {
        drawPath(
            star,
            color = color.copy(alpha = strength / k),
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
