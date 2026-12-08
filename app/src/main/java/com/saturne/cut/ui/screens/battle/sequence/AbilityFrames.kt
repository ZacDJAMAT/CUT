package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GlobalBonusChanged
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.OpponentCardSeen
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatModified
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.ui.components.battle.LOBBY_CENTER
import com.saturne.cut.ui.components.battle.LOBBY_SEAT_BASE
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_BOOST_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_RESUME_MILLIS
import com.saturne.cut.ui.components.battle.effects.DeadlyPlan
import com.saturne.cut.ui.components.battle.effects.FigurineSpawn
import com.saturne.cut.ui.components.battle.effects.INFILTRATION_MILLIS
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_SHIELD_MS
import com.saturne.cut.ui.components.battle.effects.SATIRE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TrickMove
import com.saturne.cut.ui.components.battle.effects.deadlyPlan
import com.saturne.cut.ui.components.battle.effects.deadlyTotalMs
import com.saturne.cut.ui.components.battle.effects.donutArrivalMillis
import com.saturne.cut.ui.components.battle.effects.pandoraArrivalMillis
import com.saturne.cut.ui.components.battle.lobbySeat
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.CardBoost
import com.saturne.cut.ui.screens.battle.CardFx
import com.saturne.cut.ui.screens.battle.CombatFrame
import com.saturne.cut.ui.screens.battle.handFace
import com.saturne.cut.ui.screens.battle.mythicDetail
import com.saturne.cut.ui.screens.battle.roomsUi

/*
 * Images des capacités mythiques dans le déroulé d'un tour : scène sur mesure, bonus visibles, jetons, déplacements,
 * Cliffhanger et Sans pellicule. Fonctions pures, appelées par [CombatSequenceBuilder].
 */
/**
 * Bonus à faire flotter sur chaque carte après une capacité : écart entre les modificateurs avant ([previous]) et après ([current]) le groupe [g],
 * plus le bonus d'ATK globale (Vague 3D) pour toutes les cartes vivantes du camp.
 */
internal fun boostsOf(previous: BattleState, current: BattleState, g: List<BattleEvent>): Map<Int, CardBoost> {
    val boosts = HashMap<Int, CardBoost>()
    fun add(id: Int, atk: Int, pv: Int) {
        val old = boosts[id]
        boosts[id] = CardBoost((old?.atk ?: 0) + atk, (old?.pv ?: 0) + pv)
    }
    for (e in g) when (e) {
        is SeatModified -> {
            val old = previous.rooms.first { it.index == e.roomIndex }.seats(e.side).firstOrNull { it.card.instanceId == e.instanceId }
            val dAtk = e.atkMod - (old?.atkMod ?: 0)
            val dPv = e.pvMod - (old?.pvMod ?: 0)
            if (dAtk != 0 || dPv != 0) add(e.instanceId, dAtk, dPv)
        }
        is GlobalBonusChanged -> {
            val dAtk = e.atk - previous.player(e.side).globalAtkBonus
            val dPv = e.pv - previous.player(e.side).globalPvBonus
            if (dAtk != 0 || dPv != 0) current.rooms.flatMap { it.seats(e.side) }.filter { !it.flopped && it.card.def is FilmDef }.forEach { add(it.card.instanceId, dAtk, dPv) }
        }
        else -> Unit
    }
    return boosts
}

/**
 * Les bonus [boosts] tels que les cartes les subissent : les stats sont bornées à 0, un malus plus grand que ce qui reste n'affiche donc que la perte
 * réelle (sinon la carte montrerait avant l'effet une valeur qu'elle n'a jamais eue).
 */
internal fun visibleBoosts(boosts: Map<Int, CardBoost>, previous: BattleState, current: BattleState, config: BattleConfig): Map<Int, CardBoost> {
    if (boosts.values.none { it.atk < 0 || it.pv < 0 }) return boosts
    fun faces(state: BattleState) = roomsUi(state, config).flatMap { it.mySlots + it.theirSlots }.filterNotNull().associateBy { it.id }
    val before = faces(previous)
    val after = faces(current)
    return boosts.mapValues { (id, boost) ->
        val old = before[id.toString()] ?: return@mapValues boost
        val new = after[id.toString()] ?: return@mapValues boost
        CardBoost(
            if (boost.atk < 0 && new.atk == 0) -old.atk else boost.atk,
            if (boost.pv < 0 && new.pv == 0) -old.pv else boost.pv,
        )
    }
}

