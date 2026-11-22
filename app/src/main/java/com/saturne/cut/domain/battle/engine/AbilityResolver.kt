package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind

/**
 * Capacités mythiques « à la révélation » (mythiques.md, plan paliers 2 à 4) et règles de salle qui en dépendent.
 * Cibles automatiques : « la plus forte » = film ou série vivant d'ATK effective maximale, « la plus faible » = de PV
 * restants minimaux ; à égalité, le siège le plus bas.
 */
internal object AbilityResolver {
    private const val RECETTE_ENERGY = 4
    private const val TOUT_D_UN_COUP_CARDS = 4
    private const val SORTIE_ESTIVALE_DAMAGE = 8
    private const val SATIRE_ATK = 11
    private const val AVATAR_ATK = 5
    private const val FIGURINES = 2
    private const val NAVETS = 3
    private const val SOPRANO_PV = 60
    private const val JURASSIC_PV = 20
    private const val JURASSIC_OTHERS_PV = 10
    private const val FRIENDS_PV = 20
    private const val JURASSIC_BEFORE_YEAR = 1993
    private const val BANDERSNATCH_BONUS = 50

    private val REVEAL = setOf(
        MythicAbility.RECETTE_DU_JOUR, MythicAbility.TRUCAGE, MythicAbility.PREMIERS_MOTS, MythicAbility.RACCORD_INVISIBLE,
        MythicAbility.SORTIE_ESTIVALE, MythicAbility.PRODUITS_DERIVES, MythicAbility.FIN_DU_STOP_MOTION, MythicAbility.VAGUE_3D,
        MythicAbility.CHOISIS_TON_HISTOIRE, MythicAbility.INFILTRATION, MythicAbility.SATIRE, MythicAbility.SALAIRE_EGAL,
        MythicAbility.DETRONER_LES_RESEAUX, MythicAbility.TOUT_D_UN_COUP, MythicAbility.JEU_MORTEL,
    )

    /**
     * Résout, après la pose et avant les auras, les capacités des cartes posées ce tour. Le camp A passe en premier aux
     * tours impairs, le camp B aux tours pairs ; dans un camp, dans l'ordre des poses. Une carte déjà flop ne fait rien.
     */
    fun onReveal(state: BattleState, planA: TurnPlan, planB: TurnPlan, config: BattleConfig, sink: EventSink): BattleState {
        val order = if (state.turn % 2 == 1) listOf(Side.A to planA, Side.B to planB) else listOf(Side.B to planB, Side.A to planA)
        var st = state
        for ((side, plan) in order) for (p in plan.placements) st = trigger(st, side, p.instanceId, plan, config, sink)
        return st
    }

    /** Temps figé : le tour de l'arrivée de Matrix vivante, aucune carte de sa salle ne subit de dégâts. */
    fun isFrozen(room: RoomState, turn: Int): Boolean =
        room.seatsA.any { isFreezing(it, turn) } || room.seatsB.any { isFreezing(it, turn) }

    private fun isFreezing(s: SeatedCard, turn: Int): Boolean =
        AuraCalculator.isActive(s, MythicAbility.TEMPS_FIGE) && s.placedTurn == turn

    // --- Déclenchement -------------------------------------------------------------------------

