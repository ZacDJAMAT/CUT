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
    /** Vidéothèque : pioche à la révélation. */
    VIDEO_STORE,
    /** Salle de Montage : la première pose du tour fait piocher. */
    EDITING_ROOM,
    /** Rappel : un flop fait piocher. */
    RECALL,
    /** Carré VIP : énergie au camp qui a le plus de PV ici. */
    VIP,
    /** Bar à Popcorn : énergie au camp qui a le moins de PV ici, hors camp à 0. */
    POPCORN_BAR,
    /** Critique Assassine : la carte au plus de PV de chaque camp en perd la moitié au dernier tour. */
    CRITIC,
    /** Salle Noire : toute l'ATK frappe la carte adverse au plus de PV. */
    DARK_ROOM,
    /** Salle des Bides : un jeton Navet dans chaque autre salle. */
    FLOP_ROOM,
    /** Convention : les personnes des autres salles viennent ici. */
    CONVENTION,
    /** Exclusif : cartes à petit coût interdites. */
    EXCLUSIVE,
    /** Box-office : la salle se capture à l'ATK. */
    BOX_OFFICE,
    /** Guichet : une carte par tour et par camp, films et séries renforcés. */
    TICKET_BOOTH,
    /** Avant-première : les cartes posées ici coûtent moins cher. */
    PREMIERE,
    /** Séance Gratuite : au dernier tour, les cartes posées ici sont gratuites. */
    FREE_SCREENING,
    /** Salle Intimiste : moins de sièges, plus d'ATK. */
    INTIMATE,
    /** Loge : un siège en plus, réservé à une personne. */
    LOBBY,
    /** Entracte : les cartes flop sont retirées à l'ouverture de chaque tour. */
    INTERMISSION,
    /** Remake : à un tour donné, la plus ancienne carte flop de chaque camp revient. */
    REMAKE,
    /** Doublure : une carte peut prendre la place d'un de vos flops. */
    UNDERSTUDY,
    /** Reboot : à la révélation, chaque main retourne dans son deck et autant de cartes sont repiochées. */
    REBOOT,
    /** Fuite de Scénario : dès la révélation, chacun voit la main de l'autre. */
    SCRIPT_LEAK,
    /** Piratage : à la révélation, chacun prend la carte la plus chère de la main de l'autre. */
    PIRACY,
    /** Rushes : à la révélation, chacun voit ses prochaines cartes et en garde une. */
    RUSHES,
    /** Cinéma Ambulant : à un tour donné, vos cartes d'ici peuvent partir vers une autre salle. */
    TRAVELING_CINEMA,
}
