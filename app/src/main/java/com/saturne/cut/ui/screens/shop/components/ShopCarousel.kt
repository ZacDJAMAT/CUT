package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import com.saturne.cut.domain.shop.ShopOffer
import com.saturne.cut.ui.components.boosterStyle
import com.saturne.cut.ui.screens.shop.nameRes
import kotlin.math.absoluteValue

/** Part de la largeur prise par le sachet central : ses voisins dépassent de chaque côté. */
private const val CENTER_PACK_WIDTH_FRACTION = 0.62f

/** Part de la hauteur disponible prise par le sachet central. */
private const val CENTER_PACK_HEIGHT_FRACTION = 0.94f

/** Échelle et opacité d'un sachet voisin, une page plus loin. */
private const val NEIGHBOR_SCALE = 0.76f
private const val NEIGHBOR_ALPHA = 0.45f

/**
 * Carrousel des sachets à balayer : le sachet de la page courante au centre, en grand, ses voisins plus petits et
 * estompés. La taille suit la place disponible (petit écran, grande police) sans dépasser celle d'origine.
 */
@Composable
internal fun ShopCarousel(offers: List<ShopOffer>, pagerState: PagerState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val byHeight = maxHeight * CENTER_PACK_HEIGHT_FRACTION * (PACK_NATIVE_WIDTH_DP / PACK_NATIVE_HEIGHT_DP)
        val packWidth = min(min(maxWidth * CENTER_PACK_WIDTH_FRACTION, byHeight), PACK_NATIVE_WIDTH_DP).coerceAtLeast(0.dp)
        val sidePadding = ((maxWidth - packWidth) / 2).coerceAtLeast(0.dp)
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(packWidth),
            contentPadding = PaddingValues(horizontal = sidePadding),
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) { page ->
            val offer = offers[page]
            ShopPackImage(
                style = offer.tier.boosterStyle(),
                width = packWidth,
                description = stringResource(offer.tier.nameRes()),
                modifier = Modifier
                    .wrapContentSize()
                    // Lu au dessin : le balayage ne recompose pas les sachets à chaque image
                    .graphicsLayer {
                        val distance = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                        val scale = lerp(1f, NEIGHBOR_SCALE, distance)
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(1f, NEIGHBOR_ALPHA, distance)
                    },
            )
        }
    }
}
