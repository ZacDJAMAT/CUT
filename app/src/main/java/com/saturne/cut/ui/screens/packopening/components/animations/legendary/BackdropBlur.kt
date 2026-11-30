package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import android.content.Context
import android.graphics.Bitmap
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Size
import coil.transform.Transformation

// Flou du fond calculé une seule fois, au chargement, sur une petite version de l'image : à l'écran ce n'est plus qu'une image agrandie.

private const val BLURRED_WIDTH = 480
private const val BLURRED_HEIGHT = 270

/** Rayon du flou, en pixels de la petite image (environ dix fois plus à l'écran). */
private const val BLUR_RADIUS = 1

/** Passes successives : trois flous uniformes ressemblent à un flou gaussien. */
private const val BLUR_PASSES = 3

/** Requête de l'image de fond, floutée. La même sert au préchargement, qui remplit ainsi le cache avec le résultat. */
internal fun backdropRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(BLURRED_WIDTH, BLURRED_HEIGHT)
        .scale(Scale.FILL)
        .transformations(BlurTransformation)
        .build()

private object BlurTransformation : Transformation {
    override val cacheKey = "backdropBlur-$BLUR_RADIUS-$BLUR_PASSES"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        boxBlur(pixels, width, height, BLUR_RADIUS, BLUR_PASSES)
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }
}

/** Flou uniforme d'une image opaque, en place : chaque passe moyenne les lignes puis les colonnes. Les bords sont prolongés. */
internal fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int) {
    val buffer = IntArray(pixels.size)
    repeat(passes) {
        // Chaque sens écrit dans l'autre tableau : après les deux, le résultat est revenu dans [pixels]
        blurLines(pixels, buffer, lines = height, length = width, lineStep = width, step = 1, radius = radius)
        blurLines(buffer, pixels, lines = width, length = height, lineStep = 1, step = width, radius = radius)
    }
}

/** Moyenne glissante le long de [lines] suites de [length] pixels espacés de [step]. */
private fun blurLines(source: IntArray, target: IntArray, lines: Int, length: Int, lineStep: Int, step: Int, radius: Int) {
    val window = 2 * radius + 1
    for (line in 0 until lines) {
        val start = line * lineStep
        var red = 0
        var green = 0
        var blue = 0
        fun add(index: Int, sign: Int) {
            val color = source[start + index.coerceIn(0, length - 1) * step]
            red += sign * (color shr 16 and 0xFF)
            green += sign * (color shr 8 and 0xFF)
            blue += sign * (color and 0xFF)
        }
        for (i in -radius..radius) add(i, 1)
        for (i in 0 until length) {
            target[start + i * step] = (0xFF shl 24) or (red / window shl 16) or (green / window shl 8) or (blue / window)
            add(i - radius, -1)
            add(i + radius + 1, 1)
        }
    }
}
