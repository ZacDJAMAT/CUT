package com.saturne.cut.ui.screens.profile.showcase

import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.domain.collection.ShowcaseSelection
import com.saturne.cut.domain.model.CutCardModel
import java.text.Normalizer

/**
 * Éditeur de vitrine.
 * @property cards cartes possédées, meilleures d'abord
 * @property selection les places de la vitrine, dans l'ordre d'affichage ; null pour une place vide
 * @property replacingId carte touchée alors que la vitrine est pleine : elle attend la place qu'elle va prendre
 * @property query recherche par titre dans la collection, sans tenir compte des accents ni de la casse
 * @property saving un enregistrement est en cours
 * @property finished l'enregistrement a réussi : l'écran se ferme
 */
data class ShowcaseEditorUiState(
    val loading: Boolean = true,
    val cards: List<CutCardModel> = emptyList(),
    val selection: List<String?> = List(ShowcasePicker.SHOWCASE_SIZE) { null },
    val replacingId: String? = null,
    val query: String = "",
    val saving: Boolean = false,
    val error: String? = null,
    val finished: Boolean = false,
) {
    val full: Boolean get() = ShowcaseSelection.isFull(selection)

    /** Cartes de la vitrine, place par place. */
    val slotCards: List<CutCardModel?> by lazy {
        val byId = cards.associateBy { it.id }
        selection.map { id -> id?.let(byId::get) }
    }

    /** Collection filtrée par la recherche. */
    val visibleCards: List<CutCardModel> by lazy {
        val q = query.trim().folded()
        if (q.isEmpty()) cards else cards.filter { it.name.folded().contains(q) }
    }
}

/** « Amélie » et « amelie » se retrouvent : accents et casse ne comptent pas dans la recherche. */
internal fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase()

private val DIACRITICS = Regex("\\p{Mn}+")
