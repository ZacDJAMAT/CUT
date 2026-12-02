package com.saturne.cut.domain.collection

/** Règles de l'éditeur de vitrine : une sélection ordonnée d'au plus [ShowcasePicker.SHOWCASE_SIZE] cartes. */
object ShowcaseSelection {

    /**
     * Sélection de départ : la vitrine affichée aujourd'hui (enregistrée ou automatique),
     * pour que l'utilisateur parte de ce qu'il voit.
     */
    fun initial(saved: List<String>?, owned: List<OwnedCard>): List<String> =
        ShowcasePicker.resolve(saved, owned).map { it.id }

    /**
     * Ajoute [cardId] en fin de sélection, ou le retire s'il y est déjà (les suivantes remontent d'un rang).
     * Sélection pleine : un ajout est ignoré, l'utilisateur doit d'abord retirer une carte.
     */
    fun toggle(selection: List<String>, cardId: String): List<String> = when {
        cardId in selection -> selection - cardId
        isFull(selection) -> selection
        else -> selection + cardId
    }

    fun isFull(selection: List<String>): Boolean = selection.size >= ShowcasePicker.SHOWCASE_SIZE

    /** Rang d'affichage (1 à 5) de [cardId], ou null s'il n'est pas sélectionné. */
    fun rankOf(selection: List<String>, cardId: String): Int? = selection.indexOf(cardId).takeIf { it >= 0 }?.plus(1)

    /** Valeur à enregistrer : une sélection vide revient à la vitrine automatique (null). */
    fun toSaved(selection: List<String>): List<String>? = selection.ifEmpty { null }
}
