package com.saturne.cut.ui.screens.packopening.components.sealed

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/**
 * Image du rabat (le haut du sachet, au-dessus de la ligne), capturée une seule fois quand le sachet est approché,
 * pour être déformée en maillage ([FlapMesh]) pendant la découpe et l'envol. Capturée à l'échelle du sachet approché
 * pour rester nette une fois agrandie. Tant qu'elle n'est pas prête, [bitmap] est null : le rabat reste un découpage.
 */
@Stable
internal class FlapSnapshot(private val layer: GraphicsLayer, private val captureScale: Float) {
    /** Copie logicielle de la capture (un bitmap matériel ferait échouer un éventuel rendu logiciel). */
    var bitmap: Bitmap? by mutableStateOf(null)
        private set
    /**
     * Simple drapeau (et non un état Compose) : écrit pendant le dessin qui le lit, un état provoquerait une image de
     * plus pour rien. [capture] est réveillé par [recording].
     */
    private var recorded = false
    private val recording = CompletableDeferred<Unit>()

    /** Pinceau du maillage, filtré pour que la texture reste lisse en se tordant. */
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /**
     * À appeler dans le `drawWithContent` du rabat : enregistre une fois son contenu (sans le voile ni le reflet, que
     * le maillage applique lui-même), limité à la hauteur [lineY] du rabat.
     */
    fun ContentDrawScope.recordOnce(lineY: Float) {
        if (recorded) return
        val captured = IntSize(ceil(size.width * captureScale).toInt(), ceil(lineY * captureScale).toInt())
        layer.record(captured) {
            scale(captureScale, captureScale, pivot = Offset.Zero) { this@recordOnce.drawContent() }
        }
        recorded = true
        recording.complete(Unit)
    }

    /** Attend l'enregistrement, puis en tire le bitmap une fois pour toutes. */
    suspend fun capture() {
        recording.await()
        val image = layer.toImageBitmap().asAndroidBitmap()
        bitmap = withContext(Dispatchers.Default) {
            image.copy(Bitmap.Config.ARGB_8888, false).also { image.recycle() }
        }
    }

    /** Libère la copie quand le sachet quitte l'écran (un bitmap par pack, inutile de l'attendre du ramasse-miettes). */
    fun release() {
        bitmap?.recycle()
        bitmap = null
    }

    /** Dessine le rabat capturé, déformé selon [mesh] (sommets dans le repère du sachet non mis à l'échelle). */
    fun DrawScope.drawFlapMesh(mesh: FlapMesh) {
        val image = bitmap ?: return
        drawIntoCanvas {
            it.nativeCanvas.drawBitmapMesh(image, FLAP_MESH_COLS, FLAP_MESH_ROWS, mesh.vertices, 0, mesh.colors, 0, paint)
        }
    }
}

/** Capture du rabat, lancée dès la composition et terminée au premier enregistrement (à l'approche du sachet). */
@Composable
internal fun rememberFlapSnapshot(captureScale: Float): FlapSnapshot {
    val layer = rememberGraphicsLayer()
    val snapshot = remember(layer, captureScale) { FlapSnapshot(layer, captureScale) }
    LaunchedEffect(snapshot) { snapshot.capture() }
    DisposableEffect(snapshot) { onDispose { snapshot.release() } }
    return snapshot
}
