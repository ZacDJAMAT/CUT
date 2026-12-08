package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.ui.components.battle.effects.travelMillis
import com.saturne.cut.ui.components.battle.effects.seatKey
import com.saturne.cut.ui.components.battle.effects.TravelFlight
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.mythic.MYTHIC_INTRO_ENTRY_MS
import com.saturne.cut.ui.components.battle.mythic.MYTHIC_INTRO_HOLD_MS
import com.saturne.cut.ui.components.battle.mythic.MythicIntroUi
import com.saturne.cut.ui.components.battle.effects.donutArrivalMillis
import com.saturne.cut.ui.components.battle.board.OPPONENT_STAGGER_MILLIS
import com.saturne.cut.ui.components.battle.effects.PIRACY_MILLIS
import com.saturne.cut.ui.components.battle.effects.PiracyUi
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_MILLIS
import com.saturne.cut.ui.components.battle.effects.SATIRE_MILLIS
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_LAND_MS
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_BOOST_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_RESUME_MILLIS
import com.saturne.cut.ui.components.battle.effects.DeadlyPlan
import com.saturne.cut.ui.components.battle.effects.deadlyPlan
import com.saturne.cut.ui.components.battle.LOBBY_CENTER
import com.saturne.cut.ui.components.battle.LOBBY_SEAT_BASE
import com.saturne.cut.ui.components.battle.lobbySeat
import com.saturne.cut.ui.components.battle.effects.deadlyTotalMs
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.FigurineSpawn
import com.saturne.cut.ui.components.battle.effects.INTERMISSION_MILLIS
import com.saturne.cut.ui.components.battle.effects.INTERMISSION_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.IntermissionUi
import com.saturne.cut.ui.components.battle.effects.REMAKE_MILLIS
import com.saturne.cut.ui.components.battle.effects.REMAKE_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.RemakeUi
import com.saturne.cut.ui.components.battle.effects.ReplacedSeat
import com.saturne.cut.ui.components.battle.effects.UNDERSTUDY_LAND_MILLIS
import com.saturne.cut.ui.components.battle.effects.UNDERSTUDY_MILLIS
import com.saturne.cut.ui.components.battle.effects.UnderstudyUi
import com.saturne.cut.ui.components.battle.effects.RevivedSeat
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.effects.INFILTRATION_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_SHIELD_MS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TrickMove
import com.saturne.cut.ui.components.battle.effects.pandoraArrivalMillis
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.CardBoost
import com.saturne.cut.ui.screens.battle.CardFx
import com.saturne.cut.ui.screens.battle.CombatFrame
import com.saturne.cut.ui.screens.battle.handFace
import com.saturne.cut.ui.screens.battle.mythicDetail
import com.saturne.cut.ui.screens.battle.roomsUi

/**
 * Prépare le déroulé visuel d'un tour : le moteur résout tout d'un coup (les deux attaques d'une salle sont calculées
 * ensemble sur l'état de début de combat), l'écran le montre en images fixes du plateau, dans cet ordre :
 * 1. la révélation des cartes posées ;
 * 2. la présentation de chaque mythique qui apparaît pour la première fois (voir [MythicIntroUi] : l'image attend le toucher du joueur), celles sans
 *    capacité à la révélation d'abord ; puis, capacité par capacité, la présentation de sa carte suivie de ses effets : bonus, jetons, déplacements,
 *    dégâts, flops. Une Cassette retrouvée adverse n'est présentée qu'à la fin du tour où elle se dévoile ;
 * 3. puis TOUTES les salles, une par une (1, 2, 3), même sans combat. Pour chacune : l'annonce de la salle, l'attaque de
 *    l'adversaire (dégâts sur nos cartes), notre attaque (dégâts sur ses cartes), puis les flops. Une étape vide est sautée.
 * Acte I (pas de combat) : la révélation et les capacités.
 * Un effet de salle ([RoomTriggered]) a son image, la salle mise en avant : avec les capacités (pose, dégâts), après les
 * combats (Rappel), ou à l'ouverture du tour, après son annonce (voir [buildOpening]).
 * PUR et sans règle : chaque image applique des FAITS déjà décidés par le moteur (poses, dégâts, flops).
 * Une carte tombée à 0 par la première attaque n'est marquée flop qu'après les deux (elle attaque quand même).
 */
object CombatSequenceBuilder {
    /** Durées d'affichage de chaque étape, à ajuster au ressenti. */
    const val REVEAL_MILLIS = 1200L
    /** Révélation d'une mythique : le temps de l'embrasement (flash, ondes de choc, braises). */
    const val REVEAL_MYTHIC_MILLIS = 2200L
    /** Effets d'une capacité sur le plateau, après la présentation de sa carte. */
    const val ABILITY_EFFECT_MILLIS = 1600L
    /** Effets d'une capacité qui a son animation sur mesure (voir [sceneOf]) : le temps de la voir en entier. */
    const val ABILITY_SCENE_MILLIS = 2600L
    /** Temps figé : la pluie de code, puis l'onde qui fige la salle, puis la légende. */
    const val FREEZE_SCENE_MILLIS = 4600L
    /** Porte fermée : les chaînes se croisent et le cadenas claque, dans une ambiance noir et blanc. */
    const val CHAINS_SCENE_MILLIS = 3400L
    /** Pioche par capacité : un temps d'arrivée par carte, pour voir chacune entrer dans la main. */
    const val DRAW_BASE_MILLIS = 900L
    const val DRAW_PER_CARD_MILLIS = 130L
    const val ROOM_INTRO_MILLIS = 1200L
    const val ATTACK_MILLIS = 2000L
    const val FLOP_MILLIS = 1200L
    const val ROOM_EFFECT_MILLIS = 1600L
    /** Reboot : retour de la main dans la pioche, un temps par carte (le décalage entre deux départs vient de la main). */
    const val RETURN_BASE_MILLIS = 600L
    const val RETURN_PER_CARD_MILLIS = 90L
    /** Entracte : le rideau, puis un temps pour voir les cartes à leur nouvelle place. */
    const val INTERMISSION_FRAME_MILLIS = INTERMISSION_MILLIS + 300L
    /** Remake : le faisceau, le clap et le retour, puis un temps pour lire la carte revenue. */
    const val REMAKE_FRAME_MILLIS = REMAKE_MILLIS + 400L
    /** Doublure : l'affiche arrachée et l'arrivée de la remplaçante, puis un temps pour la lire. */
    const val UNDERSTUDY_FRAME_MILLIS = UNDERSTUDY_MILLIS + 300L

