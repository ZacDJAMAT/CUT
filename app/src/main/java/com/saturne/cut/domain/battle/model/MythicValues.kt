package com.saturne.cut.domain.battle.model

/**
 * Valeurs chiffrées des capacités mythiques : source unique, lue par le moteur, les textes de [MythicAbility] et les animations.
 * Une mythique n'a aucun bonus hors de son pouvoir (CineClap/02-regles/mythiques.md).
 * Réglées avec MythicBalanceReportTest, dont l'objectif de victoires dépend du coût.
 *
 * Plafond d'un pouvoir chiffré : le total ATK + PV de la carte (points donnés à son camp ou retirés à l'adversaire).
 * Bonus cumulables : plafond atteint au plus avec 2 cibles ou 2 paliers, et 1,5 fois le plafond au maximum.
 * Pouvoirs touchant les trois salles : 4 cibles en cas courant, 6 au maximum.
 */
object MythicValues {
    // « À la révélation »
    const val RECETTE_ENERGY = 4
    const val RECETTE_ALLY_PV = 4
    const val TRUCAGE_ATK_LOSS = 12
    const val TRUCAGE_PV_LOSS = 18
    const val PREMIERS_MOTS_PER_COST = 1
    const val RACCORD_BONUS = 28
    const val SORTIE_ESTIVALE_DAMAGE = 8
    const val FIGURINES = 2
    const val NAVETS = 3
    const val JURASSIC_BEFORE_YEAR = 1993
    const val JURASSIC_OLD_PV_LOSS = 16
    const val JURASSIC_PV_LOSS = 13
    const val VAGUE_3D_ATK = 5
    const val VAGUE_3D_PV = 6
    const val BANDERSNATCH_BONUS = 34
    const val SATIRE_ATK_LOSS = 11
    const val FRIENDS_PV = 12
    const val SOPRANO_PV = 40
    const val TOUT_D_UN_COUP_CARDS = 4
    const val TOUT_D_UN_COUP_PV_PER_CARD = 4

    // Permanentes
    const val IMAGE_PAR_IMAGE_PV_PER_TURN = 6
    const val SEPT_NAINS_PER_ALLY = 9
    const val SEPT_NAINS_MAX_ALLIES = 3
    const val PORTE_FERMEE_ATK_LOSS = 14
    const val DEUX_ACTEURS_EXTRA = 8
    const val DEUX_ACTEURS_DUO = 20
    const val PETIT_BUDGET_PER_ALLY = 23
    const val TROIS_DIMENSIONS_PER_ROOM = 9
    const val CAP_DU_MILLIARD_ATK = 20
    const val CAP_DU_MILLIARD_PV = 52
    const val TEMPS_FIGE_PV_LOSS = 11
    /** Dernier tour où la Cassette retrouvée reste cachée. */
    const val CASSETTE_HIDDEN_UNTIL_TURN = 5
    const val CASSETTE_BONUS = 16
    const val PERFORMANCE_ACTOR_FACTOR = 2
    const val PERFORMANCE_PER_CAPTURE = 12
    const val PERFORMANCE_MAX_CAPTURES = 3
    const val SANS_PELLICULE_BONUS = 12
    const val SANS_TRUCAGE_PV = 23
    const val FLOP_CULTE_ATK = 10
    const val FLOP_CULTE_ALLY_PV = 2
    const val SCENE_POST_GENERIQUE_PER_FILM = 5
    const val SCENE_POST_GENERIQUE_SAGA_FACTOR = 2
    const val SACRE_MULTIPLIER = 1
    const val SACRE_EXTRA = 13
    const val ILS_GRANDISSENT_ACTOR_PER_TURN = 5
    const val ILS_GRANDISSENT_PV_PER_TURN = 10
    const val INFILTRATION_PER_NAVET = 11
    const val PUBLIC_EN_DIRECT_PV_PER_CARD = 9
    const val PUBLIC_EN_DIRECT_MAX_CARDS = 3
    const val PRIME_TIME_FIRST_TURN = 5
    const val PRIME_TIME_LAST_TURN = 6
    const val PRIME_TIME_BONUS = 18
    const val SAISON_PV_PER_ALLY = 5
    const val SAISON_SERIES_FACTOR = 2
    const val CLIFFHANGER_MULTIPLIER = 2
    const val CLIFFHANGER_PV = 17
    const val VISION_EXTRA = 14
    const val CHAQUE_SECONDE_ATK = 14
    const val RATTRAPAGE_PER_TURN = 4
}
