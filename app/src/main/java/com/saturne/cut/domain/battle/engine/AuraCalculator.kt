package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Auras des personnes, bonus de saga et bonus de salle. CineClap/02-regles/regles-combat.md section 5 et salles.md. */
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
            val partners = sagaPartners(seats, i, def, config.sagaValues.maxPartners)
            if (partners > 0) {
                atk += sagaAtk(def, partners, config)
                pv += sagaPv(def, partners, config)
            }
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

    /**
     * Autres films vivants de la même saga que [film] dans [seats] (même salle, même camp), au plus [max].
     * Un film flop ne compte plus : son bonus disparaît.
     */
    fun sagaPartners(seats: List<SeatedCard>, index: Int, film: FilmDef, max: Int): Int {
        val saga = film.sagaId ?: return 0
        var n = 0
        for (j in seats.indices) {
            if (j == index || seats[j].flopped) continue
            if ((seats[j].card.def as? FilmDef)?.sagaId == saga) n++
        }
        return minOf(n, max)
    }

    /** ATK et PV que donnent [partners] partenaires de saga à [film] (additif, selon son coût). */
    fun sagaAtk(film: FilmDef, partners: Int, config: BattleConfig): Int = partners * config.sagaValues.atkFor(film.cost)

    fun sagaPv(film: FilmDef, partners: Int, config: BattleConfig): Int = partners * config.sagaValues.pvFor(film.cost)

    /** min(plafond, 1 + lien de casting + dernier tour + Casting Ouvert). */
    fun multiplier(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): Int {
        var m = 1
        if (film.id in person.castingLinks) m++
        if (config.isLastTurn(turn)) m++
        if (effect == RoomEffect.OPEN_CASTING) m += config.roomValues.openCastingMultiplierBonus
        return minOf(config.maxPersonMultiplier, m)
    }
}
