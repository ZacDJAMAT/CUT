package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * État partagé du glisser-déposer entre la main et les salles. Les salles s'enregistrent via
 * [roomDropTarget] ; la main y écrit la salle survolée ; les salles lisent [hoverFor].
 * Le chemin chaud ([update], appelé à chaque événement tactile) n'alloue rien et ne revalide que si la salle survolée change.
 */
@Stable
class BattleDropState {
    var draggedCardId by mutableStateOf<String?>(null)
        private set
    private var hoveredIndex by mutableIntStateOf(-1)
    var hoverValid by mutableStateOf(false)
        private set

    /** Salle survolée, ou null. Les petits entiers sont mis en cache par la JVM : pas d'allocation. */
    val hoveredRoom: Int? get() = if (hoveredIndex >= 0) hoveredIndex else null

    private val rooms: MutableList<Bounds?> = MutableList(MAX_ROOMS) { null }
    /** Cartes flop qu'une pose peut viser (Doublure) : salle et zone de chacune. */
    private val targets = HashMap<String, Pair<Int, Bounds>>()
    /** Carte flop visée sous le doigt, ou null. */
    var hoveredTarget by mutableStateOf<String?>(null)
        private set
    private var validator: (Int, String?) -> Boolean = { _, _ -> true }
    private var slopPx = 0f

    fun registerRoom(index: Int, bounds: Bounds) { if (index in rooms.indices) rooms[index] = bounds }

    /** Une zone périmée est sans effet : une cible n'est retenue que si la pose sur elle est légale à cet instant. */
    fun registerTarget(cardId: String, roomIndex: Int, bounds: Bounds) { targets[cardId] = roomIndex to bounds }

    fun hoverFor(roomIndex: Int): DragHover =
        if (hoveredIndex != roomIndex) DragHover.NONE else if (hoverValid) DragHover.VALID else DragHover.INVALID

    /** [isValid] est créé une fois par glisser ; [slopPx] élargit les zones pour un doigt imprécis. */
    internal fun begin(cardId: String, slopPx: Float, isValid: (Int, String?) -> Boolean) {
        draggedCardId = cardId
        this.slopPx = slopPx
        validator = isValid
    }

    internal fun update(x: Float, y: Float) {
        val room = resolveDropRoom(x, y, rooms, slopPx) ?: -1
        val target = if (room < 0) null else targets.entries.firstOrNull { (id, zone) ->
            zone.first == room && zone.second.contains(x, y, 0f) && validator(room, id)
        }?.key
        if (room == hoveredIndex && target == hoveredTarget) return
        hoveredIndex = room
        hoveredTarget = target
        hoverValid = room >= 0 && validator(room, target)
    }

    /** Termine le glisser et rend la salle survolée (ou null) ; la carte visée se lit avant, dans [hoveredTarget]. */
    internal fun end(): Int? {
        val room = hoveredRoom
        draggedCardId = null; hoveredIndex = -1; hoverValid = false; hoveredTarget = null
        validator = { _, _ -> true }
        return room
    }

    private companion object { const val MAX_ROOMS = 8 }
}

/** À poser sur chaque RoomTile : enregistre sa zone (coordonnées racine) pour la résolution du dépôt. */
fun Modifier.roomDropTarget(state: BattleDropState, roomIndex: Int): Modifier =
    this.onGloballyPositioned { c: LayoutCoordinates ->
        val b = c.boundsInRoot()
        state.registerRoom(roomIndex, Bounds(b.left, b.top, b.right, b.bottom))
    }

/** À poser sur une carte flop remplaçable (Doublure) : enregistre sa zone pour le dépôt. */
fun Modifier.replaceDropTarget(state: BattleDropState, roomIndex: Int, cardId: String): Modifier =
    this.onGloballyPositioned { c: LayoutCoordinates ->
        val b = c.boundsInRoot()
        state.registerTarget(cardId, roomIndex, Bounds(b.left, b.top, b.right, b.bottom))
    }

/**
 * Place d'une carte de la main à l'écran : [bounds], son cadre au repos avant inclinaison (coordonnées racine), et [rotationDeg], l'inclinaison de
 * l'éventail. L'éventail incline la carte autour du milieu de son bord bas : [center] est donc le centre visuel de la carte inclinée, celui d'où
 * une animation doit la faire partir pour ne pas la décaler.
 */
