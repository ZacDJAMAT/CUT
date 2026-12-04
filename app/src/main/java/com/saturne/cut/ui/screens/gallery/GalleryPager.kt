package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.CutErrorState
import com.saturne.cut.ui.components.CutLoadingState
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private val PAGE_INDICATOR_SIZE = 14.sp

/** Opacité d'une flèche sans page de ce côté. */
private const val DISABLED_ARROW_ALPHA = 0.25f

/**
 * Toutes les cartes du jeu, page par page : navigation par swipe ou par les flèches de la barre fixée en bas, hors de la grille.
 * @param observePage flux d'une page, chargé à la demande
 * @param onRetry relance le chargement de la galerie après l'échec d'une page ; la page elle-même est relue ici
 * @param onPageFailed la page affichée est en échec : plus rien n'y défile, l'en-tête et la barre doivent se redéployer
 */
@Composable
internal fun AllCardsPager(
    state: GalleryUiState.AllCards,
    observePage: (CatalogCriteria, Int) -> Flow<GalleryPage>,
    onCardClick: (GalleryCard, Rect) -> Unit,
    onRetry: () -> Unit,
    onPageFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { state.pageCount })
    val scope = rememberCoroutineScope()
    // Relit les pages après « Réessayer » : la galerie rechargée peut garder les mêmes critères, donc les mêmes clés
    var pageRetries by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { it },
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val pageState by produceState<GalleryPage>(GalleryPage.Loading, state.criteria, page, pageRetries) {
                // Repart du chargement à chaque relecture : un nouvel échec après « Réessayer » reste perceptible
                value = GalleryPage.Loading
                observePage(state.criteria, page).collect { value = it }
            }
            val failedInView = pageState == GalleryPage.Failed && page == pagerState.currentPage
            LaunchedEffect(failedInView) { if (failedInView) onPageFailed() }
            when (val current = pageState) {
                GalleryPage.Loading -> CutLoadingState()
                is GalleryPage.Loaded -> GalleryGrid(current.cards, onCardClick)
                GalleryPage.Failed -> CutErrorState(stringResource(R.string.collection_load_error), onRetry = {
                    pageRetries++
                    onRetry()
                })
            }
        }
        // Une seule page : rien à naviguer, la barre ne prend pas de place
        if (state.pageCount > 1) {
            val currentPage = pagerState.currentPage
            PageNavigationBar(
                currentPage = currentPage,
                pageCount = state.pageCount,
                onPrevious = { scope.launch { pagerState.animateScrollToPage(currentPage - 1) } },
                onNext = { scope.launch { pagerState.animateScrollToPage(currentPage + 1) } }
            )
        }
    }
}

/** Barre compacte ‹ « 2 / 12 » › ; les flèches ont la cible tactile standard de 48 dp. */
@Composable
private fun PageNavigationBar(
    currentPage: Int,
    pageCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val pageNumber = currentPage + 1
    val description = stringResource(R.string.collection_page_description, pageNumber, pageCount)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageArrow(
            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            stringResource(R.string.collection_page_previous),
            enabled = currentPage > 0,
            onClick = onPrevious,
        )
        Text(
            text = stringResource(R.string.collection_page_indicator, pageNumber, pageCount),
            color = SheetColors.OnDark,
            fontSize = PAGE_INDICATOR_SIZE,
            // Annoncé à chaque changement de page, même par swipe
            modifier = Modifier.semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            }
        )
        PageArrow(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            stringResource(R.string.collection_page_next),
            enabled = currentPage < pageCount - 1,
            onClick = onNext,
        )
    }
}

@Composable
private fun PageArrow(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = SheetColors.OnDark,
            disabledContentColor = SheetSoft.copy(alpha = DISABLED_ARROW_ALPHA),
        ),
    ) {
        Icon(icon, contentDescription = description)
    }
}
