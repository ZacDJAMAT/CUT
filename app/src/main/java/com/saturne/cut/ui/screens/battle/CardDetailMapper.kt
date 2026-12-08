package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.CastingLinkUi
import com.saturne.cut.ui.components.battle.card.LinkBadgeUi
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.card.SagaDetailUi

/*
 * Fiche détaillée d'une carte (toucher long) : décomposition des bonus, liens de casting, saga et capacité mythique.
 * Fonctions pures : chaque valeur vient du moteur ([AuraCalculator]), rien n'est recalculé ici.
 */

/** Explique un multiplicateur de personne : « ×2 (1 de base + 1 lien de casting) ». Le résultat vient du moteur. */
internal fun multiplierExplanation(link: Boolean, lastDay: Boolean, openCasting: Boolean, openBonus: Int, finalMultiplier: Int, max: Int): String {
    val parts = ArrayList<String>()
    parts += "1 de base"
    var raw = 1
    if (link) { parts += "1 lien de casting"; raw += 1 }
    if (lastDay) { parts += "1 dernier jour"; raw += 1 }
    if (openCasting) { parts += "$openBonus Casting Ouvert"; raw += openBonus }
    val capped = if (raw > finalMultiplier) ", plafonné à ×$max" else ""
    return "×$finalMultiplier (${parts.joinToString(" + ")}$capped)"
}

private fun roleLabel(kind: CardKind) = if (kind == CardKind.ACTOR) "acteur" else "réalisateur"
private fun statLabel(kind: CardKind) = if (kind == CardKind.ACTOR) "ATK" else "PV"

/** Titre d'une œuvre liée par un lien de casting (id du catalogue vers titre réel). */
private fun linkTitle(id: String): String = CardVisuals.find(id)?.title ?: id

/** Carte liée (lien de casting ou film de saga) : titre, affiche, type, emplacement et bonus en pastilles. */
private fun castingLink(id: String, location: String? = null, badges: List<LinkBadgeUi> = emptyList(), inDeck: Boolean = false) = CastingLinkUi(
    linkTitle(id), CardVisuals.find(id)?.imagePath, CardVisuals.find(id)?.kind?.label.orEmpty(), location, badges, inDeck,
)

/** Ligne de lien pour la carte [defId] : son emplacement (« DECK » si elle est en pioche, alors grisée) et ses [badges]. */
private fun linkRow(state: BattleState, plan: TurnPlan, defId: String, badges: List<LinkBadgeUi>): CastingLinkUi {
    val room = whereIs(state, plan, defId)
    return castingLink(defId, locationLabel(room), badges, inDeck = room == DECK)
}

/** Emplacement de la main, valeur de [locationLabel] ; les salles ont leur index. */
private const val HAND = -1

/** Valeur de [whereIs] pour une carte encore dans votre pioche. */
private const val DECK = -2
private const val DECK_LABEL = "DECK"

/** Index de salle où se trouve la carte [defId] (vos poses en attente comprises), [HAND] si en main, [DECK] si en pioche, null si absente ou flop. */
private fun whereIs(state: BattleState, plan: TurnPlan, defId: String): Int? {
    plan.placements.firstOrNull { p -> state.playerA.hand.any { it.instanceId == p.instanceId && it.def.id == defId } }?.let { return it.roomIndex }
    if (state.playerA.hand.any { it.def.id == defId }) return HAND
    state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.def.id == defId && !it.flopped } } }?.let { return it.index }
    return if (state.playerA.deck.any { it.def.id == defId }) DECK else null
}

/** « MAIN », « SALLE n » ou « DECK » ; null si la carte n'est pas dans la partie. */
private fun locationLabel(room: Int?): String? = when (room) {
    null -> null
    HAND -> "MAIN"
    DECK -> DECK_LABEL
    else -> "SALLE ${room + 1}"
}

/** Emplacement de la carte de la fiche ([instanceId]) : main, salle (pose en attente comprise), null si elle n'est pas en jeu. */
private fun selfLocation(state: BattleState, plan: TurnPlan, instanceId: Int): String? {
    plan.placements.firstOrNull { it.instanceId == instanceId }?.let { return locationLabel(it.roomIndex) }
    if (state.playerA.hand.any { it.instanceId == instanceId }) return locationLabel(HAND)
    val room = state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.instanceId == instanceId } } }
    return locationLabel(room?.index)
}

