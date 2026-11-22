package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Auras des personnes, bonus de saga, bonus de salle et capacités mythiques permanentes (mythiques.md).
 * CineClap/02-regles/regles-combat.md section 5, salles.md et mythiques.md.
 * Ordre de calcul d'une carte : base, salle, saga, personnes, capacités, ATK globale, modificateurs persistants,
 * Cap du milliard, Cliffhanger, puis bornes à 0.
 */
object AuraCalculator {
    private val PRIME_TIME_TURNS = 5..6
    private const val PRIME_TIME_ATK = 14
    private const val SALTON_SEA_PV = 30
    private const val SEPT_NAINS_ATK_PER_ALLY = 6
    private const val SEPT_NAINS_MAX_ALLIES = 3
    private const val PETIT_BUDGET_ATK = 8
    private const val PUBLIC_EN_DIRECT_PV_PER_CARD = 7
    private const val PUBLIC_EN_DIRECT_MAX_CARDS = 3
    private const val CAP_DU_MILLIARD_ATK = 20
    private const val CAP_DU_MILLIARD_PV = 20
    private const val CAP_DU_MILLIARD_PV_BONUS = 32
    private const val PRIME_TIME_PV = 16
    private const val SEPT_NAINS_PV_PER_ALLY = 8
    private const val PETIT_BUDGET_PV = 10
    private const val SCENE_POST_GENERIQUE_PV_PER_SAGA = 10
    private const val IMAGE_PAR_IMAGE_PV_PER_TURN = 9
    private const val ILS_GRANDISSENT_PER_TURN = 8
    private const val RATTRAPAGE_PER_TURN = 4
    private const val TROIS_DIMENSIONS_PER_ROOM = 8
    private const val SAISON_EVENEMENT_PV_PER_SERIES = 8
    private const val SCENE_POST_GENERIQUE_ATK_PER_SAGA = 10
    private const val CLIFFHANGER_MULTIPLIER = 5

