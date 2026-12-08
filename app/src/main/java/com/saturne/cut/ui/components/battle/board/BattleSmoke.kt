package com.saturne.cut.ui.components.battle.board

import android.graphics.Bitmap
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import com.saturne.cut.ui.components.battle.rememberEffectTime
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor

/**
 * Une nappe de fumée : [tile] est la taille d'une répétition de la texture (en largeurs d'écran), [vx] et [vy] la dérive
 * (en répétitions par seconde), [alpha] l'opacité et [tint] la couleur de la fumée.
 */
private data class SmokeLayer(val tile: Float, val vx: Float, val vy: Float, val alpha: Float, val tint: Color)

// Trois plans de profondeur : grandes volutes lentes au fond, plus petites et rapides devant, teintes froide / chaude / neutre
private val SmokeLayers = listOf(
    SmokeLayer(tile = 1.9f, vx = 0.006f, vy = 0.003f, alpha = 0.05f, tint = Color(0xFFB9C4D6)),
    SmokeLayer(tile = 1.3f, vx = 0.010f, vy = -0.004f, alpha = 0.1f, tint = Color(0xFFC9D6F2)),
    SmokeLayer(tile = 0.8f, vx = -0.016f, vy = 0.006f, alpha = 0.05f, tint = Color(0xFFF2D3E6)),
)

/**
 * Fumée épaisse qui dérive lentement au fond de l'écran, derrière le plateau.
 * Chaque nappe est la même texture tuilable, générée une fois par le code ([SmokeTexture]) puis déplacée par une simple
 * matrice : aucun calcul de bruit par image, le GPU ne fait qu'échantillonner une texture.
 * Sans animation (« réduire les animations »), la fumée reste figée.
 *
 * Avec [edgeBounds], la fumée est effacée au centre de ce rectangle (celui du plateau, calculé à chaque image à partir de
 * la largeur et de la hauteur de l'écran) et ne reste que sur ses bords : à utiliser devant le plateau.
 */
@Composable
internal fun BattleSmoke(modifier: Modifier = Modifier, edgeBounds: ((width: Float, height: Float) -> Rect)? = null) {
    val motion = rememberMotionEnabled()
    val time by rememberEffectTime()
    val texture by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.Default) { SmokeTexture.get() } }
    val bitmap = texture ?: return
    val shaders = remember(bitmap) { SmokeLayers.map { ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated) } }
    val matrix = remember { Matrix() }

    Box(
        // Le masque des bords s'applique à la fumée seule : elle est dessinée dans sa propre couche, puis effacée au centre
        (if (edgeBounds != null) modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else modifier)
            .drawWithCache {
            val brushes = shaders.map { ShaderBrush(it) }
            val filters = SmokeLayers.map { ColorFilter.tint(it.tint) }
            onDrawBehind {
                val seconds = if (motion) time else 0f
                SmokeLayers.forEachIndexed { i, layer ->
                    val tilePx = size.width * layer.tile
                    val scale = tilePx / SMOKE_SIZE
                    matrix.setScale(scale, scale)
                    matrix.postTranslate(seconds * layer.vx * tilePx + i * 97f, seconds * layer.vy * tilePx)
                    shaders[i].setLocalMatrix(matrix)
                    drawRect(brushes[i], alpha = layer.alpha, colorFilter = filters[i])
                }
                if (edgeBounds != null) eraseCenter(edgeBounds(size.width, size.height))
            }
        }
    )
}

/** Largeur du bandeau de fumée le long de chaque bord du plateau, en part de sa largeur. */
private const val EDGE_BAND = 0.12f

/**
 * Efface la fumée à l'intérieur de [bounds], sauf dans un bandeau de [EDGE_BAND] le long de chaque bord : l'effacement vaut
 * 1 au centre du rectangle et retombe à 0 sur ses bords, donc la fumée reste pleine sur le cadre et hors du rectangle.
 * Le masque est le produit d'un dégradé horizontal et d'un dégradé vertical (un seul passage GPU, aucune couche en plus).
 */
