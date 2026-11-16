package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.fixtures.CardVisuals
import com.saturne.cut.domain.battle.fixtures.RoomInfo
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.CardDetailUi
import com.saturne.cut.ui.components.battle.CastingLinkUi
import com.saturne.cut.ui.components.battle.CardFaceUi
import com.saturne.cut.ui.components.battle.CardStatus
import com.saturne.cut.ui.components.battle.HandBonusUi
import com.saturne.cut.ui.components.battle.PersonBonusUi
import com.saturne.cut.ui.components.battle.RoomArt
import com.saturne.cut.ui.components.battle.RoomUi
import com.saturne.cut.ui.components.battle.SEATS_PER_SIDE
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.TurnAct

/*
 * Traduit l'état du moteur en modèles d'affichage du camp A (le joueur humain).
 * Fonctions pures : AUCUNE règle de jeu ici. Les ATK/PV effectifs et les multiplicateurs viennent de
 * [AuraCalculator], les captures et la victoire de [GameOutcome], les textes de salle de [RoomInfo].
 * Les poses en attente ne sont PAS comptées dans les totaux ; un aperçu séparé montre les totaux « après pose ».
 */

/** Titre réel (CardVisuals) ou, à défaut (cartes de test), nom de la définition. */
internal fun displayName(def: CardDef): String = CardVisuals.find(def.id)?.title ?: def.name

fun actOf(turn: Int, config: BattleConfig): TurnAct = when {
    config.isLastTurn(turn) -> TurnAct.LAST_DAY
    turn < config.combatStartTurn -> TurnAct.PREPARATION
    else -> TurnAct.COMBAT
}

/** Premier tour d'un acte : le tour 1 ouvre l'acte I, puis chaque changement d'acte. */
fun startsAct(turn: Int, config: BattleConfig): Boolean =
    turn == 1 || (turn > 1 && actOf(turn - 1, config) != actOf(turn, config))

fun toUiState(
    state: BattleState,
    pendingPlan: TurnPlan,
    config: BattleConfig,
    log: List<String>,
    selectedInstanceId: Int? = null,
): BattleTestUiState {
    val me = state.playerA
    val pendingInstances = pendingPlan.placements.mapNotNull { p ->
        me.hand.firstOrNull { it.instanceId == p.instanceId }?.let { it to p.roomIndex }
    }
    val energyLeft = (me.energy - pendingInstances.sumOf { it.first.def.cost }).coerceAtLeast(0)
    val pendingIds = pendingInstances.mapTo(HashSet()) { it.first.instanceId }
    val hand = me.hand.filter { it.instanceId !in pendingIds }.map(::handFace)
    val finished = state.outcome != null
    val rooms = roomsUi(state, config, pendingInstances)
    val selected = hand.firstOrNull { it.id == selectedInstanceId?.toString() }

    return BattleTestUiState(
        turn = state.turn,
        maxTurns = config.turns,
        act = actOf(state.turn, config),
        actStart = startsAct(state.turn, config),
        lastDay = config.isLastTurn(state.turn),
        energyLeft = energyLeft,
        energyTotal = me.energy,
        rooms = rooms,
        hand = hand,
        selectedCardId = selected?.id,
        selectedTitle = selected?.title,
        hasProgress = !finished && (state.turn > 1 || pendingInstances.isNotEmpty()),
        pendingCount = pendingInstances.size,
        log = log,
        endGame = state.outcome?.let { buildEndGame(it, rooms) },
    )
}

// --- Fin de partie ---------------------------------------------------------------------------

fun buildEndGame(outcome: GameOutcome, rooms: List<RoomUi>): EndGameUi {
    val c = outcome.captures
    val mine = c.count(Side.A)
    val theirs = c.count(Side.B)
    val result = when (outcome) {
        is GameOutcome.Win -> if (outcome.winner == Side.A) GameResult.VICTORY else GameResult.DEFEAT
        is GameOutcome.Draw -> GameResult.DRAW
    }
    return EndGameUi(
        result = result,
        roomsMine = mine,
        roomsTheirs = theirs,
        rooms = rooms.mapIndexed { i, r ->
            val star = starOf(r)
            EndRoomUi(
                i, r.name, r.art,
                when (c.byRoom.getOrNull(i)) { Side.A -> RoomResult.MINE; Side.B -> RoomResult.THEIRS; null -> RoomResult.TIED },
                r.myPv, r.theirPv, r.myAtk, r.theirAtk,
                star = star?.first, starIsMine = star?.second ?: true,
            )
        },
        totalPvMine = c.totalPvA,
        totalPvTheirs = c.totalPvB,
        decidedByPv = outcome is GameOutcome.Win && mine == theirs,
    )
}

