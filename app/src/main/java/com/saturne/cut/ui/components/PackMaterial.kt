package com.saturne.cut.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/**
 * Matière d'un sachet précieux. Fond et cadre passent par une bichromie (luminance → couleur) au lieu d'une teinte
 * posée par-dessus : les couleurs d'origine du fond disparaissent, les plis et le dessin restent, et le cadre multiplié
 * dessus (puis seul sur les bandes de fermeture) parle le même métal. Un reflet diagonal fixe finit la matière.
 *
 * @property backgroundShadow couleur des noirs du fond.
 * @property backgroundMid couleur du fond à la luminance [BACKGROUND_REFERENCE_LUMINANCE] (le gros de l'illustration).
 * @property frameShadow couleur des noirs du cadre.
 * @property frameLight couleur des blancs du cadre (reflets des plis et des bandes de fermeture).
 * @property sheen couleur du reflet diagonal (mode Screen) ; son alpha en règle l'intensité.
 * @property shade couleur d'un contre-reflet sombre plus bas sur la diagonale (mode Multiply), qui donne au métal poli
 * son alternance clair/sombre ; son alpha en règle la profondeur. null = pas de contre-reflet.
 */
data class PackMaterial(
    val backgroundShadow: Color,
    val backgroundMid: Color,
    val frameShadow: Color,
    val frameLight: Color,
    val sheen: Color,
    val shade: Color? = null,
) {
    internal val backgroundFilter: ColorFilter =
        ColorFilter.colorMatrix(duotoneMatrix(backgroundShadow, backgroundMid, BACKGROUND_REFERENCE_LUMINANCE))
    internal val frameFilter: ColorFilter = ColorFilter.colorMatrix(duotoneMatrix(frameShadow, frameLight, 1f))

    /** Reflet en bande diagonale (du haut gauche vers le bas droit), centré sur [SHEEN_CENTER] de la diagonale. */
    internal fun sheenBrush(size: Size): Brush = diagonalBand(size, sheen, SHEEN_CENTER, SHEEN_HALF_WIDTH)

    /** Contre-reflet sombre, même diagonale que le reflet, centré sur [SHADE_CENTER] ; null sans [shade]. */
    internal fun shadeBrush(size: Size): Brush? = shade?.let { diagonalBand(size, it, SHADE_CENTER, SHADE_HALF_WIDTH) }
}

/** Bande diagonale (du haut gauche vers le bas droit) de [color], centrée sur [center] de la diagonale. */
private fun diagonalBand(size: Size, color: Color, center: Float, halfWidth: Float): Brush {
    // Diagonale normalisée d(x, y) = (SLANT·x/w + y/h) / (SLANT + 1) : le dégradé va de d = 0 à d = 1
    val gx = SHEEN_SLANT / ((SHEEN_SLANT + 1f) * size.width)
    val gy = 1f / ((SHEEN_SLANT + 1f) * size.height)
    val norm = gx * gx + gy * gy
    return Brush.linearGradient(
        center - 2 * halfWidth to Color.Transparent,
        center - halfWidth to color.copy(alpha = color.alpha * SHEEN_SHOULDER),
        center to color,
        center + halfWidth to color.copy(alpha = color.alpha * SHEEN_SHOULDER),
        center + 2 * halfWidth to Color.Transparent,
        start = Offset.Zero,
        end = Offset(gx / norm, gy / norm),
    )
}

/** Luminance typique de l'illustration de fond (médiane mesurée ≈ 0,25, haut de l'image ≈ 0,37). */
private const val BACKGROUND_REFERENCE_LUMINANCE = 0.3f
private const val SHEEN_SLANT = 0.8f
private const val SHEEN_CENTER = 0.35f
private const val SHEEN_HALF_WIDTH = 0.12f
private const val SHADE_CENTER = 0.68f
private const val SHADE_HALF_WIDTH = 0.16f // centre + 2 × demi-largeur = 1 : la bande s'éteint au coin bas droit
private const val SHEEN_SHOULDER = 0.37f // ≈ e⁻¹ : profil proche d'une gaussienne

// Poids de luminance (Rec. 709), cohérents avec la perception du dessin
private const val LUM_R = 0.2126f
private const val LUM_G = 0.7152f
private const val LUM_B = 0.0722f
private const val CHANNEL_MAX = 255f

/** Bichromie linéaire : sortie = [shadow] + luminance × ([atLuminance] − [shadow]) / [reference], alpha inchangé. */
private fun duotoneMatrix(shadow: Color, atLuminance: Color, reference: Float): ColorMatrix {
    fun row(s: Float, m: Float): FloatArray {
        val k = (m - s) / reference
        return floatArrayOf(k * LUM_R, k * LUM_G, k * LUM_B, 0f, s * CHANNEL_MAX)
    }
    return ColorMatrix(
        row(shadow.red, atLuminance.red) +
            row(shadow.green, atLuminance.green) +
            row(shadow.blue, atLuminance.blue) +
            floatArrayOf(0f, 0f, 0f, 1f, 0f)
    )
}
