package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Auras des personnes et bonus de salle. CineClap/02-regles/regles-combat.md section 5 et salles.md. */
object AuraCalculator {
    /**
     * Calcule, siège par siège, l'ATK effective et les PV maximum effectifs (sans retrancher les dégâts).
     * Les personnes, les flops et les sièges vides valent 0. Tampons fournis par l'appelant (sans allocation).
     * [outDirectorPv], s'il est fourni, reçoit la part de PV venant des réalisateurs.
     */
    fun compute(
        seats: List<SeatedCard>,
        effect: RoomEffect,
        turn: Int,
        config: BattleConfig,
        outAtk: IntArray,
        outPv: IntArray,
        outDirectorPv: IntArray? = null,
    ) {
        val values = config.roomValues
        val personsActive = effect != RoomEffect.SILENT_FILM
        for (i in seats.indices) {
            val seat = seats[i]
            val def = seat.card.def
            outAtk[i] = 0
            outPv[i] = 0
            if (outDirectorPv != null) outDirectorPv[i] = 0
            if (def !is FilmDef || seat.flopped) continue
            var atk = def.atk
            var pv = def.pv
            if (effect == RoomEffect.IMAX) atk += values.imaxAtkBonus
            if (effect == RoomEffect.ART_HOUSE && def.rarity <= CardRarity.RARE) pv += values.artHousePvBonus
            if (personsActive) {
                for (j in seats.indices) {
                    val person = seats[j].card.def as? PersonDef ?: continue
                    val bonus = person.bonus * multiplier(person, def, effect, turn, config)
                    if (person.kind == CardKind.ACTOR) {
                        atk += bonus
                    } else {
                        pv += bonus
                        if (outDirectorPv != null) outDirectorPv[i] += bonus
                    }
                }
            }
            outAtk[i] = atk
            outPv[i] = pv
        }
    }

    /** min(plafond, 1 + lien de casting + dernier tour + Casting Ouvert). */
    fun multiplier(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): Int {
        var m = 1
        if (film.id in person.castingLinks) m++
        if (config.isLastTurn(turn)) m++
        if (effect == RoomEffect.OPEN_CASTING) m += config.roomValues.openCastingMultiplierBonus
        return minOf(config.maxPersonMultiplier, m)
    }
}
