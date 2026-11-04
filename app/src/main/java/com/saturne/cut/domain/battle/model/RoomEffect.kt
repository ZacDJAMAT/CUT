package com.saturne.cut.domain.battle.model

/**
 * Effets de salle implémentés. CineClap/02-regles/salles.md (valeurs dans [RoomValues], [PROVISOIRE]).
 *
 * TODO (décisions Q2/Q3 en attente, NON implémentés) : Grand Écran (dégâts doublés),
 * Tapis Rouge (+1 ATK acteurs), Masterclass (+2 PV réalisateurs). Les autres salles du pool de 42
 * ne font pas partie de la v1.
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
}
