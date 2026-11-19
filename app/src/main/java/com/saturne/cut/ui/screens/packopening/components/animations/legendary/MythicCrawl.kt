package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Texte défilant en perspective du mythe (titre et description, lus dans la base), à la façon de AffichageMythe.mp4 :
 * le titre en grandes capitales italiques condensées, puis la description, en jaune-orangé sur un fond étoilé. Le bloc monte en reculant vers un point de fuite au-dessus de l'écran, donc rétrécit un peu en s'éloignant.
 *
 * Le texte est posé sur un plan qui s'éloigne vers l'horizon. L'échelle à l'écran est proportionnelle à la distance à
 * l'horizon. Dans la vidéo (mesurée image par image) l'horizon est tout en haut du cadre, ce qui rétrécit le titre à ~70 %, mais
 * sur un écran de téléphone vertical le plan paraît alors trop penché (texte écrasé verticalement à 17 % de sa hauteur et
 * réduit à 61 % en fin de course) : l'horizon est donc reculé de [HORIZON] hauteurs d'écran au-dessus de l'écran (écrasement
 * 61 %, échelle 80 %). Le plan est tracé par une homographie ([crawlMatrix]) : x' = cx + x / w, y' = (y_v w + P) / w avec
 * w = 1 - y / L, où y_v est la hauteur de l'horizon, P la distance du pivot (là où l'échelle vaut 1) à l'horizon, et L la distance
 * caractéristique.
 *
 * Le texte est dessiné derrière la pellicule : il apparaît au fur et à mesure que le feu la consume. [progress] (0 à 1) couvre la
 * brûlure puis le temps de lecture qui la suit ; le mouvement ralentit vers la fin. [alpha] permet de l'éteindre en fondu.
 */

private val CrawlYellow = Color(0xFFFFD82D)

/**
 * Géométrie du plan, en hauteurs d'écran : hauteur du pivot (échelle 1), hauteur de l'horizon (négative = au-dessus de l'écran :
 * plus elle est loin, moins le texte est penché) et distance caractéristique L. Rapprocher l'horizon de 0 penche et rétrécit plus.
 */
private const val PIVOT = 0.82f
private const val HORIZON = -0.9f
private const val PERSPECTIVE = 2.0f

/**
 * Hauteur d'écran du centre du titre au début et à la fin de la brûlure : le texte monte de la première à la seconde. Le trou brûlé
 * grandit depuis le centre et révèle le titre vers 40 % de la brûlure ; plus l'écart est petit, plus le défilement est lent.
 */
private const val TITLE_START_Y = 0.74f
private const val TITLE_END_Y = 0.47f

/** Plus il est grand, plus le texte monte vite au début et ralentit à la fin (1 = vitesse constante). */
private const val EASE = 1.15f

/** Largeur du texte à l'échelle 1, en fraction de la largeur de l'écran. */
private const val TEXT_WIDTH = 0.88f

private const val STAR_COUNT = 110

/** Textes mesurés une fois pour une largeur d'écran donnée. */
private class CrawlLayout(
    val width: Float,
    val title: TextLayoutResult,
    val body: TextLayoutResult?,
    val bodyY: Float,
)

/**
 * Titre et description du mythe en texte défilant. [modifier] doit donner à la zone la taille de l'écran ([widthDp] ×
 * [heightDp]). Rien n'est dessiné tant que [alpha] vaut 0 ; [progress] et [alpha] sont lus au dessin (aucune recomposition).
 */
@Composable
internal fun MythicCrawl(
    title: String,
    description: String?,
    widthDp: Float,
    progress: () -> Float,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val widthPx = with(density) { widthDp.dp.toPx() }
    val layout = remember(title, description, widthPx) { buildLayout(measurer, density, title, description, widthPx) }
    Box(modifier.drawBehind { drawCrawl(layout, progress(), alpha()) })
}

