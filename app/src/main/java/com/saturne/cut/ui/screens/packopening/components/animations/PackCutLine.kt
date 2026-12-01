package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Arc-en-ciel NEUTRE de la découpe (double ligne, bord de l'éclair) : un film plastique irisé, le même pour toutes les
 * raretés, qui ne laisse rien deviner du contenu.
 */
internal val CutIridescence = listOf(
    Color(0xFFFF9EC8), Color(0xFFFFE08A), Color(0xFFA8FFB8),
    Color(0xFF8AE6FF), Color(0xFFB4A0FF), Color(0xFFFF9EC8),
)

/** Ligne de pointillés : elle déborde du sachet de chaque côté pour se lire comme un repère de découpe. */
private val GuideOverhang = 14.dp
private val GuideStroke = 1.5.dp
private val GuideDash = 7.dp
private val GuideGap = 5.dp
private const val GUIDE_ALPHA = 0.85f

/**
 * Ciseaux posés au départ gauche de la ligne. L'icône Material (ContentCut) a ses anneaux à gauche, son pivot au centre
 * et ses lames ouvertes vers la droite : telle quelle, le creux entre les lames fait face au sachet. Les pointillés
 * partent juste après le pivot pour entrer au milieu des deux lames.
 */
private val ScissorsSize = 22.dp
/** Distance du centre de l'icône (le pivot) au premier tiret, en fraction de sa taille : un peu dans le creux. */
private const val SCISSORS_PIVOT_TO_LINE = 0.12f
private const val SCISSORS_ALPHA = 0.95f
private val ScissorsTint = ColorFilter.tint(Color.White)

/** Reflet qui glisse sur le sachet quand on le tourne : opacité maximale, course, demi-largeur, pente. */
private const val SHEEN_MAX_ALPHA = 0.32f
private const val SHEEN_TRAVEL = 0.6f
private const val SHEEN_HALF_WIDTH = 0.35f
private const val SHEEN_SLANT = 0.6f

/*
 * Dégradés construits une fois en espace unité (voir UnitSpace.kt), l'opacité passant par le paramètre `alpha` du
 * dessin : rien n'est recréé à chaque image pendant toute l'approche.
 */
private val SheenBrush = Brush.linearGradient(
    listOf(Color.Transparent, Color.White, Color.Transparent),
    start = Offset(-1f, 0f),
    end = Offset(1f, SHEEN_SLANT),
)

/** Reflet qui glisse sur le sachet quand on le tourne ([tilt] de -1 à 1), dessiné uniquement sur le sachet (SrcAtop). */
internal fun DrawScope.drawPackSheen(tilt: Float) {
    val alpha = abs(tilt).coerceIn(0f, 1f) * SHEEN_MAX_ALPHA
    if (alpha <= 0f) return
    val cx = size.width * (0.5f - tilt * SHEEN_TRAVEL)
    val band = size.width * SHEEN_HALF_WIDTH
    // Le rectangle couvre tout le sachet, exprimé dans le repère du reflet (centré en cx, unité = demi-bande)
    inEllipse(Offset(cx, 0f), band, band) {
        drawRect(
            SheenBrush,
            topLeft = Offset(-cx / band, 0f),
            size = Size(size.width / band, size.height / band),
            alpha = alpha,
            blendMode = BlendMode.SrcAtop,
        )
    }
}

/**
 * Ligne à suivre : des pointillés d'un bord à l'autre du sachet, qui débordent un peu et avancent lentement
 * ([march] de 0 à 1, en boucle, d'un motif par tour), et des ciseaux au départ gauche. [alpha] porte l'apparition et
 * la disparition de l'ensemble. Les tirets sont tracés un à un, sans effet de tracé à recréer à chaque image.
 */
internal fun DrawScope.drawCutGuide(lineY: Float, alpha: Float, march: Float, scissors: Painter) {
    if (alpha <= 0f) return
    val iconSize = ScissorsSize.toPx()
    val start = -GuideOverhang.toPx()
    val end = size.width + GuideOverhang.toPx()
    val dash = GuideDash.toPx()
    val period = dash + GuideGap.toPx()
    val stroke = GuideStroke.toPx()
    // Les tirets partent d'entre les lames et glissent d'un motif par tour, coupés aux deux bouts de la ligne
    val first = start + iconSize * SCISSORS_PIVOT_TO_LINE
    var x = first - period + march * period
    while (x < end) {
        val a = x.coerceAtLeast(first)
        val b = (x + dash).coerceAtMost(end)
        if (b > a) drawLine(Color.White, Offset(a, lineY), Offset(b, lineY), stroke, alpha = GUIDE_ALPHA * alpha)
        x += period
    }
    drawScissors(Offset(start, lineY), iconSize, scissors, alpha)
}

/** Icône des ciseaux, pivot centré sur [center] : la ligne passe entre ses lames. */
private fun DrawScope.drawScissors(center: Offset, iconSize: Float, scissors: Painter, alpha: Float) {
    translate(center.x - iconSize / 2f, center.y - iconSize / 2f) {
        with(scissors) { draw(Size(iconSize, iconSize), alpha = SCISSORS_ALPHA * alpha, colorFilter = ScissorsTint) }
    }
}
