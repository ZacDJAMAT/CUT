package com.saturne.cut.domain.tutorial

/**
 * Répliques du dictaphone. Le texte (vouvoiement) vit dans les ressources de l'interface ; chaque commentaire dit ce que la
 * réplique doit affirmer, vérifié contre le moteur (`BattleConfig`, `RoomValues`, `SagaValues`, `AuraCalculator`).
 * Les chiffres des salles se lisent sur l'état du combat (texte de l'effet), pas en dur.
 */
enum class TutorialLine {
    // Scène 1 (packs) : bienvenue dans CUT ; touchez l'onglet Boosters ; touchez le sachet pour l'approcher, puis tracez la ligne
    WELCOME_APP,
    GO_TO_BOOSTERS,
    TAP_THE_PACK,
    // Scène 3 (packs) : les cartes sont dans la collection, de quoi faire un premier deck ; touchez l'onglet CinéClap
    PACKS_DONE,
    GO_TO_COMBAT,
    // Scène 4 : deux camps, trois salles, six jours ; le camp qui capture le plus de salles gagne
    WELCOME,
    GOAL,
    // Scène 5 : 4 sièges par camp et par salle ; une salle se dévoile par jour (jours 1, 2, 3) ; IMAX : +1 ATK ici
    ROOMS_SEATS,
    ROOM_IMAX,
    // Scène 6 : Acte I jours 1-2 sans combat ; Acte II jours 3-5, combat chaque soir ; Acte III = jour 6, personnes renforcées
    ACT_ONE,
    ACT_TWO,
    ACT_THREE,
    // Scène 7 : énergie = numéro du jour (1 à 6), perdue si non dépensée ; chiffre de la carte = coût ; main de 3, pioche 1 par jour
    ENERGY,
    HAND_COST_DRAW,
    // Scène 8 : glissez Batman & Robin dans la salle 1 ; les deux camps posent en secret, puis tout se révèle. « Action ! »
    PLACE_BATMAN_ROBIN,
    END_TURN_SECRET,
    // Scène 9 : les cartes sont révélées ; en Acte I, pas de combat
    REVEAL_NO_COMBAT,
    // Scène 10 : Rétrospective double les bonus de saga ; mythique = seule rareté avec une capacité ; posez Lumière en salle 3, encore cachée
    ROOM_RETROSPECTIVE,
    MYTHIC_RARITY,
    PLACE_LUMIERE_HIDDEN_ROOM,
    END_TURN_DAY_TWO,
    // Scène 11 : touchez l'écran pour lancer la projection ; Recette du jour : +4 énergie au jour suivant, +4 PV à vos autres films en jeu
    MYTHIC_TOUCH,
    RECETTE_DU_JOUR,
    // Scène 12 : jour 3 : 3 + 4 = 7 énergie ; Grand Écran : dégâts doublés ici ; ce soir, on se bat
    ENERGY_BONUS,
    ROOM_BIG_SCREEN,
    // Scène 13 : Batman Forever à côté de Batman & Robin : même saga, même salle, même camp = pop-corn ; 2 partenaires au plus
    PLACE_BATMAN_FOREVER,
    SAGA_BONUS,
    // Scène 14 : réalisateur = PV, acteur = ATK, à tous vos films de la salle ; personnes immortelles et non ciblées ;
    // vrai lien de casting = bonus doublé (mégaphone pour un réalisateur, étoile pour un acteur)
    PLACE_SCHUMACHER,
    CASTING_BONUS,
    CASTING_LINK,
    PLACE_INDEPENDENCE_DAY,
    END_TURN_FIGHT,
    // Scène 15 : salles une par une ; l'adversaire frappe d'abord à l'écran, mais les deux attaques sont simultanées ;
    // ATK totale répartie entre les films adverses ;
    // 0 PV = flop, la carte garde son siège ; dégâts persistants
    COMBAT_ROOM_BY_ROOM,
    COMBAT_DAMAGE_SPLIT,
    FLOP_KEEPS_SEAT,
    // Scène 16 : Clooney a joué Batman (étoile sur Batman & Robin, visible à la révélation) ; 4 sièges : la salle 1 est pleine
    PLACE_CLOONEY,
    ACTOR_FULL_ROOM,
    END_TURN_DAY_FOUR,
    // Scène 17 : Emmerich a réalisé les deux Independence Day ; saga et casting, et la Rétrospective double la saga
    PLACE_EMMERICH,
    PLACE_RESURGENCE,
    RETROSPECTIVE_SAGA,
    END_TURN_DAY_FIVE,
    // Scène 18 : dernier jour : +1 au multiplicateur des personnes (3 au plus) ; Casino en salle 3
    LAST_DAY,
    PLACE_CASINO,
    END_TURN_LAST,
    // Scène 19 : chaque salle va au camp qui a le plus de PV restants (égalité : personne) ; le plus de salles gagne ;
    // même nombre de salles : total des PV
    CAPTURE,
    TIEBREAK,
    // Scène 20 : 12 cases : 8 films ou séries, 4 personnes ; le chiffre d'une case = coût maximum ; mythiques sans limite de nombre
    TOUR_OPEN_DECK,
    DECK_SLOTS,
    DECK_COST_CAP,
    DECK_ONE_MYTHIC,
    // Scène 21 : touchez DECK AUTO, qui remplit les cases libres avec vos cartes (en relance : seulement raconté) ; puis
    // une carte du deck touchée, une carte de la collection touchée = échange ; appui long = fiche.
    // Collection insuffisante : DECK_MISSING_CARDS remplace DECK_EDIT (boosters à ouvrir dans l'onglet Boosters, puis DECK AUTO)
    DECK_AUTO,
    DECK_AUTO_TOLD,
    DECK_EDIT,
    DECK_MISSING_CARDS,
    // Scène 22 : deck prêt, rendez-vous sur la Bataille de salles. « Coupez ! »
    // Deck pas prêt (relance, cartes manquantes) : rien n'affirme qu'il l'est
    FINALE,
    FINALE_REPLAY,
}

/** Titres des scènes (texte dans les ressources). */
enum class TutorialSceneTitle {
    OPENING, FIRST_PACKS, TO_THE_SET,
    ROLLING, ROOMS, ACTS, ENERGY, FIRST_TAKE, REVEAL, MYTHIC, PROJECTION, ACT_TWO, SAGA, CASTING, COMBAT,
    DAY_FOUR, DAY_FIVE, LAST_DAY, CUT, SCOUTING_DECK, DECK_CASTING, WRAP,
}
