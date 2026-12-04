package com.saturne.cut.domain.collection

/**
 * Choix des cartes de la vitrine du profil. La vitrine est choisie par le joueur et ne bouge jamais toute seule :
 * ouvrir des packs ne la modifie pas. Seule exception, la toute première fois : une photo des meilleures cartes.
 */
object ShowcasePicker {
    const val SHOWCASE_SIZE = 5

    /** Place vide dans la vitrine enregistrée : les places gardent leur position quand on retire une carte. */
    const val EMPTY_SLOT = ""

    /** Ordre « meilleures d'abord » : rareté, puis notoriété, puis identifiant pour un ordre stable. */
    val BEST_FIRST: Comparator<OwnedCard> = compareByDescending<OwnedCard> { it.rarityId }
        .thenByDescending { it.notorietyScore }
        .thenBy { it.id }

    /**
     * @param saved vitrine enregistrée ; null = jamais configurée
     * @param owned cartes possédées
     * @return les [SHOWCASE_SIZE] places, dans leur ordre : null pour une place vide, une carte qui n'est plus possédée
     *   ou un doublon. Rien n'est décalé ni remplacé ; une vitrine jamais configurée ou vide n'a que des places vides.
     */
    fun resolve(saved: List<String>?, owned: List<OwnedCard>): List<OwnedCard?> {
        val ownedById = owned.associateBy { it.id }
        val seen = HashSet<String>()
        return List(SHOWCASE_SIZE) { index ->
            saved?.getOrNull(index)?.takeIf { seen.add(it) }?.let { ownedById[it] }
        }
    }

    /**
     * Vitrine à enregistrer une seule fois, quand elle n'a jamais été configurée : les 5 meilleures cartes du moment,
     * figées ensuite. Null s'il n'y a rien à enregistrer (déjà configurée, même vide, ou aucune carte possédée).
     */
    fun initialSnapshot(saved: List<String>?, owned: List<OwnedCard>): List<String>? =
        if (saved == null && owned.isNotEmpty()) owned.sortedWith(BEST_FIRST).take(SHOWCASE_SIZE).map { it.id } else null
}