/** Animation sur mesure de la capacité [trigger], si elle en a une et qu'il y a quelque chose à montrer ([hasEffects]). */
internal fun sceneOf(
    trigger: AbilityTriggered, hasHits: Boolean, hasBoosts: Boolean, deadly: DeadlyPlan?, flopRoom: Int?, roomCount: Int, trick: TrickMove?,
    seen: SeenCard? = null, originSeat: Int = 0, spawns: List<FigurineSpawn>? = null, choice: StatChoice? = null,
): AbilityScene? {
    val hasScene = when (trigger.ability) {
        MythicAbility.SORTIE_ESTIVALE -> hasHits
        MythicAbility.VAGUE_3D -> hasBoosts
        MythicAbility.SATIRE -> hasBoosts
        MythicAbility.JEU_MORTEL -> deadly != null
        MythicAbility.TRUCAGE, MythicAbility.RACCORD_INVISIBLE -> trick != null
        MythicAbility.PREMIERS_MOTS -> seen != null
        MythicAbility.PRODUITS_DERIVES, MythicAbility.INFILTRATION -> spawns != null
        MythicAbility.CHOISIS_TON_HISTOIRE -> choice != null
        else -> false
    }
    if (!hasScene) return null
    return when {
        deadly != null -> AbilityScene(trigger.ability, trigger.side == Side.A, flopRoom ?: 0, roomCount, deadly.shootMs)
        trick != null -> AbilityScene(trigger.ability, trigger.side == Side.A, trigger.roomIndex, roomCount, trick = trick, originSeat = originSeat)
        seen != null -> AbilityScene(
            trigger.ability, trigger.side == Side.A, seen = seen.face, handIndex = seen.index, handSize = seen.handSize, mythic = seen.mythic,
        )
        spawns != null -> AbilityScene(trigger.ability, trigger.side == Side.A, trigger.roomIndex, roomCount, originSeat = originSeat, spawns = spawns)
        choice != null -> AbilityScene(trigger.ability, trigger.side == Side.A, trigger.roomIndex, roomCount, originSeat = originSeat, choice = choice)
        else -> AbilityScene(trigger.ability, trigger.side == Side.A)
    }
}

/**
 * Produits dérivés ou Infiltration : les jetons créés (siège et visage, lus sur le plateau d'après [current]) ; pour Produits dérivés, liste vide si la
 * salle est pleine (repli) ; null pour une autre capacité ou s'il n'y a rien à montrer. Les Figurines arrivent dans le camp de la carte, les Navets
 * dans le camp d'en face.
 */
internal fun spawnsOf(trigger: AbilityTriggered, g: List<BattleEvent>, current: BattleState, config: BattleConfig): List<FigurineSpawn>? {
    if (trigger.ability != MythicAbility.PRODUITS_DERIVES && trigger.ability != MythicAbility.INFILTRATION) return null
    val created = g.filterIsInstance<TokenCreated>()
    if (created.isEmpty()) return if (trigger.ability == MythicAbility.PRODUITS_DERIVES && g.any { it is AbilityFizzled }) emptyList() else null
    val room = roomsUi(current, config).firstOrNull { it.index == trigger.roomIndex } ?: return null
    val owner = if (trigger.ability == MythicAbility.INFILTRATION) trigger.side.opponent else trigger.side
    val slots = if (owner == Side.A) room.mySlots else room.theirSlots
    return created.mapNotNull { c ->
        val seat = slots.indexOfFirst { it?.id == c.card.instanceId.toString() }
        if (seat < 0) null else FigurineSpawn(placeOf(slots, seat, room.lobby), slots[seat]!!)
    }.takeIf { it.isNotEmpty() }
}

/**
 * Trucage ou Raccord invisible : la carte visée (déplacée, ou restée en place faute de siège libre), ses sièges de départ et d'arrivée et son visage avant le déplacement ;
 * null s'il n'y a rien à montrer. Les sièges se lisent dans l'état d'avant ([previous]) et d'après ([current]) la capacité.
 */