private fun buildLayout(measurer: TextMeasurer, density: Density, title: String, description: String?, widthPx: Float): CrawlLayout {
    fun sp(fraction: Float): TextUnit = with(density) { (fraction * widthPx).toSp() }
    val textWidth = TEXT_WIDTH * widthPx
    val constraints = Constraints.fixedWidth(textWidth.toInt())

    val titleLayout = measurer.measure(
        title.uppercase(),
        TextStyle(
            fontSize = sp(0.105f), fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
            letterSpacing = (-0.01).em, lineHeight = 1.05.em, textAlign = TextAlign.Start,
            // Capitales condensées et penchées comme dans la vidéo
            textGeometricTransform = TextGeometricTransform(scaleX = 0.74f, skewX = -0.12f),
        ),
        constraints = constraints,
    )
    val body = description?.takeIf { it.isNotBlank() }?.let {
        measurer.measure(
            it,
            TextStyle(
                fontSize = sp(0.056f), fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                letterSpacing = 0.04.em, lineHeight = 1.55.em, textAlign = TextAlign.Start,
            ),
            constraints = constraints,
        )
    }

    // Le titre est en haut du bloc ; la description vient après lui, à une distance proportionnelle à sa hauteur
    val bodyY = titleLayout.size.height * 1.8f
    return CrawlLayout(textWidth, titleLayout, body, bodyY)
}

/**
 * Homographie du plan du texte (x centré, y vers le bas depuis le pivot) vers l'écran : x' = cx + x / w, y' = (y_v w + P) / w avec
 * w = 1 - y / L, où [pivot] est la hauteur d'écran du pivot, [horizon] celle de l'horizon (y_v) et P = pivot - horizon.
 */
private fun crawlMatrix(cx: Float, pivot: Float, horizon: Float, distance: Float): Matrix {
    val m = Matrix()
    m.values[Matrix.ScaleY] = -horizon / distance
    m.values[Matrix.SkewX] = -cx / distance
    m.values[Matrix.TranslateX] = cx
    m.values[Matrix.TranslateY] = pivot
    m.values[Matrix.Perspective1] = -1f / distance
    return m
}

private fun DrawScope.drawCrawl(layout: CrawlLayout, progress: Float, alpha: Float) {
    if (alpha <= 0f) return
    val w = size.width
    val h = size.height

    // Fond étoilé : petits points fixes, plus nombreux et plus pâles que brillants, comme dans la vidéo
    for (i in 0 until STAR_COUNT) {
        val x = hash01(i, 1) * w
        val y = hash01(i, 2) * h
        val twinkle = 0.55f + 0.45f * sin(hash01(i, 3) * 6.2832f)
        drawCircle(Color.White.copy(alpha = (0.15f + 0.45f * hash01(i, 4)) * twinkle * alpha), radius = (0.4f + 1.1f * hash01(i, 5)) * density, center = Offset(x, y))
    }

    val pivot = PIVOT * h
    val horizon = HORIZON * h
    val distance = PERSPECTIVE * h
    // Le bloc monte : le centre du titre va de TITLE_START_Y à TITLE_END_Y (hauteurs d'écran), en ralentissant (on lit la fin).
    // On interpole la position à l'écran, puis on en déduit la position sur le plan : y = L (1 - w), w = (pivot - horizon) / (Y - horizon)
    val eased = 1f - (1f - progress.coerceIn(0f, 1f)).pow(EASE)
    val titleScreenY = (TITLE_START_Y + (TITLE_END_Y - TITLE_START_Y) * eased) * h
    val titleCenter = layout.title.size.height / 2f
    val top = distance * (1f - (pivot - horizon) / (titleScreenY - horizon)) - titleCenter

    withTransform({ transform(crawlMatrix(w / 2f, pivot, horizon, distance)) }) {
        val x = -layout.width / 2f
        drawText(layout.title, color = CrawlYellow, topLeft = Offset(x, top), alpha = alpha)
        layout.body?.let { drawText(it, color = CrawlYellow, topLeft = Offset(x, top + layout.bodyY), alpha = alpha) }
    }
}

/** Pseudo-hasard stable entre 0 et 1. */
private fun hash01(a: Int, b: Int): Float {
    val v = sin(a * 12.9898 + b * 78.233) * 43758.5453
    return abs((v - floor(v)).toFloat())
}
