package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side

/**
 * Règles de pose propres aux salles : nombre de sièges, coût et interdictions. CineClap/02-regles/salles.md.
 * [effect] est toujours l'effet actif : une salle cachée se comporte comme une salle neutre (pose à l'aveugle).
 */
object RoomRules {
    /** Sièges d'un camp dans une salle : moins en Salle Intimiste, un de plus en Loge. */
    fun seatCount(effect: RoomEffect, config: BattleConfig): Int = when (effect) {
        RoomEffect.INTIMATE -> config.roomValues.intimateSeats
        RoomEffect.LOBBY -> config.seatsPerSide + config.roomValues.lobbyExtraSeats
        else -> config.seatsPerSide
    }

    /** Plus grand nombre de sièges possible : taille des tampons de calcul. */
    fun maxSeats(config: BattleConfig): Int = config.seatsPerSide + config.roomValues.lobbyExtraSeats

    /** [seated] cartes déjà assises dont [films] films ou séries : [def] trouve-t-elle un siège ? Le siège en plus de la Loge est réservé aux personnes. */
    fun canSeat(effect: RoomEffect, seated: Int, films: Int, def: CardDef, config: BattleConfig): Boolean =
        seated < seatCount(effect, config) && (effect != RoomEffect.LOBBY || def is PersonDef || films < config.seatsPerSide)

    fun canSeat(effect: RoomEffect, seats: List<SeatedCard>, def: CardDef, config: BattleConfig): Boolean =
        canSeat(effect, seats.size, seats.count { it.card.def is FilmDef }, def, config)

    /**
     * Siège que prend [def] parmi les [seats] de son camp : `seats.size` pour un siège libre, l'index d'un flop remplacé
     * (Doublure), null si la pose est impossible. Sans cible, la Doublure prend un siège libre puis le plus ancien flop,
     * jamais une carte qui combat encore flop (The Room) : elle ne se remplace qu'en la visant.
     */
    fun seatFor(effect: RoomEffect, seats: List<SeatedCard>, def: CardDef, replaces: Int?, config: BattleConfig): Int? {
        if (effect != RoomEffect.UNDERSTUDY) {
            return if (replaces == null && canSeat(effect, seats, def, config)) seats.size else null
        }
        if (replaces != null) return seats.indexOfFirst { it.flopped && it.card.instanceId == replaces }.takeIf { it >= 0 }
        if (canSeat(effect, seats, def, config)) return seats.size
        return seats.indices.filter { seats[it].flopped && !CombatResolver.isFlopCulte(seats[it]) }.minByOrNull { seats[it].floppedTurn }
    }

    /** Les salles une fois les déplacements [moves] du camp [side] faits : la carte prend le dernier siège de sa salle d'arrivée. */
    fun moved(rooms: List<RoomState>, side: Side, moves: List<MoveCard>): List<RoomState> = moves.fold(rooms) { current, move ->
        val from = current.firstOrNull { r -> r.seats(side).any { it.card.instanceId == move.instanceId } } ?: return@fold current
        val seat = from.seats(side).first { it.card.instanceId == move.instanceId }
        current.map { room ->
            when (room.index) {
                from.index -> room.withSeats(side, room.seats(side).filter { it.card.instanceId != move.instanceId })
                // Déplacée, elle n'a pas été jouée dans sa nouvelle salle
                move.toRoom -> room.withSeats(side, room.seats(side) + seat.copy(moved = true))
                else -> room
            }
        }
    }

    /** [seats] une fois [seated] assise au siège [at] donné par [seatFor]. */
    fun seatAt(seats: List<SeatedCard>, at: Int, seated: SeatedCard): List<SeatedCard> =
        if (at >= seats.size) seats + seated else seats.mapIndexed { i, s -> if (i == at) seated else s }

    /** Énergie à payer pour jouer [def] dans la salle au tour [turn]. */
    fun playCost(effect: RoomEffect, def: CardDef, turn: Int, config: BattleConfig): Int {
        val values = config.roomValues
        return when {
            effect == RoomEffect.PREMIERE -> minOf(def.cost, maxOf(values.premiereMinCost, def.cost - values.premiereDiscount))
            effect == RoomEffect.FREE_SCREENING && turn == values.freeScreeningTurn -> 0
            else -> def.cost
        }
    }

    /** La salle refuse [def] ; [playedThisTurn] : cartes que ce camp y joue déjà ce tour-ci. */
    fun forbids(effect: RoomEffect, def: CardDef, playedThisTurn: Int, config: BattleConfig): Boolean = when (effect) {
        RoomEffect.EXCLUSIVE -> def.cost <= config.roomValues.exclusiveMaxForbiddenCost
        RoomEffect.TICKET_BOOTH -> playedThisTurn >= config.roomValues.ticketCardsPerTurn
        else -> false
    }

    /**
     * L'effet [effect] d'une salle révélée ne s'appliquera plus au tour [turn] : effet à la révélation, effet d'un seul tour
     * passé, ou combats retardés désormais ouverts. [finished] : la partie est terminée.
     */
    fun isEffectSpent(effect: RoomEffect, turn: Int, finished: Boolean, config: BattleConfig): Boolean {
        val values = config.roomValues
        return when (effect) {
            RoomEffect.VIDEO_STORE, RoomEffect.FLOP_ROOM,
            RoomEffect.REBOOT, RoomEffect.PIRACY, RoomEffect.RUSHES -> true
            // Appliqué à l'ouverture du tour
            RoomEffect.REMAKE -> turn >= values.remakeTurn
            RoomEffect.CONVENTION -> turn >= values.conventionTurn
            RoomEffect.MIDNIGHT, RoomEffect.MATINEE -> turn >= config.combatStartTurnFor(effect)
            // Appliqués pendant le tour
            RoomEffect.TRAVELING_CINEMA -> finished || turn > values.travelingTurn
            RoomEffect.CRITIC -> finished || turn > values.criticTurn
            RoomEffect.FREE_SCREENING -> finished || turn > values.freeScreeningTurn
            else -> false
        }
    }
}