private fun DrawScope.eraseCenter(bounds: Rect) {
    val band = bounds.width * EDGE_BAND
    val colors = intArrayOf(0x00000000, 0xFF000000.toInt(), 0xFF000000.toInt(), 0x00000000)
    fun stops(length: Float) = floatArrayOf(0f, band / length, 1f - band / length, 1f)
    val horizontal = LinearGradient(bounds.left, 0f, bounds.right, 0f, colors, stops(bounds.width), Shader.TileMode.CLAMP)
    val vertical = LinearGradient(0f, bounds.top, 0f, bounds.bottom, colors, stops(bounds.height), Shader.TileMode.CLAMP)
    val erase = ShaderBrush(ComposeShader(horizontal, vertical, PorterDuff.Mode.MULTIPLY))
    drawRect(erase, blendMode = BlendMode.DstOut)
}

private const val SMOKE_SIZE = 256

/**
 * Texture de fumée tuilable en niveaux de blanc : bruit de valeur périodique à plusieurs octaves, déformé par lui-même
 * (les volutes), puis seuillé en densité (alpha). Calculée une seule fois par processus, hors du thread principal.
 */
private object SmokeTexture {
    private const val BASE_PERIOD = 4
    private const val OCTAVES = 4

    @Volatile private var cached: ImageBitmap? = null

    fun get(): ImageBitmap = cached ?: synchronized(this) { cached ?: generate().also { cached = it } }

    private fun generate(): ImageBitmap {
        val pixels = IntArray(SMOKE_SIZE * SMOKE_SIZE)
        for (py in 0 until SMOKE_SIZE) {
            for (px in 0 until SMOKE_SIZE) {
                val u = px.toFloat() / SMOKE_SIZE * BASE_PERIOD
                val v = py.toFloat() / SMOKE_SIZE * BASE_PERIOD
                // Déformation : les coordonnées sont décalées par un autre bruit, ce qui donne des volutes plutôt que des taches
                val wx = fbm(u + 5.2f, v + 1.3f)
                val wy = fbm(u + 8.7f, v + 3.1f)
                val d = fbm(u + (wx - 0.5f) * 2.2f, v + (wy - 0.5f) * 2.2f)
                val a = smoothstep(0.30f, 0.62f, d)
                val alpha = (a * 255f + 0.5f).toInt().coerceIn(0, 255)
                pixels[py * SMOKE_SIZE + px] = (alpha shl 24) or 0x00FFFFFF
            }
        }
        val bitmap = Bitmap.createBitmap(SMOKE_SIZE, SMOKE_SIZE, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, SMOKE_SIZE, 0, 0, SMOKE_SIZE, SMOKE_SIZE)
        return bitmap.asImageBitmap()
    }

    /** Somme d'octaves de bruit de valeur ; chaque octave double la fréquence ET la période, donc la texture se répète sans raccord. */
    private fun fbm(x: Float, y: Float): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1
        var norm = 0f
        repeat(OCTAVES) {
            sum += amp * valueNoise(x * freq, y * freq, BASE_PERIOD * freq)
            norm += amp
            amp *= 0.5f
            freq *= 2
        }
        return sum / norm
    }

    private fun valueNoise(x: Float, y: Float, period: Int): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val fx = x - xi
        val fy = y - yi
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        val a = lattice(xi, yi, period)
        val b = lattice(xi + 1, yi, period)
        val c = lattice(xi, yi + 1, period)
        val d = lattice(xi + 1, yi + 1, period)
        return lerp(lerp(a, b, sx), lerp(c, d, sx), sy)
    }

    private fun lattice(ix: Int, iy: Int, period: Int): Float {
        var h = Math.floorMod(ix, period) * 374761393 + Math.floorMod(iy, period) * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65535f
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