    /**
     * Calcule, siège par siège, l'ATK effective et les PV maximum effectifs (sans retrancher les dégâts).
     * Les personnes, les flops et les sièges vides valent 0 (sauf l'ATK de The Room flop, « Flop culte »). Tampons fournis
     * par l'appelant (sans allocation).
     * [outDirectorPv], s'il est fourni, reçoit la part de PV venant des réalisateurs.
     * [opponents] : sièges adverses de la même salle (utiles à « +1 PV par carte adverse présente »).
     * [roomIndex] et [camp] : salle courante et vue du camp sur tout le plateau (capacités « toutes salles »).
     * [cliffhanger] : faux pour obtenir l'ATK « normale » d'une carte Cliffhanger (sans le 0 d'arrivée ni le triple), pour l'animation.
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
        roomIndex: Int = -1,
        camp: CampContext = CampContext.NONE,
        cliffhanger: Boolean = true,
    ) {
        val values = config.roomValues
        val actorsGivePv = seats.any { isActive(it, MythicAbility.DEUX_ACTEURS_UN_ROLE) }
        val directorsGiveAtk = seats.any { isActive(it, MythicAbility.VISION_DAUTEUR) }
        val directorsBoosted = seats.any { isActive(it, MythicAbility.SACRE) }
        var growth = 0
        for (s in seats) if (isActive(s, MythicAbility.ILS_GRANDISSENT)) growth += ILS_GRANDISSENT_PER_TURN * elapsed(s, turn)
        val opponentsAlive = opponents.count { !it.flopped }
        for (i in seats.indices) {
            val seat = seats[i]
            val def = seat.card.def
            outAtk[i] = 0
            outPv[i] = 0
            if (outDirectorPv != null) outDirectorPv[i] = 0
            if (def !is FilmDef) continue
            val ability = def.ability
            if (seat.flopped && ability != MythicAbility.FLOP_CULTE) continue
            // Sans pellicule : la carte ignore les effets de la salle.
            val eff = if (ability == MythicAbility.SANS_PELLICULE) RoomEffect.NEUTRAL else effect
            val personsActive = eff != RoomEffect.SILENT_FILM
            var atk = def.atk
            var pv = def.pv
            if (eff == RoomEffect.IMAX) atk += values.imaxAtkBonus
            if (eff == RoomEffect.ART_HOUSE && def.rarity <= CardRarity.RARE) pv += values.artHousePvBonus
            val partners = sagaPartners(seats, i, def, config.sagaValues.maxPartners)
            if (partners > 0) {
                atk += sagaAtk(def, partners, config)
                pv += sagaPv(def, partners, config)
            }
            if (personsActive && ability != MythicAbility.SANS_TRUCAGE) {
                for (j in seats.indices) {
                    val person = seats[j].card.def as? PersonDef ?: continue
                    var m = multiplier(person, def, eff, turn, config)
                    if (directorsBoosted && person.kind == CardKind.DIRECTOR) {
                        m = minOf(config.maxPersonMultiplier, m + 1)
                    }
                    val bonus = (person.bonus + if (person.kind == CardKind.ACTOR) growth else 0) * m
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
                MythicAbility.PRIME_TIME -> if (turn in PRIME_TIME_TURNS) { atk += PRIME_TIME_ATK; pv += PRIME_TIME_PV }
                MythicAbility.ILS_GRANDISSENT -> pv += ILS_GRANDISSENT_PER_TURN * elapsed(seat, turn)
                MythicAbility.SANS_TRUCAGE -> pv += SALTON_SEA_PV
                MythicAbility.SEPT_NAINS -> {
                    val dwarfs = minOf(SEPT_NAINS_MAX_ALLIES, alliesAlive(seats, i, null))
                    atk += SEPT_NAINS_ATK_PER_ALLY * dwarfs
                    pv += SEPT_NAINS_PV_PER_ALLY * dwarfs
                }
                MythicAbility.PETIT_BUDGET -> {
                    val modest = alliesAlive(seats, i, CardRarity.RARE)
                    atk += PETIT_BUDGET_ATK * modest
                    pv += PETIT_BUDGET_PV * modest
                }
                MythicAbility.PUBLIC_EN_DIRECT -> pv += PUBLIC_EN_DIRECT_PV_PER_CARD * minOf(PUBLIC_EN_DIRECT_MAX_CARDS, opponentsAlive)
                MythicAbility.IMAGE_PAR_IMAGE -> pv += IMAGE_PAR_IMAGE_PV_PER_TURN * elapsed(seat, turn)
                MythicAbility.RATTRAPAGE -> {
                    val before = if (seat.placedTurn > 0) seat.placedTurn - 1 else 0
                    atk += RATTRAPAGE_PER_TURN * before
                    pv += RATTRAPAGE_PER_TURN * before
                }
                MythicAbility.TROIS_DIMENSIONS -> {
                    val rooms = camp.occupiedOtherRooms(roomIndex)
                    atk += TROIS_DIMENSIONS_PER_ROOM * rooms
                    pv += TROIS_DIMENSIONS_PER_ROOM * rooms
                }
                MythicAbility.SAISON_EVENEMENT -> {
                    val others = camp.seriesAlive - if (def.kind == CardKind.SERIES && !seat.flopped) 1 else 0
                    pv += SAISON_EVENEMENT_PV_PER_SERIES * others.coerceAtLeast(0)
                }
                MythicAbility.SCENE_POST_GENERIQUE -> {
                    val others = camp.sagaFilmsAlive - if (def.sagaId != null && !seat.flopped) 1 else 0
                    atk += SCENE_POST_GENERIQUE_ATK_PER_SAGA * others.coerceAtLeast(0)
                    pv += SCENE_POST_GENERIQUE_PV_PER_SAGA * others.coerceAtLeast(0)
                }
                else -> Unit
            }
            atk += flatAtk(ability) + camp.globalAtkBonus + seat.atkMod
            pv += flatPv(ability) + seat.pvMod
            if (cliffhanger && ability == MythicAbility.CLIFFHANGER) {
                if (seat.placedTurn > 0 && turn == seat.placedTurn) atk = 0
                else if (seat.placedTurn > 0 && turn == seat.placedTurn + 1) atk *= CLIFFHANGER_MULTIPLIER
            }
            outAtk[i] = atk.coerceAtLeast(0)
            outPv[i] = if (seat.flopped) 0 else pv.coerceAtLeast(0)
        }
        if (seats.any { isActive(it, MythicAbility.CAP_DU_MILLIARD) } && campPvAlive(seats, outPv) > CAP_DU_MILLIARD_PV) {
            for (i in seats.indices) if (isActive(seats[i], MythicAbility.CAP_DU_MILLIARD)) { outAtk[i] += CAP_DU_MILLIARD_ATK; outPv[i] += CAP_DU_MILLIARD_PV_BONUS }
        }
    }

    /**
     * Bonus fixes de stats que certaines capacités donnent en plus de leur effet : les capacités qui dépendent d'une situation rare
     * (personnes présentes, adversaire précis, information) restaient sans poids dans les simulations d'équilibrage.
     */
    private fun flatAtk(a: MythicAbility?): Int = when (a) {
        MythicAbility.SACRE -> 6
        MythicAbility.DEUX_ACTEURS_UN_ROLE, MythicAbility.PREMIERS_MOTS, MythicAbility.RACCORD_INVISIBLE, MythicAbility.RECETTE_DU_JOUR -> 8
        MythicAbility.FLOP_CULTE, MythicAbility.SANS_PELLICULE, MythicAbility.CASSETTE_RETROUVEE, MythicAbility.CHAQUE_SECONDE_COMPTE -> 10
        else -> 0
    }

