package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.ui.components.CutEmptyState
import com.saturne.cut.ui.components.CutErrorState
import com.saturne.cut.ui.components.CutLoadingState
import com.saturne.cut.ui.components.CutStateAction
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.LocalCardZoom

@Composable
fun CardGalleryScreen(
    viewModel: CardGalleryViewModel = run {
        val appContext = LocalContext.current.applicationContext as android.app.Application
        viewModel { CardGalleryViewModel(appContext) }
    }
) {
    val state by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filters by viewModel.filterState.collectAsState()
    val progress by viewModel.progress.collectAsState()

    var sortOpen by rememberSaveable { mutableStateOf(false) }
    val zoomCard = LocalCardZoom.current
    val onCardClick = { galleryCard: GalleryCard, bounds: Rect -> zoomCard(galleryCard.zoomedFrom(bounds)) }

    // Recherche, mode et filtres se replient quand on descend dans les cartes et réapparaissent dès qu'on remonte :
    // plus de place pour les cartes. La barre du haut se replie aussi, via CutTabScaffold.
    val header = rememberCollapsingHeaderState()
    var barExpandRequests by remember { mutableIntStateOf(0) }
    val expandAll: () -> Unit = {
        header.expand()
        barExpandRequests++
    }
    // Changer de mode repart déployé ; sans grille, plus rien ne défile pour faire revenir l'en-tête et la barre,
    // et le glissé de l'en-tête est coupé pour qu'il ne puisse plus se replier
    val hasGrid = state.hasGrid()
    LaunchedEffect(filters.showAllCards) { expandAll() }
    LaunchedEffect(hasGrid) { if (!hasGrid) expandAll() }

    CutTabScaffold(
        modifier = Modifier.nestedScroll(header.connection),
        topBar = { CollectionActionBar(progress) },
        expandSignal = barExpandRequests,
    ) {
        CollapsibleHeader(header, dragEnabled = hasGrid) {
            CollectionHeader(
                filters = filters,
                searchQuery = searchQuery,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onSearchFocused = expandAll,
                onShowAllCardsChange = viewModel::setShowAllCards,
                onOpenSort = { sortOpen = true },
                onToggleKind = viewModel::toggleKindFilter,
                onToggleRarity = viewModel::toggleRarityFilter,
            )
        }

        val clearAction = CutStateAction(stringResource(R.string.collection_clear_search_and_filters), viewModel::clearSearchAndFilters)
        when (val currentState = state) {
            is GalleryUiState.Loading -> CutLoadingState()
            is GalleryUiState.Error -> CutErrorState(stringResource(currentState.reason.messageRes()), onRetry = viewModel::refresh)
            is GalleryUiState.Success -> when {
                // De nouveaux critères remettent la grille en haut ; une mise à jour de la collection garde la position
                currentState.cards.isNotEmpty() -> key(currentState.criteria) { GalleryGrid(currentState.cards, onCardClick) }
                currentState.narrowed -> CutEmptyState(stringResource(R.string.collection_no_result), action = clearAction)
                else -> CutEmptyState(stringResource(R.string.collection_empty))
            }
            // Le catalogue n'est jamais vide : aucun résultat vient forcément de la recherche ou des filtres
            is GalleryUiState.AllCards -> if (currentState.totalCount == 0) {
                CutEmptyState(stringResource(R.string.collection_no_result), action = clearAction)
            } else {
                // De nouveaux critères repartent de la première page, en haut
                key(currentState.criteria) {
                    AllCardsPager(
                        currentState, viewModel::observeCatalogPage, onCardClick,
                        onRetry = viewModel::refresh,
                        onPageFailed = expandAll,
                    )
                }
            }
        }
    }

    if (sortOpen) {
        CollectionSortSheet(applied = filters, onApply = viewModel::applySort, onDismiss = { sortOpen = false })
    }
}

/** Vrai si des cartes sont montrées, donc s'il y a quelque chose à faire défiler. */
private fun GalleryUiState.hasGrid(): Boolean = when (this) {
    is GalleryUiState.Success -> cards.isNotEmpty()
    is GalleryUiState.AllCards -> totalCount > 0
    GalleryUiState.Loading, is GalleryUiState.Error -> false
}

/** Message d'erreur montré au joueur pour une cause de chargement. */
private fun GalleryLoadError.messageRes(): Int = when (this) {
    GalleryLoadError.LOCAL_DATA -> R.string.collection_load_error
}

/** Sous l'en-tête de l'app (qui porte le logo et le titre), la progression de la collection, à droite. */
@Composable
private fun CollectionActionBar(progress: CollectionProgress?) {
    Row(Modifier.fillMaxWidth().padding(end = 16.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        CollectionProgressAction(progress)
    }
}
