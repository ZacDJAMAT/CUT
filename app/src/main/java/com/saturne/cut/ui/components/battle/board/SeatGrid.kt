package com.saturne.cut.ui.components.battle.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import com.saturne.cut.ui.components.battle.LOBBY_CARD_SCALE
import com.saturne.cut.ui.components.battle.LOBBY_CENTER
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.effects.DEADLY_GRID_KEY
import com.saturne.cut.ui.components.battle.effects.RemakeUi
import com.saturne.cut.ui.components.battle.effects.ReplacingCard
import com.saturne.cut.ui.components.battle.effects.RevivingCard
import com.saturne.cut.ui.components.battle.effects.UnderstudyUi
import com.saturne.cut.ui.components.battle.effects.floatingCard
import com.saturne.cut.ui.components.battle.effects.replaceGlow
import com.saturne.cut.ui.components.battle.effects.seatSpot
import com.saturne.cut.ui.components.battle.lobbyOffset
import com.saturne.cut.ui.components.battle.lobbySeat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/* Sièges d'une salle : grille 2×2 de chaque camp, Loge en dé, et le siège avec ses gestes (toucher, annuler, glisser). */
/** Secousse d'une stèle refusée : légère rotation qui s'amortit, en degrés. */
internal val RejectShakeDegrees = floatArrayOf(-1.5f, 1.5f, -1f, 1f, -0.5f, 0.5f, 0f)

/** Tons de la dorure : reflet clair et creux sombre, déclinés de l'or de la salle. */
internal val GildLight = Color(0xFFF3DB94)
internal val GildDark = Color(0xFF5E4214)

/** Espace entre les cartes d'une grille 2×2. */
internal val SlotGap = ROOM_SLOT_GAP_DP.dp

/**
 * 2×2 sièges de cartes avec emplacements biseautés façon tapis de jeu.
 * Ordre de remplissage : HAUT/GAUCHE, HAUT/DROITE, BAS/GAUCHE, BAS/DROITE, où HAUT est la rangée près de la stèle.
 * [mirrored] : la grille adverse, retournée pour que sa rangée près de la stèle soit aussi remplie en premier.
 */
