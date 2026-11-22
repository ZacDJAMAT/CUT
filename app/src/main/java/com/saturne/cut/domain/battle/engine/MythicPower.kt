package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Dit si le pouvoir d'une mythique est « en train d'agir » à un instant donné : l'écran n'allume l'aura de flammes que dans ce cas,
 * et l'éteint dès que le pouvoir cesse (CineClap/02-regles/mythiques.md).
 * Les capacités « à la révélation » ne sont jamais actives ici : elles agissent une fois, et l'écran les anime pendant le rejeu du tour.
 * Les capacités permanentes sont actives tant que leur condition est remplie (par exemple Titanic tant que le total dépasse 20 PV).
 */
object MythicPower {
    private const val PRIME_TIME_FIRST = 5
    private const val PRIME_TIME_LAST = 6
    private const val CAP_DU_MILLIARD_PV = 20
    private const val CASSETTE_HIDDEN_UNTIL_TURN = 5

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
        return when (ability) {
            MythicAbility.PORTE_FERMEE -> placed in 1 until turn
            MythicAbility.TEMPS_FIGE -> placed == turn
            MythicAbility.CLIFFHANGER -> placed > 0 && turn in placed..placed + 1
            MythicAbility.PRIME_TIME -> turn in PRIME_TIME_FIRST..PRIME_TIME_LAST
            MythicAbility.CAP_DU_MILLIARD -> campPv(seats, pv) > CAP_DU_MILLIARD_PV
            MythicAbility.SEPT_NAINS -> alliesAlive(seats, index, null) > 0
            MythicAbility.PETIT_BUDGET -> alliesAlive(seats, index, CardRarity.RARE) > 0
            MythicAbility.PUBLIC_EN_DIRECT, MythicAbility.CHAQUE_SECONDE_COMPTE -> opponents.any { !it.flopped }
            MythicAbility.IMAGE_PAR_IMAGE -> placed > 0 && turn > placed
            MythicAbility.RATTRAPAGE -> placed > 1
            MythicAbility.TROIS_DIMENSIONS -> camp.occupiedOtherRooms(roomIndex) > 0
            MythicAbility.SAISON_EVENEMENT -> camp.seriesAlive - (if (def.kind == CardKind.SERIES) 1 else 0) > 0
            MythicAbility.SCENE_POST_GENERIQUE -> camp.sagaFilmsAlive - (if (def.sagaId != null) 1 else 0) > 0
            MythicAbility.DEUX_ACTEURS_UN_ROLE, MythicAbility.PERFORMANCE_CAPTUREE -> personsActive && hasPerson(seats, CardKind.ACTOR)
            MythicAbility.ILS_GRANDISSENT -> personsActive && hasPerson(seats, CardKind.ACTOR) && placed > 0 && turn > placed
            MythicAbility.VISION_DAUTEUR, MythicAbility.SACRE -> personsActive && hasPerson(seats, CardKind.DIRECTOR)
            MythicAbility.SANS_TRUCAGE -> true
            MythicAbility.SANS_PELLICULE -> effect != RoomEffect.NEUTRAL
            MythicAbility.DIRECT_PLANETAIRE -> turn >= config.combatStartTurn
            MythicAbility.CASSETTE_RETROUVEE -> turn <= CASSETTE_HIDDEN_UNTIL_TURN
            else -> false // « à la révélation » : une seule fois, animée par le rejeu du tour
        }
    }

    private fun hasPerson(seats: List<SeatedCard>, kind: CardKind): Boolean =
        seats.any { it.card.def is PersonDef && it.card.def.kind == kind }

    private fun alliesAlive(seats: List<SeatedCard>, index: Int, maxRarity: CardRarity?): Int =
        seats.indices.count { j ->
            j != index && !seats[j].flopped && (maxRarity == null || seats[j].card.def.rarity <= maxRarity)
        }

    private fun campPv(seats: List<SeatedCard>, pv: IntArray): Int =
        seats.indices.sumOf { i -> if (seats[i].flopped || seats[i].card.def !is FilmDef) 0 else (pv[i] - seats[i].damage).coerceAtLeast(0) }
}