/** Affiche vedette d'une salle : le film ou la série qui a le plus de PV restants, tous camps confondus (égalité : le vôtre). Vrai = c'est le vôtre. */
private fun starOf(room: RoomUi): Pair<CardFaceUi, Boolean>? {
    val mine = room.mySlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to true }
    val theirs = room.theirSlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to false }
    return (mine + theirs).maxByOrNull { it.first.pv }
}

// --- Salles et cartes ------------------------------------------------------------------------

/** [pending] : poses du joueur non résolues (carte, salle). [hits] : dégâts à faire flotter (instanceId vers montant, rejeu). */
internal fun roomsUi(
    state: BattleState,
    config: BattleConfig,
    pending: List<Pair<CardInstance, Int>> = emptyList(),
    hits: Map<Int, Int> = emptyMap(),
): List<RoomUi> {
    // Main affichée : les cartes déjà en attente de pose n'y figurent plus
    val hand = state.playerA.hand.filter { card -> pending.none { it.first.instanceId == card.instanceId } }
    return state.rooms.map { roomUi(it, state.turn, config, pending.filter { p -> p.second == it.index }.map { p -> p.first }, hits, hand) }
}

private fun roomUi(
    room: RoomState, turn: Int, config: BattleConfig, pending: List<CardInstance>, hits: Map<Int, Int>, hand: List<CardInstance>,
): RoomUi {
    val info = RoomInfo.of(room.effect, config.roomValues)
    val mine = sideView(room, Side.A, turn, config, emptyList(), hits)
    val theirs = sideView(room, Side.B, turn, config, emptyList(), hits)
    val preview = if (pending.isEmpty()) null else sideView(room, Side.A, turn, config, pending, hits)
    val myFaces = if (preview == null) mine.faces else mine.faces + preview.faces.takeLast(pending.size)
    val capacity = config.seatsPerSide
    return RoomUi(
        index = room.index,
        art = if (room.revealed) RoomArt.valueOf(room.effect.name) else RoomArt.HIDDEN,
        name = if (room.revealed) info.cinemaName else "Salle Mystère",
        effectText = if (room.revealed) info.effectText.removePrefix("${info.cinemaName} : ") else "",
        shortEffect = if (room.revealed) info.shortText else "",
        revealTurn = RoomInfo.revealTurn(room.index, config),
        revealed = room.revealed,
        theirSlots = List(capacity) { theirs.faces.getOrNull(it) },
        mySlots = List(capacity) { myFaces.getOrNull(it) },
        theirPv = theirs.pv, theirAtk = theirs.atk, myPv = mine.pv, myAtk = mine.atk,
        previewPv = preview?.pv, previewAtk = preview?.atk,
        handBonuses = if (room.revealed) handBonuses(room.effect, hand, config) else emptyList(),
    )
}

/** Cartes de la main que l'effet de la salle touche si elles sont posées ici. */
private fun handBonuses(effect: RoomEffect, hand: List<CardInstance>, config: BattleConfig): List<HandBonusUi> =
    hand.mapNotNull { card ->
        RoomInfo.cardBonus(effect, card.def, config.roomValues)?.let { bonus ->
            HandBonusUi(card.instanceId.toString(), displayName(card.def), bonus.label, bonus.positive)
        }
    }

private class SideView(val faces: List<CardFaceUi>, val atk: Int, val pv: Int)

/** Film factice sans lien de casting, pour le multiplicateur de base quand aucun film vivant n'est présent. */
private val noFilm = FilmDef("", "", CardRarity.COMMON, 0, CardKind.MOVIE, 0, 0)

