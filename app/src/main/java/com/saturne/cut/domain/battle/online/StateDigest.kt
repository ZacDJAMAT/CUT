package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard

/**
 * Empreinte d'un état canonique, échangée avec chaque coup pour détecter une désynchronisation : FNV-1a 64 bits écrit à la
 * main, champ par champ. Jamais `hashCode()` : celui des enums (et de tout objet sans `hashCode` propre) change d'un
 * processus à l'autre, donc d'un appareil à l'autre. Les enums entrent par leur `ordinal`, les textes en UTF-8.
 * Les définitions des cartes (coût, stats, capacité) y entrent aussi : deux catalogues différents se voient dès le tour 1.
 */
object StateDigest {
    private const val FNV_OFFSET = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
    private const val FNV_PRIME = 0x100000001b3L
    /** Marque d'une valeur absente (null), distincte de tout entier rencontré dans un état. */
    private const val ABSENT = Long.MIN_VALUE
    private const val HEX_LENGTH = 16

    /** Empreinte de [state] en 16 caractères hexadécimaux minuscules. */
    fun of(state: BattleState): String = java.lang.Long.toHexString(Fnv().apply { state(state) }.hash).padStart(HEX_LENGTH, '0')

    /** Accumulateur FNV-1a 64 bits, octet par octet. */
    private class Fnv {
        var hash = FNV_OFFSET
            private set

        fun byte(b: Int) {
            hash = (hash xor (b.toLong() and 0xff)) * FNV_PRIME
        }

        fun long(v: Long) {
            for (shift in 0 until Long.SIZE_BITS step Byte.SIZE_BITS) byte((v ushr shift).toInt())
        }

        fun int(v: Int) = long(v.toLong())
        fun bool(v: Boolean) = byte(if (v) 1 else 0)
        fun nullable(v: Int?) = long(v?.toLong() ?: ABSENT)

        fun text(s: String) {
            val bytes = s.toByteArray(Charsets.UTF_8)
            int(bytes.size)
            bytes.forEach { byte(it.toInt()) }
        }

        /** Longueur d'abord : deux listes concaténées autrement ne donnent pas la même suite d'octets. */
        inline fun <T> list(items: List<T>, each: (T) -> Unit) {
            int(items.size)
            items.forEach(each)
        }

        fun state(s: BattleState) {
            int(s.turn)
            int(s.phase.ordinal)
            player(s.playerA)
            player(s.playerB)
            list(s.rooms) { room(it) }
            outcome(s.outcome)
            int(s.nextTokenId)
            long(s.reshuffleSeed)
        }

        fun player(p: PlayerState) {
            list(p.deck) { card(it) }
            list(p.hand) { card(it) }
            int(p.energy)
            int(p.bonusEnergy)
            int(p.globalAtkBonus)
            nullable(p.seenOpponentCard)
            int(p.globalPvBonus)
            list(p.rushes) { card(it) }
        }

        fun room(r: RoomState) {
            int(r.index)
            int(r.effect.ordinal)
            bool(r.revealed)
            list(r.seatsA) { seat(it) }
            list(r.seatsB) { seat(it) }
        }

        fun seat(s: SeatedCard) {
            card(s.card)
            int(s.damage)
            bool(s.flopped)
            int(s.placedTurn)
            int(s.atkMod)
            int(s.pvMod)
            bool(s.moved)
            int(s.floppedTurn)
        }

        fun card(c: CardInstance) {
            int(c.instanceId)
            def(c.def)
        }

        fun def(d: CardDef) {
            text(d.id)
            int(d.rarity.ordinal)
            int(d.cost)
            int(d.kind.ordinal)
            when (d) {
                is FilmDef -> {
                    byte(0)
                    int(d.atk)
                    int(d.pv)
                    nullable(d.sagaId)
                    nullable(d.ability?.ordinal)
                    nullable(d.releaseYear)
                }
                is PersonDef -> {
                    byte(1)
                    int(d.bonus)
                    // Un ensemble : trié pour ne pas dépendre de son ordre d'itération
                    list(d.castingLinks.sorted()) { text(it) }
                }
            }
        }

        fun outcome(o: GameOutcome?) {
            when (o) {
                null -> byte(0)
                is GameOutcome.Win -> {
                    byte(1)
                    int(o.winner.ordinal)
                }
                is GameOutcome.Draw -> byte(2)
            }
            o?.captures?.let { c ->
                list(c.byRoom) { nullable(it?.ordinal) }
                int(c.totalPvA)
                int(c.totalPvB)
            }
        }
    }
}