    private fun trigger(st: BattleState, side: Side, id: Int, plan: TurnPlan, config: BattleConfig, sink: EventSink): BattleState {
        val room = st.rooms.firstOrNull { r -> r.seats(side).any { it.card.instanceId == id } } ?: return st
        val seat = room.seats(side).first { it.card.instanceId == id }
        val ability = (seat.card.def as? FilmDef)?.ability ?: return st
        if (seat.flopped || ability !in REVEAL) return st
        sink.emitLazy { AbilityTriggered(side, id, room.index, ability) }
        return when (ability) {
            MythicAbility.RECETTE_DU_JOUR -> {
                sink.emitLazy { BonusEnergyGained(side, RECETTE_ENERGY) }
                updatePlayer(st, side) { it.copy(bonusEnergy = it.bonusEnergy + RECETTE_ENERGY) }
            }
            MythicAbility.TOUT_D_UN_COUP -> {
                var p = st.player(side)
                repeat(TOUT_D_UN_COUP_CARDS) { p = BattleEngine.draw(p, side, config, sink) }
                st.withPlayer(side, p)
            }
            MythicAbility.VAGUE_3D -> {
                val total = st.player(side).globalAtkBonus + AVATAR_ATK
                sink.emitLazy { GlobalAtkChanged(side, total) }
                updatePlayer(st, side) { it.copy(globalAtkBonus = total) }
            }
            MythicAbility.PREMIERS_MOTS -> premiersMots(st, side, sink)
            MythicAbility.CHOISIS_TON_HISTOIRE -> {
                val choice = plan.choices[id] ?: StatChoice.PV
                if (choice == StatChoice.ATK) modify(st, room.index, side, id, BANDERSNATCH_BONUS, 0, sink)
                else modify(st, room.index, side, id, 0, BANDERSNATCH_BONUS, sink)
            }
            MythicAbility.JEU_MORTEL -> jeuMortel(st, side, room, config, sink)
            MythicAbility.SATIRE -> satire(st, side, sink)
            MythicAbility.TRUCAGE -> trucage(st, side, room, config, sink)
            MythicAbility.RACCORD_INVISIBLE -> raccordInvisible(st, side, room, id, config, sink)
            MythicAbility.SORTIE_ESTIVALE -> sortieEstivale(st, side, id, config, sink)
            MythicAbility.PRODUITS_DERIVES -> produitsDerives(st, room.index, side, id, config, sink)
            MythicAbility.INFILTRATION -> addTokens(st, room.index, side.opponent, TokenDefs.NAVET, NAVETS, flopped = true, config, sink)
            MythicAbility.FIN_DU_STOP_MOTION -> finDuStopMotion(st, side, room, sink)
            MythicAbility.SALAIRE_EGAL -> salaireEgal(st, side, room, id, config, sink)
            MythicAbility.DETRONER_LES_RESEAUX -> detroner(st, side, room, id, config, sink)
            else -> st
        }
    }

    // --- Effets --------------------------------------------------------------------------------

    private fun premiersMots(st: BattleState, side: Side, sink: EventSink): BattleState {
        val seen = st.player(side.opponent).hand.sortedWith(compareByDescending<CardInstance> { it.def.cost }.thenBy { it.instanceId }).firstOrNull()
        if (seen != null) sink.emitLazy { OpponentCardSeen(side, seen.instanceId) }
        return updatePlayer(st, side) { it.copy(seenOpponentCard = seen?.instanceId) }
    }

    /** La carte adverse la plus faible en PV de la salle flop. */
    private fun jeuMortel(st: BattleState, side: Side, room: RoomState, config: BattleConfig, sink: EventSink): BattleState {
        val enemy = side.opponent
        val eff = effective(st, room, enemy, config)
        val target = pick(room.seats(enemy), eff, strongest = false) ?: return st
        val flopped = room.seats(enemy)[target]
        sink.emitLazy { CardFlopped(enemy, flopped.card.instanceId, room.index) }
        return replaceSeat(st, room.index, enemy, target) { it.copy(flopped = true) }
    }

    /** Toutes les cartes adverses encore en jeu, dans toutes les salles (de la première à la dernière), perdent 5 ATK. */
    private fun satire(st: BattleState, side: Side, sink: EventSink): BattleState {
        val enemy = side.opponent
        var next = st
        for (room in st.rooms) for (seat in room.seats(enemy)) {
            if (!seat.flopped) next = modify(next, room.index, enemy, seat.card.instanceId, -SATIRE_ATK, 0, sink)
        }
        return next
    }

    /** Déplace la carte adverse la plus forte de la salle vers la première autre salle où l'adversaire a un siège libre. */
    private fun trucage(st: BattleState, side: Side, room: RoomState, config: BattleConfig, sink: EventSink): BattleState {
        val enemy = side.opponent
        val eff = effective(st, room, enemy, config)
        val target = pick(room.seats(enemy), eff, strongest = true) ?: return st
        val id = room.seats(enemy)[target].card.instanceId
        val dest = st.rooms.firstOrNull { it.index != room.index && it.seats(enemy).size < config.seatsPerSide }
        if (dest == null) {
            sink.emitLazy { AbilityFizzled(enemy, id, room.index) }
            return st
        }
        return move(st, enemy, room.index, dest.index, id, sink)
    }

    /**
     * Déplace votre film vivant le plus fort d'une autre salle vers un siège libre de la salle de La Corde. Si la salle est pleine, rien ne bouge,
     * mais l'écran en est informé ([AbilityFizzled]) pour jouer son repli : le film visé reste dans sa salle.
     */
    private fun raccordInvisible(st: BattleState, side: Side, room: RoomState, selfId: Int, config: BattleConfig, sink: EventSink): BattleState {
        var bestAtk = Int.MIN_VALUE
        var bestId = -1
        var bestRoom = -1
        for (other in st.rooms) {
            if (other.index == room.index) continue
            val eff = effective(st, other, side, config)
            val i = pick(other.seats(side), eff, strongest = true) ?: continue
            if (eff.atk[i] > bestAtk) { bestAtk = eff.atk[i]; bestId = other.seats(side)[i].card.instanceId; bestRoom = other.index }
        }
        if (bestId < 0 || bestId == selfId) return st
        if (room.seats(side).size >= config.seatsPerSide) {
            sink.emitLazy { AbilityFizzled(side, bestId, bestRoom) }
            return st
        }
        return move(st, side, bestRoom, room.index, bestId, sink)
    }

