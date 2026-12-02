package com.saturne.cut.domain.battle.model

/**
 * Effets de salle implémentés. CineClap/02-regles/salles.md (valeurs dans [RoomValues], [PROVISOIRE]).
 */
enum class RoomEffect {
    NEUTRAL,
    /** IMAX : vos films et séries gagnent +1 ATK. */
    IMAX,
    /** Art et Essai : communes et rares gagnent +2 PV. */
    ART_HOUSE,
    /** Drive-in : aucun combat. */
    DRIVE_IN,
    /** Salle Blindée : une carte perd au plus 3 PV par tour. */
    ARMORED,
    /** Casting Ouvert : +1 au multiplicateur des personnes (plafond conservé). */
    OPEN_CASTING,
    /** Film Muet : bonus des personnes désactivés. */
    SILENT_FILM,
    /** Grand Écran : dégâts doublés. */
    BIG_SCREEN,
    /** Séance de Minuit : combats plus tôt. */
    MIDNIGHT,
    /** Matinée : combats plus tard. */
    MATINEE,
    /** Masterclass : bonus des réalisateurs augmenté. */
    MASTERCLASS,
    /** Tapis Rouge : bonus des acteurs augmenté. */
    RED_CARPET,
    /** Festival : bonus « dernier jour » avancé. */
    FESTIVAL,
    /** Rétrospective : bonus de saga doublés (la décennie n'existe pas encore). */
    RETROSPECTIVE,
    /** Marathon : ATK pour les cartes d'une même saga réunies. */
    MARATHON,
    /** Années 80 : films et séries de la décennie renforcés. */
    EIGHTIES,
    /** Séance Classique : anciens films renforcés. */
    CLASSIC,
    /** Nouveautés : films et séries récents renforcés. */
    NEW_RELEASES,
    /** Hommage : films et séries liés par casting à une personne de la salle renforcés. */
    HOMAGE,
}
