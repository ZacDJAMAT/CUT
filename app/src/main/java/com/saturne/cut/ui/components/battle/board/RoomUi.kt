package com.saturne.cut.ui.components.battle.board

import com.saturne.cut.ui.components.battle.RoomLead
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.DeadlyPlan
import com.saturne.cut.ui.components.battle.effects.IntermissionUi
import com.saturne.cut.ui.components.battle.effects.RemakeUi
import com.saturne.cut.ui.components.battle.effects.UnderstudyUi
import com.saturne.cut.ui.components.battle.roomLead
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
/** Visuel de salle choisi par le mapper (découplé de l'énumération du moteur). */
enum class RoomArt { NEUTRAL, IMAX, ART_HOUSE, DRIVE_IN, ARMORED, OPEN_CASTING, SILENT_FILM,
    BIG_SCREEN, MIDNIGHT, MATINEE, MASTERCLASS, RED_CARPET, FESTIVAL, RETROSPECTIVE, MARATHON, EIGHTIES, CLASSIC, NEW_RELEASES, HOMAGE,
    VIDEO_STORE, EDITING_ROOM, RECALL, VIP, POPCORN_BAR, CRITIC, DARK_ROOM, FLOP_ROOM, CONVENTION,
    EXCLUSIVE, BOX_OFFICE, TICKET_BOOTH, PREMIERE, FREE_SCREENING, INTIMATE, LOBBY, INTERMISSION, REMAKE, UNDERSTUDY, REBOOT, SCRIPT_LEAK, PIRACY, RUSHES, TRAVELING_CINEMA,
    HIDDEN,
}

/** Modèle d'affichage d'une salle. Un siège vide vaut `null` ; la liste a la taille du nombre de sièges de la salle. */
/** Totaux ATK et PV d'une salle avant l'effet qui vient de les changer, et délai (ms) avant que la stèle affiche les nouveaux. */
@Immutable
data class RoomTotalsBefore(val myPv: Int, val myAtk: Int, val theirPv: Int, val theirAtk: Int, val delayMillis: Int)

@Immutable
data class RoomUi(
    val index: Int,
    val art: RoomArt,
    val name: String,
    val effectText: String,
    val revealTurn: Int,
    val revealed: Boolean,
    val theirSlots: List<CardFaceUi?>,
    val mySlots: List<CardFaceUi?>,
    val theirPv: Int,
    val theirAtk: Int,
    val myPv: Int,
    val myAtk: Int,
    val previewPv: Int? = null,
    val previewAtk: Int? = null,
    val shortEffect: String = "",
    /** L'effet ne s'appliquera plus : le texte de la stèle est grisé. */
    val effectSpent: Boolean = false,
    /** Cartes de la main que l'effet de la salle touche si elles sont posées ici (vide si aucun effet sur les cartes). */
    val handBonuses: List<HandBonusUi> = emptyList(),
    /** Cartes de la main qui activent une saga ou un lien de casting avec les cartes que vous avez déjà dans cette salle (même cachée : ce sont vos cartes). */
    val synergyHints: List<HandBonusUi> = emptyList(),
    /** Porte fermée (Psychose adverse) : vous ne pouvez plus poser de carte dans cette salle. */
    val locked: Boolean = false,
    /** Salle fermée par une Psychose (de l'un ou l'autre camp) : chaînes et cadenas restent sur la salle, cartes visibles. */
    val chained: Boolean = false,
    /** La fermeture a lieu à cet instant (rejeu du tour uniquement) : les chaînes glissent et le cadenas claque. */
    val chainsClosing: Boolean = false,
    /** Totaux d'avant un effet (rejeu du tour uniquement) : la stèle les garde jusqu'à l'arrivée de l'onde ou de la vague. Null : rien n'a bougé. */
    val totalsBefore: RoomTotalsBefore? = null,
    /** Jeu mortel (rejeu du tour uniquement) : parcours du point laser sur les cartes adverses de cette salle, ou null. */
    val deadly: DeadlyPlan? = null,
    /** Loge : cinq sièges en dé, le centre réservé à une personne. */
    val lobby: Boolean = false,
    /** Box-office : le camp qui mène est celui qui a le plus d'ATK. */
    val scoredByAtk: Boolean = false,
    /** Entracte (rejeu du tour uniquement) : le rideau se ferme sur cette salle et cache le départ des flops. */
    val intermission: IntermissionUi? = null,
    /** Remake (rejeu du tour uniquement) : les cartes qui reviennent sous le faisceau et le clap. */
    val remake: RemakeUi? = null,
    /** Doublure : vos cartes flop sur lesquelles une pose peut se faire. */
    val replaceable: Set<String> = emptySet(),
    /** Cinéma Ambulant : vos cartes qui peuvent partir ce tour-ci ; elles flottent au-dessus de leur siège. */
    val movable: Set<String> = emptySet(),
    /** Doublure (rejeu du tour uniquement) : les affiches arrachées sous les cartes qui les remplacent. */
    val understudy: UnderstudyUi? = null,
) {
    val lead: RoomLead get() = if (scoredByAtk) roomLead(myAtk, theirAtk) else roomLead(myPv, theirPv)
    val isMyZoneFull: Boolean get() = mySlots.count { it != null } >= mySlots.size
}

/** Carte de la main touchée par l'effet d'une salle, avec le libellé du bonus ou du malus. */
@Immutable
data class HandBonusUi(val cardId: String, val title: String, val label: String, val positive: Boolean)

/** Survol d'un glisser au-dessus de la salle. */
enum class DragHover { NONE, VALID, INVALID }

/** Rôle de la salle pendant le déroulé du combat : la salle en cours est mise en avant, les autres s'estompent. */
enum class RoomFocus { NONE, ACTIVE, DIMMED }

/** Qui attaque à cet instant dans la salle en cours : l'adversaire (vers nos cartes) ou nous (vers les siennes). */
enum class RoomAttack { NONE, THEIRS, MINE }