@Composable
internal fun SlotGrid(
    slots: List<CardFaceUi?>,
    slotW: Dp,
    showSlots: Boolean,
    onCardClick: (CardFaceUi) -> Unit,
    onCardUndo: ((String) -> Unit)? = null,
    mirrored: Boolean = false,
    modifier: Modifier = Modifier,
    lobby: Boolean = false,
    centerOpen: Boolean = false,
    /** Entracte : sièges d'avant le retrait des flops ; les cartes restantes glissent de leur ancienne place ([slide] de 0 à 1). */
    slotsBefore: List<CardFaceUi?>? = null,
    slide: () -> Float = { 1f },
    /** Les cartes changent de siège sans avoir été posées : pas de lueur de pose. */
    quiet: Boolean = false,
    remake: RemakeUi? = null,
    remakeClock: State<Float>? = null,
    understudy: UnderstudyUi? = null,
    understudyClock: State<Float>? = null,
    replaceable: Set<String> = emptySet(),
    showReplaceable: Boolean = false,
    hoveredTarget: String? = null,
    replaceTarget: ((String) -> Modifier)? = null,
    /** Clé du premier siège de cette grille, pour les vols entre salles. */
    spotBase: Int = 0,
    movable: Set<String> = emptySet(),
    boardDrag: (@Composable (CardFaceUi) -> Modifier)? = null,
    selectedCardId: String? = null,
) {
    val slotH = slotW * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp)
    if (lobby) {
        LobbyGrid(slots, slotW, slotH, showSlots, centerOpen, onCardClick, onCardUndo, mirrored, modifier, spotBase)
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SlotGap)) {
        for (row in 0 until 2) {
            // Rangée des sièges affichée à cette position : inversée pour la grille adverse
            val logicalRow = if (mirrored) 1 - row else row
            Row(horizontalArrangement = Arrangement.spacedBy(SlotGap)) {
                for (col in 0 until 2) {
                    val index = logicalRow * 2 + col
                    val card = slots.getOrNull(index)
                    val from = if (card == null || slotsBefore == null) -1 else slotsBefore.indexOfFirst { it?.id == card.id }
                    val slideModifier = if (from < 0 || from == index) Modifier else Modifier.graphicsLayer {
                        val left = 1f - slide()
                        val fromRow = if (mirrored) 1 - from / 2 else from / 2
                        translationX = (from % 2 - col) * (slotW + SlotGap).toPx() * left
                        translationY = (fromRow - row) * (slotH + SlotGap).toPx() * left
                    }
                    // Salle Intimiste : seuls les sièges de la salle se dessinent
                    val revived = remake?.revived?.firstOrNull { it.mine != mirrored && it.index == index && it.before.id == card?.id }
                    val replaced = understudy?.replaced?.firstOrNull { it.mine != mirrored && it.arriving == card?.id }
                    var seatModifier = slideModifier
                    if (card != null && card.id in replaceable && replaceTarget != null) {
                        seatModifier = seatModifier.then(replaceTarget(card.id))
                        if (showReplaceable) seatModifier = seatModifier.replaceGlow(hovered = hoveredTarget == card.id)
                    }
                    if (card != null && card.id in movable) {
                        seatModifier = seatModifier.floatingCard(card.id, selected = card.id == selectedCardId)
                        if (boardDrag != null) seatModifier = seatModifier.then(boardDrag(card))
                    }
                    seatModifier = seatModifier.seatSpot(spotBase + index)
                    // La carte qui arrive passe devant ses voisines
                    if (replaced != null) seatModifier = seatModifier.zIndex(1f)
                    Seat(
                        card, slotW, slotH, showSlots && index < slots.size, onCardClick, onCardUndo, seatModifier, quiet || replaced != null || card?.inFlight == true,
                        revivedFrom = revived?.before, remakeClock = remakeClock,
                        replacedFace = replaced?.before, understudyClock = understudyClock,
                    )
                }
            }
        }
    }
}

/** Loge : même empreinte qu'une grille 2×2, cartes réduites en dé à 5 ; la première personne arrivée prend le centre. */
@Composable
private fun LobbyGrid(
    slots: List<CardFaceUi?>,
    slotW: Dp,
    slotH: Dp,
    showSlots: Boolean,
    centerOpen: Boolean,
    onCardClick: (CardFaceUi) -> Unit,
    onCardUndo: ((String) -> Unit)?,
    mirrored: Boolean,
    modifier: Modifier = Modifier,
    spotBase: Int = 0,
) {
    val center = slots.indexOfFirst { it?.personBonus != null }
    val faces = arrayOfNulls<CardFaceUi>(LOBBY_CENTER + 1)
    slots.forEachIndexed { i, card -> if (card != null) faces[lobbySeat(center, i)] = card }
    Box(modifier.size(slotW * 2 + SlotGap, slotH * 2 + SlotGap)) {
        // Le centre est dessiné en dernier : il passe au-dessus des coins
        for (place in 0..LOBBY_CENTER) {
            val (x, y) = lobbyOffset(place, slotW.value, slotH.value, SlotGap.value, mirrored)
            val card = faces[place]
            val open = showSlots && (place != LOBBY_CENTER || centerOpen)
            key(card?.id ?: "place$place") {
                Box(Modifier.offset(x.dp, y.dp)) {
                    val spot = if (card == null) Modifier else Modifier.seatSpot(spotBase + slots.indexOfFirst { it?.id == card.id })
                    Seat(card, slotW * LOBBY_CARD_SCALE, slotH * LOBBY_CARD_SCALE, open, onCardClick, onCardUndo, spot)
                }
            }
        }
    }
}

