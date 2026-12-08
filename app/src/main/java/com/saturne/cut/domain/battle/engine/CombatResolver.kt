package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side

/** Combat d'une salle. CineClap/02-regles/regles-combat.md section 6 (simultané, sauf « Chaque seconde compte »). */
internal object CombatResolver {
    /** The Room flop (« Flop culte ») : elle n'est plus ciblée mais son ATK compte encore. */
    fun isFlopCulte(s: SeatedCard): Boolean =
        s.flopped && (s.card.def as? FilmDef)?.ability == MythicAbility.FLOP_CULTE

    /**
     * Par défaut, les deux attaques sont calculées sur l'état figé (ATK et vivants du début de combat), puis appliquées
     * ensemble. Si un seul camp a une 24 heures chrono vivante, il frappe d'abord, ses cibles tuées flop, puis l'autre
     * camp riposte avec ses cartes encore vivantes. Si les deux en ont une : combat simultané.
     * [atkA]/[pvA]/[atkB]/[pvB] viennent de [AuraCalculator]. [extraAtkA]/[extraAtkB] : ATK venue d'autres salles
     * (Direct planétaire). [share] est un tampon de taille >= sièges.
     */
    fun resolveRoom(
        room: RoomState,
        atkA: IntArray, pvA: IntArray, atkB: IntArray, pvB: IntArray,
        extraAtkA: Int, extraAtkB: Int,
        config: BattleConfig,
        share: IntArray,
        sink: EventSink,
    ): RoomState {
        val effect = room.activeEffect
        val chronoA = hasChrono(room.seatsA)
        val chronoB = hasChrono(room.seatsB)
        val totalA = sum(room.seatsA, atkA) + extraAtkA
        val totalB = sum(room.seatsB, atkB) + extraAtkB
        if (chronoA != chronoB) {
            return if (chronoA) {
                val flopB = FlopControl.apply(room.index, Side.B, attack(room.index, Side.A, totalA, room.seatsB, pvB, effect, config, share, sink), pvB, sink)
                val retaliation = sum(flopB, atkB) + extraAtkB
                val flopA = FlopControl.apply(room.index, Side.A, attack(room.index, Side.B, retaliation, room.seatsA, pvA, effect, config, share, sink), pvA, sink)
                room.copy(seatsA = flopA, seatsB = flopB)
            } else {
                val flopA = FlopControl.apply(room.index, Side.A, attack(room.index, Side.B, totalB, room.seatsA, pvA, effect, config, share, sink), pvA, sink)
                val retaliation = sum(flopA, atkA) + extraAtkA
                val flopB = FlopControl.apply(room.index, Side.B, attack(room.index, Side.A, retaliation, room.seatsB, pvB, effect, config, share, sink), pvB, sink)
                room.copy(seatsA = flopA, seatsB = flopB)
            }
        }
        val newB = attack(room.index, Side.A, totalA, room.seatsB, pvB, effect, config, share, sink)
        val newA = attack(room.index, Side.B, totalB, room.seatsA, pvA, effect, config, share, sink)
        val flopA = FlopControl.apply(room.index, Side.A, newA, pvA, sink)
        val flopB = FlopControl.apply(room.index, Side.B, newB, pvB, sink)
        return room.copy(seatsA = flopA, seatsB = flopB)
    }

    private fun hasChrono(seats: List<SeatedCard>): Boolean =
        seats.any { AuraCalculator.isActive(it, MythicAbility.CHAQUE_SECONDE_COMPTE) }

    /** ATK des cartes vivantes, plus celle de The Room flop. */
    private fun sum(seats: List<SeatedCard>, atk: IntArray): Int {
        var total = 0
        for (i in seats.indices) if (!seats[i].flopped || isFlopCulte(seats[i])) total += atk[i]
        return total
    }

    /**
     * Répartit [totalAtk] sur les cibles vivantes de [defenders], selon l'effet [effect] de leur salle (dégâts doublés, perte plafonnée) ; [source] : carte dont la capacité inflige les dégâts (null : combat). */
    fun attack(
        roomIndex: Int, attacker: Side, totalAtk: Int, defenders: List<SeatedCard>, defPv: IntArray,
        effect: RoomEffect, config: BattleConfig, share: IntArray, sink: EventSink, source: Int? = null,
    ): List<SeatedCard> {
        val cap = if (effect == RoomEffect.ARMORED) config.roomValues.armoredMaxLossPerTurn else Int.MAX_VALUE
        val factor = if (effect == RoomEffect.BIG_SCREEN) config.roomValues.bigScreenDamageFactor else 1
        if (totalAtk <= 0) return defenders
        var targets = 0
        for (s in defenders) if (isTarget(s)) targets++
        if (targets == 0) return defenders // plus de cible vivante : dégâts perdus
        // Salle Noire : en combat, pas de répartition (les dégâts d'une capacité restent répartis)
        val single = if (effect == RoomEffect.DARK_ROOM && source == null) toughest(defenders, defPv) else -1
        if (single < 0) DamageDistributor.distribute(totalAtk, targets, share)
        val result = ArrayList<SeatedCard>(defenders.size)
        var k = 0
        for (i in defenders.indices) {
            val s = defenders[i]
            if (!isTarget(s)) {
                result += s
                continue
            }
            val incoming = if (single < 0) share[k++] * factor else if (i == single) totalAtk * factor else 0
            val remaining = (defPv[i] - s.damage).coerceAtLeast(0)
            val applied = minOf(incoming, cap, remaining)
            if (incoming > 0) {
                sink.emitLazy { DamageDealt(roomIndex, attacker, s.card.instanceId, applied, incoming - applied, source) }
            }
            result += s.copy(damage = s.damage + applied)
        }
        return result
    }

    /** Siège du film ou de la série vivant au plus de PV restants (le plus bas à égalité), -1 s'il n'y en a pas. */
    fun toughest(seats: List<SeatedCard>, pv: IntArray): Int {
        var best = -1
        var bestPv = -1
        for (i in seats.indices) {
            if (!isTarget(seats[i])) continue
            val remaining = (pv[i] - seats[i].damage).coerceAtLeast(0)
            if (remaining > bestPv) { best = i; bestPv = remaining }
        }
        return best
    }

    /** Seuls les films et séries vivants sont ciblés ; les personnes sont sautées. */
    private fun isTarget(s: SeatedCard) = !s.flopped && s.card.def is FilmDef
}
