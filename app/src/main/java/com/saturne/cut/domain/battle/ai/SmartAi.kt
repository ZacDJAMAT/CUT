package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.math.exp
import kotlin.math.tanh
import kotlin.random.Random

/** Paramètres de l'IA tactique. */
data class SmartAiConfig(
    /** Sous-ensembles de la main essayés à chaque tour (les plus dépensiers d'abord). */
    val maxSubsets: Int = 4,
    /** Jusqu'à ce nombre de cartes posées, toutes les répartitions dans les salles sont essayées ; au-delà, un échantillon. */
    val maxEnumeratedCards: Int = 4,
    /** Taille de l'échantillon de répartitions au-delà de [maxEnumeratedCards]. */
    val sampledAssignments: Int = 81,
    /** Part de l'ATK qui devient des dégâts réels sur les combats restants (surplus perdu, cibles qui flop). */
    val damageEfficiency: Double = 0.7,
    /** Incertitude de base sur l'issue d'une salle, en PV. */
    val baseUncertainty: Double = 4.0,
    /** Incertitude ajoutée par point d'énergie encore à jouer et par siège libre de la salle (les deux camps). */
    val uncertaintyPerEnergySeat: Double = 0.25,
)

/**
 * IA tactique : essaie les poses les plus dépensières et leurs répartitions dans les salles, résout le tour avec le moteur
 * (l'adversaire étant supposé passer), puis note le plateau par la probabilité de gagner la majorité des salles.
 * Chaque salle est estimée par sa marge de PV en fin de partie (auras du dernier tour, dégâts des combats restants),
 * rapportée à une incertitude qui décroît avec l'énergie restante et les sièges libres.
 * N'utilise que la [PlayerView] : ni la main ni le deck adverses.
 */
