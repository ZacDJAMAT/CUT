package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader

/** Opacité du voile noir posé sur l'image : la carte et les textes restent lisibles. */
private const val VEIL_ALPHA = 0.55f

/** Durée du fondu d'apparition de l'image une fois chargée. */
const val BACKDROP_FADE_IN_MS = 1000

/**
 * Fond d'une légendaire ou d'une mythique : image horizontale de l'œuvre, floutée, en parallaxe gyroscopique sous un voile noir uni. Elle apparaît
 * en fondu une fois chargée. Le flou est calculé au chargement (voir [backdropRequest]) : à l'écran, une image et un aplat ne coûtent presque rien.
 * Sans URL, rien n'est dessiné.
 *
 * @param backdropUrl URL du backdrop 16:9 (null → rien).
 * @param parallax état d'orientation ; par défaut lié au cycle de vie de l'écran (écouté seulement quand le fond est affiché).
 */
@Composable
fun LegendaryBackdrop(
    backdropUrl: String?,
    modifier: Modifier = Modifier,
    parallax: GyroscopeParallaxState = rememberGyroscopeParallax(),
    overscan: Float = 1.15f,
    maxOffset: Dp = 40.dp,
) {
    if (backdropUrl == null) return

    // Fondu d'apparition : l'image arrive une fois chargée, au lieu de surgir d'un coup
    val loaded = remember(backdropUrl) { mutableStateOf(false) }
    val fade = animateFloatAsState(
        targetValue = if (loaded.value) 1f else 0f,
        animationSpec = tween(BACKDROP_FADE_IN_MS, easing = FastOutSlowInEasing),
        label = "backdropFadeIn",
    )

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        if (!LocalInspectionMode.current) {
            val context = LocalContext.current
            val request = remember(backdropUrl) { backdropRequest(context, backdropUrl) }
            AsyncImage(
                model = request,
                imageLoader = context.imageLoader, // singleton Coil de l'application
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded.value = true },
                // Capteur et fondu lus ici seulement, en phase de rendu : aucune recomposition quand le téléphone bouge
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    alpha = fade.value
                    scaleX = overscan
                    scaleY = overscan
                    // Marge disponible de chaque côté grâce à l'agrandissement : jamais dépassée (pas de bords vides)
                    val limitX = size.width * (overscan - 1f) / 2f
                    val limitY = size.height * (overscan - 1f) / 2f
                    translationX = (parallax.roll * maxOffset.toPx()).coerceIn(-limitX, limitX)
                    translationY = (parallax.pitch * maxOffset.toPx()).coerceIn(-limitY, limitY)
                },
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = VEIL_ALPHA)))
    }
}
