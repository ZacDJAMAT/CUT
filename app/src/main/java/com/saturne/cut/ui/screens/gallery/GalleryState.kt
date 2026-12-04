package com.saturne.cut.ui.screens.gallery

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

const val ALL_CARDS_PAGE_SIZE = 26

/** Tris proposés, dans l'ordre d'affichage de la feuille « Trier ». */
enum class SortOption {
    NOTORIETY_SCORE_DESC,
    NOTORIETY_SCORE_ASC,
    RARITY_DESC,
    RARITY_ASC,
    ALPHABETICAL,
    RELEASE_YEAR,
    /** Cartes obtenues le plus récemment en premier (collection uniquement). */
    ACQUIRED_RECENT,
    /** Cartes obtenues il y a le plus longtemps en premier (collection uniquement). */
    ACQUIRED_OLDEST;

    /** Tri sur la date d'obtention : n'a de sens que pour les cartes possédées. */
    val needsCollection: Boolean get() = this == ACQUIRED_RECENT || this == ACQUIRED_OLDEST

    companion object {
        /** Tri de départ, et repli du catalogue quand le tri choisi n'y existe pas. */
        val DEFAULT = NOTORIETY_SCORE_DESC
    }
}

data class GalleryFilterState(
    val selectedKinds: Set<CardKind> = emptySet(),
    val selectedRarities: Set<CardRarity> = emptySet(),
    val sortOption: SortOption = SortOption.DEFAULT,
    /** Si vrai, affiche toutes les cartes du jeu (les non possédées sont assombries). */
    val showAllCards: Boolean = false
) {
    /**
     * Tri réellement appliqué : le catalogue n'a pas de date d'obtention, un tri par date y retombe sur le tri par défaut.
     * Le choix est gardé dans [sortOption] pour être retrouvé en revenant aux cartes possédées.
     */
    fun effectiveSort(): SortOption =
        if (showAllCards && sortOption.needsCollection) SortOption.DEFAULT else sortOption

    /** Vrai si le tri appliqué est celui par défaut (pas de point doré sur le bouton « Trier » pour lui). */
    fun isSortDefault(): Boolean = effectiveSort() == SortOption.DEFAULT

    /** Vrai si la recherche ou un filtre réduit les cartes montrées : un résultat vide vient alors d'eux. */
    fun isNarrowed(query: String): Boolean =
        query.isNotBlank() || selectedKinds.isNotEmpty() || selectedRarities.isNotEmpty()

    /** Types, raretés et tri remis à zéro, dans le même mode d'affichage. */
    fun cleared(): GalleryFilterState = GalleryFilterState(showAllCards = showAllCards)
}

/**
 * Tri choisi dans la feuille « Trier », gardé tel quel même s'il ne s'applique pas au mode affiché :
 * un tri par date choisi en « Global » prend effet en revenant à « Ma collection » (voir [GalleryFilterState.effectiveSort]).
 */
internal fun GalleryFilterState.withSort(sort: SortOption): GalleryFilterState = copy(sortOption = sort)

/** Ajoute [item] s'il manque, le retire sinon : un filtre de type ou de rareté coché ou décoché. */
internal fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item

/** Une carte de la galerie ; une carte non possédée est assombrie. */
data class GalleryCard(
    val card: CutCardModel,
    val owned: Boolean
)

/** Critères de recherche appliqués : au catalogue complet en mode « Global », à la collection sinon. */
data class CatalogCriteria(
    val query: String,
    val filters: GalleryFilterState
)

/** Cause d'un échec de chargement ; le texte montré au joueur vient de `strings.xml`, jamais de l'exception. */
enum class GalleryLoadError {
    /** Lecture de la base locale (catalogue ou collection) impossible. */
    LOCAL_DATA
}

/** Une page du mode « Global », chargée à la demande par le pager. */
sealed interface GalleryPage {
    data object Loading : GalleryPage
    data class Loaded(val cards: List<GalleryCard>) : GalleryPage
    /** Lecture du catalogue impossible ; le texte montré vient de `strings.xml`. */
    data object Failed : GalleryPage
}

sealed interface GalleryUiState {
    data object Loading : GalleryUiState

    /**
     * Cartes possédées, avec les [criteria] réellement appliqués (après le délai de saisie) : la grille repart en haut quand ils changent,
     * mais garde sa position quand seule la collection change.
     */
    data class Success(val cards: List<GalleryCard>, val criteria: CatalogCriteria) : GalleryUiState {
        /**
         * Vrai si la recherche appliquée ou un filtre réduit la liste : tiré des critères livrés avec elle, il ne peut pas annoncer
         * « collection vide » pendant qu'une recherche effacée attend d'être appliquée.
         */
        val narrowed: Boolean get() = criteria.filters.isNarrowed(criteria.query)
    }
    /** Mode "toutes les cartes" : les pages sont chargées à la demande par le pager. */
    data class AllCards(
        val criteria: CatalogCriteria,
        val totalCount: Int,
        val pageSize: Int = ALL_CARDS_PAGE_SIZE
    ) : GalleryUiState {
        val pageCount: Int get() = ((totalCount + pageSize - 1) / pageSize).coerceAtLeast(1)
    }
    data class Error(val reason: GalleryLoadError) : GalleryUiState
}
