package com.saturne.cut.ui.screens.gallery

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/*
 * Conversion des chargements de la galerie en états, séparée de la ViewModel pour être testée sans Android.
 * Aucun message d'exception ne remonte dans l'état : il ne dit rien au joueur et peut exposer des détails techniques.
 */

/**
 * Mode « Global » : compte les cartes du catalogue qui répondent à [criteria] ; les pages sont chargées ensuite à la demande.
 * Une annulation est relancée (nouvelle saisie, écran quitté) ; tout autre échec devient [GalleryLoadError.LOCAL_DATA].
 */
internal suspend fun loadCatalogTotal(
    criteria: CatalogCriteria,
    countCards: suspend (CatalogCriteria) -> Int,
): GalleryUiState = try {
    GalleryUiState.AllCards(criteria = criteria, totalCount = countCards(criteria))
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    GalleryUiState.Error(GalleryLoadError.LOCAL_DATA)
}

/**
 * Mode « Ma collection » : chaque liste émise devient un succès ; un échec du flux devient une erreur au lieu de faire planter l'app.
 * @param criteria recherche et réglages qui ont produit la liste (voir [GalleryUiState.Success.criteria])
 */
internal fun Flow<List<GalleryCard>>.toGalleryStates(criteria: CatalogCriteria): Flow<GalleryUiState> =
    map<List<GalleryCard>, GalleryUiState> { GalleryUiState.Success(it, criteria) }
        .catch { failure ->
            failure.rethrowIfFatal()
            emit(GalleryUiState.Error(GalleryLoadError.LOCAL_DATA))
        }

/** Mode « Global » : chaque page lue devient [GalleryPage.Loaded] ; un échec de lecture devient [GalleryPage.Failed]. */
internal fun Flow<List<GalleryCard>>.toPageStates(): Flow<GalleryPage> =
    map<List<GalleryCard>, GalleryPage> { GalleryPage.Loaded(it) }
        .catch { failure ->
            failure.rethrowIfFatal()
            emit(GalleryPage.Failed)
        }

/**
 * État affiché pendant un nouveau chargement : la grille en place reste jusqu'à la nouvelle liste s'il s'agit du même mode
 * (recherche, filtre décoché, « Appliquer »), pour éviter un éclair de chargement ; sinon l'indicateur de chargement.
 */
internal fun GalleryUiState.whileReloading(showAllCards: Boolean): GalleryUiState = when (this) {
    is GalleryUiState.Success -> if (showAllCards) GalleryUiState.Loading else this
    is GalleryUiState.AllCards -> if (showAllCards) this else GalleryUiState.Loading
    GalleryUiState.Loading, is GalleryUiState.Error -> GalleryUiState.Loading
}

/**
 * Une erreur grave de la JVM (mémoire, liaison…) ou une annulation ne se change pas en message « Réessayer » : elle est relancée.
 */
private fun Throwable.rethrowIfFatal() {
    if (this !is Exception || this is CancellationException) throw this
}
