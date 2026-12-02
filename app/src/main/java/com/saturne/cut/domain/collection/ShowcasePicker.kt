package com.saturne.cut.domain.collection

/**
 * Choix des cartes de la vitrine du profil. La vitrine est choisie par le joueur et ne bouge jamais toute seule :
 * ouvrir des packs ne la modifie pas. Seule exception, la toute première fois : une photo des meilleures cartes.
 */
object ShowcasePicker {
    const val SHOWCASE_SIZE = 5

    /** Ordre « meilleures d'abord » : rareté, puis notoriété, puis identifiant pour un ordre stable. */
    val BEST_FIRST: Comparator<OwnedCard> = compareByDescending<OwnedCard> { it.rarityId }
        .thenByDescending { it.notorietyScore }
        .thenBy { it.id }

    /**
     * @param saved vitrine enregistrée ; null = jamais configurée
     * @param owned cartes possédées
     * @return les cartes enregistrées encore possédées, sans doublon, dans leur ordre. Une carte qui n'est plus
     *   possédée disparaît sans être remplacée ; une vitrine jamais configurée ou vide reste vide.
     */
    fun resolve(saved: List<String>?, owned: List<OwnedCard>): List<OwnedCard> {
        val ownedById = owned.associateBy { it.id }
        return saved.orEmpty().distinct().mapNotNull { ownedById[it] }.take(SHOWCASE_SIZE)
    }

    /**
     * Vitrine à enregistrer une seule fois, quand elle n'a jamais été configurée : les 5 meilleures cartes du moment,
     * figées ensuite. Null s'il n'y a rien à enregistrer (déjà configurée, même vide, ou aucune carte possédée).
     */
    fun initialSnapshot(saved: List<String>?, owned: List<OwnedCard>): List<String>? =
        if (saved == null && owned.isNotEmpty()) owned.sortedWith(BEST_FIRST).take(SHOWCASE_SIZE).map { it.id } else null
}
