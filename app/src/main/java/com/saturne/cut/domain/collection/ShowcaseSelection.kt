package com.saturne.cut.domain.collection

/**
 * Règles de l'éditeur de vitrine : [ShowcasePicker.SHOWCASE_SIZE] places fixes, chacune vide (null) ou occupée par une carte.
 * Retirer une carte vide sa place sans décaler les autres.
 */
object ShowcaseSelection {

    /** Sélection de départ : la vitrine affichée aujourd'hui, pour que l'utilisateur parte de ce qu'il voit. */
    fun initial(saved: List<String>?, owned: List<OwnedCard>): List<String?> =
        ShowcasePicker.resolve(saved, owned).map { it?.id }

    /**
     * Retire [cardId] s'il est en vitrine (sa place devient vide), sinon le pose dans la première place vide.
     * Vitrine pleine : un ajout est ignoré, l'éditeur propose alors un échange ([replace]).
     */
    fun toggle(selection: List<String?>, cardId: String): List<String?> {
        val current = selection.indexOf(cardId)
        if (current >= 0) return replace(selection, current, null)
        val free = selection.indexOf(null)
        return if (free >= 0) replace(selection, free, cardId) else selection
    }

    /** Met [cardId] (ou une place vide) à la place [slot]. */
    fun replace(selection: List<String?>, slot: Int, cardId: String?): List<String?> =
        selection.mapIndexed { index, id -> if (index == slot) cardId else id }

    fun isFull(selection: List<String?>): Boolean = selection.none { it == null }

    /** Place d'affichage (1 à 5) de [cardId], ou null s'il n'est pas en vitrine. */
    fun rankOf(selection: List<String?>, cardId: String): Int? = selection.indexOf(cardId).takeIf { it >= 0 }?.plus(1)

    /** Forme enregistrée : les places vides deviennent [ShowcasePicker.EMPTY_SLOT] pour garder les positions. */
    fun toSaved(selection: List<String?>): List<String> = selection.map { it ?: ShowcasePicker.EMPTY_SLOT }
}
