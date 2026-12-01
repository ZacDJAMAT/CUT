package com.saturne.cut.ui.screens.packopening.components.animations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.saturne.cut.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Hauteur du booster fermé, en dp : son dessin y est affiché à pleine hauteur (`ContentScale.Crop` sur 270 × 465 dp). */
private const val BOOSTER_HEIGHT_DP = 465f

/** Hauteur du dessin du booster à demi-résolution, l'échelle de la tuile (voir tools/symbol_tile). */
private const val BOOSTER_ART_HALF_HEIGHT_PX = 1264f

/**
 * Taille d'un pixel de la tuile à l'écran, en dp : celle du dessin sur le booster fermé. Les symboles du fond ont ainsi
 * exactement la taille de ceux du pack, sans zoom.
 */
internal const val SYMBOL_TILE_DP_PER_PX = BOOSTER_HEIGHT_DP / BOOSTER_ART_HALF_HEIGHT_PX

/**
 * Tuile de symboles du fond de révélation (`bg_reveal_symbols`), générée par `tools/symbol_tile` à partir du dessin du
 * booster : les mêmes symboles, entiers, redistribués pour se répéter sans raccord. Elle ne porte que l'opacité des
 * traits (décodée en ALPHA_8, ~3 Mo) : la couleur de la rareté est posée au dessin. Décodée une fois, partagée.
 */
internal object SymbolTileArt {
    @Volatile
    private var bitmap: Bitmap? = null
    private val lock = Mutex()

    fun cached(): Bitmap? = bitmap

    suspend fun load(context: Context): Bitmap? = lock.withLock {
        bitmap ?: withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ALPHA_8
                inScaled = false
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.bg_reveal_symbols, options)
                ?.also { it.prepareToDraw() }
        }.also { bitmap = it }
    }
}

/** Décode la tuile dès l'ouverture de l'écran, bien avant la première carte : aucun décodage pendant un fondu. */
suspend fun preloadRevealSymbols(context: Context) {
    SymbolTileArt.load(context.applicationContext)
}