    private fun flatPv(a: MythicAbility?): Int = when (a) {
        MythicAbility.SACRE, MythicAbility.PERFORMANCE_CAPTUREE, MythicAbility.CASSETTE_RETROUVEE, MythicAbility.INFILTRATION,
        MythicAbility.FIN_DU_STOP_MOTION -> 12
        MythicAbility.SCENE_POST_GENERIQUE -> 18
        MythicAbility.DEUX_ACTEURS_UN_ROLE, MythicAbility.FLOP_CULTE, MythicAbility.SANS_PELLICULE, MythicAbility.CHAQUE_SECONDE_COMPTE,
        MythicAbility.DETRONER_LES_RESEAUX, MythicAbility.IMAGE_PAR_IMAGE -> 10
        MythicAbility.PORTE_FERMEE, MythicAbility.PREMIERS_MOTS, MythicAbility.RECETTE_DU_JOUR, MythicAbility.TOUT_D_UN_COUP -> 14
        MythicAbility.TEMPS_FIGE, MythicAbility.RACCORD_INVISIBLE, MythicAbility.VISION_DAUTEUR, MythicAbility.ILS_GRANDISSENT,
        MythicAbility.PETIT_BUDGET -> 16
        MythicAbility.SAISON_EVENEMENT -> 24
        MythicAbility.VAGUE_3D -> 20
        MythicAbility.TRUCAGE -> 24
        MythicAbility.CLIFFHANGER -> 20
        else -> 0
    }

    /** Vrai si la carte est vivante et porte la capacité [ability]. Une carte flop ne donne plus sa capacité. */
    internal fun isActive(seat: SeatedCard, ability: MythicAbility): Boolean =
        !seat.flopped && (seat.card.def as? FilmDef)?.ability == ability

    /** Tours écoulés depuis la pose (0 le tour de la pose, ou si le tour de pose est inconnu). */
    private fun elapsed(seat: SeatedCard, turn: Int): Int =
        if (seat.placedTurn > 0) (turn - seat.placedTurn).coerceAtLeast(0) else 0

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