internal fun trickOf(g: List<BattleEvent>, previous: BattleState, current: BattleState, config: BattleConfig): TrickMove? {
    val moved = g.filterIsInstance<CardMoved>().firstOrNull()
    val fizzled = g.filterIsInstance<AbilityFizzled>().firstOrNull()
    val side = moved?.side ?: fizzled?.side ?: return null
    val id = moved?.instanceId ?: fizzled?.targetInstanceId ?: return null
    val fromRoom = moved?.fromRoom ?: fizzled?.roomIndex ?: return null
    val fromSeat = previous.rooms.firstOrNull { it.index == fromRoom }?.seats(side)?.indexOfFirst { it.card.instanceId == id } ?: -1
    if (fromSeat < 0) return null
    val toSeat = if (moved == null) fromSeat
    else current.rooms.firstOrNull { it.index == moved.toRoom }?.seats(side)?.indexOfFirst { it.card.instanceId == id } ?: -1
    if (toSeat < 0) return null
    // Le plateau vu du joueur : le camp adverse est en haut
    val inTop = side == Side.B
    val room = roomsUi(previous, config).firstOrNull { it.index == fromRoom } ?: return null
    val face = (if (inTop) room.theirSlots else room.mySlots).getOrNull(fromSeat) ?: return null
    val fromPlace = placeOf(previous, fromRoom, side, fromSeat)
    val toPlace = if (moved == null) fromPlace else placeOf(current, moved.toRoom, side, toSeat)
    return TrickMove(fromRoom, fromPlace, moved?.toRoom, toPlace, inTop, face)
}

/** Parcours du laser de Jeu mortel : les cartes encore debout du camp visé dans la salle de [flop], la carte éliminée en dernier ; null si introuvable. */
internal fun deadlyPlanOf(rooms: List<RoomUi>, flop: CardFlopped): DeadlyPlan? {
    val room = rooms.firstOrNull { it.index == flop.roomIndex } ?: return null
    val mySide = flop.side == Side.A
    val slots = if (mySide) room.mySlots else room.theirSlots
    val target = slots.indexOfFirst { it?.id == flop.instanceId.toString() }.takeIf { it >= 0 } ?: return null
    val alive = slots.indices.filter { slots[it] != null && slots[it]!!.status != CardStatus.FLOP }
    return deadlyPlan(alive.map { placeOf(slots, it, room.lobby) }, placeOf(slots, target, room.lobby), seed = flop.instanceId, mySide = mySide)
}

/** Premiers mots : le visage de la carte vue, son rang et la taille de la main d'où elle sort. */
internal class SeenCard(val face: CardFaceUi, val index: Int, val handSize: Int, val mythic: MythicDetailUi? = null)

/**
 * Premiers mots : la carte vue par [trigger], dans la main de l'autre camp telle qu'elle était à cet instant (cartes posées ce tour-ci retirées) ;
 * null si la capacité n'a rien vu. Si la capacité est adverse, c'est notre propre carte (que l'on connaît) : rien de caché n'est montré.
 */
internal fun seenOf(trigger: AbilityTriggered, g: List<BattleEvent>, before: BattleState, resolution: List<BattleEvent>): SeenCard? {
    if (trigger.ability != MythicAbility.PREMIERS_MOTS) return null
    val seen = g.filterIsInstance<OpponentCardSeen>().firstOrNull { it.viewer == trigger.side } ?: return null
    val owner = trigger.side.opponent
    val placed = resolution.filterIsInstance<CardPlaced>().filter { it.side == owner }.mapTo(HashSet()) { it.instanceId }
    val hand = before.player(owner).hand.filter { it.instanceId !in placed }
    val index = hand.indexOfFirst { it.instanceId == seen.instanceId }.takeIf { it >= 0 } ?: return null
    // Si la carte vue est mythique, son mythe et sa capacité s'affichent avec elle
    return SeenCard(handFace(hand[index]), index, hand.size, mythicDetail(before, seen.instanceId))
}

/**
 * Satire : le donut roule de gauche à droite sur toute la largeur ; une carte est touchée quand il atteint sa colonne (la grille est 2×2 : les
 * sièges pairs à gauche de la salle, les impairs à droite).
 */
internal fun donutDelays(boosts: Map<Int, CardBoost>, state: BattleState): Map<Int, Int> = boosts.keys.associateWith { id ->
    var x = 0f
    for (room in state.rooms) for (side in Side.entries) {
        val i = room.seats(side).indexOfFirst { it.card.instanceId == id }
        if (i >= 0) {
            val place = placeOf(state, room.index, side, i)
            val offset = when {
                place == LOBBY_SEAT_BASE + LOBBY_CENTER -> 0f
                place % 2 == 0 -> -DONUT_COLUMN_OFFSET
                else -> DONUT_COLUMN_OFFSET
            }
            x = (room.index + 0.5f + offset) / state.rooms.size
        }
    }
    donutArrivalMillis(x)
}

/** Écart d'une colonne de cartes au centre de sa salle, en fraction de la largeur d'une salle. */
private const val DONUT_COLUMN_OFFSET = 0.22f

