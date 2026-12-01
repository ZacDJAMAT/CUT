package com.saturne.cut.ui.screens.packopening.components.sealed

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Résolution de la grille du rabat : assez de colonnes pour une torsion régulière, deux rangées suffisent en hauteur. */
internal const val FLAP_MESH_COLS = 16
internal const val FLAP_MESH_ROWS = 2

/** Une colonne coupée se raccourcit en basculant vers l'avant, jusqu'à cet angle pour un gondolage complet. */
private const val CURL_TILT_DEGREES = 40f
/** Le milieu du rabat gondolé bombe vers le haut de cette part du soulèvement. */
private const val CURL_BULGE_RATIO = 0.35f
/** Assombrissement de la lèvre soulevée (rangée basse) et du haut du rabat, à gondolage complet. */
private const val CURL_EDGE_SHADE = 0.35f
private const val CURL_TOP_SHADE = 0.15f

/** Torsion du ruban en vol : θ(u, t) = amplitude · sin(π·u + 2π·t), installée sur le premier quart du vol. */
private const val RIBBON_TWIST_DEGREES = 70f
private const val RIBBON_RAMP_FRACTION = 0.25f
/** Le ruban ondule verticalement de cette fraction de la hauteur du rabat. */
private const val RIBBON_WAVE_FRACTION = 0.35f
/** Nombre de demi-ondes de cette ondulation sur la largeur du rabat. */
private const val RIBBON_WAVE_HALF_WAVES = 1.5f
/** Une face vue de biais perd de la lumière ; le revers (colonnes retournées) est franchement plus sombre. */
private const val RIBBON_EDGE_LIGHT = 0.6f
private const val RIBBON_BACK_SHADE = 0.55f

private const val DEG_TO_RAD = (PI / 180.0).toFloat()
private const val CHANNEL_MAX = 255f

/**
 * Maillage du rabat (au-dessus de la ligne de découpe), pour `Canvas.drawBitmapMesh` : une grille de
 * ([FLAP_MESH_COLS] + 1) × ([FLAP_MESH_ROWS] + 1) sommets, rangée 0 en haut du sachet, dernière rangée sur la ligne.
 * Les tableaux sont alloués une fois et réécrits à chaque image, sans allocation pendant l'animation.
 *
 * Repère : celui du sachet non mis à l'échelle, origine en haut à gauche ; [width] est la largeur du sachet, [lineY]
 * l'ordonnée de la ligne et [curlLiftPx] le soulèvement de la lèvre au bord de départ, découpe complète. Kotlin pur
 * pour être testé sans appareil.
 */
internal class FlapMesh(private val width: Float, private val lineY: Float, private val curlLiftPx: Float) {
    /**
     * Positions (x, y) des sommets, rangée par rangée. Les coordonnées de texture ne sont pas stockées :
     * `drawBitmapMesh` répartit l'image uniformément sur la grille, ce qui correspond à la grille au repos.
     */
    val vertices = FloatArray(VERTEX_COUNT * 2)

    /** Couleur de chaque sommet (ARGB opaque), multipliée par la texture : l'ombrage du film plastique. */
    val colors = IntArray(VERTEX_COUNT) { gray(1f) }

    init {
        // Au repos, grille régulière : `drawBitmapMesh` y répartit la texture uniformément
        deform(cut = 0f, fromRight = false, flight = 0f)
    }

    /**
     * Pose le rabat pour l'image courante.
     * - [cut] (0..1) : part coupée depuis le bord de départ ; la lèvre déjà coupée se soulève et gondole, d'autant plus
     *   qu'elle est près du bord de départ, la partie non coupée reste jointive.
     * - [flight] (0..1) : envol ; le gondolage se résorbe pendant que le rabat se tord en ruban.
     * - [brightness] (0..1) : voile de la découpe, appliqué à tout le rabat.
     */
    fun deform(cut: Float, fromRight: Boolean, flight: Float, brightness: Float = 1f) {
        val ribbon = smooth(flight / RIBBON_RAMP_FRACTION)
        for (col in 0..FLAP_MESH_COLS) {
            val u = col / FLAP_MESH_COLS.toFloat()
            val curl = curlAt(u, cut, fromRight) * (1f - ribbon)
            // Gondolage : la lèvre monte, la colonne bascule (raccourcie) et son milieu bombe
            val bottom = lineY - curlLiftPx * curl
            val height = lineY * cos(CURL_TILT_DEGREES * DEG_TO_RAD * curl)
            val bulge = curlLiftPx * CURL_BULGE_RATIO * curl
            // Ruban : la colonne tourne autour de son axe horizontal (cos θ < 0 : on en voit le revers)
            val theta = RIBBON_TWIST_DEGREES * DEG_TO_RAD * ribbon * sin(PI.toFloat() * (u + 2f * flight))
            val cosTheta = cos(theta)
            val center = bottom - height / 2f + RIBBON_WAVE_FRACTION * lineY * ribbon * sin(PI.toFloat() * (RIBBON_WAVE_HALF_WAVES * u + 2f * flight))
            val half = height / 2f * cosTheta
            val facing = (1f - RIBBON_EDGE_LIGHT) + RIBBON_EDGE_LIGHT * abs(cosTheta)
            val light = brightness * (if (cosTheta < 0f) RIBBON_BACK_SHADE else 1f) * lerp(1f, facing, ribbon)
            for (row in 0..FLAP_MESH_ROWS) {
                val v = row / FLAP_MESH_ROWS.toFloat()
                val arch = bulge * sin(PI.toFloat() * v)
                vertices[yIndex(col, row) - 1] = width * u
                vertices[yIndex(col, row)] = center + (2f * v - 1f) * half - arch
                val shade = lerp(CURL_TOP_SHADE, CURL_EDGE_SHADE, v) * curl
                colors[row * (FLAP_MESH_COLS + 1) + col] = gray(light * (1f - shade))
            }
        }
    }

    /** Gondolage d'une colonne en [u] : plein au bord de départ, nul au-delà de la pointe de la découpe. */
    private fun curlAt(u: Float, cut: Float, fromRight: Boolean): Float {
        if (cut <= 0f) return 0f
        val fromStart = if (fromRight) 1f - u else u
        val reach = (1f - fromStart / cut).coerceAtLeast(0f)
        return cut * reach * reach
    }

    companion object {
        const val VERTEX_COUNT = (FLAP_MESH_COLS + 1) * (FLAP_MESH_ROWS + 1)

        /** Indice de l'ordonnée du sommet ([col], [row]) dans [vertices] (l'abscisse est juste avant). */
        fun yIndex(col: Int, row: Int): Int = (row * (FLAP_MESH_COLS + 1) + col) * 2 + 1

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

        private fun smooth(t: Float): Float {
            val x = t.coerceIn(0f, 1f)
            return x * x * (3f - 2f * x)
        }

        /** Gris opaque de luminosité [value] (0..1), pour moduler la texture sans toucher à son opacité. */
        private fun gray(value: Float): Int {
            val c = (value.coerceIn(0f, 1f) * CHANNEL_MAX).roundToInt()
            return (0xFF shl 24) or (c shl 16) or (c shl 8) or c
        }
    }
}