/** [extra] : cartes ajoutées virtuellement (aperçu des poses en attente), jamais présentes dans l'état du moteur. */
private fun sideView(
    room: RoomState, side: Side, turn: Int, config: BattleConfig, extra: List<CardInstance>, hits: Map<Int, Int>,
): SideView {
    val real = room.seats(side)
    val seats = if (extra.isEmpty()) real else real + extra.map { SeatedCard(it, 0, false) }
    val atk = IntArray(seats.size)
    val pv = IntArray(seats.size)
    val effect = room.activeEffect
    AuraCalculator.compute(seats, effect, turn, config, atk, pv)
    val livingFilms = seats.mapNotNull { s -> (s.card.def as? FilmDef)?.takeIf { !s.flopped } }
    var totalAtk = 0
    var totalPv = 0
    val faces = seats.mapIndexed { i, s ->
        val def = s.card.def
        val status = when {
            s.flopped -> CardStatus.FLOP
            i >= real.size -> CardStatus.PENDING
            else -> CardStatus.ALIVE
        }
        when (def) {
            is PersonDef -> {
                val multiplier = livingFilms.ifEmpty { listOf(noFilm) }
                    .maxOf { AuraCalculator.multiplier(def, it, effect, turn, config) }
                val active = effect != RoomEffect.SILENT_FILM
                personFace(s.card, status, multiplier, active)
            }
            is FilmDef -> {
                val remaining = if (s.flopped) 0 else (pv[i] - s.damage).coerceAtLeast(0)
                totalAtk += atk[i]
                totalPv += remaining
                CardFaceUi(
                    id = s.card.instanceId.toString(), title = displayName(def), posterPath = CardVisuals.find(def.id)?.imagePath,
                    cost = def.cost, kind = def.kind, rarity = def.rarity,
                    atk = atk[i], pv = remaining, pvMax = if (s.flopped) def.pv else pv[i], status = status,
                    hitAmount = hits[s.card.instanceId] ?: 0,
                    atkBase = def.atk, costBase = def.cost, pvBase = def.pv,
                )
            }
        }
    }
    return SideView(faces, totalAtk, totalPv)
}

private fun personFace(card: CardInstance, status: CardStatus, multiplier: Int, active: Boolean): CardFaceUi {
    val def = card.def as PersonDef
    val stat = if (def.kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV
    val value = if (active) def.bonus * multiplier else 0
    return CardFaceUi(
        id = card.instanceId.toString(), title = displayName(def), posterPath = CardVisuals.find(def.id)?.imagePath,
        cost = def.cost, kind = def.kind, rarity = def.rarity,
        atk = if (stat == StatKind.ATK) value else 0,
        pv = if (stat == StatKind.PV) value else 0,
        pvMax = if (stat == StatKind.PV) value else 0,
        status = status,
        personBonus = PersonBonusUi(def.bonus, multiplier, stat, active),
        atkBase = if (stat == StatKind.ATK) def.bonus else 0,
        costBase = def.cost,
    )
}

/** Carte de la main : stats de base (pas de bonus tant qu'elle n'est pas posée). */
internal fun handFace(card: CardInstance): CardFaceUi = when (val def = card.def) {
    is FilmDef -> CardFaceUi(
        card.instanceId.toString(), displayName(def), CardVisuals.find(def.id)?.imagePath, def.cost, def.kind, def.rarity,
        def.atk, def.pv, def.pv, atkBase = def.atk, costBase = def.cost,
    )
    is PersonDef -> personFace(card, CardStatus.ALIVE, 1, true)
}

// --- Fiche détaillée --------------------------------------------------------------------------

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

/** Lien de casting vers l'œuvre ou la personne [id] : titre, affiche et type (Film, Série, Acteur, Réalisateur). */
private fun castingLink(id: String) = CastingLinkUi(linkTitle(id), CardVisuals.find(id)?.imagePath, CardVisuals.find(id)?.kind?.label.orEmpty())

/**
 * Fiche d'une carte : en main, posée (en attente ou résolue), de l'un ou l'autre camp. null si la carte est inconnue.
 * ATK = base + bonus, PV = max − dégâts, multiplicateurs détaillés personne par personne.
 */
fun cardDetail(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? {
    val pendingRoom = plan.placements.firstOrNull { it.instanceId == instanceId }?.roomIndex
    if (pendingRoom != null) {
        val extras = plan.placements.filter { it.roomIndex == pendingRoom }
            .mapNotNull { p -> state.playerA.hand.firstOrNull { it.instanceId == p.instanceId } }
        if (extras.none { it.instanceId == instanceId }) return null
        return seatedDetail(state, config, state.rooms[pendingRoom], Side.A, extras, instanceId)
    }
    for (room in state.rooms) for (side in Side.entries) {
        if (room.seats(side).any { it.card.instanceId == instanceId }) return seatedDetail(state, config, room, side, emptyList(), instanceId)
    }
    val inHand = state.playerA.hand.firstOrNull { it.instanceId == instanceId } ?: return null
    return handDetail(inHand, config)
}

private fun handDetail(card: CardInstance, config: BattleConfig): CardDetailUi {
    val face = handFace(card)
    val visual = CardVisuals.find(card.def.id)
    return when (val def = card.def) {
        is FilmDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.atk, atkBonus = 0,
            bonusLines = listOf("Posée dans une salle, elle peut recevoir des bonus : personnes de sa salle et effet de salle."),
        )
        is PersonDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.bonus, atkBonus = 0,
            bonusLines = listOf(
                "Posée dans une salle : +${def.bonus} ${statLabel(def.kind)} de base à tous vos films et séries de cette salle.",
                "Multiplicateur : ×1 de base, +1 avec un vrai lien de casting, +1 au dernier jour, ×${config.maxPersonMultiplier} au maximum.",
            ),
            castingLinks = def.castingLinks.map { castingLink(it) },
        )
    }
}

