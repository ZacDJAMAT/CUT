package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Auras des personnes, bonus de saga, bonus de salle et capacités mythiques de palier 1 (mythiques.md).
 * CineClap/02-regles/regles-combat.md section 5, salles.md et mythiques.md.
 */
object AuraCalculator {
    private val PRIME_TIME_TURNS = 5..6
    private const val PRIME_TIME_ATK = 6
    private const val SALTON_SEA_PV = 6
    private const val SEPT_NAINS_ATK_PER_ALLY = 2
    private const val SEPT_NAINS_MAX_ALLIES = 3
    private const val PETIT_BUDGET_ATK = 3
    private const val PUBLIC_EN_DIRECT_PV_PER_CARD = 2
    private const val PUBLIC_EN_DIRECT_MAX_CARDS = 3
    private const val CAP_DU_MILLIARD_ATK = 6
    private const val CAP_DU_MILLIARD_PV = 20

    /**
     * Calcule, siège par siège, l'ATK effective et les PV maximum effectifs (sans retrancher les dégâts).
     * Les personnes, les flops et les sièges vides valent 0. Tampons fournis par l'appelant (sans allocation).
     * [outDirectorPv], s'il est fourni, reçoit la part de PV venant des réalisateurs.
     * [opponents] : sièges adverses de la même salle (utiles à « +1 PV par carte adverse présente »).
     */
    fun compute(
        seats: List<SeatedCard>,
        effect: RoomEffect,
        turn: Int,
        config: BattleConfig,
        outAtk: IntArray,
        outPv: IntArray,
        outDirectorPv: IntArray? = null,
        opponents: List<SeatedCard> = emptyList(),
    ) {
        val values = config.roomValues
        val personsActive = effect != RoomEffect.SILENT_FILM
        val actorsGivePv = seats.any { isActive(it, MythicAbility.DEUX_ACTEURS_UN_ROLE) }
        val directorsGiveAtk = seats.any { isActive(it, MythicAbility.VISION_DAUTEUR) }
        val directorsBoosted = seats.any { isActive(it, MythicAbility.SACRE) }
        val opponentsAlive = opponents.count { !it.flopped }
        for (i in seats.indices) {
            val seat = seats[i]
            val def = seat.card.def
            outAtk[i] = 0
            outPv[i] = 0
            if (outDirectorPv != null) outDirectorPv[i] = 0
            if (def !is FilmDef || seat.flopped) continue
            val ability = def.ability
            var atk = def.atk
            var pv = def.pv
            if (effect == RoomEffect.IMAX) atk += values.imaxAtkBonus
            if (effect == RoomEffect.ART_HOUSE && def.rarity <= CardRarity.RARE) pv += values.artHousePvBonus
            val partners = sagaPartners(seats, i, def, config.sagaValues.maxPartners)
            if (partners > 0) {
                atk += sagaAtk(def, partners, config)
                pv += sagaPv(def, partners, config)
            }
            if (personsActive && ability != MythicAbility.SANS_TRUCAGE) {
                for (j in seats.indices) {
                    val person = seats[j].card.def as? PersonDef ?: continue
                    var m = multiplier(person, def, effect, turn, config)
                    if (directorsBoosted && person.kind == CardKind.DIRECTOR) {
                        m = minOf(config.maxPersonMultiplier, m + 1)
                    }
                    val bonus = person.bonus * m
                    if (person.kind == CardKind.ACTOR) {
                        atk += bonus
                        if (actorsGivePv) pv += bonus
                    } else {
                        pv += bonus
                        if (outDirectorPv != null) outDirectorPv[i] += bonus
                        if (directorsGiveAtk) atk += bonus
                    }
                }
            }
            when (ability) {
                MythicAbility.PRIME_TIME -> if (turn in PRIME_TIME_TURNS) atk += PRIME_TIME_ATK
                MythicAbility.SANS_TRUCAGE -> pv += SALTON_SEA_PV
                MythicAbility.SEPT_NAINS -> atk += SEPT_NAINS_ATK_PER_ALLY * minOf(SEPT_NAINS_MAX_ALLIES, alliesAlive(seats, i, null))
                MythicAbility.PETIT_BUDGET -> atk += PETIT_BUDGET_ATK * alliesAlive(seats, i, CardRarity.RARE)
                MythicAbility.PUBLIC_EN_DIRECT -> pv += PUBLIC_EN_DIRECT_PV_PER_CARD * minOf(PUBLIC_EN_DIRECT_MAX_CARDS, opponentsAlive)
                else -> Unit
            }
            outAtk[i] = atk
            outPv[i] = pv
        }
        if (seats.any { isActive(it, MythicAbility.CAP_DU_MILLIARD) } && campPvAlive(seats, outPv) > CAP_DU_MILLIARD_PV) {
            for (i in seats.indices) if (isActive(seats[i], MythicAbility.CAP_DU_MILLIARD)) outAtk[i] += CAP_DU_MILLIARD_ATK
        }
    }

    /** Vrai si la carte est vivante et porte la capacité [ability]. Une carte flop ne donne plus sa capacité. */
    private fun isActive(seat: SeatedCard, ability: MythicAbility): Boolean =
        !seat.flopped && (seat.card.def as? FilmDef)?.ability == ability

    /** Autres cartes vivantes du camp dans [seats], au plus de rareté [maxRarity] si fournie. */
    private fun alliesAlive(seats: List<SeatedCard>, index: Int, maxRarity: CardRarity?): Int {
        var n = 0
        for (j in seats.indices) {
            if (j == index || seats[j].flopped) continue
            if (maxRarity != null && seats[j].card.def.rarity > maxRarity) continue
            n++
        }
        return n
    }

    /** PV actuels des films vivants du camp (PV effectifs moins dégâts), pour « tant que le total dépasse 20 ». */
    private fun campPvAlive(seats: List<SeatedCard>, outPv: IntArray): Int {
        var total = 0
        for (i in seats.indices) {
            if (seats[i].flopped || seats[i].card.def !is FilmDef) continue
            total += (outPv[i] - seats[i].damage).coerceAtLeast(0)
        }
        return total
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

    /**
     * min(plafond, 1 + lien de casting + dernier tour + Casting Ouvert), doublé pour les acteurs des Deux Tours
     * (« Performance capturée », plafond inclus).
     */
    fun multiplier(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): Int {
        var m = 1
        if (film.id in person.castingLinks) m++
        if (config.isLastTurn(turn)) m++
        if (effect == RoomEffect.OPEN_CASTING) m += config.roomValues.openCastingMultiplierBonus
        if (film.ability == MythicAbility.PERFORMANCE_CAPTUREE && person.kind == CardKind.ACTOR) m *= 2
        return minOf(config.maxPersonMultiplier, m)
    }
}
