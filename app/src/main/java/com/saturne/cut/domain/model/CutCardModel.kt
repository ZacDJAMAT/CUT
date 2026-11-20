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
    val mythDescription: String? = null, // Uniquement pour les cartes Mythe : description du mythe, affichée quand la pellicule brûle
    val notorietyScore: Double? = null,
    val tmdbId: Int? = null,
    // Détails lus dans la base locale pour la révélation des cartes légendaires (voir LegendaryInfoRepository)
    val releaseDate: String? = null, // Film / Série : date ISO yyyy-MM-dd
    val genres: List<String> = emptyList(), // Film / Série
    val birthDate: String? = null, // Personne : date ISO yyyy-MM-dd
    val deathDate: String? = null,
    val birthPlace: String? = null // Personne : lieu libre fourni par TMDB (« Brooklyn, New York, USA »)
)