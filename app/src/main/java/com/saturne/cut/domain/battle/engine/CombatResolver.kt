package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*

/** Combat simultané d'une salle. CineClap/02-regles/regles-combat.md section 6. */
internal object CombatResolver {
    /**
     * Les deux attaques sont calculées sur l'état figé (ATK et vivants du début de combat), puis appliquées ensemble.
     * [atkA]/[pvA]/[atkB]/[pvB] viennent de [AuraCalculator]. [share] est un tampon de taille >= sièges.
     */
    fun resolveRoom(
        room: RoomState,
        atkA: IntArray, pvA: IntArray, atkB: IntArray, pvB: IntArray,
        config: BattleConfig,
        share: IntArray,
        sink: EventSink,
    ): RoomState {
        val cap = if (room.activeEffect == RoomEffect.ARMORED) config.roomValues.armoredMaxLossPerTurn else Int.MAX_VALUE
        val totalA = sum(room.seatsA, atkA)
        val totalB = sum(room.seatsB, atkB)
        val newB = attack(room.index, Side.A, totalA, room.seatsB, pvB, cap, share, sink)
        val newA = attack(room.index, Side.B, totalB, room.seatsA, pvA, cap, share, sink)
        val flopA = FlopControl.apply(room.index, Side.A, newA, pvA, sink)
        val flopB = FlopControl.apply(room.index, Side.B, newB, pvB, sink)
        return room.copy(seatsA = flopA, seatsB = flopB)
    }

    private fun sum(seats: List<SeatedCard>, atk: IntArray): Int {
        var total = 0
        for (i in seats.indices) if (!seats[i].flopped) total += atk[i]
        return total
    }

    private fun attack(
        roomIndex: Int, attacker: Side, totalAtk: Int, defenders: List<SeatedCard>, defPv: IntArray,
        cap: Int, share: IntArray, sink: EventSink,
    ): List<SeatedCard> {
        if (totalAtk <= 0) return defenders
        var targets = 0
        for (s in defenders) if (isTarget(s)) targets++
        if (targets == 0) return defenders // plus de cible vivante : dégâts perdus
        DamageDistributor.distribute(totalAtk, targets, share)
        val result = ArrayList<SeatedCard>(defenders.size)
        var k = 0
        for (i in defenders.indices) {
            val s = defenders[i]
            if (!isTarget(s)) {
                result += s
                continue
            }
            val incoming = share[k++]
            val remaining = (defPv[i] - s.damage).coerceAtLeast(0)
            val applied = minOf(incoming, cap, remaining)
            if (incoming > 0) {
                sink.emitLazy { DamageDealt(roomIndex, attacker, s.card.instanceId, applied, incoming - applied) }
            }
            result += s.copy(damage = s.damage + applied)
        }
        return result
    }

    /** Seuls les films et séries vivants sont ciblés ; les personnes sont sautées. */
    private fun isTarget(s: SeatedCard) = !s.flopped && s.card.def is FilmDef
}
