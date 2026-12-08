package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Auras des personnes, bonus de saga, bonus de salle et capacités mythiques permanentes (mythiques.md).
 * CineClap/02-regles/regles-combat.md section 5, salles.md et mythiques.md.
 * Ordre de calcul d'une carte : base, salle, saga, personnes, capacités, ATK globale, modificateurs persistants,
 * Cliffhanger, puis bornes à 0.
 */
object AuraCalculator {
    private val PRIME_TIME_TURNS = MythicValues.PRIME_TIME_FIRST_TURN..MythicValues.PRIME_TIME_LAST_TURN

    /**
     * Calcule, siège par siège, l'ATK effective et les PV maximum effectifs (sans retrancher les dégâts).
     * Les personnes, les flops et les sièges vides valent 0 (sauf l'ATK de The Room flop, « Flop culte »). Tampons fournis
     * par l'appelant (sans allocation).
     * [outDirectorPv], s'il est fourni, reçoit la part de PV venant des réalisateurs.
     * [opponents] : sièges adverses de la même salle (utiles à « +1 PV par carte adverse présente »).
     * [roomIndex] et [camp] : salle courante et vue du camp sur tout le plateau (capacités « toutes salles »).
     * [cliffhanger] : faux pour obtenir l'ATK « normale » d'une carte Cliffhanger (sans la multiplication), pour l'animation.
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
        // Capacités qui profitent à tout le camp dans la salle : cumulées avant de parcourir les sièges.
        var actorExtra = 0
        var directorExtra = 0
        var campAtk = 0
        var campPv = 0
        for (s in seats) {
            val ability = (s.card.def as? FilmDef)?.ability ?: continue
            if (s.flopped) {
                if (ability == MythicAbility.FLOP_CULTE) campPv += MythicValues.FLOP_CULTE_ALLY_PV
                continue
            }
            when (ability) {
                MythicAbility.DEUX_ACTEURS_UN_ROLE -> actorExtra += MythicValues.DEUX_ACTEURS_EXTRA
                MythicAbility.ILS_GRANDISSENT -> {
                    actorExtra += MythicValues.ILS_GRANDISSENT_ACTOR_PER_TURN * growthSteps(s, turn)
                    campPv += MythicValues.ILS_GRANDISSENT_PV_PER_TURN * growthSteps(s, turn)
                }
                MythicAbility.VISION_DAUTEUR -> directorExtra += MythicValues.VISION_EXTRA
                MythicAbility.SACRE -> directorExtra += MythicValues.SACRE_EXTRA
                MythicAbility.CHAQUE_SECONDE_COMPTE -> campAtk += MythicValues.CHAQUE_SECONDE_ATK
                else -> Unit
            }
        }
        // Capacités adverses de la salle qui affaiblissent ce camp.
        var enemyAtkLoss = 0
        var enemyPvLoss = 0
        for (s in opponents) {
            if (isActive(s, MythicAbility.PORTE_FERMEE)) enemyAtkLoss += MythicValues.PORTE_FERMEE_ATK_LOSS
            if (isActive(s, MythicAbility.TEMPS_FIGE) && s.placedTurn == turn) enemyPvLoss += MythicValues.TEMPS_FIGE_PV_LOSS
        }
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
            if (eff == RoomEffect.INTIMATE) atk += values.intimateAtkBonus
            if (eff == RoomEffect.TICKET_BOOTH) pv += values.ticketPvBonus
            if (eff == RoomEffect.ART_HOUSE && def.rarity <= CardRarity.RARE) pv += values.artHousePvBonus
            val year = def.releaseYear
            if (year != null) {
                if (eff == RoomEffect.EIGHTIES && year in values.eightiesFirstYear..values.eightiesLastYear) {
                    atk += values.eightiesAtkBonus
                    pv += values.eightiesPvBonus
                }
                if (eff == RoomEffect.CLASSIC && def.kind == CardKind.MOVIE && year < values.classicBeforeYear) pv += values.classicPvBonus
                if (eff == RoomEffect.NEW_RELEASES && year >= values.newReleasesFirstYear) atk += values.newReleasesAtkBonus
            }
            if (eff == RoomEffect.MARATHON && sagaPartners(seats, i, def, Int.MAX_VALUE) >= values.marathonMinCards - 1 && def.sagaId != null) {
                atk += values.marathonAtkBonus
            }
            if (eff == RoomEffect.HOMAGE && hasCastingLink(seats, def)) pv += values.homagePvBonus
            val partners = sagaPartners(seats, i, def, config.sagaValues.maxPartners)
            if (partners > 0) {
                atk += sagaAtk(def, partners, config, eff)
                pv += sagaPv(def, partners, config, eff)
            }
            if (personsActive && ability != MythicAbility.SANS_TRUCAGE) {
                for (j in seats.indices) {
                    val person = seats[j].card.def as? PersonDef ?: continue
                    if (seats[j].flopped) continue
                    var m = multiplier(person, def, eff, turn, config)
                    if (directorsBoosted && person.kind == CardKind.DIRECTOR) {
                        m = minOf(config.maxPersonMultiplier, m + MythicValues.SACRE_MULTIPLIER)
                    }
                    val bonus = (personBonus(person, eff, config) + if (person.kind == CardKind.ACTOR) actorExtra else directorExtra) * m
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
            // Bonus de pouvoir identiques en ATK et en PV
            var both = 0
            when (ability) {
                MythicAbility.PRIME_TIME -> if (turn in PRIME_TIME_TURNS) both = MythicValues.PRIME_TIME_BONUS
                MythicAbility.SANS_TRUCAGE -> pv += MythicValues.SANS_TRUCAGE_PV
                MythicAbility.SEPT_NAINS -> both = MythicValues.SEPT_NAINS_PER_ALLY *
                    minOf(MythicValues.SEPT_NAINS_MAX_ALLIES, alliesAlive(seats, i, null))
                MythicAbility.PETIT_BUDGET -> both = MythicValues.PETIT_BUDGET_PER_ALLY * alliesAlive(seats, i, CardRarity.RARE)
                MythicAbility.PUBLIC_EN_DIRECT -> pv += MythicValues.PUBLIC_EN_DIRECT_PV_PER_CARD *
                    minOf(MythicValues.PUBLIC_EN_DIRECT_MAX_CARDS, opponentsAlive)
                MythicAbility.IMAGE_PAR_IMAGE -> pv += MythicValues.IMAGE_PAR_IMAGE_PV_PER_TURN * elapsed(seat, turn)
                MythicAbility.RATTRAPAGE -> if (seat.placedTurn > 0) both = MythicValues.RATTRAPAGE_PER_TURN * (seat.placedTurn - 1)
                MythicAbility.TROIS_DIMENSIONS -> both = MythicValues.TROIS_DIMENSIONS_PER_ROOM * camp.occupiedOtherRooms(roomIndex)
                MythicAbility.SAISON_EVENEMENT -> {
                    val self = if (seat.flopped) 0 else 1
                    val films = (camp.filmsAlive - self).coerceAtLeast(0)
                    val series = (camp.seriesAlive - if (def.kind == CardKind.SERIES) self else 0).coerceAtLeast(0)
                    // Une série compte dans les films, puis une fois de plus par le facteur
                    pv += MythicValues.SAISON_PV_PER_ALLY * (films + series * (MythicValues.SAISON_SERIES_FACTOR - 1))
                }
                MythicAbility.SCENE_POST_GENERIQUE -> {
                    val self = if (seat.flopped) 0 else 1
                    val films = (camp.filmsAlive - self).coerceAtLeast(0)
                    val saga = (camp.sagaFilmsAlive - if (def.sagaId != null) self else 0).coerceAtLeast(0)
                    both = MythicValues.SCENE_POST_GENERIQUE_PER_FILM * (films + saga * (MythicValues.SCENE_POST_GENERIQUE_SAGA_FACTOR - 1))
                }
                MythicAbility.CASSETTE_RETROUVEE ->
                    if (turn > MythicValues.CASSETTE_HIDDEN_UNTIL_TURN) both = MythicValues.CASSETTE_BONUS
                MythicAbility.PERFORMANCE_CAPTUREE -> both = MythicValues.PERFORMANCE_PER_CAPTURE *
                    minOf(MythicValues.PERFORMANCE_MAX_CAPTURES, actors(seats) + opponentsAlive)
                // Deux époques : un partenaire allié ici, ou une présence dans une autre salle
                MythicAbility.DEUX_ACTEURS_UN_ROLE ->
                    if (hasPartner(seats, i) || camp.occupiedOtherRooms(roomIndex) > 0) both = MythicValues.DEUX_ACTEURS_DUO
                MythicAbility.SANS_PELLICULE -> if (effect != RoomEffect.NEUTRAL) both = MythicValues.SANS_PELLICULE_BONUS
                MythicAbility.INFILTRATION -> both = MythicValues.INFILTRATION_PER_NAVET * navets(opponents)
                MythicAbility.CLIFFHANGER -> if (seat.placedTurn > 0 && turn > seat.placedTurn) pv += MythicValues.CLIFFHANGER_PV
                MythicAbility.FLOP_CULTE -> if (seat.flopped) atk += MythicValues.FLOP_CULTE_ATK
                MythicAbility.CAP_DU_MILLIARD -> if (otherFilmAlive(seats, i)) {
                    atk += MythicValues.CAP_DU_MILLIARD_ATK
                    pv += MythicValues.CAP_DU_MILLIARD_PV
                }
                else -> Unit
            }
            // Un bonus donné « aux autres films » ne revient pas à sa source
            val ownAtk = if (ability == MythicAbility.CHAQUE_SECONDE_COMPTE && !seat.flopped) MythicValues.CHAQUE_SECONDE_ATK else 0
            val ownPv = if (ability == MythicAbility.ILS_GRANDISSENT && !seat.flopped) {
                MythicValues.ILS_GRANDISSENT_PV_PER_TURN * growthSteps(seat, turn)
            } else 0
            atk += both + campAtk - ownAtk + camp.globalAtkBonus + seat.atkMod - enemyAtkLoss
            pv += both + campPv - ownPv + camp.globalPvBonus + seat.pvMod - enemyPvLoss
            if (cliffhanger && ability == MythicAbility.CLIFFHANGER && seat.placedTurn > 0 && turn == seat.placedTurn + 1) {
                atk *= MythicValues.CLIFFHANGER_MULTIPLIER
            }
            outAtk[i] = atk.coerceAtLeast(0)
            outPv[i] = if (seat.flopped) 0 else pv.coerceAtLeast(0)
        }
    }

    /** Vrai s'il y a ici un autre film ou série vivant dans le camp. */
    internal fun otherFilmAlive(seats: List<SeatedCard>, index: Int): Boolean =
        seats.indices.any { it != index && !seats[it].flopped && seats[it].card.def is FilmDef }

