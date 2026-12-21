package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.AuraComputed
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDrawn
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardRevived
import com.saturne.cut.domain.battle.model.CardsRevealed
import com.saturne.cut.domain.battle.model.CombatSkipReason
import com.saturne.cut.domain.battle.model.CombatSkipped
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.EnergySet
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GlobalBonusChanged
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.SeatModified
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.domain.battle.model.TurnStarted
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.board.OPPONENT_STAGGER_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_LAND_MS
import com.saturne.cut.ui.components.battle.effects.TrickMove
import com.saturne.cut.ui.components.battle.effects.deadlyPlan
import com.saturne.cut.ui.components.battle.mythic.MYTHIC_INTRO_ENTRY_MS
import com.saturne.cut.ui.components.battle.mythic.MYTHIC_INTRO_HOLD_MS
import com.saturne.cut.ui.components.battle.mythic.MythicIntroUi
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.CardBoost
import com.saturne.cut.ui.screens.battle.CardFx
import com.saturne.cut.ui.screens.battle.CombatFrame
import com.saturne.cut.ui.screens.battle.handFace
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
        // Mythiques (embrasement) et légendaires (sacre) révélées, hors Cassette cachée dont l'identité reste
        // secrète : la révélation dure plus longtemps
        val ignited = resolution.filterIsInstance<CardPlaced>().mapNotNull { p ->
            val card = before.player(p.side).hand.firstOrNull { it.instanceId == p.instanceId } ?: return@mapNotNull null
            val seat = current.rooms.first { it.index == p.roomIndex }.seats(p.side).firstOrNull { it.card.instanceId == p.instanceId }
            p.instanceId.takeIf { card.def.rarity >= CardRarity.LEGENDARY && (seat == null || p.side == Side.A || !PlayerView.isCassetteHidden(before.turn, seat)) }
        }.toSet()
        // L'écran tremble fort pour une mythique, plus doucement pour une légendaire seule
        val mythicIgnited = ignited.any { id -> current.rooms.any { room -> Side.entries.any { side -> room.seats(side).any { it.card.instanceId == id && it.card.def.rarity == CardRarity.MYTHIC } } } }
        if (revealEvents.isNotEmpty()) {
            var revealed = roomsUi(current, config, fx = CardFx(ignited = ignited))
            val crowned = ignited.isNotEmpty() && !mythicIgnited
            var hold = when {
                mythicIgnited -> REVEAL_MYTHIC_MILLIS
                crowned -> REVEAL_LEGENDARY_MILLIS
                else -> REVEAL_MILLIS
            }
            val replacements = replacementsOf(resolution)
            if (replacements.isNotEmpty()) {
                revealed = tearingOff(roomsUi(before, config), revealed, replacements)
                hold = maxOf(hold, UNDERSTUDY_FRAME_MILLIS)
            }
            frames.add(
                CombatFrame(
                    revealed, hold,
                    hand = handFaces(), ignite = mythicIgnited, crown = crowned,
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
                        rooms, abilityHoldMillis(trigger.ability, scene, deadlyPlan, spawns, trick),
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

    /** Le plateau de la scène de Trucage : le siège de la carte visée est vide, les autres cartes gardent leur place. */
    internal fun withoutTrickCard(rooms: List<RoomUi>, trick: TrickMove): List<RoomUi> = rooms.map { room ->
        if (room.index != trick.fromRoom) room
        else if (trick.inTopGrid) room.copy(theirSlots = room.theirSlots.map { card -> if (card?.id == trick.face.id) null else card })
        else room.copy(mySlots = room.mySlots.map { card -> if (card?.id == trick.face.id) null else card })
    }

}