/** Vague 3D : le bonus de chaque carte jaillit quand la vague (de gauche à droite) atteint sa salle. */
internal fun waveDelays(boosts: Map<Int, CardBoost>, state: BattleState): Map<Int, Int> = boosts.keys.associateWith { id ->
    val room = state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.instanceId == id } } }
    if (room == null) 0 else pandoraArrivalMillis((room.index + 0.5f) / state.rooms.size)
}

/** Matrix posée ce tour-ci et encore en vie : c'est elle qui fige sa salle. */
internal fun isFreezer(seat: SeatedCard, turn: Int) =
    (seat.card.def as? FilmDef)?.ability == MythicAbility.TEMPS_FIGE && seat.placedTurn == turn && !seat.flopped

/**
 * Cliffhanger : une image par carte concernée. Le tour de son arrivée ([resume] faux, [turn] est le tour résolu), le panneau « À SUIVRE… », sans
 * changement de chiffre. À l'ouverture du tour suivant ([resume] vrai, [turn] est ce nouveau tour), l'ATK multipliée et les PV du pouvoir : la scène
 * joue à l'instant où le gain s'active, le plateau de préparation montre ensuite les mêmes valeurs. [current] : le plateau de la scène (après les
 * capacités à l'arrivée, après les combats à l'ouverture) ; la carte garde sa place pendant toute la scène.
 */
internal fun cliffhangerFrames(
    turn: Int, resume: Boolean, current: BattleState, config: BattleConfig, handFaces: () -> List<CardFaceUi>?,
): List<CombatFrame> {
    val frames = ArrayList<CombatFrame>()
    val arrivalTurn = if (resume) turn - 1 else turn
    val shownState = current.copy(turn = turn)
    for (room in current.rooms) for (side in Side.entries) {
        for ((i, seat) in room.seats(side).withIndex()) {
            if (seat.flopped || seat.placedTurn != arrivalTurn || (seat.card.def as? FilmDef)?.ability != MythicAbility.CLIFFHANGER) continue
            val id = seat.card.instanceId
            val fx = if (!resume) CardFx.NONE else {
                val gain = cliffhangerAtk(turn, current, room, side, i, config, swing = true) -
                    cliffhangerAtk(turn, current, room, side, i, config, swing = false)
                CardFx(boosts = mapOf(id to CardBoost(gain, MythicValues.CLIFFHANGER_PV)), boostDelays = mapOf(id to CLIFFHANGER_BOOST_MS))
            }
            frames.add(
                CombatFrame(
                    roomsUi(shownState, config, fx = fx), (if (resume) CLIFFHANGER_RESUME_MILLIS else CLIFFHANGER_MILLIS).toLong(),
                    focusRoom = room.index, hand = handFaces(),
                    scene = AbilityScene(
                        MythicAbility.CLIFFHANGER, side == Side.A, room.index, current.rooms.size,
                        originSeat = placeOf(current, room.index, side, i), resume = resume,
                    ),
                ),
            )
        }
    }
    return frames
}

/**
 * Sans pellicule : une image par carte arrivée ce tour-ci, quel que soit l'effet de sa salle (le champ de force est là pour le reste de la partie). Capacité
 * passive : aucun événement, la scène se lit sur le plateau. [current] : le plateau après les capacités ; la carte garde sa place pendant toute la scène, son
 * champ de force se déploie à [SANS_PELLICULE_SHIELD_MS]. Les identifiants des cartes concernées sont ajoutés à [arrivals].
 */
internal fun sansPelliculeFrames(
    before: BattleState, current: BattleState, config: BattleConfig, handFaces: () -> List<CardFaceUi>?, arrivals: MutableList<String>,
): List<CombatFrame> {
    val frames = ArrayList<CombatFrame>()
    for (room in current.rooms) for (side in Side.entries) for ((i, seat) in room.seats(side).withIndex()) {
        if (seat.flopped || seat.placedTurn != before.turn || (seat.card.def as? FilmDef)?.ability != MythicAbility.SANS_PELLICULE) continue
        val id = seat.card.instanceId.toString()
        arrivals += id
        val rooms = roomsUi(current, config).map { r ->
            r.copy(
                mySlots = r.mySlots.map { c -> if (c?.id == id) c.copy(shieldDelayMillis = SANS_PELLICULE_SHIELD_MS) else c },
                theirSlots = r.theirSlots.map { c -> if (c?.id == id) c.copy(shieldDelayMillis = SANS_PELLICULE_SHIELD_MS) else c },
            )
        }
        frames.add(
            CombatFrame(
                rooms, SANS_PELLICULE_MILLIS.toLong(), focusRoom = room.index, hand = handFaces(),
                scene = AbilityScene(
                    MythicAbility.SANS_PELLICULE, side == Side.A, room.index, before.rooms.size,
                    originSeat = placeOf(current, room.index, side, i),
                ),
            ),
        )
    }
    return frames
}

