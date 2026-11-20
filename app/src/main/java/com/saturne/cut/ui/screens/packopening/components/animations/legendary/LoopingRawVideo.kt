package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.max

/**
 * Lit en boucle et sans son une vidéo de `res/raw`, recadrée pour remplir toute la zone (center-crop).
 * Basé sur TextureView (et non SurfaceView) pour suivre les rotations 3D et les clips de la carte.
 *
 * Avec [loop] = false la vidéo ne se joue qu'une fois (puis reste sur sa dernière image). Avec [screenBlend] = true elle est
 * fusionnée en mode « Screen » avec ce qu'il y a derrière : son noir est sans effet, seules les parties claires s'ajoutent
 * (la carte reste visible dessous). [alpha] règle alors son opacité (lue au dessin).
 */
@Composable
fun LoopingRawVideo(
    @RawRes resId: Int,
    modifier: Modifier = Modifier,
    loop: Boolean = true,
    screenBlend: Boolean = false,
    alpha: () -> Float = { 1f },
) {
    val blendModifier = if (!screenBlend) Modifier else Modifier.drawWithContent {
        val paint = Paint().apply {
            blendMode = BlendMode.Screen
            this.alpha = alpha()
        }
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            canvas.restore()
        }
    }
    AndroidView(
        modifier = modifier.then(blendModifier),
        factory = { context ->
            val textureView = TextureView(context)
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                private var player: MediaPlayer? = null
                private var surface: Surface? = null
                private var sourceWidth = 0
                private var sourceHeight = 0

                override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                    val newSurface = Surface(st)
                    surface = newSurface
                    player = MediaPlayer().apply {
                        context.resources.openRawResourceFd(resId).use { afd ->
                            setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        }
                        setSurface(newSurface)
                        isLooping = loop
                        setVolume(0f, 0f)
                        setOnVideoSizeChangedListener { _, w, h ->
                            sourceWidth = w
                            sourceHeight = h
                            textureView.centerCrop(w, h)
                        }
                        setOnPreparedListener { it.start() }
                        prepareAsync()
                    }
                }

                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                    textureView.centerCrop(sourceWidth, sourceHeight)
                }

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                    player?.release()
                    player = null
                    surface?.release()
                    surface = null
                    return true
                }

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
            }
            textureView
        },
    )
}

/** TextureView étire la vidéo aux dimensions de la vue : on compense pour obtenir un recadrage « cover ». */
private fun TextureView.centerCrop(videoWidth: Int, videoHeight: Int) {
    if (videoWidth == 0 || videoHeight == 0 || width == 0 || height == 0) return
    val scale = max(width.toFloat() / videoWidth, height.toFloat() / videoHeight)
    setTransform(
        Matrix().apply {
            setScale(
                videoWidth * scale / width,
                videoHeight * scale / height,
                width / 2f,
                height / 2f,
            )
        }
    )
}
