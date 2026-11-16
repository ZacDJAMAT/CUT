package com.saturne.cut.domain.model

/**
 * Modèle de données purement visuel d'une carte CUT.
 * Aucune statistique de combat (PV/ATK) n'est présente ici.
 */
data class CutCardModel(
    val id: String,
    val name: String,
    val kind: CardKind,
    val rarity: CardRarity,
    val imageUrl: String? = null,
    val backdropUrl: String? = null,
    val subtitle: String? = null, // Année de sortie (Film/Série) OU Oeuvres connues (Acteur/Réal)
    val director: String? = null,
    val saga: String? = null,
    val mythRecord: String? = null, // Uniquement pour les cartes Mythe
    val notorietyScore: Double? = null,
    val tmdbId: Int? = null // Sert à récupérer les détails (révélation des cartes légendaires)
)