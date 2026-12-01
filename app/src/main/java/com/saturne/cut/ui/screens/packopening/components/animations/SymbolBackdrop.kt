package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.saturne.cut.ui.screens.packopening.components.bleedVertically

/** Opacité du fond de l'écran ramené sur les bords, pour recentrer le regard sur la carte. */
private const val VIGNETTE_EDGE_ALPHA = 0.75f

/** Début du vignettage, en fraction de son rayon : le centre, derrière la carte, garde tout son motif. */
private const val VIGNETTE_START_FRACTION = 0.15f

/** Rayon du vignettage, en fraction de la plus grande dimension de l'écran. */
private const val VIGNETTE_RADIUS_FRACTION = 0.75f

/**
 * Fond plein écran de la révélation, jusque sous les barres système : les symboles du booster fermé, à leur taille sur
 * le pack, répétés sans raccord sur tout l'écran ([SymbolTileArt]), en bichromie aux couleurs de chaque couche de
 * [layers] (voir [symbolDuotone]). Les opacités sont lues au dessin : les fondus ne recomposent pas, et le calque
 * propre évite de redessiner le reste de l'écran.
 *
 * Le vignettage ramène les bords vers [screenColor] (le fond de l'écran) avec une force constante : il ne fait que
 * réduire la part du motif, si bien que l'image reste une simple somme des couches pondérées par leur opacité. Aucun
 * fondu ne « pompe » donc la luminosité, et sans couche visible rien n'est dessiné : l'écran reste celui d'origine.
 *
 * La tuile est décodée à l'ouverture de l'écran ([preloadRevealSymbols]) : on attend ce décodage sans en lancer
 * d'autre, et sa texture est envoyée au GPU d'avance pour que la première apparition ne saccade pas.
 */
@Composable
internal fun SymbolBackdrop(layers: SymbolLayers, screenColor: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Déjà décodé à l'ouverture de l'écran en temps normal : disponible dès la première image
    val tile by produceState(initialValue = SymbolTileArt.cached()?.asImageBitmap()) {
        value = SymbolTileArt.load(context.applicationContext)?.asImageBitmap()
    }
    val duotones = remember(layers.colors) { layers.colors.map(::symbolDuotone) }
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density)
    val bottom = WindowInsets.navigationBars.getBottom(density)
    val image = tile ?: return

    Spacer(
        modifier
            .bleedVertically(top, bottom)
            .graphicsLayer()
            .drawWithCache {
                val symbols = ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))
                val tileScale = SYMBOL_TILE_DP_PER_PX * this.density
                val vignette = Brush.radialGradient(
                    *smoothStops(
                        from = VIGNETTE_START_FRACTION,
                        to = 1f,
                        startColor = screenColor.copy(alpha = 0f),
                        endColor = screenColor.copy(alpha = VIGNETTE_EDGE_ALPHA),
                    ),
                    center = size.center,
                    radius = size.maxDimension * VIGNETTE_RADIUS_FRACTION,
                )
                onDrawBehind {
                    for (i in layers.lowestVisibleLayer() until layers.layerCount) {
                        val alpha = layers.layerAlpha(i)
                        if (alpha > 0f) drawSymbolLayer(symbols, tileScale, duotones[layers.layerColorIndex(i)], alpha)
                    }
                    if (layers.coverage > 0f) drawRect(vignette)
                }
            }
    )
}

/**
 * Une couche : fond uni de la rareté, puis ses symboles ajoutés par-dessus, le tout pondéré par [alpha]. La tuile est
 * dessinée dans un repère agrandi de [tileScale] (pixels de l'écran par pixel de la tuile) : ses symboles ont la taille
 * de ceux du pack et se répètent jusqu'aux bords.
 */
private fun DrawScope.drawSymbolLayer(symbols: ShaderBrush, tileScale: Float, duotone: SymbolDuotone, alpha: Float) {
    drawRect(duotone.ground, alpha = alpha)
    scale(tileScale, pivot = Offset.Zero) {
        drawRect(
            brush = symbols,
            size = Size(size.width / tileScale, size.height / tileScale),
            alpha = alpha,
            colorFilter = duotone.strokes,
            blendMode = BlendMode.Plus,
        )
    }
}