class HandCardSpot(val bounds: Rect, val rotationDeg: Float) {
    val center: Offset = run {
        val angle = Math.toRadians(rotationDeg.toDouble())
        val halfH = bounds.height / 2f
        Offset(bounds.center.x + halfH * sin(angle).toFloat(), bounds.center.y + halfH - halfH * cos(angle).toFloat())
    }
}

/**
 * Registre des places des cartes de la main, lu par les animations qui partent de la main (Premiers mots). Ce n'est pas un état observé :
 * écrire dans le registre ne recompose rien, il est relu quand une animation commence. Les places viennent de la géométrie de l'éventail (décalage
 * de chaque carte dans sa zone) et de l'origine de la zone à l'écran, jamais d'une mesure de la carte inclinée.
 */
class HandCardSpots {
    private class Local(val left: Float, val top: Float, val width: Float, val height: Float, val rotationDeg: Float)

    private val locals = HashMap<String, Local>()
    private var originX = 0f
    private var originY = 0f

    fun reportOrigin(x: Float, y: Float) { originX = x; originY = y }

    /** Ne réalloue que si la place a changé. */
    fun report(id: String, left: Float, top: Float, width: Float, height: Float, rotationDeg: Float) {
        val old = locals[id]
        if (old == null || old.left != left || old.top != top || old.width != width || old.height != height || old.rotationDeg != rotationDeg) {
            locals[id] = Local(left, top, width, height, rotationDeg)
        }
    }

    operator fun get(id: String): HandCardSpot? = locals[id]?.let {
        HandCardSpot(Rect(originX + it.left, originY + it.top, originX + it.left + it.width, originY + it.top + it.height), it.rotationDeg)
    }
}

@Stable
private class FanCardState(enterFrom: Float = 1f) {
    /** Arrivée dans la main (pioche par capacité) : 0 = hors de la main, 1 = à sa place. */
    val enter = Animatable(enterFrom)
    var drag by mutableStateOf(Offset.Zero)
    var dragging by mutableStateOf(false)
    val lift = Animatable(0f)
    val straighten = Animatable(0f)
    var coords: LayoutCoordinates? = null
}

private const val LIFT_DP = 18f
/** Délai entre l'arrivée de deux cartes piochées. */
private const val DRAW_STAGGER_MILLIS = 450L
/** Distance (dp) d'où une carte piochée arrive : du coin haut droit, côté pioche. */
private const val DRAW_FROM_X_DP = 150f
private const val DRAW_FROM_Y_DP = -70f
private const val FAN_SIDE_MARGIN_DP = 12f

/**
 * Hauteur réservée à la main : constante pour une densité donnée, la zone ne bouge pas quand la main change.
 * Elle contient l'éventail au repos en entier (chute de l'arc et inclinaison comprises, voir [handAreaHeightDp]) : seule la carte
 * soulevée ou glissée sort de la zone, volontairement.
 */
fun handAreaHeight(density: BattleDensity) = handAreaHeightDp(density).dp

/**
 * Main en éventail. Deux façons de jouer, toujours accessibles :
 * glisser la carte sur une salle, ou toucher la carte (elle remonte) puis toucher la salle.
 * Les ATK/PV de toutes les cartes sont dessinés dans une couche au-dessus de l'éventail : jamais masqués ni superposés
 * (positions calculées par [fanStatRects], testées).
 * Ne pas mettre ce composable dans un parent qui rogne (clip) : la carte glissée doit passer sur les salles,
 * et la main doit être placée APRÈS les salles dans l'ordre de dessin.
 */
