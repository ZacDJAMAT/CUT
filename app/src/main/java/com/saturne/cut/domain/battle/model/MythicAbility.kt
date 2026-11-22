package com.saturne.cut.domain.battle.model

/**
 * Capacités des 39 cartes mythiques, avec leur libellé et leur texte (CineClap/02-regles/mythiques.md).
 * Toutes sont implémentées : les auras permanentes dans [com.saturne.cut.domain.battle.engine.AuraCalculator], les effets
 * « à la révélation » dans [com.saturne.cut.domain.battle.engine.AbilityResolver], le combat dans
 * [com.saturne.cut.domain.battle.engine.CombatResolver], la pose dans [com.saturne.cut.domain.battle.engine.MoveValidator]
 * et l'information cachée dans [com.saturne.cut.domain.battle.ai.PlayerView].
 * Les valeurs chiffrées sont gonflées (une mythique doit se sentir « cheatée ») ; les constantes sont dans ces objets.
 */
enum class MythicAbility(val label: String, val text: String) {
    // Films
    RECETTE_DU_JOUR("Recette du jour", "À la révélation, vous gagnez +4 énergie au tour suivant. +8 ATK et +14 PV."),
    TRUCAGE("Trucage", "À la révélation, déplacez la carte adverse la plus forte de cette salle vers une autre salle (siège libre). +24 PV."),
    IMAGE_PAR_IMAGE("Image par image", "Gagne +9 PV à chaque tour écoulé depuis sa pose. +10 PV."),
    PREMIERS_MOTS("Premiers mots", "À la révélation, vous voyez la carte la plus chère de la main adverse. +8 ATK et +14 PV."),
    SEPT_NAINS("Sept nains", "+6 ATK et +8 PV par autre carte alliée ici (maximum +18 ATK et +24 PV)."),
    RACCORD_INVISIBLE("Raccord invisible", "À la révélation, déplacez votre film le plus fort d'une autre salle vers un siège libre ici. +8 ATK et +16 PV."),
    PORTE_FERMEE("Porte fermée", "À partir du tour suivant, plus personne (vous compris) ne peut poser de carte dans cette salle. +14 PV."),
    DEUX_ACTEURS_UN_ROLE("Deux acteurs, un rôle", "Vos acteurs ici donnent aussi leur bonus en PV. +8 ATK et +10 PV."),
    SORTIE_ESTIVALE("Sortie estivale", "À la révélation, inflige 8 dégâts répartis dans chaque salle adverse."),
    PRODUITS_DERIVES("Produits dérivés", "À la révélation, créez 2 jetons Figurine (3 ATK, 5 PV) dans des sièges libres ici."),
    FIN_DU_STOP_MOTION("Fin du stop-motion", "À la révélation, les films adverses de cette salle perdent 10 PV, 20 PV s'ils sont sortis avant 1993. +12 PV."),
    PETIT_BUDGET("Petit budget, grand triomphe", "+8 ATK et +10 PV par carte alliée commune ou rare ici. +16 PV."),
    TROIS_DIMENSIONS("Trois dimensions", "+8 ATK et +8 PV pour chaque autre salle où vous avez au moins une carte."),
    CAP_DU_MILLIARD("Cap du milliard", "Tant que le total de PV de votre camp ici dépasse 20, +20 ATK et +32 PV."),
    TEMPS_FIGE("Temps figé", "Le tour de son arrivée, aucune carte de cette salle ne subit de dégâts. +16 PV."),
    CASSETTE_RETROUVEE("Cassette retrouvée", "Posée face cachée, son identité et ses stats restent cachées à l'adversaire jusqu'à la fin du tour 5. +10 ATK et +12 PV."),
    PERFORMANCE_CAPTUREE("Performance capturée", "Les bonus d'acteurs sur cette carte sont doublés (dans la limite du ×3). +12 PV."),
    SANS_PELLICULE("Sans pellicule", "Ignore les effets de la salle. +10 ATK et +10 PV."),
    SANS_TRUCAGE("Sans trucage", "+30 PV, mais aucun bonus de personne ne s'applique."),
    FLOP_CULTE("Flop culte", "Si elle flop, elle continue à combattre (son ATK compte, ses PV non). +10 ATK et +10 PV."),
    SCENE_POST_GENERIQUE("Scène post-générique", "+10 ATK et +10 PV pour chaque autre film allié appartenant à une saga (toutes salles). +18 PV."),
    SACRE("Sacre", "Le multiplicateur des bonus de vos réalisateurs ici gagne +1 (×3 max). +6 ATK et +12 PV."),
    VAGUE_3D("Vague 3D", "À la révélation, toutes vos cartes (toutes salles, même posées plus tard) gagnent +5 ATK. +20 PV."),
    ILS_GRANDISSENT("Ils grandissent", "Le bonus d'ATK de vos acteurs ici augmente de +8 à chaque tour écoulé depuis sa pose, et elle gagne +8 PV par tour. +16 PV."),
    CHOISIS_TON_HISTOIRE("Choisis ton histoire", "À la révélation, choisissez +50 ATK ou +50 PV."),
    INFILTRATION("Infiltration", "À la révélation, 3 jetons Navet sont placés dans des sièges libres du camp adverse ici. +12 PV."),
    // Séries
    PUBLIC_EN_DIRECT("Public en direct", "+7 PV par carte adverse présente ici (maximum +21)."),
    PRIME_TIME("Prime time", "Aux tours 5 et 6, +14 ATK et +16 PV."),
    SAISON_EVENEMENT("Saison événement", "+8 PV par autre série alliée (toutes salles). +24 PV."),
    CLIFFHANGER("Cliffhanger", "N'inflige aucun dégât le tour de son arrivée ; le tour suivant, son ATK est quintuplée. +20 PV."),
    SATIRE("Satire", "À la révélation, toutes les cartes adverses (toutes salles) perdent 11 ATK."),
    VISION_DAUTEUR("Vision d'auteur", "Vos réalisateurs ici donnent aussi leur bonus en ATK. +16 PV."),
    SALAIRE_EGAL("Salaire égal", "À la révélation, les PV de toutes vos cartes ici sont égalisés (moyenne arrondie au supérieur), puis elle gagne +20 PV."),
    DETRONER_LES_RESEAUX("Détrôner les réseaux", "À la révélation, si l'adversaire a plus de PV ici, +60 PV. +10 PV."),
    CHAQUE_SECONDE_COMPTE("Chaque seconde compte", "Vos dégâts ici sont résolus avant ceux de l'adversaire. +10 ATK et +10 PV."),
    RATTRAPAGE("Rattrapage", "À son arrivée, +4 ATK et +4 PV par tour déjà écoulé."),
    DIRECT_PLANETAIRE("Direct planétaire", "Son ATK compte dans les trois salles à la fois."),
    TOUT_D_UN_COUP("Tout d'un coup", "À la révélation, piochez 4 cartes. +14 PV."),
    JEU_MORTEL("Jeu mortel", "À la révélation, la carte adverse ayant le moins de PV ici flop."),
}
