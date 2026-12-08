package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.effects.trickHash

/**
 * Visuel de la carte Figurine (jeton de Produits dérivés) : le stormtrooper (image `figurine_stormtrooper`) sur un fond d'espace bleu nuit étoilé,
 * comme une affiche. La carte l'affiche à la place d'une affiche TMDB quand `CardFaceUi.figurine` est vrai.
 */

/** Rapport hauteur sur largeur d'une carte du plateau. */
internal val ART_RATIO = CardSize.BOARD.heightDp / CardSize.BOARD.widthDp

private val SpaceCore = Color(0xFF1B2C5C)
private val SpaceEdge = Color(0xFF04060E)

/** Étoiles du fond : abscisse et ordonnée (fractions de la carte) et rayon (fraction de la largeur). */
private val BackStars: List<Triple<Float, Float, Float>> = List(18) { i ->
    Triple(trickHash(i * 3 + 1), trickHash(i * 3 + 2), 0.004f + trickHash(i * 3 + 3) * 0.006f)
}

/** Fond d'espace : un dégradé radial bleu nuit et quelques étoiles, sur toute la carte. */
private fun DrawScope.drawSpaceBackdrop() {
    drawRect(Brush.radialGradient(listOf(SpaceCore, SpaceEdge), Offset(size.width * 0.5f, size.height * 0.4f), size.height * 0.75f))
    for ((x, y, r) in BackStars) drawCircle(Color.White.copy(alpha = 0.55f), r * size.width, Offset(x * size.width, y * size.height * 0.7f))
}

/** Affiche de la Figurine, à poser en plein cadre d'une carte. */
@Composable
internal fun FigurinePoster(modifier: Modifier = Modifier) {
    Box(modifier.drawBehind { drawSpaceBackdrop() }) {
        // Le personnage occupe le haut de la carte : le bas porte le titre et les stats
        Image(
            painter = painterResource(R.drawable.figurine_stormtrooper), contentDescription = null,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.72f).padding(start = 6.dp, end = 6.dp, top = 8.dp),
            contentScale = ContentScale.Fit, alignment = Alignment.TopCenter,
        )
    }
}
