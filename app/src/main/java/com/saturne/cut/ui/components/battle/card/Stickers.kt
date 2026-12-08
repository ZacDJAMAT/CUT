package com.saturne.cut.ui.components.battle.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.cos
import kotlin.math.sin

/*
 * Autocollants de bonus : dessinés en code (aucune image), avec le contour blanc découpé d'un vrai sticker, une ombre et un reflet.
 * Un autocollant par source de bonus (partenaire de saga, acteur lié, réalisateur lié) est « collé » sur le film ou la série qui reçoit le bonus.
 */

/** Au plus 3 autocollants affichés par carte : au-delà, ils cacheraient l'affiche. */
internal const val MAX_STICKERS = 3

/**
 * Pile d'autocollants, en bas à gauche de la carte juste au-dessus du titre ([bottom]), chacun décalé vers la droite. Un léger désordre
 * (angle, décalage horizontal, hauteur) est tiré de l'identifiant de la carte : il est stable, il ne change pas d'une recomposition à l'autre,
 * et un autocollant ne descend jamais sur le titre. Chaque autocollant « claque » à son apparition (rebond), sauf si les animations sont réduites.
 */
@Composable
internal fun BoxScope.StickerStack(stickers: List<StickerKind>, cardId: String, size: Dp, bottom: Dp, inset: Dp) {
    if (stickers.isEmpty()) return
    // En aperçu (mode inspection) l'animation ne tourne pas : on montre directement l'état final.
    val motion = rememberMotionEnabled() && !LocalInspectionMode.current
    val step = size * 0.62f
    Box(Modifier.align(Alignment.BottomStart).padding(start = inset, bottom = bottom)) {
        stickers.take(MAX_STICKERS).forEachIndexed { i, kind ->
            key(i, kind) {
                val dx = size * 0.10f * (1f + stickerNoise(cardId, i, SALT_X))
                val lift = size * 0.14f * (1f + stickerNoise(cardId, i, SALT_Y)) / 2f
                PlacedSticker(
                    kind, size, stickerTilt(cardId, i), motion,
                    Modifier.offset(x = step * i + dx, y = -(size * 0.12f) * (i % 2) - lift),
                )
            }
        }
    }
}

private const val SALT_TILT = 1
private const val SALT_X = 2
private const val SALT_Y = 3

/**
 * Nombre pseudo-aléatoire entre -1 et 1, déterministe pour une carte, une position de la pile et une graine [salt] : le désordre des
 * autocollants est stable d'une recomposition à l'autre et d'une partie à l'autre pour la même carte.
 */
internal fun stickerNoise(cardId: String, index: Int, salt: Int): Float {
    var h = cardId.hashCode() * 31 + index * 17 + salt * 131
    h = h xor (h ushr 15)
    h *= 0x2c1b3c6d
    h = h xor (h ushr 12)
    h *= 0x297a2d39
    h = h xor (h ushr 15)
    return ((h and 0x7fffffff) % 2001) / 1000f - 1f
}

/** Inclinaison de -18° à +18° pour une carte et une position de la pile. */
internal fun stickerTilt(cardId: String, index: Int): Float = stickerNoise(cardId, index, SALT_TILT) * 18f

@Composable
private fun PlacedSticker(kind: StickerKind, size: Dp, tilt: Float, motion: Boolean, modifier: Modifier) {
    val slap = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (motion) slap.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    Sticker(
        kind, size,
        modifier.graphicsLayer {
            val t = slap.value
            val scale = 1.8f - 0.8f * t
            scaleX = scale
            scaleY = scale
            rotationZ = tilt + (1f - t) * 25f
            alpha = (t * 4f).coerceIn(0f, 1f)
        },
    )
}

/** Un autocollant de [kind], dessiné dans un carré de [size]. */
@Composable
internal fun Sticker(kind: StickerKind, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .drawWithCache {
                val side = this.size.minDimension
                val art = stickerArt(kind, side)
                onDrawBehind { drawSticker(art, side) }
            },
    )
}

// --- Dessin --------------------------------------------------------------------------------------

private val PopcornRed = Color(0xFFE63946)
private val PopcornRim = Color(0xFFB3202C)
private val PopcornYellow = Color(0xFFFFE9A8)
private val PopcornShade = Color(0xFFE8B64A)
private val StarGold = Color(0xFFE0A21B)
private val StarGoldDark = Color(0xFF9A6A0F)
private val StarYellow = Color(0xFFFFD84A)
private val StarYellowDark = Color(0xFFC98E12)
private val MegaBlue = Color(0xFF2D9CFF)
private val MegaBlueDark = Color(0xFF1A63B8)
private val MegaLight = Color(0xFFBDE3FF)
private val MegaGrey = Color(0xFF3A4256)

/** Une forme remplie de [fill], avec un trait fin [outline] facultatif. */
private class Layer(val path: Path, val fill: Color, val outline: Color? = null)

/** [silhouette] : contour d'ensemble, qui sert à la découpe blanche, à l'ombre et au reflet ; [layers] : le dessin, du fond vers le dessus. */
private class StickerArt(val silhouette: Path, val layers: List<Layer>)

private fun stickerArt(kind: StickerKind, s: Float): StickerArt = when (kind) {
    StickerKind.POPCORN -> popcornArt(s)
    StickerKind.STAR -> starArt(s)
    StickerKind.MEGAPHONE -> megaphoneArt(s)
}

private fun circle(s: Float, x: Float, y: Float, r: Float): Path =
    Path().apply { addOval(Rect(Offset(s * (x - r), s * (y - r)), Size(s * 2 * r, s * 2 * r))) }

private fun roundRect(s: Float, l: Float, t: Float, r: Float, b: Float, radius: Float): Path =
    Path().apply { addRoundRect(RoundRect(Rect(s * l, s * t, s * r, s * b), CornerRadius(s * radius))) }

