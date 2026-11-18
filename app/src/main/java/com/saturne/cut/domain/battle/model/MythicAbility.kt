package com.saturne.cut.domain.battle.model

/**
 * Capacités des 39 cartes mythiques, avec leur libellé et leur texte (CineClap/02-regles/mythiques.md).
 * Le comportement n'est implémenté que pour le palier 1 (voir [com.saturne.cut.domain.battle.engine.AuraCalculator]) ;
 * les autres capacités s'affichent mais restent sans effet en partie.
 */
enum class MythicAbility(val label: String, val text: String) {
    // Films
    RECETTE_DU_JOUR("Recette du jour", "À la révélation, vous gagnez +1 énergie au tour suivant."),
    TRUCAGE("Trucage", "À la révélation, déplacez une carte adverse de cette salle vers une autre salle (siège libre)."),
    IMAGE_PAR_IMAGE("Image par image", "Gagne +1 PV au début de chaque tour."),
    PREMIERS_MOTS("Premiers mots", "À la révélation, vous voyez la carte la plus chère de la main adverse."),
    SEPT_NAINS("Sept nains", "+2 ATK par autre carte alliée ici (maximum +6)."),
    RACCORD_INVISIBLE("Raccord invisible", "À la révélation, déplacez l'une de vos cartes d'une autre salle vers un siège libre ici."),
    PORTE_FERMEE("Porte fermée", "À partir du tour suivant, l'adversaire ne peut plus poser de carte dans cette salle."),
    DEUX_ACTEURS_UN_ROLE("Deux acteurs, un rôle", "Vos acteurs ici donnent aussi leur bonus en PV."),
    SORTIE_ESTIVALE("Sortie estivale", "À la révélation, inflige 2 dégâts répartis dans chaque salle adverse."),
    PRODUITS_DERIVES("Produits dérivés", "À la révélation, créez 2 jetons Figurine (1 ATK, 2 PV) dans des sièges libres ici."),
    FIN_DU_STOP_MOTION("Fin du stop-motion", "À la révélation, les films adverses de cette salle sortis avant 1993 perdent 2 PV."),
    PETIT_BUDGET("Petit budget, grand triomphe", "+3 ATK par carte alliée commune ou rare ici."),
    TROIS_DIMENSIONS("Trois dimensions", "+1 ATK et +1 PV pour chaque autre salle où vous avez au moins une carte."),
    CAP_DU_MILLIARD("Cap du milliard", "Tant que le total de PV de votre camp ici dépasse 20, +6 ATK."),
    TEMPS_FIGE("Temps figé", "Le tour de son arrivée, aucune carte de cette salle ne subit de dégâts."),
    CASSETTE_RETROUVEE("Cassette retrouvée", "Posée face cachée, son identité et ses stats restent cachées à l'adversaire jusqu'à la fin du tour 5."),
    PERFORMANCE_CAPTUREE("Performance capturée", "Les bonus d'acteurs sur cette carte sont doublés (dans la limite du ×3)."),
    SANS_PELLICULE("Sans pellicule", "Ignore les effets de la salle."),
    SANS_TRUCAGE("Sans trucage", "+6 PV, mais aucun bonus de personne ne s'applique."),
    FLOP_CULTE("Flop culte", "Si elle flop, elle continue à combattre (son ATK compte, ses PV non)."),
    SCENE_POST_GENERIQUE("Scène post-générique", "+1 ATK pour chaque autre carte alliée appartenant à une saga (toutes salles)."),
    SACRE("Sacre", "Le multiplicateur des bonus de vos réalisateurs ici gagne +1 (×3 max)."),
    VAGUE_3D("Vague 3D", "À la révélation, toutes vos cartes (toutes salles) gagnent +1 ATK."),
    ILS_GRANDISSENT("Ils grandissent", "Le bonus d'ATK de vos acteurs ici augmente de +1 à chaque tour."),
    CHOISIS_TON_HISTOIRE("Choisis ton histoire", "À la révélation, choisissez +3 ATK ou +3 PV."),
    INFILTRATION("Infiltration", "À la révélation, un jeton Navet est placé dans un siège libre du camp adverse ici."),
    // Séries
    PUBLIC_EN_DIRECT("Public en direct", "+2 PV par carte adverse présente ici (maximum +6)."),
    PRIME_TIME("Prime time", "Aux tours 5 et 6, +6 ATK."),
    SAISON_EVENEMENT("Saison événement", "+1 PV par autre série alliée (toutes salles)."),
    CLIFFHANGER("Cliffhanger", "N'inflige aucun dégât le tour de son arrivée ; le tour suivant, son ATK est triplée."),
    SATIRE("Satire", "À la révélation, la carte adverse ayant le plus d'ATK ici perd la moitié de son ATK (arrondi au supérieur)."),
    VISION_DAUTEUR("Vision d'auteur", "Vos réalisateurs ici donnent aussi leur bonus en ATK."),
    SALAIRE_EGAL("Salaire égal", "À la révélation, les PV de toutes vos cartes ici sont égalisés (moyenne arrondie au supérieur)."),
    DETRONER_LES_RESEAUX("Détrôner les réseaux", "À la révélation, si l'adversaire a plus de PV ici, +4 PV."),
    CHAQUE_SECONDE_COMPTE("Chaque seconde compte", "Vos dégâts ici sont résolus avant ceux de l'adversaire."),
    RATTRAPAGE("Rattrapage", "À son arrivée, +1 ATK et +1 PV par tour déjà écoulé."),
    DIRECT_PLANETAIRE("Direct planétaire", "Son ATK compte dans les trois salles à la fois."),
    TOUT_D_UN_COUP("Tout d'un coup", "À la révélation, piochez 2 cartes."),
    JEU_MORTEL("Jeu mortel", "À la révélation, la carte adverse ayant le moins de PV ici flop."),
}
