package com.saturne.cut.ui.screens.profile.showcase

import com.saturne.cut.domain.collection.ShowcaseSelection
import com.saturne.cut.domain.model.CutCardModel

/** Une carte possédée proposée dans l'éditeur. */
data class ShowcaseEditorCard(val card: CutCardModel, val count: Int)

/**
 * Éditeur de vitrine.
 * @property cards cartes possédées, meilleures d'abord
 * @property selection identifiants choisis, dans l'ordre d'affichage
 * @property saving un enregistrement est en cours
 * @property finished l'enregistrement a réussi : l'écran se ferme
 */
data class ShowcaseEditorUiState(
    val loading: Boolean = true,
    val cards: List<ShowcaseEditorCard> = emptyList(),
    val selection: List<String> = emptyList(),
    val saving: Boolean = false,
    val error: String? = null,
    val finished: Boolean = false,
) {
    val full: Boolean get() = ShowcaseSelection.isFull(selection)
}