    /** [SORTIE_ESTIVALE_DAMAGE] dégâts répartis dans chaque salle adverse (hors salles figées, plafond Salle Blindée respecté). */
    private fun sortieEstivale(st: BattleState, side: Side, sourceId: Int, config: BattleConfig, sink: EventSink): BattleState {
        val enemy = side.opponent
        val share = IntArray(config.seatsPerSide.coerceAtLeast(st.rooms.maxOf { it.seats(enemy).size }))
        var next = st
        for (room in st.rooms) {
            if (isFrozen(room, st.turn)) continue
            val eff = effective(next, room, enemy, config)
            val cap = if (room.activeEffect == RoomEffect.ARMORED) config.roomValues.armoredMaxLossPerTurn else Int.MAX_VALUE
            val hit = CombatResolver.attack(room.index, side, SORTIE_ESTIVALE_DAMAGE, room.seats(enemy), eff.pv, cap, share, sink, sourceId)
            next = replaceRoom(next, room.index) { it.withSeats(enemy, hit) }
        }
        return next
    }

    /** Ajoute jusqu'à [count] jetons [def] dans les sièges libres du camp [owner], en salle [roomIndex]. */
    private fun addTokens(
        st: BattleState, roomIndex: Int, owner: Side, def: FilmDef, count: Int, flopped: Boolean,
        config: BattleConfig, sink: EventSink,
    ): BattleState {
        var next = st
        val free = config.seatsPerSide - st.rooms.first { it.index == roomIndex }.seats(owner).size
        repeat(minOf(count, free.coerceAtLeast(0))) {
            val card = CardInstance(next.nextTokenId, def)
            sink.emitLazy { TokenCreated(owner, roomIndex, card, flopped) }
            next = replaceRoom(next, roomIndex) { it.withSeats(owner, it.seats(owner) + SeatedCard(card, flopped = flopped, placedTurn = st.turn)) }
                .copy(nextTokenId = next.nextTokenId + 1)
        }
        return next
    }

    /**
     * Crée jusqu'à 2 Figurines dans les sièges libres du camp de La Guerre des étoiles. Si la salle est pleine, rien n'est créé,
     * mais l'écran en est informé ([AbilityFizzled]) pour jouer son repli.
     */
    private fun produitsDerives(st: BattleState, roomIndex: Int, side: Side, selfId: Int, config: BattleConfig, sink: EventSink): BattleState {
        val seated = st.rooms.first { it.index == roomIndex }.seats(side).size
        if (seated >= config.seatsPerSide) {
            sink.emitLazy { AbilityFizzled(side, selfId, roomIndex) }
            return st
        }
        return addTokens(st, roomIndex, side, TokenDefs.FIGURINE, FIGURINES, flopped = false, config, sink)
    }

    /** Les films adverses de la salle sortis avant 1993 perdent des PV. */
    private fun finDuStopMotion(st: BattleState, side: Side, room: RoomState, sink: EventSink): BattleState {
        val enemy = side.opponent
        var next = st
        for (s in room.seats(enemy)) {
            val def = s.card.def as? FilmDef ?: continue
            val year = def.releaseYear ?: continue
            if (s.flopped || def.kind != CardKind.MOVIE) continue
            next = modify(next, room.index, enemy, s.card.instanceId, 0, -(if (year < JURASSIC_BEFORE_YEAR) JURASSIC_PV else JURASSIC_OTHERS_PV), sink)
        }
        return next
    }

    /** Égalise les PV restants des films vivants alliés de la salle (moyenne arrondie au supérieur). */
    private fun salaireEgal(st: BattleState, side: Side, room: RoomState, selfId: Int, config: BattleConfig, sink: EventSink): BattleState {
        val seats = room.seats(side)
        val eff = effective(st, room, side, config)
        val alive = seats.indices.filter { !seats[it].flopped && seats[it].card.def is FilmDef }
        if (alive.isEmpty()) return st
        val remaining = alive.map { (eff.pv[it] - seats[it].damage).coerceAtLeast(0) }
        val avg = (remaining.sum() + alive.size - 1) / alive.size
        var next = st
        for ((k, i) in alive.withIndex()) {
            val delta = avg - remaining[k]
            if (delta != 0) next = modify(next, room.index, side, seats[i].card.instanceId, 0, delta, sink)
        }
        return modify(next, room.index, side, selfId, 0, FRIENDS_PV, sink)
    }