class SmartAi(private val config: SmartAiConfig = SmartAiConfig()) : BattleAi {
    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val base = hypotheticalState(view)
        val playable = view.hand.filter { it.def.cost <= view.energy }.take(MAX_HAND_BITS)
        var best = TurnPlan.EMPTY
        var bestScore = score(base, TurnPlan.EMPTY, view)
        var ties = 1
        for (subset in candidateSubsets(playable, view.energy)) {
            for (plan in assignments(subset, view, random)) {
                val s = score(base, plan, view)
                if (s > bestScore + EPS) {
                    best = plan; bestScore = s; ties = 1
                } else if (s > bestScore - EPS) {
                    ties++
                    if (random.nextInt(ties) == 0) best = plan
                }
            }
        }
        return withChoices(best, view)
    }

    /** Bandersnatch : des PV au dernier tour (pour la capture), de l'ATK avant. */
    private fun withChoices(plan: TurnPlan, view: PlayerView): TurnPlan {
        val choice = if (view.config.isLastTurn(view.turn)) StatChoice.PV else StatChoice.ATK
        val choices = plan.placements.mapNotNull { p ->
            val def = view.hand.firstOrNull { it.instanceId == p.instanceId }?.def as? FilmDef
            if (def?.ability == MythicAbility.CHOISIS_TON_HISTOIRE) p.instanceId to choice else null
        }.toMap()
        return if (choices.isEmpty()) plan else plan.copy(choices = choices)
    }

    /** Sous-ensembles légaux par énergie, triés par énergie dépensée puis somme des carrés des coûts. */
    private fun candidateSubsets(cards: List<CardInstance>, energy: Int): List<List<CardInstance>> {
        val masks = ArrayList<IntArray>()
        for (mask in 1 until (1 shl cards.size)) {
            var cost = 0
            var squares = 0
            for (i in cards.indices) if (mask and (1 shl i) != 0) {
                val c = cards[i].def.cost
                cost += c; squares += c * c
            }
            if (cost <= energy) masks += intArrayOf(mask, cost, squares)
        }
        masks.sortWith(compareByDescending<IntArray> { it[1] }.thenByDescending { it[2] }.thenBy { it[0] })
        return masks.take(config.maxSubsets).map { m -> cards.filterIndexed { i, _ -> m[0] and (1 shl i) != 0 } }
    }

    /** Répartitions légales (sièges libres) des cartes dans les salles : toutes, ou un échantillon si elles sont trop nombreuses. */
    private fun assignments(cards: List<CardInstance>, view: PlayerView, random: Random): List<TurnPlan> {
        val rooms = view.rooms.size
        // Une salle fermée par Porte fermée n'a aucun siège utilisable
        val free = IntArray(rooms) { if (view.rooms[it].locked) 0 else (RoomRules.seatCount(view.rooms[it].effect, view.config) - view.rooms[it].mine.size).coerceAtLeast(0) }
        if (free.sum() < cards.size) return emptyList()
        val out = ArrayList<TurnPlan>()
        if (cards.size <= config.maxEnumeratedCards) {
            val roomOf = IntArray(cards.size)
            fun rec(k: Int) {
                if (k == cards.size) {
                    out += TurnPlan(cards.indices.map { PlaceCard(cards[it].instanceId, roomOf[it]) })
                    return
                }
                for (r in 0 until rooms) if (free[r] > 0) {
                    free[r]--; roomOf[k] = r
                    rec(k + 1)
                    free[r]++
                }
            }
            rec(0)
        } else {
            repeat(config.sampledAssignments) {
                val left = free.copyOf()
                val placements = cards.map { c ->
                    val open = (0 until rooms).filter { left[it] > 0 }
                    val r = open[random.nextInt(open.size)]
                    left[r]--
                    PlaceCard(c.instanceId, r)
                }
                out += TurnPlan(placements)
            }
        }
        return out
    }

    private fun score(base: BattleState, plan: TurnPlan, view: PlayerView): Double {
        val side = view.side
        val (planA, planB) = if (side == Side.A) plan to TurnPlan.EMPTY else TurnPlan.EMPTY to plan
        val resolved = when (val r = BattleEngine.resolveTurn(base, planA, planB, view.config)) {
            is TurnResolution.Resolved -> r.state
            is TurnResolution.Rejected -> return Double.NEGATIVE_INFINITY
        }
        return evaluate(
            resolved.rooms, side, view.turn, view.config,
            resolved.player(side).globalAtkBonus, resolved.player(side.opponent).globalAtkBonus,
            resolved.player(side).globalPvBonus, resolved.player(side.opponent).globalPvBonus,
        )
    }

    /** Probabilité estimée de gagner au moins 2 salles sur 3, plus un léger départage par les marges. */
    internal fun evaluate(
        rooms: List<RoomState>, side: Side, turn: Int, cfg: BattleConfig, globalAtkMine: Int = 0, globalAtkTheirs: Int = 0,
        globalPvMine: Int = 0, globalPvTheirs: Int = 0,
    ): Double {
        val n = RoomRules.maxSeats(cfg)
        val campMine = CampContext.of(rooms, side, globalAtkMine, globalPvMine)
        val campTheirs = CampContext.of(rooms, side.opponent, globalAtkTheirs, globalPvTheirs)
        val atk = IntArray(n)
        val pv = IntArray(n)
        val remainingCombats = (turn + 1..cfg.turns).count { it >= cfg.combatStartTurn }
        val futureEnergy = (turn..cfg.turns).sumOf { cfg.energyAt(it) }
        val p = DoubleArray(rooms.size)
        var tiebreak = 0.0
        for ((k, room) in rooms.withIndex()) {
            val mine = room.seats(side)
            val theirs = room.seats(side.opponent)
            val effect = room.activeEffect
            val myAtk = liveAtk(mine, theirs, effect, turn, cfg, atk, pv, room.index, campMine)
            val theirAtk = liveAtk(theirs, mine, effect, turn, cfg, atk, pv, room.index, campTheirs)
            val myPv = finalPv(mine, theirs, effect, cfg, atk, pv, room.index, campMine)
            val theirPv = finalPv(theirs, mine, effect, cfg, atk, pv, room.index, campTheirs)
            val fight = if (effect == RoomEffect.DRIVE_IN) 0.0 else remainingCombats * config.damageEfficiency
            val myEnd = (myPv - fight * theirAtk).coerceAtLeast(0.0)
            val theirEnd = (theirPv - fight * myAtk).coerceAtLeast(0.0)
            val margin = myEnd - theirEnd
            val seats = RoomRules.seatCount(effect, cfg)
            val freeSeats = (seats - mine.size).coerceAtLeast(0) + (seats - theirs.size).coerceAtLeast(0)
            val sigma = config.baseUncertainty + config.uncertaintyPerEnergySeat * futureEnergy * freeSeats
            p[k] = 1.0 / (1.0 + exp(-LOGISTIC_SCALE * margin / sigma))
            tiebreak += tanh(margin / TIEBREAK_SCALE)
        }
        val majority = if (p.size == 3) {
            p[0] * p[1] + p[0] * p[2] + p[1] * p[2] - 2 * p[0] * p[1] * p[2]
        } else p.average()
        return majority + TIEBREAK_WEIGHT * tiebreak
    }

    /** ATK totale des films vivants au tour [turn]. */
    private fun liveAtk(
        seats: List<SeatedCard>, opponents: List<SeatedCard>, effect: RoomEffect, turn: Int, cfg: BattleConfig, atk: IntArray, pv: IntArray,
        roomIndex: Int, camp: CampContext,
    ): Double {
        AuraCalculator.compute(seats, effect, turn, cfg, atk, pv, opponents = opponents, roomIndex = roomIndex, camp = camp)
        var total = 0
        for (i in seats.indices) {
            val s = seats[i]
            // The Room flop (Flop culte) attaque encore
            val culte = s.flopped && (s.card.def as? FilmDef)?.ability == MythicAbility.FLOP_CULTE
            if (culte || (!s.flopped && pv[i] - s.damage > 0)) total += atk[i]
        }
        return total.toDouble()
    }

    /** PV restants des films vivants avec les auras du dernier tour (celles qui comptent pour la capture). */
    private fun finalPv(
        seats: List<SeatedCard>, opponents: List<SeatedCard>, effect: RoomEffect, cfg: BattleConfig, atk: IntArray, pv: IntArray,
        roomIndex: Int, camp: CampContext,
    ): Double {
        AuraCalculator.compute(seats, effect, cfg.turns, cfg, atk, pv, opponents = opponents, roomIndex = roomIndex, camp = camp)
        var total = 0
        for (i in seats.indices) if (!seats[i].flopped) total += (pv[i] - seats[i].damage).coerceAtLeast(0)
        return total.toDouble()
    }

    /** État de partie reconstitué depuis la vue : adversaire sans main ni énergie (il est supposé passer). */
    private fun hypotheticalState(view: PlayerView): BattleState {
        val rooms = view.rooms.map { r ->
            RoomState(r.index, r.effect, r.revealed, emptyList(), emptyList())
                .withSeats(view.side, r.mine)
                .withSeats(view.side.opponent, r.theirs)
        }
        val me = PlayerState(emptyList(), view.hand, view.energy, globalAtkBonus = view.globalAtkMine, globalPvBonus = view.globalPvMine)
        val them = PlayerState(emptyList(), emptyList(), 0, globalAtkBonus = view.globalAtkTheirs, globalPvBonus = view.globalPvTheirs)
        return BattleState(view.turn, TurnPhase.PLANNING, me, them, rooms, null)
            .withPlayer(view.side, me)
            .withPlayer(view.side.opponent, them)
    }

    private companion object {
        const val MAX_HAND_BITS = 10
        const val LOGISTIC_SCALE = 1.7
        const val TIEBREAK_SCALE = 50.0
        const val TIEBREAK_WEIGHT = 1e-3
        const val EPS = 1e-9
    }
}
