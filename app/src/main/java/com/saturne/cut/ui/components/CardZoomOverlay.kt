package com.saturne.cut.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.layout.BoxWithConstraints
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.launch

private val NATIVE_W = 240.dp
private val NATIVE_H = 436.dp

/** Carte sélectionnée pour l'aperçu en grand, avec sa position d'origine (coordonnées fenêtre). */
data class ZoomedCard(val card: CutCardModel, val origin: Rect)

/**
 * Rend l'élément cliquable et fournit ses bornes (coordonnées fenêtre) au clic,
 * pour que [CardZoomOverlay] puisse animer l'agrandissement depuis cette position.
 */
fun Modifier.clickableWithBounds(onClick: (Rect) -> Unit): Modifier = composed {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    this
        .onGloballyPositioned { bounds = it.boundsInWindow() }
        .clickable { onClick(bounds) }
}

/**
 * Aperçu plein écran d'une carte : fond sombre, carte agrandie au centre,
 * animation de zoom depuis la position d'origine. Tap n'importe où ou retour pour fermer.
 */
@Composable
fun CardZoomOverlay(
    zoomed: ZoomedCard,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var containerOrigin by remember { mutableStateOf(Offset.Zero) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 300, easing = FastOutSlowInEasing))
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    BackHandler(onBack = ::close)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { containerOrigin = it.positionInWindow() }
            .graphicsLayer { alpha = 1f }
            .background(Color.Black.copy(alpha = 0.85f * progress.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = ::close,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val aspect = NATIVE_W.value / NATIVE_H.value
        // La carte occupe au maximum 85 % de la largeur et 85 % de la hauteur disponibles.
        val maxW = maxWidth * 0.85f
        val maxH = maxHeight * 0.85f
        val cardW = minOf(maxW, maxH * aspect)
        val cardWPx = with(density) { cardW.toPx() }

        // La carte est composée exactement à la taille de la carte d'origine (même mise en page,
        // mêmes retours à la ligne) puis agrandie par une échelle uniforme : c'est la même carte,
        // en plus grosse.
        val origin = zoomed.origin
        val layoutWPx = if (origin.width > 0f) origin.width else with(density) { NATIVE_W.toPx() }
        val layoutW = with(density) { layoutWPx.toDp() }
        val layoutH = layoutW / aspect
        val startScale = 1f
        val endScale = cardWPx / layoutWPx
        val containerCenter = Offset(
            containerOrigin.x + with(density) { maxWidth.toPx() } / 2f,
            containerOrigin.y + with(density) { maxHeight.toPx() } / 2f,
        )
        val startShift = origin.center - containerCenter

        Box(
            modifier = Modifier
                .size(layoutW, layoutH)
                .graphicsLayer {
                    val p = progress.value
                    val s = lerp(startScale, endScale, p)
                    scaleX = s
                    scaleY = s
                    translationX = lerp(startShift.x, 0f, p)
                    translationY = lerp(startShift.y, 0f, p)
                }
                // Absorbe le tap sur la carte elle-même (seul le fond ferme l'aperçu).
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::close,
                )
        ) {
            CutCard(card = zoomed.card, modifier = Modifier.fillMaxSize())
        }
    }
}