private fun polygon(s: Float, vararg p: Float): Path = Path().apply {
    moveTo(s * p[0], s * p[1])
    for (i in 2 until p.size step 2) lineTo(s * p[i], s * p[i + 1])
    close()
}

/** Seau de pop-corn rayé rouge et blanc, débordant de pop-corn. */
private fun popcornArt(s: Float): StickerArt {
    val puffs = listOf(
        Triple(0.27f, 0.40f, 0.15f), Triple(0.73f, 0.40f, 0.15f), Triple(0.50f, 0.27f, 0.17f),
        Triple(0.38f, 0.43f, 0.14f), Triple(0.62f, 0.43f, 0.14f),
    ).map { (x, y, r) -> Layer(circle(s, x, y, r), PopcornYellow, PopcornShade) }
    val stripes = (0 until 5).map { i ->
        val path = polygon(
            s,
            0.13f + 0.148f * i, 0.50f, 0.13f + 0.148f * (i + 1), 0.50f,
            0.25f + 0.10f * (i + 1), 0.95f, 0.25f + 0.10f * i, 0.95f,
        )
        Layer(path, if (i % 2 == 0) PopcornRed else Color.White)
    }
    val rim = Layer(roundRect(s, 0.10f, 0.45f, 0.90f, 0.53f, 0.03f), PopcornRim)
    val layers = puffs + stripes + rim
    val silhouette = Path().apply { layers.forEach { addPath(it.path) } }
    return StickerArt(silhouette, layers)
}

/** Étoile du Walk of Fame : étoile jaune vif cerclée d'une bordure dorée. */
private fun starArt(s: Float): StickerArt {
    val outer = starPath(s, 0.5f, 0.55f, 0.47f, 0.20f)
    val inner = starPath(s, 0.5f, 0.55f, 0.35f, 0.15f)
    val layers = listOf(
        Layer(outer, StarGold, StarGoldDark),
        Layer(inner, StarYellow, StarYellowDark),
        Layer(circle(s, 0.41f, 0.40f, 0.04f), Color.White.copy(alpha = 0.7f)),
    )
    return StickerArt(outer, layers)
}

private fun starPath(s: Float, cx: Float, cy: Float, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = Math.toRadians(-90.0 + 36.0 * i)
        val x = s * (cx + radius * cos(angle).toFloat())
        val y = s * (cy + radius * sin(angle).toFloat())
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Mégaphone de réalisateur : cône bleu ouvert vers la droite, embouchure et poignée grises. */
private fun megaphoneArt(s: Float): StickerArt {
    val mouthpiece = Layer(roundRect(s, 0.05f, 0.40f, 0.27f, 0.66f, 0.04f), MegaGrey)
    val handle = Layer(polygon(s, 0.30f, 0.62f, 0.42f, 0.66f, 0.36f, 0.90f, 0.24f, 0.86f), MegaGrey)
    val cone = Layer(polygon(s, 0.24f, 0.38f, 0.74f, 0.12f, 0.74f, 0.90f, 0.24f, 0.66f), MegaBlue, MegaBlueDark)
    val shine = Layer(polygon(s, 0.27f, 0.41f, 0.72f, 0.18f, 0.72f, 0.31f, 0.27f, 0.51f), Color.White.copy(alpha = 0.28f))
    val ring = Layer(Path().apply { addOval(Rect(s * 0.66f, s * 0.10f, s * 0.88f, s * 0.92f)) }, MegaBlueDark)
    val mouth = Layer(Path().apply { addOval(Rect(s * 0.69f, s * 0.16f, s * 0.85f, s * 0.86f)) }, MegaLight)
    val layers = listOf(mouthpiece, handle, cone, shine, ring, mouth)
    val silhouette = Path().apply { listOf(mouthpiece, handle, cone, ring).forEach { addPath(it.path) } }
    return StickerArt(silhouette, layers)
}

/** Ombre portée, découpe blanche épaisse, dessin, puis reflet en diagonale. Le tout est réduit à 86 % pour que la découpe tienne dans le carré. */
private fun DrawScope.drawSticker(art: StickerArt, s: Float) {
    withTransform({ scale(0.86f, 0.86f, Offset(s / 2f, s / 2f)) }) {
        val cut = Stroke(width = s * 0.15f, join = StrokeJoin.Round)
        translate(s * 0.02f, s * 0.045f) {
            drawPath(art.silhouette, Color.Black.copy(alpha = 0.4f), style = cut)
            drawPath(art.silhouette, Color.Black.copy(alpha = 0.4f))
        }
        drawPath(art.silhouette, Color.White, style = cut)
        drawPath(art.silhouette, Color.White)
        for (layer in art.layers) {
            drawPath(layer.path, layer.fill)
            layer.outline?.let { drawPath(layer.path, it, style = Stroke(width = s * 0.02f, join = StrokeJoin.Round)) }
        }
        clipPath(art.silhouette) {
            drawRect(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.4f), Color.Transparent),
                    start = Offset.Zero, end = Offset(s * 0.7f, s * 0.7f),
                ),
            )
        }
    }
}

// --- Aperçu --------------------------------------------------------------------------------------

/** Les trois autocollants en grand (juger le dessin), à la taille de la fiche, du plateau, et en pile. */
@Preview(showBackground = true, backgroundColor = 0xFF2A3350, widthDp = 360, name = "Autocollants : popcorn, étoile, mégaphone")
@Composable
private fun StickerGalleryPreview() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { StickerKind.entries.forEach { Sticker(it, 96.dp) } }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            StickerKind.entries.forEach { Sticker(it, 46.dp) }
            StickerKind.entries.forEach { Sticker(it, 20.dp) }
        }
    }
}