    /** Le bonus que Choisis ton histoire a donné, lu sur le gain constaté : de l'ATK, sinon des PV (le choix par défaut) ; null s'il n'y a rien à montrer. */
    internal fun bandersnatchChoice(boost: CardBoost?): StatChoice? = when {
        boost == null -> null
        boost.atk > 0 -> StatChoice.ATK
        boost.pv > 0 -> StatChoice.PV
        else -> null
    }

    /** Applique poses, effets de capacités, dégâts et flops de [events] (jusqu'au prochain [TurnStarted]) sur [state]. */
    fun apply(state: BattleState, events: List<BattleEvent>, hands: BattleState = state): BattleState {
        var st = state
        for (e in events) {
            if (e is TurnStarted) break
            st = applyOne(st, hands, e)
        }
        return st
    }

    private fun applyOne(st: BattleState, hands: BattleState, e: BattleEvent): BattleState = when (e) {
        is CardPlaced -> {
            val card = hands.player(e.side).hand.first { it.instanceId == e.instanceId }
            // Au siège annoncé par le moteur : le dernier, ou celui d'un flop que [CardRemoved] vient de libérer
            st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
                seats.toMutableList().also { it.add(minOf(e.seat, it.size), SeatedCard(card, placedTurn = hands.turn)) }
            })
        }
        is DamageDealt -> st.copy(rooms = update(st.rooms, e.roomIndex, e.attacker.opponent) { seats ->
            seats.map { if (it.card.instanceId == e.targetInstanceId) it.copy(damage = it.damage + e.amount) else it }
        })
        is CardFlopped -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(flopped = true) else it }
        })
        is SeatModified -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(atkMod = e.atkMod, pvMod = e.pvMod) else it }
        })
        is CardMoved -> {
            val seat = st.rooms.first { it.index == e.fromRoom }.seats(e.side).firstOrNull { it.card.instanceId == e.instanceId }
            if (seat == null) st else st.copy(
                rooms = update(update(st.rooms, e.fromRoom, e.side) { seats -> seats.filter { it.card.instanceId != e.instanceId } }, e.toRoom, e.side) { it + seat },
            )
        }
        is CardRemoved -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats -> seats.filter { it.card.instanceId != e.instanceId } })
        is CardRevived -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(flopped = false, damage = e.damage) else it }
        })
        is TokenCreated -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) {
            it + SeatedCard(e.card, flopped = e.flopped, placedTurn = hands.turn)
        })
        is GlobalBonusChanged -> st.withPlayer(e.side, st.player(e.side).copy(globalAtkBonus = e.atk, globalPvBonus = e.pv))
        else -> st
    }

    private fun update(rooms: List<RoomState>, index: Int, side: Side, f: (List<SeatedCard>) -> List<SeatedCard>): List<RoomState> =
        rooms.map { if (it.index == index) it.withSeats(side, f(it.seats(side))) else it }

    /** Vrai si l'événement change ce qu'on voit sur le plateau (énergie, pioche et information n'y changent rien : l'annonce suffit). */
    private fun changesBoard(e: BattleEvent) =
        e is SeatModified || e is DamageDealt || e is CardFlopped || e is TokenCreated || e is CardMoved || e is GlobalBonusChanged || e is AbilityFizzled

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
    private fun visibleBoosts(boosts: Map<Int, CardBoost>, previous: BattleState, current: BattleState, config: BattleConfig): Map<Int, CardBoost> {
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
    private fun sceneOf(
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
    private fun spawnsOf(trigger: AbilityTriggered, g: List<BattleEvent>, current: BattleState, config: BattleConfig): List<FigurineSpawn>? {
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
    private fun trickOf(g: List<BattleEvent>, previous: BattleState, current: BattleState, config: BattleConfig): TrickMove? {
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
    private fun deadlyPlanOf(rooms: List<RoomUi>, flop: CardFlopped): DeadlyPlan? {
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
    private fun seenOf(trigger: AbilityTriggered, g: List<BattleEvent>, before: BattleState, resolution: List<BattleEvent>): SeenCard? {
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
    private fun donutDelays(boosts: Map<Int, CardBoost>, state: BattleState): Map<Int, Int> = boosts.keys.associateWith { id ->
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
    private fun waveDelays(boosts: Map<Int, CardBoost>, state: BattleState): Map<Int, Int> = boosts.keys.associateWith { id ->
        val room = state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.instanceId == id } } }
        if (room == null) 0 else pandoraArrivalMillis((room.index + 0.5f) / state.rooms.size)
    }

    /** Matrix posée ce tour-ci et encore en vie : c'est elle qui fige sa salle. */
    private fun isFreezer(seat: SeatedCard, turn: Int) =
        (seat.card.def as? FilmDef)?.ability == MythicAbility.TEMPS_FIGE && seat.placedTurn == turn && !seat.flopped

    /**
     * [before] : état avant résolution (mains comprises). [events] : résolution puis tour suivant ([TurnStarted] les sépare).
     * Vide si rien ne bouge : l'écran passe alors directement au tour suivant.
     */
    fun build(before: BattleState, events: List<BattleEvent>, config: BattleConfig): List<CombatFrame> {
        val resolution = events.takeWhile { it !is TurnStarted }
        val frames = ArrayList<CombatFrame>()
        // Aucune salle au combat avant l'Acte II : seule la révélation se voit. Séance de Minuit rouvre le défilé des salles.
        val noCombat = before.turn < config.combatStartTurn &&
            before.rooms.none { before.turn >= config.combatStartTurnFor(it.activeEffect) }

        // Phase des capacités : entre la révélation et les premières auras
        val start = resolution.indexOfFirst { it is CardsRevealed } + 1
        val end = (start until resolution.size).firstOrNull {
            val e = resolution[it]
            e is AuraComputed || e is CombatSkipped || (e is RoomTriggered && e.effect == RoomEffect.RECALL)
        } ?: resolution.size
        val segment = resolution.subList(start, end)
        // Les flops de cette phase sont montrés avec la capacité (ou la salle), jamais une seconde fois dans la salle
        val abilityFlops = if (segment.any { it is AbilityTriggered || it is RoomTriggered }) {
            segment.filterIsInstance<CardFlopped>().mapTo(HashSet()) { it.instanceId }
        } else emptySet()

        // Révélation (les flops à la pose, comme une salle interdite, se voient dès la révélation en Acte I)
        val revealEvents = resolution.filter { it is CardPlaced || it is CardRemoved || (noCombat && it is CardFlopped && it.instanceId !in abilityFlops) }
        // Cinéma Ambulant : les déplacements des deux camps précèdent les poses, chaque carte vole jusqu'à son siège
        val travels = resolution.takeWhile { it !is CardsRevealed }.filterIsInstance<CardMoved>()
        val arrived = apply(before, travels, before)
        if (travels.isNotEmpty()) frames.add(travelFrame(before, arrived, travels, config))
        var current = apply(arrived, revealEvents, before)
        // Cartes piochées par une capacité : la main affichée les ajoute une capacité après l'autre, au lieu de les montrer dès le début
        val drawsCards = resolution.any { it is CardDrawn && it.side == Side.A }
        val playedIds = resolution.filterIsInstance<CardPlaced>().filter { it.side == Side.A }.mapTo(HashSet()) { it.instanceId }
        var handCards = before.playerA.hand.filter { it.instanceId !in playedIds }
        fun handFaces(): List<CardFaceUi>? = if (drawsCards) handCards.map(::handFace) else null
        // Mythiques révélées (hors Cassette cachée, dont l'identité reste secrète) : embrasement, et la révélation dure plus longtemps
        val ignited = resolution.filterIsInstance<CardPlaced>().mapNotNull { p ->
            val card = before.player(p.side).hand.firstOrNull { it.instanceId == p.instanceId } ?: return@mapNotNull null
            val seat = current.rooms.first { it.index == p.roomIndex }.seats(p.side).firstOrNull { it.card.instanceId == p.instanceId }
            p.instanceId.takeIf { card.def.rarity == CardRarity.MYTHIC && (seat == null || p.side == Side.A || !PlayerView.isCassetteHidden(before.turn, seat)) }
        }.toSet()
        if (revealEvents.isNotEmpty()) {
            var revealed = roomsUi(current, config, fx = CardFx(ignited = ignited))
            var hold = if (ignited.isEmpty()) REVEAL_MILLIS else REVEAL_MYTHIC_MILLIS
            val replacements = replacementsOf(resolution)
            if (replacements.isNotEmpty()) {
                revealed = tearingOff(roomsUi(before, config), revealed, replacements)
                hold = maxOf(hold, UNDERSTUDY_FRAME_MILLIS)
            }
            frames.add(
                CombatFrame(
                    revealed, hold,
                    hand = handFaces(), ignite = ignited.isNotEmpty(),
                ),
            )
        }

        // Mythiques déjà présentées lors d'un tour précédent (une Cassette adverse encore cachée ne l'a pas été)
        val presented = HashSet<String>()
        for (room in before.rooms) for (side in Side.entries) for (seat in room.seats(side)) {
            if (side == Side.A || !PlayerView.isCassetteHidden(before.turn, seat)) presented += seat.card.def.id
        }
        /** Ajoute la présentation de la carte [instanceId], vue sur le plateau au tour [turn], si c'est sa première apparition visible. */
        fun introduce(instanceId: Int, turn: Int = before.turn) {
            for (room in current.rooms) for (side in Side.entries) {
                val index = room.seats(side).indexOfFirst { it.card.instanceId == instanceId }
                if (index < 0) continue
                val seat = room.seats(side)[index]
                val def = seat.card.def as? FilmDef ?: return
                val ability = def.ability ?: return
                if (side == Side.B && PlayerView.isCassetteHidden(turn, seat)) return
                if (!presented.add(def.id)) return
                val rooms = roomsUi(current.copy(turn = turn), config, fx = CardFx(staged = instanceId))
                val shownRoom = rooms.first { it.index == room.index }
                val face = (if (side == Side.A) shownRoom.mySlots else shownRoom.theirSlots)[index] ?: return
                frames.add(
                    CombatFrame(
                        rooms, MYTHIC_INTRO_ENTRY_MS + MYTHIC_INTRO_HOLD_MS, hand = handFaces(),
                        intro = MythicIntroUi(face.copy(onStage = false), def.mythicTitle ?: ability.label, ability.text, side == Side.A),
                    ),
                )
                return
            }
        }
        val triggered = segment.filterIsInstance<AbilityTriggered>().mapTo(HashSet()) { it.instanceId }
        for (p in resolution.filterIsInstance<CardPlaced>()) if (p.instanceId !in triggered) introduce(p.instanceId)

        // Une image par capacité déclenchée, avec tout ce qu'elle provoque
        val groups = ArrayList<List<BattleEvent>>()
        var group: MutableList<BattleEvent>? = null
        for (e in segment) {
            if (e is AbilityTriggered || e is RoomTriggered) { group = mutableListOf(e); groups += group } else group?.add(e)
        }
        /** Ajoute à la main affichée les cartes que [g] nous fait piocher, avec leur image d'arrivée. */
        fun drawnBy(g: List<BattleEvent>): Set<String> {
            val pool = before.playerA.deck + before.playerA.hand
            val drawn = g.filterIsInstance<CardDrawn>().filter { it.side == Side.A }.mapNotNull { d -> pool.firstOrNull { it.instanceId == d.instanceId } }
            handCards = handCards + drawn
            return drawn.mapTo(HashSet()) { it.instanceId.toString() }
        }
        /** Image d'un effet de salle : les dégâts et les flops de [g] et les cartes qu'il fait piocher. */
        fun roomStep(g: List<BattleEvent>) {
            val trigger = g.first() as RoomTriggered
            current = apply(current, g, before)
            val hits = HashMap<Int, Int>()
            g.filterIsInstance<DamageDealt>().forEach { if (it.amount > 0) hits[it.targetInstanceId] = (hits[it.targetInstanceId] ?: 0) + it.amount }
            val drawn = drawnBy(g)
            frames.add(
                CombatFrame(
                    roomsUi(current, config, hits = hits), maxOf(ROOM_EFFECT_MILLIS, DRAW_BASE_MILLIS + DRAW_PER_CARD_MILLIS * drawn.size),
                    focusRoom = trigger.roomIndex, damage = hits.values.sum(), hand = handFaces(), drawn = drawn, roomEffect = true,
                ),
            )
        }
        for (g in groups) {
            if (g.first() is RoomTriggered) {
                roomStep(g)
                continue
            }
            val trigger = g.first() as AbilityTriggered
            introduce(trigger.instanceId)
            val previous = current
            current = apply(current, g, before)
            val hits = HashMap<Int, Int>()
            g.filterIsInstance<DamageDealt>().forEach { if (it.amount > 0) hits[it.targetInstanceId] = (hits[it.targetInstanceId] ?: 0) + it.amount }
            val boosts = visibleBoosts(boostsOf(previous, current, g), previous, current, config)
            val flop = g.filterIsInstance<CardFlopped>().firstOrNull()
            val deadlyPlan = if (trigger.ability == MythicAbility.JEU_MORTEL && flop != null) deadlyPlanOf(roomsUi(previous, config), flop) else null
            val trick = if (trigger.ability == MythicAbility.TRUCAGE || trigger.ability == MythicAbility.RACCORD_INVISIBLE) trickOf(g, previous, current, config) else null
            val seenCard = seenOf(trigger, g, before, resolution)
            val spawns = spawnsOf(trigger, g, current, config)
            // Raccord invisible : la corde part de La Corde, dont on lit le siège sur le plateau d'avant le déplacement
            val originSeat = previous.rooms.firstOrNull { it.index == trigger.roomIndex }?.seats(trigger.side)
                ?.indexOfFirst { it.card.instanceId == trigger.instanceId }?.coerceAtLeast(0) ?: 0
            val originPlace = placeOf(previous, trigger.roomIndex, trigger.side, originSeat)
            val scene = sceneOf(
                trigger, hasHits = hits.isNotEmpty(), hasBoosts = boosts.isNotEmpty(), deadly = deadlyPlan, flopRoom = flop?.roomIndex,
                roomCount = before.rooms.size, trick = trick, seen = seenCard, originSeat = originPlace, spawns = spawns,
                choice = if (trigger.ability == MythicAbility.CHOISIS_TON_HISTOIRE) bandersnatchChoice(boosts[trigger.instanceId]) else null,
            )
            val deadly = deadlyPlan != null
            val fx = CardFx(
                boosts = boosts,
                boostDelays = when (scene?.ability) {
                    MythicAbility.VAGUE_3D -> waveDelays(boosts, current)
                    // Satire : l'ATK de chaque carte tombe à l'instant où le donut géant roule dessus
                    MythicAbility.SATIRE -> donutDelays(boosts, current)
                    // Bandersnatch : le bonus de la carte apparaît quand le chemin gardé la touche
                    MythicAbility.CHOISIS_TON_HISTOIRE -> boosts.keys.associateWith { BANDERSNATCH_LAND_MS }
                    else -> emptyMap()
                },
                spotlight = trigger.instanceId,
                spawned = g.filterIsInstance<TokenCreated>().mapTo(HashSet()) { it.card.instanceId },
                moved = g.filterIsInstance<CardMoved>().associate { it.instanceId to it.fromRoom - it.toRoom },
            )
            // Jeu mortel : la scène montre la carte encore debout (verrouillée puis brisée), le flop vient à l'image suivante
            val rooms = if (deadlyPlan != null && flop != null) {
                roomsUi(previous, config, fx = CardFx(eliminated = mapOf(flop.instanceId to deadlyPlan.shootMs)))
                    .map { if (it.index == flop.roomIndex) it.copy(deadly = deadlyPlan) else it }
            } else if (trick != null) {
                // Trucage : la scène joue sur le plateau d'avant, le siège de la carte visée vide (c'est la scène qui la dessine, puis la dépose ailleurs)
                withoutTrickCard(roomsUi(previous, config), trick)
            } else if (spawns != null) {
                // Produits dérivés, Infiltration : la scène joue sur le plateau d'avant, les sièges des jetons vides (c'est la scène qui les amène)
                roomsUi(previous, config)
            } else roomsUi(current, config, hits = hits, fx = fx)
            // Les effets sur le plateau, seulement s'il y en a à voir
            if (g.any(::changesBoard) || seenCard != null) {
                frames.add(
                    CombatFrame(
                        rooms, if (deadlyPlan != null) deadlyTotalMs(deadlyPlan.shootMs).toLong() else if (scene?.ability == MythicAbility.PREMIERS_MOTS) PREMIERS_MOTS_MILLIS.toLong() else if (scene?.ability == MythicAbility.SATIRE) SATIRE_MILLIS.toLong() else if (scene?.ability == MythicAbility.CHOISIS_TON_HISTOIRE) BANDERSNATCH_MILLIS.toLong() else if (spawns != null) (if (trigger.ability == MythicAbility.INFILTRATION) INFILTRATION_MILLIS else if (spawns.isEmpty()) PRODUITS_FIZZLE_MILLIS else PRODUITS_MILLIS).toLong() else if (trick != null) trickMillis(trigger.ability, trick) else if (scene != null) ABILITY_SCENE_MILLIS else ABILITY_EFFECT_MILLIS,
                        focusRoom = trigger.roomIndex, damage = hits.values.sum(), hand = handFaces(), scene = scene,
                    ),
                )
                // Trucage, Raccord invisible : la scène pose la carte avec ses anciens chiffres, le malus ou le bonus s'affiche juste après
                if (trick != null && boosts.isNotEmpty()) {
                    frames.add(CombatFrame(roomsUi(current, config, fx = CardFx(boosts = boosts)), ABILITY_EFFECT_MILLIS, focusRoom = trick.toRoom, hand = handFaces()))
                }
                if (deadly) {
                    frames.add(CombatFrame(roomsUi(current, config, hits = hits, fx = fx), FLOP_MILLIS, focusRoom = trigger.roomIndex, hand = handFaces()))
                }
            }
            // Pioche : les cartes arrivent dans la main l'une après l'autre, avant de passer à la suite
            val drawn = drawnBy(g)
            if (drawn.isNotEmpty()) {
                frames.add(CombatFrame(roomsUi(current, config), DRAW_BASE_MILLIS + DRAW_PER_CARD_MILLIS * drawn.size, hand = handFaces(), drawn = drawn))
            }
        }
        // Rappel : après les combats, une image par salle concernée
        val recalls = ArrayList<MutableList<BattleEvent>>()
        for (e in resolution.subList(end, resolution.size)) {
            if (e is RoomTriggered) recalls += mutableListOf<BattleEvent>(e) else if (e is CardDrawn) recalls.lastOrNull()?.add(e)
        }

        // Porte fermée : une Psychose révélée ce tour-ci ferme sa salle dès le tour suivant. Les chaînes se posent maintenant (une image
        // par Psychose) et restent sur la salle pour toutes les images qui suivent.
        val closedRooms = HashSet<Int>()
        for (p in resolution.filterIsInstance<CardPlaced>()) {
            val seat = current.rooms.firstOrNull { it.index == p.roomIndex }?.seats(p.side)?.firstOrNull { it.card.instanceId == p.instanceId } ?: continue
            if ((seat.card.def as? FilmDef)?.ability != MythicAbility.PORTE_FERMEE || seat.flopped) continue
            closedRooms += p.roomIndex
            frames.add(
                CombatFrame(
                    withChains(roomsUi(current, config), closedRooms, closing = p.roomIndex), CHAINS_SCENE_MILLIS, focusRoom = p.roomIndex,
                    hand = handFaces(), scene = AbilityScene(MythicAbility.PORTE_FERMEE, p.side == Side.A, p.roomIndex, before.rooms.size),
                ),
            )
        }
        val chainsFrom = frames.size
        frames += cliffhangerFrames(before.turn, resume = false, current, config, ::handFaces)
        // Sans pellicule : le champ de force ne se voit qu'à partir de la scène qui le déploie, jamais dans les images d'avant
        val shieldFrom = frames.size
        val shielded = ArrayList<String>()
        frames += sansPelliculeFrames(before, current, config, ::handFaces, shielded)
        if (shielded.isNotEmpty()) for (i in 0 until shieldFrom) frames[i] = frames[i].copy(rooms = withoutShield(frames[i].rooms, shielded))
        fun finish(): List<CombatFrame> {
            // Cassette retrouvée adverse : elle se dévoile à la fin de son dernier tour caché, c'est là qu'on la présente
            if (before.turn == PlayerView.CASSETTE_HIDDEN_UNTIL_TURN) {
                current.rooms.flatMap { it.seatsB }.filter { PlayerView.isCassetteHidden(before.turn, it) }
                    .forEach { introduce(it.card.instanceId, turn = before.turn + 1) }
            }
            // Ouverture du tour suivant : un Cliffhanger posé ce tour-ci y multiplie son ATK
            events.filterIsInstance<TurnStarted>().firstOrNull()?.let {
                frames += cliffhangerFrames(it.turn, resume = true, current, config, ::handFaces)
            }
            return if (closedRooms.isEmpty()) frames else frames.mapIndexed { i, f -> if (i >= chainsFrom) f.copy(rooms = withChains(f.rooms, closedRooms)) else f }
        }
        if (noCombat) {
            recalls.forEach(::roomStep)
            return finish()
        }

        for (room in before.rooms.map { it.index }.sorted()) {
            fun step(events: List<BattleEvent>, hold: Long, attack: RoomAttack, hits: Boolean) {
                current = apply(current, events, before)
                val hitMap = HashMap<Int, Int>()
                if (hits) events.filterIsInstance<DamageDealt>().forEach { if (it.amount > 0) hitMap[it.targetInstanceId] = (hitMap[it.targetInstanceId] ?: 0) + it.amount }
                frames.add(CombatFrame(roomsUi(current, config, hits = hitMap), hold, focusRoom = room, attack = attack, damage = hitMap.values.sum(), hand = handFaces()))
            }
            // Annonce de la salle, même sans rien à y voir : on montre l'ordre 1, 2, 3.
            // Une salle figée par Temps figé n'a pas de combat : son annonce devient l'animation du gel.
            val frozenRoom = current.rooms.first { it.index == room }.takeIf {
                resolution.any { e -> e is CombatSkipped && e.roomIndex == room && e.reason == CombatSkipReason.TEMPS_FIGE }
            }
            if (frozenRoom != null) {
                val freezerSide = if (frozenRoom.seatsA.any { isFreezer(it, before.turn) }) Side.A else Side.B
                val ids = (frozenRoom.seatsA + frozenRoom.seatsB).mapTo(HashSet()) { it.card.instanceId }
                frames.add(
                    CombatFrame(
                        roomsUi(current, config, fx = CardFx(frozen = ids)), FREEZE_SCENE_MILLIS, focusRoom = room, hand = handFaces(),
                        scene = AbilityScene(MythicAbility.TEMPS_FIGE, freezerSide == Side.A, room, before.rooms.size),
                    ),
                )
            } else step(emptyList(), ROOM_INTRO_MILLIS, RoomAttack.NONE, hits = false)
            val damage = resolution.filterIsInstance<DamageDealt>().filter { it.roomIndex == room && it.source == null }
            val theirs = damage.filter { it.attacker == Side.B }
            val mine = damage.filter { it.attacker == Side.A }
            if (theirs.isNotEmpty()) step(theirs, ATTACK_MILLIS, RoomAttack.THEIRS, hits = true)
            if (mine.isNotEmpty()) step(mine, ATTACK_MILLIS, RoomAttack.MINE, hits = true)
            val flops = resolution.filterIsInstance<CardFlopped>().filter { it.roomIndex == room && it.instanceId !in abilityFlops }
            if (flops.isNotEmpty()) step(flops, FLOP_MILLIS, RoomAttack.NONE, hits = false)
        }
        recalls.forEach(::roomStep)
        return finish()
    }

    /**
     * Effets de salle de l'ouverture d'un tour, joués après son annonce. [held] : l'état d'avant l'ouverture, [state] : le
     * tour ouvert, [events] : les événements de l'ouverture (à partir de [TurnStarted]). La pioche normale du tour est déjà
     * dans la main ; les cartes, jetons, déplacements et l'énergie donnés par une salle arrivent un effet après l'autre.
     * Vide si aucune salle n'agit.
     */
    fun buildOpening(held: BattleState, state: BattleState, events: List<BattleEvent>, config: BattleConfig): List<CombatFrame> {
        // Un groupe par effet de salle ; l'énergie du camp ([EnergySet]) clôt le dernier, la pioche normale n'en fait pas partie
        val groups = ArrayList<List<BattleEvent>>()
        var group: MutableList<BattleEvent>? = null
        for (e in events) {
            if (e is RoomTriggered) { group = mutableListOf(e); groups += group }
            else if (e is EnergySet) group = null
            else group?.add(e)
        }
        if (groups.isEmpty()) return emptyList()
        fun energyOf(trigger: RoomTriggered): Int = when {
            trigger.side != Side.A -> 0
            trigger.effect == RoomEffect.VIP -> config.roomValues.vipEnergy
            trigger.effect == RoomEffect.POPCORN_BAR -> config.roomValues.popcornEnergy
            else -> 0
        }
        val waiting = groups.flatten().filterIsInstance<CardDrawn>().filter { it.side == Side.A }.mapTo(HashSet()) { it.instanceId }
        var energy = state.playerA.energy - groups.sumOf { energyOf(it.first() as RoomTriggered) }
        var current = state.copy(rooms = state.rooms.map { it.copy(seatsA = held.rooms[it.index].seatsA, seatsB = held.rooms[it.index].seatsB) })
        // Avant un Reboot ou un Piratage, la main est encore celle d'avant l'ouverture
        val rebootAt = groups.indexOfFirst { (it.first() as RoomTriggered).effect == RoomEffect.REBOOT }
        val handChangeAt = groups.indexOfFirst { (it.first() as RoomTriggered).effect.let { e -> e == RoomEffect.REBOOT || e == RoomEffect.PIRACY } }
        return groups.flatMapIndexed { index, g ->
            val trigger = g.first() as RoomTriggered
            if (index == rebootAt) return@flatMapIndexed rebootFrames(held, state, roomsUi(current, config), trigger.roomIndex, energy)
            if (trigger.effect == RoomEffect.PIRACY) {
                return@flatMapIndexed listOf(piracyFrame(held, state, g, roomsUi(current, config), trigger.roomIndex, energy))
            }
            val previous = current
            current = apply(current, g, state)
            val drawn = g.filterIsInstance<CardDrawn>().filter { it.side == Side.A }.map { it.instanceId }
            waiting.removeAll(drawn.toSet())
            energy += energyOf(trigger)
            val fx = CardFx(
                spawned = g.filterIsInstance<TokenCreated>().mapTo(HashSet()) { it.card.instanceId },
                moved = g.filterIsInstance<CardMoved>().associate { it.instanceId to it.fromRoom - it.toRoom },
            )
            var rooms = roomsUi(current, config, fx = fx)
            var hold = maxOf(ROOM_EFFECT_MILLIS, DRAW_BASE_MILLIS + DRAW_PER_CARD_MILLIS * drawn.size)
            if (trigger.effect == RoomEffect.INTERMISSION) {
                rooms = behindCurtain(roomsUi(previous, config), rooms, trigger.roomIndex)
                hold = INTERMISSION_FRAME_MILLIS
            }
            if (trigger.effect == RoomEffect.SCRIPT_LEAK) {
                hold = maxOf(hold, DRAW_BASE_MILLIS + OPPONENT_STAGGER_MILLIS * state.playerB.hand.size)
            }
            if (trigger.effect == RoomEffect.REMAKE) {
                val revived = g.filterIsInstance<CardRevived>().mapTo(HashSet()) { it.instanceId.toString() }
                rooms = underClap(roomsUi(previous, config), rooms, trigger.roomIndex, revived)
                hold = REMAKE_FRAME_MILLIS
            }
            val hand = if (index < handChangeAt) held.playerA.hand else state.playerA.hand.filter { it.instanceId !in waiting }
            listOf(
                CombatFrame(
                    rooms, hold, focusRoom = trigger.roomIndex, hand = hand.map(::handFace),
                    drawn = drawn.mapTo(HashSet()) { it.toString() }, roomEffect = true, energy = energy,
                ),
            )
        }
    }

    /**
     * Piratage : la main sans la carte prise, avec la carte volée à la fin (la pioche du tour arrive ensuite), et les deux
     * cartes que l'animation fait changer de camp.
     */
    private fun piracyFrame(
        held: BattleState, state: BattleState, events: List<BattleEvent>, rooms: List<RoomUi>, roomIndex: Int, energy: Int,
    ): CombatFrame {
        val stolen = events.filterIsInstance<CardStolen>()
        fun card(from: Side) = stolen.firstOrNull { it.from == from }
            ?.let { e -> held.player(from).hand.first { it.instanceId == e.instanceId } }
        val lost = card(Side.A)
        val gained = card(Side.B)
        val hand = held.playerA.hand.filter { it.instanceId != lost?.instanceId } + listOfNotNull(gained)
        return CombatFrame(
            rooms, PIRACY_MILLIS + 300L, focusRoom = roomIndex, hand = hand.map(::handFace), roomEffect = true, energy = energy,
            piracy = PiracyUi(lost?.let(::handFace), gained?.let(::handFace)),
        )
    }

    /**
     * Reboot : d'abord la main d'avant repart dans la pioche, carte par carte, puis la nouvelle main (pioche du tour comprise)
     * arrive comme une pioche. Rien à montrer si votre main était vide.
     */
    private fun rebootFrames(held: BattleState, state: BattleState, rooms: List<RoomUi>, roomIndex: Int, energy: Int): List<CombatFrame> {
        val old = held.playerA.hand.map(::handFace)
        if (old.isEmpty()) return emptyList()
        val new = state.playerA.hand.map(::handFace)
        return listOf(
            CombatFrame(
                rooms, RETURN_BASE_MILLIS + RETURN_PER_CARD_MILLIS * old.size, focusRoom = roomIndex, hand = old,
                returning = old.mapTo(HashSet()) { it.id }, roomEffect = true, energy = energy,
            ),
            CombatFrame(
                rooms, DRAW_BASE_MILLIS + DRAW_PER_CARD_MILLIS * new.size, focusRoom = roomIndex, hand = new,
                drawn = new.mapTo(HashSet()) { it.id }, roomEffect = true, energy = energy,
            ),
        )
    }

    /**
     * Entracte : la salle garde ses cartes d'avant jusqu'à ce que le rideau soit fermé, ses totaux compris (The Room retirée
     * change les stats). [before] et [after] : le plateau de part et d'autre du retrait.
     */
    private fun behindCurtain(before: List<RoomUi>, after: List<RoomUi>, roomIndex: Int): List<RoomUi> = after.map { room ->
        if (room.index != roomIndex) return@map room
        val old = before.first { it.index == roomIndex }
        room.copy(
            intermission = IntermissionUi(theirSlotsBefore = old.theirSlots, mySlotsBefore = old.mySlots),
            totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = INTERMISSION_SWAP_MILLIS),
        )
    }

    private fun travelFrame(before: BattleState, arrived: BattleState, travels: List<CardMoved>, config: BattleConfig): CombatFrame {
        fun seatIndex(state: BattleState, room: Int, e: CardMoved) = state.rooms[room].seats(e.side).indexOfFirst { it.card.instanceId == e.instanceId }
        val rooms = roomsUi(arrived, config)
        val flying = travels.mapTo(HashSet()) { it.instanceId.toString() }
        val flights = travels.mapNotNull { e ->
            val room = rooms.first { it.index == e.toRoom }
            val mine = e.side == Side.A
            val face = (if (mine) room.mySlots else room.theirSlots).firstOrNull { it?.id == e.instanceId.toString() } ?: return@mapNotNull null
            TravelFlight(
                face, from = seatKey(e.fromRoom, mine, seatIndex(before, e.fromRoom, e)),
                to = seatKey(e.toRoom, mine, seatIndex(arrived, e.toRoom, e)),
            )
        }
        fun hide(slots: List<CardFaceUi?>) = slots.map { if (it != null && it.id in flying) it.copy(inFlight = true) else it }
        return CombatFrame(
            rooms.map { it.copy(mySlots = hide(it.mySlots), theirSlots = hide(it.theirSlots)) },
            travelMillis(flights.size), flights = flights,
        )
    }

    /** Doublure : pour chaque carte flop retirée par une pose, son identifiant et celui de la carte qui prend sa place. */
    private fun replacementsOf(resolution: List<BattleEvent>): Map<String, String> {
        val replacements = LinkedHashMap<String, String>()
        var removed: CardRemoved? = null
        for (e in resolution) when {
            e is CardRemoved -> removed = e
            e is CardPlaced && removed?.roomIndex == e.roomIndex && removed.side == e.side -> {
                replacements[removed.instanceId.toString()] = e.instanceId.toString()
                removed = null
            }
        }
        return replacements
    }

    /** Doublure : chaque salle garde la face d'avant des cartes remplacées, que l'animation arrache sous la nouvelle. */
    private fun tearingOff(before: List<RoomUi>, after: List<RoomUi>, replacements: Map<String, String>): List<RoomUi> = after.map { room ->
        val old = before.first { it.index == room.index }
        fun seats(slots: List<CardFaceUi?>, mine: Boolean) = slots.mapNotNull { face ->
            val arriving = face?.let { replacements[it.id] } ?: return@mapNotNull null
            ReplacedSeat(mine, arriving, face)
        }
        val replaced = seats(old.mySlots, mine = true) + seats(old.theirSlots, mine = false)
        if (replaced.isEmpty()) room else room.copy(
            understudy = UnderstudyUi(replaced),
            totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = UNDERSTUDY_LAND_MILLIS),
        )
    }

    /** Remake : les cartes [revived] restent flop à l'écran jusqu'au claquement du clap, les totaux de la salle aussi. */
    private fun underClap(before: List<RoomUi>, after: List<RoomUi>, roomIndex: Int, revived: Set<String>): List<RoomUi> = after.map { room ->
        if (room.index != roomIndex) return@map room
        val old = before.first { it.index == roomIndex }
        fun seats(slots: List<CardFaceUi?>, mine: Boolean) =
            slots.mapIndexedNotNull { i, card -> card?.takeIf { it.id in revived }?.let { RevivedSeat(mine, i, it) } }
        room.copy(
            remake = RemakeUi(seats(old.mySlots, mine = true) + seats(old.theirSlots, mine = false)),
            totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = REMAKE_SWAP_MILLIS),
        )
    }

    /**
     * Cliffhanger : une image par carte concernée. Le tour de son arrivée ([resume] faux, [turn] est le tour résolu), le panneau « À SUIVRE… », sans
     * changement de chiffre. À l'ouverture du tour suivant ([resume] vrai, [turn] est ce nouveau tour), l'ATK multipliée et les PV du pouvoir : la scène
     * joue à l'instant où le gain s'active, le plateau de préparation montre ensuite les mêmes valeurs. [current] : le plateau de la scène (après les
     * capacités à l'arrivée, après les combats à l'ouverture) ; la carte garde sa place pendant toute la scène.
     */
    private fun cliffhangerFrames(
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
    private fun sansPelliculeFrames(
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
    private fun withoutShield(rooms: List<RoomUi>, ids: List<String>): List<RoomUi> = rooms.map { r ->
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
    private fun trickMillis(ability: MythicAbility, trick: TrickMove): Long = when {
        ability == MythicAbility.RACCORD_INVISIBLE -> if (trick.toRoom != null) RACCORD_MILLIS else RACCORD_FIZZLE_MILLIS
        trick.toRoom != null -> TRUCAGE_MILLIS
        else -> TRUCAGE_FIZZLE_MILLIS
    }.toLong()

    /** Le plateau de la scène de Trucage : le siège de la carte visée est vide, les autres cartes gardent leur place. */
    internal fun withoutTrickCard(rooms: List<RoomUi>, trick: TrickMove): List<RoomUi> = rooms.map { room ->
        if (room.index != trick.fromRoom) room
        else if (trick.inTopGrid) room.copy(theirSlots = room.theirSlots.map { card -> if (card?.id == trick.face.id) null else card })
        else room.copy(mySlots = room.mySlots.map { card -> if (card?.id == trick.face.id) null else card })
    }

    /** Place visuelle (celle que les animations dessinent) du siège [index] : en Loge, le dé à 5 remplace la grille 2×2. */
    private fun placeOf(slots: List<CardFaceUi?>, index: Int, lobby: Boolean): Int =
        if (!lobby) index else LOBBY_SEAT_BASE + lobbySeat(slots.indexOfFirst { it?.personBonus != null }, index)

    private fun placeOf(state: BattleState, roomIndex: Int, side: Side, index: Int): Int {
        val room = state.rooms.firstOrNull { it.index == roomIndex } ?: return index
        if (room.activeEffect != RoomEffect.LOBBY) return index
        return LOBBY_SEAT_BASE + lobbySeat(room.seats(side).indexOfFirst { it.card.def is PersonDef }, index)
    }

    /** Salles fermées par une Psychose de ce tour : chaînes en place, et [closing] : la salle dont le cadenas se ferme à cet instant. */
    private fun withChains(rooms: List<RoomUi>, closed: Set<Int>, closing: Int? = null): List<RoomUi> =
        rooms.map { if (it.index in closed) it.copy(chained = true, chainsClosing = it.index == closing) else it }
}