@Composable
fun HandFan(
    cards: List<CardFaceUi>,
    energyAvailable: Int,
    selectedCardId: String?,
    dropState: BattleDropState,
    canDropOn: (card: CardFaceUi, roomIndex: Int, target: String?) -> Boolean,
    onTap: (CardFaceUi) -> Unit,
    onDragStart: (CardFaceUi) -> Unit,
    onDrop: (card: CardFaceUi, roomIndex: Int, target: String?) -> Unit,
    modifier: Modifier = Modifier,
    density: BattleDensity = BattleDensity.COMFORTABLE,
    onLongPress: (CardFaceUi) -> Unit = {},
    /** Cartes qui viennent d'être piochées (capacité) : elles entrent dans la main l'une après l'autre. */
    drawn: Set<String> = emptySet(),
    /** Où chaque carte est à l'écran, pour qu'une capacité la fasse sortir de sa place exacte. */
    spots: HandCardSpots? = null,
    /** Carte sortie de la main par une capacité : invisible dans l'éventail le temps que l'animation la montre. */
    hiddenCardId: String? = null,
) {
    val motion = rememberMotionEnabled()
    val scope = rememberCoroutineScope()
    val compact = density != BattleDensity.COMFORTABLE
    val scale = density.handScale()
    val topPad = handTopPadDp(density)
    val slopPx = with(LocalDensity.current) { 24.dp.toPx() }
    val onTapS by rememberUpdatedState(onTap)
    val onDragStartS by rememberUpdatedState(onDragStart)
    val onDropS by rememberUpdatedState(onDrop)
    val onLongS by rememberUpdatedState(onLongPress)
    val canDropS by rememberUpdatedState(canDropOn)

    val pixels = LocalDensity.current
    BoxWithConstraints(
        modifier.fillMaxWidth().height(handAreaHeight(density)).onGloballyPositioned { spots?.reportOrigin(it.positionInRoot().x, it.positionInRoot().y) },
    ) {
        val fan = remember(cards.size, maxWidth, density) {
            val baseW = CardSize.HAND.widthDp * scale
            fanLayout(cards.size, maxWidth.value - 24f, baseW, arcDp = if (compact) 1.2f else 2.5f, minCardWidthDp = baseW * 0.9f)
        }
        val cardW = fan.cardWidthDp
        val cardH = cardW * CardSize.HAND.heightDp / CardSize.HAND.widthDp

        cards.forEachIndexed { i, card ->
            key(card.id) {
                val arriving = motion && card.id in drawn
                val st = remember { FanCardState(if (arriving) 0f else 1f) }
                // Carte sortie de la main par une capacité : elle s'efface (et revient) en fondu, pendant que l'animation prend le relais (ou le rend)
                val hidden = card.id == hiddenCardId
                val presence = remember { Animatable(1f) }
                LaunchedEffect(hidden) {
                    val target = if (hidden) 0f else 1f
                    if (motion) presence.animateTo(target, tween(PREMIERS_MOTS_LIFT_MS, easing = LinearEasing)) else presence.snapTo(target)
                }
                val rank = if (arriving) cards.filter { it.id in drawn }.indexOfFirst { it.id == card.id } else 0
                LaunchedEffect(arriving) {
                    if (arriving) {
                        delay((DRAW_STAGGER_MILLIS * rank).milliseconds)
                        st.enter.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow))
                    } else if (st.enter.value < 1f) st.enter.snapTo(1f) // l'image de pioche est passée : la carte est à sa place
                }
                val slot = fan.slots[i]
                // Place de la carte au repos, déduite du même décalage que [fanPlacement] : une animation peut la faire sortir de là
                if (spots != null) SideEffect {
                    with(pixels) {
                        spots.report(
                            card.id, (slot.leftDp + FAN_SIDE_MARGIN_DP).dp.roundToPx().toFloat(), (topPad + slot.dropDp).dp.roundToPx().toFloat(),
                            cardW.dp.toPx(), cardH.dp.toPx(), slot.rotationDeg,
                        )
                    }
                }
                val selected = card.id == selectedCardId
                // Coût supérieur à l'énergie : carte grisée et non glissable (le toucher reste possible)
                val tooExpensive = card.costsMoreThan(energyAvailable)
                LaunchedEffect(selected) {
                    val target = if (selected) -LIFT_DP else 0f
                    if (motion) st.lift.animateTo(target, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) else st.lift.snapTo(target)
                }
                // Couche 1 : corps de la carte (touchable)
                Box(
                    Modifier
                        .fanPlacement(slot, topPad)
                        .zIndex(if (st.dragging) 100f else if (selected) 50f else i.toFloat())
                        .pointerInput(card.id) {
                            detectTapGestures(onTap = { onTapS(card) }, onLongPress = { onLongS(card) })
                        }
                        .pointerInput(card.id, tooExpensive) {
                            if (!tooExpensive) detectDragGestures(
                                onDragStart = {
                                    st.dragging = true
                                    dropState.begin(card.id, slopPx) { room, target -> canDropS(card, room, target) }
                                    onDragStartS(card)
                                    scope.launch { if (motion) st.straighten.animateTo(1f, tween(120)) else st.straighten.snapTo(1f) }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    st.drag += amount
                                    st.coords?.localToRoot(change.position)?.let { p -> dropState.update(p.x, p.y) }
                                },
                                onDragEnd = {
                                    val target = dropState.hoveredTarget
                                    val room = dropState.end()
                                    val valid = room != null && canDropS(card, room, target)
                                    scope.launch { finishDrag(st, card, room, valid, motion) { c, r -> onDropS(c, r, target) } }
                                },
                                onDragCancel = {
                                    dropState.end()
                                    scope.launch { finishDrag(st, card, null, false, motion) { _, _ -> } }
                                },
                            )
                        }
                        .onGloballyPositioned { st.coords = it }
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            onClick("Sélectionner la carte") { onTapS(card); true }
                            onLongClick("Voir la fiche") { onLongS(card); true }
                        }
                        .fanLayer(slot, st, presence),
                ) {
                    BattleCard(
                        card, CardSize.HAND, selected = selected, dragging = st.dragging,
                        energyAvailable = energyAvailable, width = cardW.dp, statsOverlay = false,
                    )
                }
            }
        }
    }
}

