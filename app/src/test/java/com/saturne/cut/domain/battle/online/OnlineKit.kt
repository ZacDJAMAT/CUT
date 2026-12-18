package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.TravelMoves
import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.assertNull
import kotlin.random.Random

/** Outils des tests du combat en ligne : decks, réglages et appareils simulés. */
internal object OnlineKit {
    val decks: List<NamedDeck> by lazy { RealDecks.all + MythicTestDecks.all }

    /** Salles imposées qui exercent ce que le lockstep doit transporter : Rushes, déplacements, mains révélées. */
    val forcedConfig: BattleConfig = RealBattleConfig.WITH_ROOMS.copy(
        forcedRooms = listOf(RoomEffect.RUSHES, RoomEffect.TRAVELING_CINEMA, RoomEffect.SCRIPT_LEAK),
    )

    /** Un quart des parties avec les salles imposées, les autres avec le tirage du jeu. */
    fun configFor(seed: Long): BattleConfig = if (seed % 4 == 0L) forcedConfig else RealBattleConfig.WITH_ROOMS

    fun deckPair(seed: Long): Pair<NamedDeck, NamedDeck> {
        val n = decks.size
        val a = Math.floorMod(seed, n.toLong()).toInt()
        val b = Math.floorMod(seed * 7 + 3, n.toLong()).toInt()
        return decks[a] to decks[b]
    }

    /**
     * Un appareil : il garde l'état local (en miroir pour l'invité), joue le camp A de cet état avec [ai], et ne passe au
     * moteur que l'état canonique. Comme l'écran, il choisit ses Rushes sur l'état local avant de préparer son plan.
     */
    class Device(val seat: Seat, private val ai: BattleAi, private val random: Random, private val config: BattleConfig) {
        lateinit var local: BattleState
            private set
        var picks = 0
            private set
        var moves = 0
            private set

        val canonical: BattleState get() = if (seat == Seat.HOST) local else local.mirrored()

        fun start(started: LockstepResolver.Started) {
            local = started.state.let { if (seat == Seat.HOST) it else it.mirrored() }
        }

        fun play(): OnlineTurn {
            val digest = StateDigest.of(canonical)
            var mine = local
            val offered = mine.playerA.rushes
            val pick = if (offered.isEmpty()) null else ai.chooseRushes(PlayerView.of(mine, Side.A, config), random)
            if (pick != null) {
                mine = BattleEngine.chooseRushes(mine, Side.A, pick)
                picks++
            }
            val chosen = ai.plan(PlayerView.of(mine, Side.A, config), random)
            val plan = if (ai.handlesMoves) chosen else TravelMoves.addTo(chosen, mine, Side.A, config)
            moves += plan.moves.size
            assertNull("plan local refusé (${seat})", MoveValidator.validate(mine, Side.A, plan, config))
            return OnlineTurn(plan, pick, digest)
        }

        /** Résout le tour avec les deux coups ; rend l'étape, l'état local suit si elle est résolue. */
        fun resolve(host: OnlineTurn, guest: OnlineTurn): LockstepResolver.Step {
            val step = LockstepResolver.resolve(canonical, host, guest, config)
            if (step is LockstepResolver.Step.Resolved) local = if (seat == Seat.HOST) step.state else step.state.mirrored()
            return step
        }
    }

    /**
     * Joueur scripté sans IA (indépendant de leurs réglages) : premier Rushes proposé, un déplacement si le Cinéma
     * Ambulant le permet, puis les cartes de la main par coût croissant, chacune dans la première salle qui l'accepte.
     */
    fun scriptedTurn(local: BattleState, config: BattleConfig): Pair<Int?, TurnPlan> {
        val pick = local.playerA.rushes.firstOrNull()?.instanceId
        val ready = if (pick == null) local else BattleEngine.chooseRushes(local, Side.A, pick)
        var plan = TurnPlan.EMPTY
        move@ for (room in ready.rooms) for (seat in room.seatsA) for (to in ready.rooms.indices) {
            val candidate = plan.copy(moves = listOf(MoveCard(seat.card.instanceId, to)))
            if (MoveValidator.validate(ready, Side.A, candidate, config) == null) {
                plan = candidate
                break@move
            }
        }
        for (card in ready.playerA.hand.sortedWith(compareBy({ it.def.cost }, { it.instanceId }))) {
            for (r in ready.rooms.indices) {
                val candidate = plan.copy(placements = plan.placements + PlaceCard(card.instanceId, r))
                if (MoveValidator.validate(ready, Side.A, candidate, config) == null) {
                    plan = candidate
                    break
                }
            }
        }
        return pick to plan
    }
}