/** Effet de la salle [room] (neutre si la carte n'est pas dans une salle). */
private fun effectAt(state: BattleState, room: Int?): RoomEffect = state.rooms.firstOrNull { it.index == room }?.activeEffect ?: RoomEffect.NEUTRAL

/** Cartes qui comptent dans la partie : votre main et les salles des deux camps, flops exclus. */
private fun inGame(state: BattleState): List<CardDef> =
    state.playerA.hand.map { it.def } + state.rooms.flatMap { r -> Side.entries.flatMap { s -> r.seats(s).filter { !it.flopped }.map { it.card.def } } }

/** Bonus qu'un lien de casting donne à [film] : ATK ou PV de la personne, multiplié comme au moteur. Vide en Film Muet. */
private fun linkBadges(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): List<LinkBadgeUi> {
    if (effect == RoomEffect.SILENT_FILM) return emptyList()
    val gain = AuraCalculator.personBonus(person, effect, config) * AuraCalculator.multiplier(person, film, effect, turn, config)
    return listOf(LinkBadgeUi(if (person.kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV, gain))
}

/** Cartes de la partie et de votre pioche : celles en jeu d'abord, la pioche ensuite (voir [linkRow]). */
private fun linkable(state: BattleState): List<CardDef> = inGame(state) + state.playerA.deck.map { it.def }

/** Films de votre pioche de la saga de [def] (hors ceux déjà comptés [inPlay]) : partenaires grisés, sans effet tant qu'ils ne sont pas en salle. */
private fun deckPartnersOf(state: BattleState, def: FilmDef, inPlay: List<FilmDef>): List<FilmDef> {
    val sagaId = def.sagaId ?: return emptyList()
    return state.playerA.deck.mapNotNull { it.def as? FilmDef }
        .filter { it.sagaId == sagaId && it.id != def.id && inPlay.none { p -> p.id == it.id } }
        .distinctBy { it.id }
}

/** Personnes de la partie et de la pioche liées à [film] par un lien de casting réel, avec leur emplacement et le bonus du lien pour ce film. */
private fun linkedPersonsInGame(state: BattleState, plan: TurnPlan, film: FilmDef, config: BattleConfig): List<CastingLinkUi> {
    val effect = effectAt(state, whereIs(state, plan, film.id))
    return linkable(state).filterIsInstance<PersonDef>().filter { film.id in it.castingLinks }.distinctBy { it.id }
        .map { p -> linkRow(state, plan, p.id, linkBadges(p, film, effect, state.turn, config)) }
        .sortedBy { it.inDeck }
}

/** Films et séries de la partie et de la pioche liés à [person] par un lien de casting réel, avec leur emplacement et le bonus du lien. */
private fun linkedFilmsInGame(state: BattleState, plan: TurnPlan, person: PersonDef, config: BattleConfig): List<CastingLinkUi> =
    linkable(state).filterIsInstance<FilmDef>().filter { it.id in person.castingLinks }.distinctBy { it.id }
        .map { film -> linkRow(state, plan, film.id, linkBadges(person, film, effectAt(state, whereIs(state, plan, film.id)), state.turn, config)) }
        .sortedBy { it.inDeck }

/**
 * Section Saga de la fiche d'un film de saga ; null sans saga. [partners] : les autres films de la saga dans la salle, [location] : leur salle
 * (nul en main). [deckPartners] : ceux de votre pioche, listés après et grisés. Seuls les partenaires en salle comptent pour le bonus ;
 * les pastilles suivent le même rang (au plus [maxPartners]).
 */
private fun sagaDetail(
    def: FilmDef, partners: List<FilmDef>, deckPartners: List<FilmDef>, location: String?, config: BattleConfig,
    effect: RoomEffect = RoomEffect.NEUTRAL,
): SagaDetailUi? {
    if (def.sagaId == null) return null
    val values = config.sagaValues
    val counted = minOf(partners.size, values.maxPartners)
    val rows = partners.map { it to location } + deckPartners.map { it to DECK_LABEL }
    val atkPerPartner = AuraCalculator.sagaAtk(def, 1, config, effect)
    val pvPerPartner = AuraCalculator.sagaPv(def, 1, config, effect)
    return SagaDetailUi(
        name = def.sagaName,
        atkPerPartner = atkPerPartner, pvPerPartner = pvPerPartner, maxPartners = values.maxPartners,
        bonusAtk = atkPerPartner * counted, bonusPv = pvPerPartner * counted,
        partners = rows.mapIndexed { i, (f, where) ->
            val badges = if (i < values.maxPartners) {
                listOf(LinkBadgeUi(StatKind.ATK, atkPerPartner), LinkBadgeUi(StatKind.PV, pvPerPartner))
            } else {
                emptyList()
            }
            CastingLinkUi(displayName(f), CardVisuals.find(f.id)?.imagePath, f.kind.label, where, badges, inDeck = where == DECK_LABEL)
        },
    )
}

/**
 * Fiche d'une carte : en main, posée (en attente ou résolue), de l'un ou l'autre camp. null si la carte est inconnue.
 * ATK = base + bonus, PV = max − dégâts, multiplicateurs détaillés personne par personne.
 */
fun cardDetail(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? {
    // Cassette retrouvée adverse : la fiche ne révèle rien
    val hidden = state.rooms.flatMap { it.seatsB }.firstOrNull { it.card.instanceId == instanceId && PlayerView.isCassetteHidden(state.turn, it) }
    if (hidden != null) {
        return CardDetailUi(
            hiddenFace(hidden.card, if (hidden.flopped) CardStatus.FLOP else CardStatus.ALIVE), null, atkBase = 0, atkBonus = 0,
            bonusLines = listOf("Carte cachée : son identité et ses stats se révèlent à la fin du tour ${PlayerView.CASSETTE_HIDDEN_UNTIL_TURN}."),
        )
    }
    return cardDetailVisible(state, config, plan, instanceId)
}

private fun cardDetailVisible(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? =
    detailOf(state, config, plan, instanceId)?.copy(
        location = selfLocation(state, plan, instanceId),
        mythic = mythicDetail(state, instanceId),
    )

/** Titre du mythe et capacité d'une carte mythique (sur le plateau, en main ou en attente de pose) ; nul pour les autres. */
internal fun mythicDetail(state: BattleState, instanceId: Int): MythicDetailUi? {
    val card = state.rooms.flatMap { it.seatsA + it.seatsB }.map { it.card }.firstOrNull { it.instanceId == instanceId }
        ?: (state.playerA.hand + state.playerB.hand).firstOrNull { it.instanceId == instanceId }
    val def = card?.def as? FilmDef ?: return null
    val ability = def.ability ?: return null
    return MythicDetailUi(def.mythicTitle, ability.label, ability.text)
}

private fun detailOf(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? {
    val pendingRoom = plan.placements.firstOrNull { it.instanceId == instanceId }?.roomIndex
    if (pendingRoom != null) {
        val extras = plan.placements.filter { it.roomIndex == pendingRoom }
            .mapNotNull { p -> state.playerA.hand.firstOrNull { it.instanceId == p.instanceId } }
        if (extras.none { it.instanceId == instanceId }) return null
        return seatedDetail(state, config, plan, state.rooms[pendingRoom], Side.A, extras, instanceId)
    }
    for (room in state.rooms) for (side in Side.entries) {
        if (room.seats(side).any { it.card.instanceId == instanceId }) return seatedDetail(state, config, plan, room, side, emptyList(), instanceId)
    }
    // Carte de la main adverse : à découvert (Fuite de Scénario) ou révélée par Premiers mots
    val visible = if (state.handsExposed) state.playerB.hand
    else listOfNotNull(state.playerA.seenOpponentCard?.let { id -> state.playerB.hand.firstOrNull { it.instanceId == id } })
    val inHand = (state.playerA.hand + visible).firstOrNull { it.instanceId == instanceId } ?: return null
    return handDetail(inHand, state, plan, config)
}

private fun signed(n: Int): String = if (n > 0) "+$n" else n.toString()

/** Ligne de fiche « source : +x ATK, +y PV » (les valeurs nulles sont omises), ou null si la source n'apporte rien. */
private fun statLine(source: String, atk: Int, pv: Int): String? {
    val parts = listOfNotNull(
        if (atk != 0) "${signed(atk)} ATK" else null,
        if (pv != 0) "${signed(pv)} PV" else null,
    )
    return if (parts.isEmpty()) null else "$source : ${parts.joinToString(", ")}"
}

/** La même carte, sans capacité ni modificateur posé par une capacité. */
private fun SeatedCard.withoutPower(): SeatedCard {
    val film = card.def as? FilmDef ?: return this
    return copy(card = CardInstance(card.instanceId, film.copy(ability = null)), atkMod = 0, pvMod = 0)
}

private fun handDetail(card: CardInstance, state: BattleState, plan: TurnPlan, config: BattleConfig): CardDetailUi {
    val face = handFace(card)
    val visual = CardVisuals.find(card.def.id)
    return when (val def = card.def) {
        is FilmDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.atk, atkBonus = 0,
            bonusLines = listOf("Posée dans une salle, elle peut recevoir des bonus : personnes de sa salle et effet de salle."),
            castingLinks = linkedPersonsInGame(state, plan, def, config),
            saga = sagaDetail(def, emptyList(), deckPartnersOf(state, def, emptyList()), location = null, config = config),
        )
        is PersonDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.bonus, atkBonus = 0,
            bonusLines = listOf(
                "Posée dans une salle : +${def.bonus} ${statLabel(def.kind)} de base à tous vos films et séries de cette salle.",
                "Multiplicateur : ×1 de base, +1 avec un vrai lien de casting, +1 au dernier jour, ×${config.maxPersonMultiplier} au maximum.",
            ),
            castingLinks = linkedFilmsInGame(state, plan, def, config),
        )
    }
}

private fun seatedDetail(
    state: BattleState, config: BattleConfig, plan: TurnPlan, room: RoomState, side: Side, extra: List<CardInstance>, instanceId: Int,
): CardDetailUi {
    val turn = state.turn
    val effect = room.activeEffect
    val seats = withPending(room, side, extra, replacesOf(plan), turn, config)
    val idx = seats.indexOfFirst { it.card.instanceId == instanceId }
    val seat = seats[idx]
    val def = seat.card.def
    val camp = if (extra.isEmpty()) CampContext.of(state, side) else campWithPending(state, plan.placements.mapNotNull { p ->
        state.playerA.hand.firstOrNull { it.instanceId == p.instanceId }?.let { it to p.roomIndex }
    }, replacesOf(plan), config)
    val face = sideView(room, side, turn, config, extra, emptyMap(), CardFx.NONE, camp, replacesOf(plan)).faces[idx]
    val atk = IntArray(seats.size)
    val pv = IntArray(seats.size)
    AuraCalculator.compute(seats, effect, turn, config, atk, pv, opponents = room.seats(side.opponent), roomIndex = room.index, camp = camp)
    val info = RoomInfo.of(room.effect, config.roomValues)
    val year = CardVisuals.find(def.id)?.releaseYear
    val silent = effect == RoomEffect.SILENT_FILM
    val lastDay = AuraCalculator.isLastDay(effect, turn, config)
    val open = effect == RoomEffect.OPEN_CASTING
    val openBonus = config.roomValues.openCastingMultiplierBonus
    fun explain(person: PersonDef, film: FilmDef): String = multiplierExplanation(
        film.id in person.castingLinks, lastDay, open, openBonus,
        AuraCalculator.multiplier(person, film, effect, turn, config), config.maxPersonMultiplier,
    )

    return when (def) {
        is FilmDef -> {
            if (seat.flopped) {
                return CardDetailUi(
                    face, year, atkBase = 0, atkBonus = 0,
                    bonusLines = listOf("FLOP : la carte garde sa place mais ne compte plus (ATK 0, PV 0)."),
                    baseFace = handFace(seat.card),
                )
            }
            // Même calcul sans aucune capacité : l'écart avec les stats réelles est la part des pouvoirs mythiques
            val plainAtk = IntArray(seats.size)
            val plainPv = IntArray(seats.size)
            AuraCalculator.compute(
                seats.map { it.withoutPower() }, effect, turn, config, plainAtk, plainPv,
                opponents = room.seats(side.opponent).map { it.withoutPower() }, roomIndex = room.index,
                camp = camp.copy(globalAtkBonus = 0, globalPvBonus = 0),
            )
            val plainDef = def.copy(ability = null)
            val lines = ArrayList<String>()
            var fromActors = 0
            var fromDirectors = 0
            if (silent && seats.any { it.card.def is PersonDef }) lines += "Film Muet : les bonus des personnes sont désactivés dans cette salle."
            if (!silent) for (s in seats) {
                val p = s.card.def as? PersonDef ?: continue
                if (s.flopped) continue
                val m = AuraCalculator.multiplier(p, plainDef, effect, turn, config)
                val bonus = AuraCalculator.personBonus(p, effect, config)
                val gain = bonus * m
                if (p.kind == CardKind.ACTOR) fromActors += gain else fromDirectors += gain
                lines += "${displayName(p)} (${roleLabel(p.kind)}) : +$bonus ${statLabel(p.kind)} ${explain(p, def)} = +$gain ${statLabel(p.kind)}"
            }
            val partnerFilms = seats.filterIndexed { j, s -> j != idx && !s.flopped }.mapNotNull { it.card.def as? FilmDef }.filter { it.sagaId == def.sagaId }
            val saga = sagaDetail(def, partnerFilms, deckPartnersOf(state, def, partnerFilms), location = "SALLE ${room.index + 1}", config = config, effect = effect)
            val atkBonus = atk[idx] - def.atk
            val pvBonus = pv[idx] - def.pv
            val sagaAtkGain = saga?.bonusAtk ?: 0
            val sagaPvGain = saga?.bonusPv ?: 0
            if (sagaAtkGain > 0 || sagaPvGain > 0) lines += "Saga : +$sagaAtkGain ATK, +$sagaPvGain PV"
            statLine("Salle ${info.cinemaName}", plainAtk[idx] - def.atk - fromActors - sagaAtkGain, plainPv[idx] - def.pv - fromDirectors - sagaPvGain)
                ?.let { lines += it }
            statLine("Pouvoirs mythiques", atk[idx] - plainAtk[idx], pv[idx] - plainPv[idx])?.let { lines += it }
            CardDetailUi(
                face, year, atkBase = def.atk, atkBonus = atkBonus, pvBase = def.pv, bonusLines = lines,
                castingLinks = linkedPersonsInGame(state, plan, def, config), saga = saga, baseFace = handFace(seat.card),
            )
        }
        is PersonDef -> {
            if (seat.flopped) {
                return CardDetailUi(
                    face, year, atkBase = 0, atkBonus = 0,
                    bonusLines = listOf("FLOP : la carte garde sa place et ne donne plus de bonus."), baseFace = handFace(seat.card),
                )
            }
            val lines = ArrayList<String>()
            val films = seats.filter { it.card.def is FilmDef && !it.flopped }.map { it.card.def as FilmDef }
            when {
                silent -> lines += "Film Muet : le bonus de cette personne est désactivé dans cette salle."
                films.isEmpty() -> {
                    lines += "Aucun film ni série vivant de ce côté : le bonus attend un film ou une série."
                    lines += "Multiplicateur de base : ${multiplierExplanation(false, lastDay, open, openBonus, AuraCalculator.multiplier(def, noFilm, effect, turn, config), config.maxPersonMultiplier)}"
                }
                else -> films.forEach { f ->
                    val m = AuraCalculator.multiplier(def, f, effect, turn, config)
                    lines += "${displayName(f)} : ${explain(def, f)} = +${AuraCalculator.personBonus(def, effect, config) * m} ${statLabel(def.kind)}"
                }
            }
            val links = linkedFilmsInGame(state, plan, def, config)
            CardDetailUi(face, year, atkBase = def.bonus, atkBonus = 0, bonusLines = lines, castingLinks = links, baseFace = handFace(seat.card))
        }
    }
}