    private fun actors(seats: List<SeatedCard>): Int = seats.count { !it.flopped && it.card.def is PersonDef && it.card.def.kind == CardKind.ACTOR }

    /** Vrai s'il y a ici un autre film vivant ou un acteur dans le camp. */
    internal fun hasPartner(seats: List<SeatedCard>, index: Int): Boolean = seats.indices.any { j ->
        val def = seats[j].card.def
        j != index && !seats[j].flopped && (def is FilmDef || def.kind == CardKind.ACTOR)
    }

    private fun navets(seats: List<SeatedCard>): Int = seats.count { it.card.def === TokenDefs.NAVET }

    /** Vrai si la carte est vivante et porte la capacité [ability]. Une carte flop ne donne plus sa capacité. */
    internal fun isActive(seat: SeatedCard, ability: MythicAbility): Boolean =
        !seat.flopped && (seat.card.def as? FilmDef)?.ability == ability

    /** Tours écoulés depuis la pose (0 le tour de la pose, ou si le tour de pose est inconnu). */
    private fun elapsed(seat: SeatedCard, turn: Int): Int =
        if (seat.placedTurn > 0) (turn - seat.placedTurn).coerceAtLeast(0) else 0

    /** Paliers de croissance d'Ils grandissent : un à l'arrivée, un de plus par tour écoulé (0 si le tour de pose est inconnu). */
    private fun growthSteps(seat: SeatedCard, turn: Int): Int = if (seat.placedTurn > 0) elapsed(seat, turn) + 1 else 0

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

