package com.saturne.cut.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saturne.cut.R
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryFilmStripOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LoopingRawVideo
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelCenterOffsetY
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelHeight
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelWidth

// Parties de [CutCard] propres à la révélation d'une carte légendaire à l'ouverture d'un pack.

/**
 * Ouverture ([open], 0..1) d'une fenêtre transparente à la place de la bobine, pour voir la pellicule derrière la carte.
 * Sans [open], la carte est dessinée normalement.
 */
internal fun Modifier.reelWindowCutout(open: (() -> Float)?): Modifier = if (open == null) this else this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val opening = open()
        if (opening > 0f) {
            val w = ReelWidth.toPx()
            val h = ReelHeight.toPx()
            drawRoundRect(
                color = Color.Black.copy(alpha = opening),
                topLeft = Offset((size.width - w) / 2f, size.height / 2f + ReelCenterOffsetY.toPx() - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(4.dp.toPx()),
                blendMode = BlendMode.DstOut
            )
        }
    }

/**
 * Zone d'affiche d'une carte légendaire : la vidéo de pellicule (avec l'info en cours en grand)
 * jusqu'à la fin de la révélation, puis fondu vers l'affiche avec un éclat blanc.
 */
@Composable
internal fun LegendaryPoster(
    imageUrl: String?,
    contentDescription: String,
    accentColor: Color,
    state: LegendaryRevealState
) {
    val imageAlpha by animateFloatAsState(if (state.finished) 1f else 0f, tween(600), label = "legendaryPoster")
    val flash = remember { Animatable(0f) }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            flash.snapTo(0.8f)
            flash.animateTo(0f, tween(700))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.playVideo && imageAlpha < 1f) {
            LoopingRawVideo(resId = R.raw.legendary_film_overlay, modifier = Modifier.fillMaxSize())
        }
        if (state.playVideo && imageAlpha < 1f) {
            LegendaryFilmStripOverlay(modifier = Modifier.fillMaxSize())
        }
        // L'affiche est chargée dès le départ (alpha 0) pour apparaître sans délai
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = if (state.finished) contentDescription else null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imageAlpha }
            )
        } else if (state.finished) {
            NoImagePlaceholder()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = flash.value }
                .background(Color(0xFFFFF1B8))
        )
    }
}

/** Infos déjà révélées (hors type, affiché dans l'en-tête), qui se posent une à une dans le talon. */
@Composable
internal fun LegendaryStubLines(
    state: LegendaryRevealState,
    accentColor: Color
) {
    // Le talon ne fait que ~44 dp de haut : une info par ligne (libellé + valeur) pour que rien ne soit coupé,
    // notamment l'année des dates
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        state.revealedItems.drop(1).forEach { item ->
            key(item.label) {
                AnimatedVisibility(
                    visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                    enter = fadeIn(tween(500))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = item.label,
                            color = accentColor,
                            fontSize = 7.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = item.value,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = if (item.isFlag) 14.sp else 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
