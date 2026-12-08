package com.saturne.cut.ui.screens.battle.devtools

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.RoomEffect

/**
 * Outil de développement « Salles de test » : salles imposées par position (null : au hasard), énergie illimitée pour le
 * joueur, deck entier en main (pour les deux camps), et parcours salle par salle ([tour]).
 */
@Immutable
data class RoomTestSetup(
    val rooms: List<RoomEffect?> = listOf(null, null, null),
    val unlimitedEnergy: Boolean = false,
    val fullHand: Boolean = false,
    val tour: Boolean = false,
) {
    fun applyTo(base: BattleConfig): BattleConfig = base.copy(
        forcedRooms = rooms,
        energyByTurn = if (unlimitedEnergy) IntArray(base.turns) { UNLIMITED_ENERGY } else base.energyByTurn,
        startingHandSize = if (fullHand) FULL_HAND else base.startingHandSize,
    )

    /** Parcours : la salle [step] places plus loin (en boucle) passe en position 1. */
    fun moved(step: Int): RoomTestSetup {
        val index = (TOUR_ROOMS.indexOf(rooms.first()).coerceAtLeast(0) + step).mod(TOUR_ROOMS.size)
        return copy(rooms = listOf(TOUR_ROOMS[index]) + rooms.drop(1))
    }

    companion object {
        const val UNLIMITED_ENERGY = 99
        private const val FULL_HAND = 99

        /** Salles du parcours, dans l'ordre de [RoomInfo.IMPLEMENTED]. */
        val TOUR_ROOMS: List<RoomEffect> = RoomInfo.IMPLEMENTED.filter { it != RoomEffect.NEUTRAL }
    }
}

/** Ce qu'il faut regarder à l'écran pour chaque salle. */
internal fun roomTestChecklist(effect: RoomEffect): String = when (effect) {
    RoomEffect.NEUTRAL -> "Rien de particulier."
    RoomEffect.IMAX -> "Un film posé affiche plus d'ATK."
    RoomEffect.ART_HOUSE -> "Communes et rares gagnent des PV, pas les autres."
    RoomEffect.DRIVE_IN -> "Aucun combat, même après le tour 3."
    RoomEffect.ARMORED -> "Une carte ne perd jamais plus que le plafond en un tour."
    RoomEffect.OPEN_CASTING -> "Acteur ou réalisateur : multiplicateur plus haut."
    RoomEffect.SILENT_FILM -> "Les personnes ne donnent aucun bonus."
    RoomEffect.BIG_SCREEN -> "Dégâts du combat doublés."
    RoomEffect.MIDNIGHT -> "Combat dès le tour 2."
    RoomEffect.MATINEE -> "Pas de combat avant le tour 4."
    RoomEffect.MASTERCLASS -> "Bonus des réalisateurs plus fort."
    RoomEffect.RED_CARPET -> "Bonus des acteurs plus fort."
    RoomEffect.FESTIVAL -> "Multiplicateur du dernier jour dès le tour 3."
    RoomEffect.RETROSPECTIVE -> "Deux films d'une saga : bonus doublé."
    RoomEffect.MARATHON -> "Deux films d'une saga : ATK en plus."
    RoomEffect.EIGHTIES -> "Seules les sorties des années 80 changent."
    RoomEffect.CLASSIC -> "Seuls les vieux films gagnent des PV."
    RoomEffect.NEW_RELEASES -> "Seules les sorties récentes gagnent de l'ATK."
    RoomEffect.HOMAGE -> "Film lié à une personne présente : PV en plus."
    RoomEffect.VIDEO_STORE -> "Pioche à l'ouverture (main complète coupée)."
    RoomEffect.EDITING_ROOM -> "Poser ici fait piocher, une fois par tour."
    RoomEffect.RECALL -> "Un flop ici fait piocher."
    RoomEffect.VIP -> "En tête ici : énergie en plus au tour suivant (énergie illimitée coupée)."
    RoomEffect.POPCORN_BAR -> "Mené ici : énergie en plus au tour suivant (énergie illimitée coupée)."
    RoomEffect.CRITIC -> "Au tour 6, la carte au plus de PV de chaque camp en perd la moitié."
    RoomEffect.DARK_ROOM -> "En combat, une seule carte encaisse toute l'ATK."
    RoomEffect.FLOP_ROOM -> "À la révélation, des Navets dans les autres salles."
    RoomEffect.CONVENTION -> "Poser des personnes ailleurs avant le tour 6 : elles viennent ici à l'ouverture du tour 6."
    RoomEffect.EXCLUSIVE -> "Carte à 1 énergie : pas de cadre doré. En position 3, posée à l'aveugle : flop."
    RoomEffect.BOX_OFFICE -> "Tapis et chiffre doré suivent l'ATK, écran de fin compris."
    RoomEffect.TICKET_BOOTH -> "Une carte par tour puis plus de cadre. En position 3, deux à l'aveugle : la 2e flop."
    RoomEffect.PREMIERE -> "Carte trop chère ailleurs mais posable ici, coût réduit débité (énergie illimitée coupée)."
    RoomEffect.FREE_SCREENING -> "Au tour 6, poser ici ne débite rien (énergie illimitée coupée)."
    RoomEffect.INTIMATE -> "2 emplacements. En position 3, 3 cartes à l'aveugle : la 3e flop."
    RoomEffect.LOBBY -> "5 en dé, centre réservé à une personne. Vérifier les animations mythiques."
    RoomEffect.INTERMISSION -> "Après un flop, au tour suivant : le rideau se ferme, les flops partent, les cartes se resserrent."
    RoomEffect.REMAKE -> "Avoir un flop ici avant le tour 5 : aura dorée, clap, la carte revient."
    RoomEffect.UNDERSTUDY -> "Glisser une carte sur un flop (ou la choisir puis toucher le flop) : l'affiche s'arrache."
    RoomEffect.REBOOT -> "À la révélation, la main repart dans la pioche puis revient (main complète coupée)."
    RoomEffect.SCRIPT_LEAK -> "La main adverse apparaît en haut ; toucher une carte ouvre sa fiche."
    RoomEffect.PIRACY -> "À la révélation, les deux cartes les plus chères changent de main (main complète coupée)."
    RoomEffect.RUSHES -> "À la révélation, choisir 1 carte sur 2, jouable ce tour (main complète coupée)."
    RoomEffect.TRAVELING_CINEMA -> "Au tour 4, les cartes d'ici flottent : les glisser vers une autre salle."
}