    /** ATK et PV que donnent [partners] partenaires de saga à [film] (additif, selon son coût), dans une salle d'effet [effect]. */
    fun sagaAtk(film: FilmDef, partners: Int, config: BattleConfig, effect: RoomEffect = RoomEffect.NEUTRAL): Int =
        partners * config.sagaValues.atkFor(film.cost) * sagaFactor(effect, config)

    fun sagaPv(film: FilmDef, partners: Int, config: BattleConfig, effect: RoomEffect = RoomEffect.NEUTRAL): Int =
        partners * config.sagaValues.pvFor(film.cost) * sagaFactor(effect, config)

    private fun sagaFactor(effect: RoomEffect, config: BattleConfig): Int =
        if (effect == RoomEffect.RETROSPECTIVE) config.roomValues.retrospectiveSagaFactor else 1

    /** Bonus de [person] avant multiplicateur, supplément de salle compris (Masterclass, Tapis Rouge). */
    fun personBonus(person: PersonDef, effect: RoomEffect, config: BattleConfig): Int = person.bonus + when {
        effect == RoomEffect.MASTERCLASS && person.kind == CardKind.DIRECTOR -> config.roomValues.masterclassPvBonus
        effect == RoomEffect.RED_CARPET && person.kind == CardKind.ACTOR -> config.roomValues.redCarpetAtkBonus
        else -> 0
    }

    /** Vrai au dernier tour, ou dès que le Festival avance le « dernier jour ». */
    fun isLastDay(effect: RoomEffect, turn: Int, config: BattleConfig): Boolean =
        config.isLastTurn(turn) || (effect == RoomEffect.FESTIVAL && turn >= config.roomValues.festivalFirstTurn)

    private fun hasCastingLink(seats: List<SeatedCard>, film: FilmDef): Boolean {
        for (s in seats) {
            val person = s.card.def as? PersonDef ?: continue
            if (!s.flopped && film.id in person.castingLinks) return true
        }
        return false
    }

    /**
     * min(plafond, 1 + lien de casting + dernier tour + Casting Ouvert), doublé pour les acteurs des Deux Tours
     * (« Performance capturée », plafond inclus).
     */
    fun multiplier(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): Int {
        var m = 1
        if (film.id in person.castingLinks) m++
        if (isLastDay(effect, turn, config)) m++
        if (effect == RoomEffect.OPEN_CASTING) m += config.roomValues.openCastingMultiplierBonus
        if (film.ability == MythicAbility.PERFORMANCE_CAPTUREE && person.kind == CardKind.ACTOR) m *= MythicValues.PERFORMANCE_ACTOR_FACTOR
        return minOf(config.maxPersonMultiplier, m)
    }
}