/** Un siège : la carte posée (annulable tant qu'elle est en attente) ou l'emplacement libre pendant une pose valide. */
@Composable
private fun Seat(
    card: CardFaceUi?,
    width: Dp,
    height: Dp,
    showEmpty: Boolean,
    onCardClick: (CardFaceUi) -> Unit,
    onCardUndo: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
    /** Remake : la face flop que la carte quitte au claquement du clap, au rythme de [remakeClock]. */
    revivedFrom: CardFaceUi? = null,
    remakeClock: State<Float>? = null,
    /** Doublure : l'affiche que cette carte arrache en arrivant, au rythme de [understudyClock]. */
    replacedFace: CardFaceUi? = null,
    understudyClock: State<Float>? = null,
) {
    // La lueur est dessinée sous la carte, depuis le centre de l'emplacement
    Box(modifier.size(width, height).then(placementGlowModifier(card?.id, quiet))) {
        if (card != null) {
            val isPending = card.status == CardStatus.PENDING
            var dragDistanceY by remember { mutableFloatStateOf(0f) }
            val cardModifier = if (isPending && onCardUndo != null) {
                Modifier
                    .pointerInput(card.id) {
                        detectDragGestures(
                            onDragStart = { dragDistanceY = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragDistanceY += dragAmount.y
                            },
                            onDragEnd = {
                                if (dragDistanceY > 25f) {
                                    onCardUndo(card.id)
                                }
                            },
                        )
                    }
                    .cardClickable { onCardUndo(card.id) }
            } else {
                Modifier.cardClickable { onCardClick(card) }
            }
            // Pose en attente sur un flop : un coin de l'affiche remplacée dépasse
            card.covering?.let { old ->
                BattleCard(
                    card = old, size = CardSize.BOARD, width = width, stampSlam = false,
                    modifier = Modifier.graphicsLayer {
                        translationX = -9.dp.toPx(); translationY = -6.dp.toPx(); rotationZ = -13f
                    }.clearAndSetSemantics {},
                )
            }
            if (replacedFace != null && understudyClock != null) {
                ReplacingCard(card, replacedFace, understudyClock, width, cardModifier.slotJitter(card.id))
            } else if (revivedFrom != null && remakeClock != null) {
                RevivingCard(card, revivedFrom, remakeClock, width, cardModifier.slotJitter(card.id))
            } else {
                BattleCard(
                    card = card,
                    size = CardSize.BOARD,
                    width = width,
                    modifier = cardModifier.slotJitter(card.id),
                )
            }
        } else if (showEmpty) {
            EmptySlot(width, height)
        }
    }
}

/** Jeu mortel : la grille des cartes visées annonce sa position ([DEADLY_GRID_KEY]) quand la scène mesure l'écran ; [active] : c'est cette grille. */
internal fun gridMeasure(report: ((Int, androidx.compose.ui.geometry.Rect) -> Unit)?, active: Boolean, key: Int): Modifier =
    if (report == null) Modifier else Modifier.onGloballyPositioned {
        val bounds = it.boundsInRoot()
        report(key, bounds)
        if (active) report(DEADLY_GRID_KEY, bounds)
    }

/**
 * Léger désordre figé par carte : rotation de ±2° et décalage vertical de ±1,5 dp, tirés de l'id de la carte
 * pour qu'il reste stable d'une recomposition à l'autre.
 */
private fun Modifier.slotJitter(cardId: String): Modifier {
    val random = Random(cardId.hashCode())
    val rotation = random.nextFloat() * 4f - 2f
    val offsetY = random.nextFloat() * 3f - 1.5f
    return graphicsLayer {
        rotationZ = rotation
        translationY = offsetY.dp.toPx()
    }
}

/** Toucher une carte ouvre sa fiche (les cartes en attente, elles, se retirent au toucher : voir SlotGrid). */
private fun Modifier.cardClickable(onClick: () -> Unit): Modifier =
    this.clickable(role = Role.Button, onClickLabel = "Voir la carte", onClick = onClick)

/** Emplacement de carte vide : creux noir discret incrusté dans le tapis, visible seulement pendant un glisser valide. */
@Composable
private fun EmptySlot(w: Dp, h: Dp) {
    val shape = remember { RoundedCornerShape(6.dp) }
    Box(
        modifier = Modifier
            .size(w, h)
            .clearAndSetSemantics { contentDescription = "Emplacement libre" }
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.4f))
            .border(width = 1.dp, color = Color.Black.copy(alpha = 0.6f), shape = shape),
    )
}
