package com.saturne.cut.domain.battle.fixtures

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.RoomEffect

/**
 * Configuration de partie prête pour l'écran de test avec des cartes réelles.
 * [PROVISOIRE] : les effets de salle implémentés sont activés ; les trois salles d'une partie sont tirées au
 * hasard et distinctes parmi eux (NEUTRAL n'est jamais tiré). Valeurs de salle : voir `RoomValues` [PROVISOIRE].
 */
object RealBattleConfig {
    /** Effets tirables : tous les effets implémentés sauf la salle neutre. */
    val ENABLED_ROOM_EFFECTS: Set<RoomEffect> = setOf(
        RoomEffect.IMAX, RoomEffect.ART_HOUSE, RoomEffect.DRIVE_IN,
        RoomEffect.ARMORED, RoomEffect.OPEN_CASTING, RoomEffect.SILENT_FILM,
        RoomEffect.BIG_SCREEN, RoomEffect.MIDNIGHT, RoomEffect.MATINEE,
        RoomEffect.MASTERCLASS, RoomEffect.RED_CARPET, RoomEffect.FESTIVAL,
        RoomEffect.RETROSPECTIVE, RoomEffect.MARATHON, RoomEffect.EIGHTIES,
        RoomEffect.CLASSIC, RoomEffect.NEW_RELEASES, RoomEffect.HOMAGE,
        RoomEffect.VIDEO_STORE, RoomEffect.EDITING_ROOM, RoomEffect.RECALL,
        RoomEffect.VIP, RoomEffect.POPCORN_BAR, RoomEffect.CRITIC,
        RoomEffect.DARK_ROOM, RoomEffect.FLOP_ROOM, RoomEffect.CONVENTION,
        RoomEffect.EXCLUSIVE, RoomEffect.BOX_OFFICE, RoomEffect.TICKET_BOOTH, RoomEffect.PREMIERE,
        RoomEffect.FREE_SCREENING, RoomEffect.INTIMATE, RoomEffect.LOBBY,
        RoomEffect.INTERMISSION, RoomEffect.REMAKE, RoomEffect.UNDERSTUDY,
        RoomEffect.REBOOT, RoomEffect.SCRIPT_LEAK,
        RoomEffect.PIRACY, RoomEffect.RUSHES,
        RoomEffect.TRAVELING_CINEMA,
    )

    /** Partie avec salles à effet. */
    val WITH_ROOMS: BattleConfig = BattleConfig(enabledRoomEffects = ENABLED_ROOM_EFFECTS)
}
