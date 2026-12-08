package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Dit si le pouvoir d'une mythique est « en train d'agir » à un instant donné : l'écran n'allume l'aura de flammes que dans ce cas,
 * et l'éteint dès que le pouvoir cesse (CineClap/02-regles/mythiques.md).
 * Les capacités « à la révélation » ne sont jamais actives ici : elles agissent une fois, et l'écran les anime pendant le rejeu du tour.
 * Les capacités permanentes sont actives tant que leur condition est remplie (par exemple Titanic tant qu'un autre film tient la salle).
 */
object MythicPower {
    /**
     * [seats] et [index] : la carte et son camp dans la salle ; [opponents] : camp adverse de la salle ; [pv] : PV effectifs du camp
     * (sortie de [AuraCalculator.compute]) ; [camp] et [roomIndex] : vue du camp sur tout le plateau.
     */
    fun isActive(
        seats: List<SeatedCard>, index: Int, opponents: List<SeatedCard>, effect: RoomEffect, turn: Int,
        pv: IntArray, camp: CampContext, roomIndex: Int, config: BattleConfig,
    ): Boolean {
        val seat = seats[index]
        val def = seat.card.def as? FilmDef ?: return false
        val ability = def.ability ?: return false
        if (ability == MythicAbility.FLOP_CULTE) return seat.flopped
        if (seat.flopped) return false
        val placed = seat.placedTurn
        val personsActive = effect != RoomEffect.SILENT_FILM && ability != MythicAbility.SANS_TRUCAGE
        val otherFilms = camp.filmsAlive - 1 > 0
        return when (ability) {
            // Porte fermée affaiblit les films adverses dès son arrivée, puis ferme la salle
            MythicAbility.PORTE_FERMEE -> opponents.any { !it.flopped && it.card.def is FilmDef } || placed in 1 until turn
            MythicAbility.TEMPS_FIGE -> placed == turn
            MythicAbility.CLIFFHANGER -> placed > 0 && turn >= placed
            MythicAbility.PRIME_TIME -> turn in MythicValues.PRIME_TIME_FIRST_TURN..MythicValues.PRIME_TIME_LAST_TURN
            MythicAbility.CAP_DU_MILLIARD -> AuraCalculator.otherFilmAlive(seats, index)
            MythicAbility.SEPT_NAINS -> alliesAlive(seats, index, null) > 0
            MythicAbility.PETIT_BUDGET -> alliesAlive(seats, index, CardRarity.RARE) > 0
            MythicAbility.PUBLIC_EN_DIRECT -> opponents.any { !it.flopped }
            MythicAbility.CHAQUE_SECONDE_COMPTE -> true
            MythicAbility.IMAGE_PAR_IMAGE -> placed > 0 && turn > placed
            MythicAbility.ILS_GRANDISSENT -> placed > 0 && (AuraCalculator.otherFilmAlive(seats, index) || (personsActive && hasPerson(seats, CardKind.ACTOR)))
            MythicAbility.RATTRAPAGE -> placed > 1
            MythicAbility.TROIS_DIMENSIONS -> camp.occupiedOtherRooms(roomIndex) > 0
            MythicAbility.SAISON_EVENEMENT, MythicAbility.SCENE_POST_GENERIQUE -> otherFilms
            MythicAbility.DEUX_ACTEURS_UN_ROLE -> AuraCalculator.hasPartner(seats, index) || camp.occupiedOtherRooms(roomIndex) > 0
            MythicAbility.PERFORMANCE_CAPTUREE -> hasPerson(seats, CardKind.ACTOR) || opponents.any { !it.flopped }
            MythicAbility.VISION_DAUTEUR, MythicAbility.SACRE -> personsActive && hasPerson(seats, CardKind.DIRECTOR)
            MythicAbility.INFILTRATION -> opponents.any { it.card.def === TokenDefs.NAVET }
            MythicAbility.SANS_TRUCAGE -> true
            MythicAbility.SANS_PELLICULE -> effect != RoomEffect.NEUTRAL
            MythicAbility.DIRECT_PLANETAIRE -> turn >= config.combatStartTurnFor(effect)
            // Active tant qu'elle est cachée, puis tant que la cassette retrouvée donne son bonus
            MythicAbility.CASSETTE_RETROUVEE -> true
            else -> false // « à la révélation » : une seule fois, animée par le rejeu du tour
        }
    }

    private fun hasPerson(seats: List<SeatedCard>, kind: CardKind): Boolean =
        seats.any { !it.flopped && it.card.def is PersonDef && it.card.def.kind == kind }

    private fun alliesAlive(seats: List<SeatedCard>, index: Int, maxRarity: CardRarity?): Int =
        seats.indices.count { j ->
            j != index && !seats[j].flopped && (maxRarity == null || seats[j].card.def.rarity <= maxRarity)
        }
}