private fun seatedDetail(state: BattleState, config: BattleConfig, room: RoomState, side: Side, extra: List<CardInstance>, instanceId: Int): CardDetailUi {
    val turn = state.turn
    val effect = room.activeEffect
    val seats = room.seats(side) + extra.map { SeatedCard(it, 0, false) }
    val idx = seats.indexOfFirst { it.card.instanceId == instanceId }
    val seat = seats[idx]
    val def = seat.card.def
    val face = sideView(room, side, turn, config, extra, emptyMap()).faces[idx]
    val atk = IntArray(seats.size)
    val pv = IntArray(seats.size)
    AuraCalculator.compute(seats, effect, turn, config, atk, pv)
    val info = RoomInfo.of(room.effect, config.roomValues)
    val year = CardVisuals.find(def.id)?.releaseYear
    val silent = effect == RoomEffect.SILENT_FILM
    val lastDay = config.isLastTurn(turn)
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
            val lines = ArrayList<String>()
            val links = ArrayList<CastingLinkUi>()
            var fromActors = 0
            var fromDirectors = 0
            if (silent && seats.any { it.card.def is PersonDef }) lines += "Film Muet : les bonus des personnes sont désactivés dans cette salle."
            if (!silent) for (s in seats) {
                val p = s.card.def as? PersonDef ?: continue
                val m = AuraCalculator.multiplier(p, def, effect, turn, config)
                val gain = p.bonus * m
                if (p.kind == CardKind.ACTOR) fromActors += gain else fromDirectors += gain
                lines += "${displayName(p)} (${roleLabel(p.kind)}) : +${p.bonus} ${statLabel(p.kind)} ${explain(p, def)} = +$gain ${statLabel(p.kind)}"
                if (def.id in p.castingLinks) links += CastingLinkUi(displayName(p), CardVisuals.find(p.id)?.imagePath, roleLabel(p.kind).replaceFirstChar { it.uppercase() })
            }
            val atkBonus = atk[idx] - def.atk
            val pvBonus = pv[idx] - def.pv
            if (atkBonus - fromActors > 0) lines += "Salle ${info.cinemaName} : +${atkBonus - fromActors} ATK"
            if (pvBonus - fromDirectors > 0) lines += "Salle ${info.cinemaName} : +${pvBonus - fromDirectors} PV"
            CardDetailUi(face, year, atkBase = def.atk, atkBonus = atkBonus, pvBase = def.pv, bonusLines = lines, castingLinks = links, baseFace = handFace(seat.card))
        }
        is PersonDef -> {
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
                    lines += "${displayName(f)} : ${explain(def, f)} = +${def.bonus * m} ${statLabel(def.kind)}"
                }
            }
            val links = def.castingLinks.map { id ->
                castingLink(id)
            }
            CardDetailUi(face, year, atkBase = def.bonus, atkBonus = 0, bonusLines = lines, castingLinks = links, baseFace = handFace(seat.card))
        }
    }
}