/** Les cartes [ids] sans leur champ de force : le plateau d'avant la scène qui le déploie. */
internal fun withoutShield(rooms: List<RoomUi>, ids: List<String>): List<RoomUi> = rooms.map { r ->
    r.copy(
        mySlots = r.mySlots.map { c -> if (c != null && c.shielded && c.id in ids) c.copy(shielded = false) else c },
        theirSlots = r.theirSlots.map { c -> if (c != null && c.shielded && c.id in ids) c.copy(shielded = false) else c },
    )
}

/** ATK de la carte du siège [index] dans [room] au tour [turn], avec ([swing]) ou sans la multiplication du Cliffhanger. */
private fun cliffhangerAtk(turn: Int, state: BattleState, room: RoomState, side: Side, index: Int, config: BattleConfig, swing: Boolean): Int {
    val seats = room.seats(side)
    val atk = IntArray(seats.size)
    AuraCalculator.compute(
        seats, room.activeEffect, turn, config, atk, IntArray(seats.size), opponents = room.seats(side.opponent), roomIndex = room.index,
        camp = CampContext.of(state, side), cliffhanger = swing,
    )
    return atk[index]
}

/** Durée de la scène d'un déplacement de carte : Trucage ou Raccord invisible, avec ou sans siège libre. */
internal fun trickMillis(ability: MythicAbility, trick: TrickMove): Long = when {
    ability == MythicAbility.RACCORD_INVISIBLE -> if (trick.toRoom != null) RACCORD_MILLIS else RACCORD_FIZZLE_MILLIS
    trick.toRoom != null -> TRUCAGE_MILLIS
    else -> TRUCAGE_FIZZLE_MILLIS
}.toLong()

/** Place visuelle (celle que les animations dessinent) du siège [index] : en Loge, le dé à 5 remplace la grille 2×2. */
internal fun placeOf(slots: List<CardFaceUi?>, index: Int, lobby: Boolean): Int =
    if (!lobby) index else LOBBY_SEAT_BASE + lobbySeat(slots.indexOfFirst { it?.personBonus != null }, index)

internal fun placeOf(state: BattleState, roomIndex: Int, side: Side, index: Int): Int {
    val room = state.rooms.firstOrNull { it.index == roomIndex } ?: return index
    if (room.activeEffect != RoomEffect.LOBBY) return index
    return LOBBY_SEAT_BASE + lobbySeat(room.seats(side).indexOfFirst { it.card.def is PersonDef }, index)
}

/** Salles fermées par une Psychose de ce tour : chaînes en place, et [closing] : la salle dont le cadenas se ferme à cet instant. */
internal fun withChains(rooms: List<RoomUi>, closed: Set<Int>, closing: Int? = null): List<RoomUi> =
    rooms.map { if (it.index in closed) it.copy(chained = true, chainsClosing = it.index == closing) else it }

/** Durée de l'image d'une capacité : celle de sa scène sur mesure, sinon le temps de voir ses effets sur le plateau. */
internal fun abilityHoldMillis(
    ability: MythicAbility, scene: AbilityScene?, deadly: DeadlyPlan?, spawns: List<FigurineSpawn>?, trick: TrickMove?,
): Long = when {
    deadly != null -> deadlyTotalMs(deadly.shootMs).toLong()
    scene?.ability == MythicAbility.PREMIERS_MOTS -> PREMIERS_MOTS_MILLIS.toLong()
    scene?.ability == MythicAbility.SATIRE -> SATIRE_MILLIS.toLong()
    scene?.ability == MythicAbility.CHOISIS_TON_HISTOIRE -> BANDERSNATCH_MILLIS.toLong()
    spawns != null -> when {
        ability == MythicAbility.INFILTRATION -> INFILTRATION_MILLIS
        spawns.isEmpty() -> PRODUITS_FIZZLE_MILLIS
        else -> PRODUITS_MILLIS
    }.toLong()
    trick != null -> trickMillis(ability, trick)
    scene != null -> ABILITY_SCENE_MILLIS
    else -> ABILITY_EFFECT_MILLIS
}
