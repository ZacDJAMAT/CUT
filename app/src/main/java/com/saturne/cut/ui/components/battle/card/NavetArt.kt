package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.saturne.cut.R

/**
 * Visuel de la carte Navet (jeton d'Infiltration) : le logo des Razzie Awards (`razzie_awards`, la framboise des pires films) sur un fond or terni,
 * comme une affiche. La carte l'affiche à la place d'une affiche TMDB quand `CardFaceUi.navet` est vrai.
 */

internal val NavetGoldLight = Color(0xFFF3DE8A)
internal val NavetGoldDark = Color(0xFF8A6A12)

/** Affiche du Navet, à poser en plein cadre d'une carte. */
@Composable
internal fun NavetPoster(modifier: Modifier = Modifier) {
    Box(
        modifier.drawBehind {
            drawRect(Brush.radialGradient(listOf(NavetGoldLight, NavetGoldDark), Offset(size.width * 0.5f, size.height * 0.36f), size.height * 0.85f))
        },
    ) {
        // Le logo occupe le haut de la carte : le bas porte le titre et les stats
        Image(
            painter = painterResource(R.drawable.razzie_awards), contentDescription = null,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.74f).padding(start = 6.dp, end = 6.dp, top = 8.dp),
            contentScale = ContentScale.Fit, alignment = Alignment.TopCenter,
        )
    }
}
