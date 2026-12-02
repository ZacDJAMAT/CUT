package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Assombrissement maximal pendant la découpe. Le fond de l'écran est déjà presque noir : le même voile, posé aussi
 * sur le sachet, est ce qui fait réellement ressortir la ligne lumineuse.
 */
internal const val CUT_SCRIM_MAX_ALPHA = 0.55f

/** L'éclair part de cette fraction de la largeur du sachet et s'étire jusqu'à la dépasser. */
private const val FLASH_START_WIDTH_RATIO = 0.35f
private const val FLASH_MAX_WIDTH_RATIO = 1.3f
/** Hauteur de l'ellipse pleine, en fraction de sa largeur : un œil de lumière posé sur la ligne. */
private const val FLASH_HEIGHT_RATIO = 0.3f
/** En s'affinant, le trait finit plus large que l'écran (ses bouts fondus ne s'arrêtent pas sur un bord). */
private const val FLASH_LINE_WIDTH_RATIO = 1.15f
private val FlashLineHeight = 2.dp
/** Le trait reste plein sur cette part de l'affinement, puis s'éteint. */
private const val FLASH_FADE_START = 0.45f
/** Le blanc reste plein jusqu'à cette part du rayon avant de se fondre. */
private const val FLASH_CORE_STOP = 0.45f
private const val FLASH_EDGE_ALPHA = 0.55f

/** Bord arc-en-ciel de l'éclair : anneau irisé un peu en dehors du blanc. */
private const val FLASH_RIM_RADIUS_RATIO = 0.97f
private val FlashRimStroke = 7.dp
private const val FLASH_RIM_ALPHA = 0.85f

/** Liseré du bord ouvert : cœur blanc, halo cyan au-dessus et au-dessous de l'ouverture. */
private val RimCore = 1.5.dp
private val RimHalo = 9.dp
internal val RimCyan = Color(0xFF8EF0FF)
private const val RIM_HALO_ALPHA = 0.7f

/*
 * Dégradés construits une fois en espace unité (voir UnitSpace.kt) et placés par translation et mise à l'échelle :
 * l'éclair ne recrée aucun pinceau pendant ses 190 ms ; seul l'anneau alloue un `Stroke` (son épaisseur locale change).
 */
private val FlashBrush = Brush.radialGradient(
    0f to Color.White, FLASH_CORE_STOP to Color.White, 1f to Color.White.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f,
)
private val FlashRimBrush = Brush.sweepGradient(CutIridescence, Offset.Zero)
private val RimHaloBrush = Brush.verticalGradient(listOf(Color.Transparent, RimCyan, Color.Transparent), 0f, 1f)
private val RimCoreBrush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White, Color.White, Color.Transparent), 0f, 1f)
private val UnitSize = Size(1f, 1f)

/** Voile sombre de la découpe ([alpha] de 0 à 1) ; avec [BlendMode.SrcAtop], il ne couvre que le calque du sachet. */
internal fun DrawScope.drawCutScrim(alpha: Float, blendMode: BlendMode = BlendMode.SrcOver) {
    if (alpha <= 0f) return
    drawRect(Color.Black, alpha = (alpha * CUT_SCRIM_MAX_ALPHA).coerceIn(0f, 1f), blendMode = blendMode)
}

/**
 * Éclair blanc NEUTRE quand le sachet cède, en mode additif : une ellipse blanche au bord irisé s'étire sur la ligne
 * jusqu'à 1,3 fois [packWidth] ([grow] de 0 à 1), puis s'affine en un trait sur toute la largeur de l'écran qui
 * s'éteint ([thin] de 0 à 1). Identique pour toutes les raretés : il précède la lumière qui annonce le contenu.
 */
internal fun DrawScope.drawCutFlash(lineY: Float, packWidth: Float, grow: Float, thin: Float) {
    if (grow <= 0f || thin >= 1f) return
    val growWidth = packWidth * lerpFloat(FLASH_START_WIDTH_RATIO, FLASH_MAX_WIDTH_RATIO, easeOutCubic(grow))
    val thinEase = easeOutCubic(thin)
    val width = lerpFloat(growWidth, size.width * FLASH_LINE_WIDTH_RATIO, thinEase)
    val height = lerpFloat(growWidth * FLASH_HEIGHT_RATIO, FlashLineHeight.toPx(), thinEase)
    val alpha = 1f - smoothstep(FLASH_FADE_START, 1f, thin)
    val center = Offset(size.width / 2f, lineY)
    val radius = width / 2f
    // Le disque unité devient l'ellipse de l'éclair : le blanc suit sa forme
    inEllipse(center, radius, height / 2f) {
        drawCircle(FlashBrush, 1f, Offset.Zero, alpha = alpha, blendMode = BlendMode.Plus)
        val rimAlpha = alpha * (1f - thin) * (1f - thin) * grow * FLASH_RIM_ALPHA
        // Épaisseur en unités locales : pleine sur les côtés, écrasée avec l'ellipse dessus et dessous
        if (rimAlpha > 0f) {
            drawCircle(FlashRimBrush, FLASH_RIM_RADIUS_RATIO, Offset.Zero, alpha = rimAlpha, style = Stroke(FlashRimStroke.toPx() / radius), blendMode = BlendMode.Plus)
        }
    }
    drawLine(Color.White, Offset(center.x - radius, lineY), Offset(center.x + radius, lineY), FlashLineHeight.toPx(), alpha = alpha * FLASH_EDGE_ALPHA, blendMode = BlendMode.Plus)
}

/**
 * Liseré lumineux le long du bord ouvert du corps, à l'ordonnée [lineY] ([glow] de 0 à 1) : un cœur blanc et un halo
 * cyan qui déborde de part et d'autre, fondu aux deux bouts. Neutre : la couleur de la rareté vient du projecteur.
 */
internal fun DrawScope.drawPackRimGlow(lineY: Float, glow: Float) {
    if (glow <= 0f) return
    val halo = RimHalo.toPx()
    // Halo : le carré unité couvre la largeur du corps sur 2 halos de haut, centrés sur l'ouverture
    inEllipse(Offset(0f, lineY - halo), size.width, 2f * halo) {
        drawRect(RimHaloBrush, Offset.Zero, UnitSize, alpha = RIM_HALO_ALPHA * glow, blendMode = BlendMode.Plus)
    }
    alongSpan(0f, size.width, lineY) {
        drawLine(RimCoreBrush, Offset.Zero, Offset(1f, 0f), RimCore.toPx(), alpha = glow, blendMode = BlendMode.Plus)
    }
}