    /** Si l'adversaire a strictement plus de PV restants dans la salle, la carte gagne des PV. */
    private fun detroner(st: BattleState, side: Side, room: RoomState, id: Int, config: BattleConfig, sink: EventSink): BattleState {
        val mine = campPv(effective(st, room, side, config), room.seats(side))
        val theirs = campPv(effective(st, room, side.opponent, config), room.seats(side.opponent))
        return if (theirs > mine) modify(st, room.index, side, id, 0, SOPRANO_PV, sink) else st
    }

    // --- Outils --------------------------------------------------------------------------------

    private class Eff(val atk: IntArray, val pv: IntArray)

    /** ATK et PV effectifs (auras comprises) des sièges de [side] dans [room]. */
    private fun effective(st: BattleState, room: RoomState, side: Side, config: BattleConfig): Eff {
        val seats = room.seats(side)
        val atk = IntArray(seats.size)
        val pv = IntArray(seats.size)
        AuraCalculator.compute(
            seats, room.activeEffect, st.turn, config, atk, pv,
            opponents = room.seats(side.opponent), roomIndex = room.index, camp = CampContext.of(st, side),
        )
        return Eff(atk, pv)
    }

    private fun campPv(eff: Eff, seats: List<SeatedCard>): Int {
        var total = 0
        for (i in seats.indices) if (!seats[i].flopped && seats[i].card.def is FilmDef) total += (eff.pv[i] - seats[i].damage).coerceAtLeast(0)
        return total
    }

    /** Index du film vivant le plus fort (ATK) ou le plus faible (PV restants), ou null s'il n'y en a pas. */
    private fun pick(seats: List<SeatedCard>, eff: Eff, strongest: Boolean): Int? {
        var best: Int? = null
        var bestValue = 0
        for (i in seats.indices) {
            if (seats[i].flopped || seats[i].card.def !is FilmDef) continue
            val v = if (strongest) eff.atk[i] else (eff.pv[i] - seats[i].damage).coerceAtLeast(0)
            if (best == null || (if (strongest) v > bestValue else v < bestValue)) { best = i; bestValue = v }
        }
        return best
    }

    private fun replaceRoom(st: BattleState, roomIndex: Int, f: (RoomState) -> RoomState): BattleState =
        st.copy(rooms = st.rooms.map { if (it.index == roomIndex) f(it) else it })

    private fun replaceSeat(st: BattleState, roomIndex: Int, side: Side, seat: Int, f: (SeatedCard) -> SeatedCard): BattleState =
        replaceRoom(st, roomIndex) { r -> r.withSeats(side, r.seats(side).mapIndexed { i, s -> if (i == seat) f(s) else s }) }

    private fun updatePlayer(st: BattleState, side: Side, f: (PlayerState) -> PlayerState): BattleState =
        st.withPlayer(side, f(st.player(side)))

    /** Ajoute [atkDelta] et [pvDelta] aux modificateurs de la carte et émet les valeurs absolues. */
    private fun modify(st: BattleState, roomIndex: Int, side: Side, id: Int, atkDelta: Int, pvDelta: Int, sink: EventSink): BattleState {
        val room = st.rooms.first { it.index == roomIndex }
        val i = room.seats(side).indexOfFirst { it.card.instanceId == id }
        if (i < 0) return st
        val s = room.seats(side)[i]
        val atkMod = s.atkMod + atkDelta
        val pvMod = s.pvMod + pvDelta
        sink.emitLazy { SeatModified(roomIndex, side, id, atkMod, pvMod) }
        return replaceSeat(st, roomIndex, side, i) { it.copy(atkMod = atkMod, pvMod = pvMod) }
    }

    /** Déplace la carte au dernier siège de la salle d'arrivée ; elle garde dégâts, modificateurs et tour de pose. */
    private fun move(st: BattleState, side: Side, from: Int, to: Int, id: Int, sink: EventSink): BattleState {
        val src = st.rooms.first { it.index == from }.seats(side).firstOrNull { it.card.instanceId == id } ?: return st
        sink.emitLazy { CardMoved(side, id, from, to) }
        return replaceRoom(replaceRoom(st, from) { r -> r.withSeats(side, r.seats(side).filter { it.card.instanceId != id }) }, to) { r ->
            r.withSeats(side, r.seats(side) + src)
        }
    }
}
