package com.saturne.cut.domain.battle.sim

import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.catalog.StatProfile
import com.saturne.cut.domain.battle.model.AuraComputed
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardsRevealed
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.TurnStarted

/**
 * Collecte des métriques d'équilibrage à partir des événements, sans conserver de liste d'événements.
 * Compteurs primitifs. Appeler [beginGame] avant chaque partie et [endGame] après.
 */
class MetricsCollector(private val combatStartTurn: Int, private val seatsPerSide: Int = 4) : EventSink {
    // Consultation (cumulés sur toutes les parties).
    val placedByCost = IntArray(MAX_COST + 1)
    val flopsByCost = IntArray(MAX_COST + 1)
    val placedByProfile = IntArray(PROFILES)
    val flopsByProfile = IntArray(PROFILES)
    val atkEngagedByProfile = LongArray(PROFILES)
    val pvLeftByProfile = LongArray(PROFILES)
    var roomsTotal = 0; private set
    var roomsTied = 0; private set
    var gamesWithTiedRoom = 0; private set
    var captureTotalPv = 0L; private set
    var captureBonusPv = 0L; private set
    var cardOverflows = 0; private set
    var roomOverflows = 0; private set
    var gamesWithCardOverflow = 0; private set
    var gamesWithRoomOverflow = 0; private set
    var gamesWithFlop = 0; private set
    var firstFlopTurnSum = 0L; private set
    var turnsPlayed = 0L; private set
    var games = 0; private set

    // État de la partie courante (index = instanceId, 0..23).
    private val cost = IntArray(IDS)
    private val profile = IntArray(IDS)
    private val isFilm = BooleanArray(IDS)
    private val placed = BooleanArray(IDS)
    private val flopped = BooleanArray(IDS)
    private val remaining = IntArray(IDS)
    private val sumAtk = IntArray(ROOM_SLOTS)
    private val sumPv = IntArray(ROOM_SLOTS)
    private val atkFlagged = BooleanArray(ROOM_SLOTS)
    private val pvFlagged = BooleanArray(ROOM_SLOTS)
    private var turn = 0
    private var tiedInGame = false
    private var cardOverflowInGame = false
    private var roomOverflowInGame = false
    private var flopInGame = false

    fun beginGame(deckA: List<CardDef>, deckB: List<CardDef>) {
        placed.fill(false); flopped.fill(false); remaining.fill(0)
        tiedInGame = false; cardOverflowInGame = false; roomOverflowInGame = false; flopInGame = false
        turn = 0
        fill(deckA, 0)
        fill(deckB, CardInstance.SIDE_B_OFFSET)
    }

    private fun fill(deck: List<CardDef>, offset: Int) {
        for (i in 0 until IDS / 2) {
            val def = deck.getOrNull(i)
            cost[offset + i] = def?.cost ?: 0
            isFilm[offset + i] = def is FilmDef
            profile[offset + i] = def?.let { StatProfile.profileOf(it)?.ordinal } ?: -1
        }
    }

    fun endGame() {
        games++
        for (id in 0 until IDS) {
            if (placed[id] && isFilm[id] && profile[id] >= 0 && !flopped[id]) pvLeftByProfile[profile[id]] += remaining[id].toLong()
        }
        if (tiedInGame) gamesWithTiedRoom++
        if (cardOverflowInGame) gamesWithCardOverflow++
        if (roomOverflowInGame) gamesWithRoomOverflow++
        if (flopInGame) gamesWithFlop++
    }

    override fun emit(event: BattleEvent) {
        // Les jetons créés par des capacités (ids >= TOKEN_ID_START) ne font pas partie des 24 cartes suivies
        if (event is AuraComputed && event.instanceId >= IDS) return
        if (event is CardFlopped && event.instanceId >= IDS) return
        if (event is DamageDealt && event.targetInstanceId >= IDS) return
        when (event) {
            is TurnStarted -> { turn = event.turn; turnsPlayed++ }
            is CardPlaced -> onPlaced(event)
            is CardsRevealed -> { sumAtk.fill(0); sumPv.fill(0); atkFlagged.fill(false); pvFlagged.fill(false) }
            is AuraComputed -> onAura(event)
            is DamageDealt -> remaining[event.targetInstanceId] -= event.amount
            is CardFlopped -> onFlop(event)
            is RoomCaptured -> onCaptured(event)
            else -> Unit
        }
    }

    private fun onPlaced(e: CardPlaced) {
        placed[e.instanceId] = true
        if (!isFilm[e.instanceId]) return
        placedByCost[cost[e.instanceId].coerceIn(0, MAX_COST)]++
        profile[e.instanceId].let { if (it >= 0) placedByProfile[it]++ }
    }

    private fun onAura(e: AuraComputed) {
        remaining[e.instanceId] = e.maxPv - e.damage
        if (e.atk > CAP || e.maxPv > CAP) { cardOverflows++; cardOverflowInGame = true }
        val slot = e.roomIndex * 2 + e.side.ordinal
        sumAtk[slot] += e.atk
        sumPv[slot] += e.maxPv
        if (sumAtk[slot] > CAP && !atkFlagged[slot]) { atkFlagged[slot] = true; countRoomOverflow() }
        if (sumPv[slot] > CAP && !pvFlagged[slot]) { pvFlagged[slot] = true; countRoomOverflow() }
        if (turn >= combatStartTurn) profile[e.instanceId].let { if (it >= 0) atkEngagedByProfile[it] += e.atk.toLong() }
    }

    private fun countRoomOverflow() { roomOverflows++; roomOverflowInGame = true }

    private fun onFlop(e: CardFlopped) {
        flopped[e.instanceId] = true
        remaining[e.instanceId] = 0
        flopsByCost[cost[e.instanceId].coerceIn(0, MAX_COST)]++
        profile[e.instanceId].let { if (it >= 0) flopsByProfile[it]++ }
        if (!flopInGame) { flopInGame = true; firstFlopTurnSum += turn }
    }

    private fun onCaptured(e: RoomCaptured) {
        roomsTotal++
        if (e.winner == null) { roomsTied++; tiedInGame = true }
        captureTotalPv += (e.pvA + e.pvB).toLong()
        captureBonusPv += (e.bonusPvA + e.bonusPvB).toLong()
    }

    companion object {
        const val MAX_COST = 6
        const val PROFILES = 3
        private const val IDS = 24
        private const val ROOM_SLOTS = 6
        private const val CAP = 99
    }
}
