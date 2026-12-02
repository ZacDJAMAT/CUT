package com.saturne.cut.domain.collection

/** Choix des cartes de la vitrine du profil. */
object ShowcasePicker {
    const val SHOWCASE_SIZE = 5

    /** Ordre « meilleures d'abord » : rareté, puis notoriété, puis identifiant pour un ordre stable. */
    val BEST_FIRST: Comparator<OwnedCard> = compareByDescending<OwnedCard> { it.rarityId }
        .thenByDescending { it.notorietyScore }
        .thenBy { it.id }

    /**
     * @param saved vitrine enregistrée par l'utilisateur ; null = automatique
     * @param owned cartes possédées
     * @return les cartes enregistrées encore possédées, sans doublon, dans leur ordre ; à défaut les 5 meilleures
     */
    fun resolve(saved: List<String>?, owned: List<OwnedCard>): List<OwnedCard> {
        val ownedById = owned.associateBy { it.id }
        val chosen = saved.orEmpty().distinct().mapNotNull { ownedById[it] }.take(SHOWCASE_SIZE)
        // Une vitrine vide (aucune carte enregistrée encore possédée) ne montrerait rien : on retombe sur l'automatique
        return chosen.ifEmpty { owned.sortedWith(BEST_FIRST).take(SHOWCASE_SIZE) }
    }
}
