package com.saturne.cut.domain.battle.model

/**
 * Capacités des 39 cartes mythiques, avec leur libellé et leur texte (CineClap/02-regles/mythiques.md).
 * Toutes sont implémentées : les auras permanentes dans [com.saturne.cut.domain.battle.engine.AuraCalculator], les effets
 * « à la révélation » dans [com.saturne.cut.domain.battle.engine.AbilityResolver], le combat dans
 * [com.saturne.cut.domain.battle.engine.CombatResolver], la pose dans [com.saturne.cut.domain.battle.engine.MoveValidator]
 * et l'information cachée dans [com.saturne.cut.domain.battle.ai.PlayerView].
 * Les chiffres viennent de [MythicValues] : ils sont gonflés (une mythique doit se sentir « cheatée ») mais toujours liés au pouvoir.
 */
enum class MythicAbility(val label: String, val text: String) {
    // Films
    RECETTE_DU_JOUR("Recette du jour", "À la révélation, vous gagnez +${MythicValues.RECETTE_ENERGY} énergie au tour suivant et vos autres films gagnent +${MythicValues.RECETTE_ALLY_PV} PV."),
    TRUCAGE("Trucage", "À la révélation, escamotez la carte adverse la plus forte de cette salle vers une autre salle (siège libre) : elle perd ${MythicValues.TRUCAGE_ATK_LOSS} ATK et ${MythicValues.TRUCAGE_PV_LOSS} PV."),
    IMAGE_PAR_IMAGE("Image par image", "Gagne +${MythicValues.IMAGE_PAR_IMAGE_PV_PER_TURN} PV à chaque tour écoulé depuis sa pose."),
    PREMIERS_MOTS("Premiers mots", "À la révélation, vous voyez la carte la plus chère de la main adverse et gagnez +${MythicValues.PREMIERS_MOTS_PER_COST} ATK et +${MythicValues.PREMIERS_MOTS_PER_COST} PV par point de son coût."),
    SEPT_NAINS("Sept nains", "+${MythicValues.SEPT_NAINS_PER_ALLY} ATK et +${MythicValues.SEPT_NAINS_PER_ALLY} PV par autre carte alliée ici (${MythicValues.SEPT_NAINS_MAX_ALLIES} au maximum)."),
    RACCORD_INVISIBLE("Raccord invisible", "À la révélation, déplacez votre film le plus fort d'une autre salle vers un siège libre ici : il gagne +${MythicValues.RACCORD_BONUS} ATK et +${MythicValues.RACCORD_BONUS} PV."),
    PORTE_FERMEE("Porte fermée", "Les films adverses de cette salle perdent ${MythicValues.PORTE_FERMEE_ATK_LOSS} ATK. À partir du tour suivant, plus personne (vous compris) ne peut y poser de carte."),
    DEUX_ACTEURS_UN_ROLE("Deux acteurs, un rôle", "Vos acteurs ici ont un bonus de +${MythicValues.DEUX_ACTEURS_EXTRA} et le donnent aussi en PV. Deux époques : avec un autre film ou un acteur allié ici, ou une de vos cartes dans une autre salle, +${MythicValues.DEUX_ACTEURS_DUO} ATK et +${MythicValues.DEUX_ACTEURS_DUO} PV."),
    SORTIE_ESTIVALE("Sortie estivale", "À la révélation, inflige ${MythicValues.SORTIE_ESTIVALE_DAMAGE} dégâts répartis dans chaque salle adverse."),
    PRODUITS_DERIVES("Produits dérivés", "À la révélation, créez ${MythicValues.FIGURINES} jetons Figurine (${TokenDefs.FIGURINE.atk} ATK, ${TokenDefs.FIGURINE.pv} PV) dans des sièges libres ici."),
    FIN_DU_STOP_MOTION("Fin du stop-motion", "À la révélation, tous les films adverses (toutes salles) perdent ${MythicValues.JURASSIC_PV_LOSS} PV, ${MythicValues.JURASSIC_OLD_PV_LOSS} PV s'ils sont sortis avant ${MythicValues.JURASSIC_BEFORE_YEAR}."),
    PETIT_BUDGET("Petit budget, grand triomphe", "+${MythicValues.PETIT_BUDGET_PER_ALLY} ATK et +${MythicValues.PETIT_BUDGET_PER_ALLY} PV par carte alliée commune ou rare ici."),
    TROIS_DIMENSIONS("Trois dimensions", "+${MythicValues.TROIS_DIMENSIONS_PER_ROOM} ATK et +${MythicValues.TROIS_DIMENSIONS_PER_ROOM} PV pour chaque autre salle où vous avez au moins une carte."),
    CAP_DU_MILLIARD("Cap du milliard", "Tant qu'au moins un autre de vos films tient cette salle avec elle, +${MythicValues.CAP_DU_MILLIARD_ATK} ATK et +${MythicValues.CAP_DU_MILLIARD_PV} PV."),
    TEMPS_FIGE("Temps figé", "Le tour de son arrivée, aucune carte de cette salle ne subit de dégâts et les films adverses ici perdent ${MythicValues.TEMPS_FIGE_PV_LOSS} PV."),
    CASSETTE_RETROUVEE("Cassette retrouvée", "Posée face cachée, son identité et ses stats restent cachées à l'adversaire jusqu'à la fin du tour ${MythicValues.CASSETTE_HIDDEN_UNTIL_TURN}. Ensuite, la cassette est retrouvée : +${MythicValues.CASSETTE_BONUS} ATK et +${MythicValues.CASSETTE_BONUS} PV."),
    PERFORMANCE_CAPTUREE("Performance capturée", "Les bonus d'acteurs sur cette carte sont doublés (dans la limite du ×3). +${MythicValues.PERFORMANCE_PER_CAPTURE} ATK et +${MythicValues.PERFORMANCE_PER_CAPTURE} PV par interprète capté ici : vos acteurs et les cartes adverses (${MythicValues.PERFORMANCE_MAX_CAPTURES} au maximum)."),
    SANS_PELLICULE("Sans pellicule", "Ignore les effets de la salle. Dans une salle à effet, +${MythicValues.SANS_PELLICULE_BONUS} ATK et +${MythicValues.SANS_PELLICULE_BONUS} PV."),
    SANS_TRUCAGE("Sans trucage", "+${MythicValues.SANS_TRUCAGE_PV} PV, mais aucun bonus de personne ne s'applique."),
    FLOP_CULTE("Flop culte", "Si elle flop, elle continue à combattre (ses PV ne comptent plus) avec +${MythicValues.FLOP_CULTE_ATK} ATK, et vos films ici gagnent +${MythicValues.FLOP_CULTE_ALLY_PV} PV."),
    SCENE_POST_GENERIQUE("Scène post-générique", "+${MythicValues.SCENE_POST_GENERIQUE_PER_FILM} ATK et +${MythicValues.SCENE_POST_GENERIQUE_PER_FILM} PV pour chaque autre film allié (toutes salles), le double s'il appartient à une saga."),
    SACRE("Sacre", "Le multiplicateur des bonus de vos réalisateurs ici gagne +${MythicValues.SACRE_MULTIPLIER} (×3 max) et leur bonus augmente de +${MythicValues.SACRE_EXTRA}."),
    VAGUE_3D("Vague 3D", "À la révélation, tous vos films (toutes salles, même posés plus tard) gagnent +${MythicValues.VAGUE_3D_ATK} ATK et +${MythicValues.VAGUE_3D_PV} PV."),
    ILS_GRANDISSENT("Ils grandissent", "Dès son arrivée puis à chaque tour, vos autres films ici gagnent +${MythicValues.ILS_GRANDISSENT_PV_PER_TURN} PV et le bonus de vos acteurs ici augmente de +${MythicValues.ILS_GRANDISSENT_ACTOR_PER_TURN} (cumulés)."),
    CHOISIS_TON_HISTOIRE("Choisis ton histoire", "À la révélation, choisissez +${MythicValues.BANDERSNATCH_BONUS} ATK ou +${MythicValues.BANDERSNATCH_BONUS} PV."),
    INFILTRATION("Infiltration", "À la révélation, ${MythicValues.NAVETS} jetons Navet sont placés dans des sièges libres du camp adverse ici. +${MythicValues.INFILTRATION_PER_NAVET} ATK et +${MythicValues.INFILTRATION_PER_NAVET} PV par Navet dans le camp adverse ici."),
    // Séries
    PUBLIC_EN_DIRECT("Public en direct", "+${MythicValues.PUBLIC_EN_DIRECT_PV_PER_CARD} PV par carte adverse présente ici (${MythicValues.PUBLIC_EN_DIRECT_MAX_CARDS} au maximum)."),
    PRIME_TIME("Prime time", "Aux tours ${MythicValues.PRIME_TIME_FIRST_TURN} et ${MythicValues.PRIME_TIME_LAST_TURN}, +${MythicValues.PRIME_TIME_BONUS} ATK et +${MythicValues.PRIME_TIME_BONUS} PV."),
    SAISON_EVENEMENT("Saison événement", "+${MythicValues.SAISON_PV_PER_ALLY} PV par autre film allié (toutes salles), le double pour une série."),
    CLIFFHANGER("Cliffhanger", "N'inflige aucun dégât le tour de son arrivée ; le tour suivant, son ATK est multipliée par ${MythicValues.CLIFFHANGER_MULTIPLIER}. Dès ce tour suivant, +${MythicValues.CLIFFHANGER_PV} PV."),
    SATIRE("Satire", "À la révélation, toutes les cartes adverses (toutes salles) perdent ${MythicValues.SATIRE_ATK_LOSS} ATK."),
    VISION_DAUTEUR("Vision d'auteur", "Vos réalisateurs ici ont un bonus de +${MythicValues.VISION_EXTRA} et le donnent aussi en ATK."),
    SALAIRE_EGAL("Salaire égal", "À la révélation, les PV de tous vos films ici sont égalisés (moyenne arrondie au supérieur), puis chacun gagne +${MythicValues.FRIENDS_PV} PV."),
    DETRONER_LES_RESEAUX("Détrôner les réseaux", "À la révélation, si l'adversaire a plus de PV ici que vos autres films, +${MythicValues.SOPRANO_PV} PV."),
    CHAQUE_SECONDE_COMPTE("Chaque seconde compte", "Vos dégâts ici sont résolus avant ceux de l'adversaire et vos autres films ici gagnent +${MythicValues.CHAQUE_SECONDE_ATK} ATK."),
    RATTRAPAGE("Rattrapage", "À son arrivée, +${MythicValues.RATTRAPAGE_PER_TURN} ATK et +${MythicValues.RATTRAPAGE_PER_TURN} PV par tour déjà écoulé."),
    DIRECT_PLANETAIRE("Direct planétaire", "Son ATK compte dans les trois salles à la fois."),
    TOUT_D_UN_COUP("Tout d'un coup", "À la révélation, piochez ${MythicValues.TOUT_D_UN_COUP_CARDS} cartes, puis +${MythicValues.TOUT_D_UN_COUP_PV_PER_CARD} PV par carte dans votre main."),
    JEU_MORTEL("Jeu mortel", "À la révélation, la carte adverse ayant le moins de PV ici flop."),
}