private fun Modifier.fanPlacement(slot: FanSlot, topPad: Float): Modifier = this
    // 12 dp de marge de chaque côté (la largeur donnée à fanLayout est celle de l'écran moins 24 dp) : la rotation ne rogne pas la première carte
    .offset { IntOffset((slot.leftDp + FAN_SIDE_MARGIN_DP).dp.roundToPx(), (topPad + slot.dropDp).dp.roundToPx()) }

private fun Modifier.fanLayer(slot: FanSlot, st: FanCardState, presence: Animatable<Float, *>): Modifier = this
    .graphicsLayer {
        val away = 1f - st.enter.value
        alpha = presence.value * (st.enter.value * 3f).coerceIn(0f, 1f)
        translationX = st.drag.x + away * DRAW_FROM_X_DP.dp.toPx()
        translationY = st.drag.y + st.lift.value.dp.toPx() + away * DRAW_FROM_Y_DP.dp.toPx()
        rotationZ = slot.rotationDeg * (1f - st.straighten.value)
        transformOrigin = TransformOrigin(0.5f, 1f) // pivot en bas : les stats bougent à peine
        val s = (1f + 0.08f * st.straighten.value) * (0.6f + 0.4f * st.enter.value.coerceAtMost(1f))
        scaleX = s; scaleY = s
    }

/** Fin du glisser : dépôt valide → la carte est posée ; sinon elle revient dans la main, sans aucun retour (ni secousse, ni bord rouge). */
private suspend fun finishDrag(
    st: FanCardState,
    card: CardFaceUi,
    room: Int?,
    valid: Boolean,
    motion: Boolean,
    onDrop: (CardFaceUi, Int) -> Unit,
) {
    if (room != null && valid) onDrop(card, room)
    if (motion) {
        animate(Offset.VectorConverter, st.drag, Offset.Zero, animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { v, _ -> st.drag = v }
        st.straighten.animateTo(0f, tween(120))
    } else {
        st.drag = Offset.Zero
        st.straighten.snapTo(0f)
    }
    st.dragging = false
}

// --- Aperçus -----------------------------------------------------------------------------------

private fun handOf(n: Int) = List(n) { i ->
    previewFace(
        id = "c$i", title = listOf("Inception", "Alien", "Heat", "Marion Cotillard", "Le Parrain", "Dune", "Seven")[i % 7],
        cost = 1 + i % 5, atk = 2 + i % 4, pv = 3 + i % 3, pvMax = 5 + i % 3,
        rarity = com.saturne.cut.domain.model.CardRarity.values()[i % 5],
        kind = if (i == 3) com.saturne.cut.domain.model.CardKind.ACTOR else com.saturne.cut.domain.model.CardKind.MOVIE,
        bonus = if (i == 3) PersonBonusUi(3, 1) else null,
    )
}

@Composable
private fun HandPreview(n: Int, selected: String? = null, energy: Int = 3, density: BattleDensity = BattleDensity.COMFORTABLE) = BattlePreviewSurface {
    HandFan(handOf(n), energy, selected, remember { BattleDropState() }, { _, _, _ -> true }, {}, {}, { _, _, _ -> }, density = density)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 200, name = "HandFan 4 cartes")
@Composable private fun HandFan4Preview() = HandPreview(4, selected = "c1")

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 200, name = "HandFan 7 cartes")
@Composable private fun HandFan7Preview() = HandPreview(7, energy = 2)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 200, fontScale = 1.3f, name = "HandFan 7 cartes police x1,3")
@Composable private fun HandFan7BigFontPreview() = HandPreview(7)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 160, name = "HandFan 7 cartes compact")
@Composable private fun HandFan7CompactPreview() = HandPreview(7, selected = "c2", density = BattleDensity.COMPACT)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 200, name = "HandFan 5 cartes")
@Composable private fun HandFan5Preview() = HandPreview(5)
