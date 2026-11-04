package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Visuel de salle choisi par le mapper (découplé de l'énumération du moteur). */
enum class RoomArt { NEUTRAL, IMAX, ART_HOUSE, DRIVE_IN, ARMORED, OPEN_CASTING, SILENT_FILM, HIDDEN }

/** Modèle d'affichage d'une salle. Les 4 sièges de chaque camp sont `null` si vides. */
@Immutable
data class RoomUi(
    val index: Int,
    val art: RoomArt,
    val name: String,
    val effectText: String,
    val revealTurn: Int,
    val revealed: Boolean,
    val theirSlots: List<CardFaceUi?>,
    val mySlots: List<CardFaceUi?>,
    val theirPv: Int,
    val theirAtk: Int,
    val myPv: Int,
    val myAtk: Int,
    val previewPv: Int? = null,
    val previewAtk: Int? = null,
    val shortEffect: String = "",
) {
    val lead: RoomLead get() = roomLead(myPv, theirPv)
    val isMyZoneFull: Boolean get() = mySlots.count { it != null } >= SEATS_PER_SIDE
}

/** Survol d'un glisser au-dessus de la salle. */
enum class DragHover { NONE, VALID, INVALID }

/**
 * Architecture de Salle façon Marvel Snap :
 * - Haut : 2×2 cartes adverses posées sur la table.
 * - Centre : Grande Stèle 3D de Salle avec couleurs studio épurées, plaque titre métal biseautée et médaillons incrustés.
 * - Bas : 2×2 cartes du joueur posées sur la table (annulables au tap ou au glisser).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoomTile(
    room: RoomUi,
    modifier: Modifier = Modifier,
    hover: DragHover = DragHover.NONE,
    targetable: Boolean = false,
    density: BattleDensity = BattleDensity.COMFORTABLE,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onCardLongClick: (CardFaceUi) -> Unit = {},
    onCardUndo: (String) -> Unit = {},
) {
    val motion = rememberMotionEnabled()
    val frame by animateFloatAsState(
        if (hover != DragHover.NONE) 1f else if (targetable) 0.8f else 0f,
        tween(if (motion) 120 else 0),
        label = "frame",
    )
    val frameColor = when (hover) {
        DragHover.VALID -> BattleColors.ValidDrop
        DragHover.INVALID -> BattleColors.InvalidDrop
        DragHover.NONE -> BattleColors.Gold
    }
    val status = roomStatusText(room.revealed, room.revealTurn, room.mySlots.count { it != null })
    val compact = density != BattleDensity.COMFORTABLE
    val description = "${if (room.revealed) room.name else "Salle non révélée"}. ${if (room.revealed) room.effectText else ""} $status. " +
        "Vous : ${room.myPv} PV, ${room.myAtk} ATK. Adversaire : ${room.theirPv} PV, ${room.theirAtk} ATK."

    BoxWithConstraints(
        modifier = modifier
            .semantics { contentDescription = description }
            .padding(horizontal = 2.dp),
    ) {
        val colWidth = maxWidth
        val slotW = ((colWidth - 4.dp) / 2f).coerceIn(28.dp, 58.dp)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1. Grille 2×2 des cartes adverses (Haut)
            SlotGrid(
                slots = room.theirSlots,
                slotW = slotW,
                showHint = false,
                onCardClick = onClick,
                onCardLongClick = onCardLongClick,
            )

            // 2. Totem Central 3D de la Salle avec scores incrustés au sommet et à la base
            CentralRoomStela(
                room = room,
                compact = compact,
                targetable = targetable,
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(vertical = 4.dp),
            )

            // 3. Grille 2×2 des cartes du joueur (Bas)
            SlotGrid(
                slots = room.mySlots,
                slotW = slotW,
                showHint = targetable || hover == DragHover.VALID,
                onCardClick = onClick,
                onCardLongClick = onCardLongClick,
                onCardUndo = onCardUndo,
            )
        }

        // Cadre de survol / de cible pour le drag & drop
        if (frame > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val sw = 2.5.dp.toPx()
                        val dashed = Stroke(sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
                        val solid = Stroke(sw * 1.3f)
                        val r = CornerRadius(12.dp.toPx())
                        val off = Offset(sw / 2, sw / 2)
                        val sz = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw)
                        onDrawBehind {
                            drawRoundRect(frameColor.copy(alpha = frame), off, sz, r, style = if (hover == DragHover.NONE) dashed else solid)
                            if (hover != DragHover.NONE) drawRoundRect(frameColor.copy(alpha = 0.14f * frame), off, sz, r)
                        }
                    },
            )
        }
    }
}

internal fun roomThemeGradient(art: RoomArt): Brush = when (art) {
    RoomArt.NEUTRAL -> Brush.verticalGradient(listOf(Color(0xFF242C3D), Color(0xFF131722), Color(0xFF0A0D14)))
    RoomArt.IMAX -> Brush.verticalGradient(listOf(Color(0xFF13365E), Color(0xFF0C1B33), Color(0xFF070F1E)))
    RoomArt.ART_HOUSE -> Brush.verticalGradient(listOf(Color(0xFF481B30), Color(0xFF240E1B), Color(0xFF12070D)))
    RoomArt.DRIVE_IN -> Brush.verticalGradient(listOf(Color(0xFF592D1B), Color(0xFF291515), Color(0xFF120A0B)))
    RoomArt.ARMORED -> Brush.verticalGradient(listOf(Color(0xFF323D47), Color(0xFF182026), Color(0xFF0B0E12)))
    RoomArt.OPEN_CASTING -> Brush.verticalGradient(listOf(Color(0xFF523F13), Color(0xFF291E09), Color(0xFF120C03)))
    RoomArt.SILENT_FILM -> Brush.verticalGradient(listOf(Color(0xFF383631), Color(0xFF1E1D1B), Color(0xFF0E0E0D)))
    RoomArt.HIDDEN -> Brush.verticalGradient(listOf(Color(0xFF351A47), Color(0xFF1A0D24), Color(0xFF0C0612)))
}

/**
 * Grande Stèle 3D de la Salle :
 * - Arche de cinéma biseautée avec encadrement métal & couleur studio épurée.
 * - Plaque titre 3D en métal et description claire.
 * - Badges de score (PV + ATK) incrustés au bord haut (Adversaire) et bas (Joueur), rayonnant d'or en cas de domination.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CentralRoomStela(
    room: RoomUi,
    compact: Boolean,
    targetable: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { CutCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 10.dp, bottomEnd = 10.dp) }

    Box(
        modifier = modifier
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (targetable) "Poser la carte sélectionnée ici" else "Voir la salle",
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Corps de la stèle découpé avec dégradé studio épuré
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    shadowElevation = 8.dp.toPx()
                    clip = false
                }
                .clip(shape)
                .background(roomThemeGradient(room.art)),
        ) {
            // Lueur d'ambiance et dégradé subtil
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )

            // Informations de la salle au centre
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Plaque Titre 3D biseautée
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF283244),
                                    Color(0xFF131822),
                                ),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    BattleColors.CinemaChrome,
                                    BattleColors.CinemaSilverDark,
                                ),
                            ),
                            shape = CutCornerShape(4.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        if (room.revealed && room.isMyZoneFull) {
                            Icon(Icons.Filled.Lock, null, tint = BattleColors.Gold, modifier = Modifier.size(11.dp))
                            Box(Modifier.width(2.dp))
                        }
                        Text(
                            text = if (room.revealed) room.name.uppercase() else "SALLE ?",
                            color = if (room.revealed) BattleColors.Gold else Color.White.copy(alpha = 0.85f),
                            fontSize = if (compact) 9.5.sp else 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = if (room.revealed) {
                        room.shortEffect.ifEmpty { room.effectText }
                    } else {
                        "Révélée tour ${room.revealTurn}"
                    },
                    color = BattleColors.CinemaAmberGlow,
                    fontSize = if (compact) 9.sp else 10.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 4.dp),
                )
            }

            // Encadrement métallique de la stèle
            Box(
                Modifier
                    .matchParentSize()
                    .border(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                BattleColors.CinemaChrome,
                                BattleColors.CinemaSilverDark,
                                BattleColors.CinemaPetrolLight,
                            ),
                        ),
                        shape = shape,
                    ),
            )
        }

        // Médaillon de score supérieur (Adversaire) incrusté au sommet de la stèle
        StelaScoreBadge(
            pv = room.theirPv,
            atk = room.theirAtk,
            isLeading = room.lead == RoomLead.THEIRS,
            isMine = false,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-11).dp),
        )

        // Médaillon de score inférieur (Joueur) incrusté à la base de la stèle
        StelaScoreBadge(
            pv = room.myPv,
            atk = room.myAtk,
            isLeading = room.lead == RoomLead.MINE,
            isMine = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 11.dp),
        )
    }
}

/**
 * Médaillon 3D incrusté au bord de la stèle :
 * Affiche la vie (grand chiffre central) et l'attaque dans un écusson métallique biseauté.
 * Rayonne d'un halo doré étincelant lorsque le camp mène la salle.
 */
@Composable
private fun StelaScoreBadge(
    pv: Int,
    atk: Int,
    isLeading: Boolean,
    isMine: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    val halo by animateFloatAsState(if (isLeading) 1f else 0f, tween(if (motion) 250 else 0), label = "halo")
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Halo doré rayonnant quand le camp est vainqueur
        if (halo > 0f) {
            Box(
                Modifier
                    .size(width = 68.dp, height = 28.dp)
                    .drawWithCache {
                        val brush = Brush.radialGradient(
                            listOf(BattleColors.Gold.copy(alpha = 0.75f * halo), Color.Transparent),
                        )
                        onDrawBehind { drawCircle(brush) }
                    },
            )
        }

        // Pastilles façon cartes : même rendu que les pop-out ATK et PV du plateau
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PopoutStatBadge(value = pv, baseValue = pv, type = PopoutBadgeType.PV, size = 20.dp)
            PopoutStatBadge(value = atk, baseValue = atk, type = PopoutBadgeType.ATK, size = 20.dp)
        }
    }
}

/** 2×2 sièges de cartes avec emplacements biseautés façon tapis de jeu. */
@Composable
private fun SlotGrid(
    slots: List<CardFaceUi?>,
    slotW: Dp,
    showHint: Boolean,
    onCardClick: () -> Unit,
    onCardLongClick: (CardFaceUi) -> Unit,
    onCardUndo: ((String) -> Unit)? = null,
) {
    val slotH = slotW * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (row in 0 until 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (col in 0 until 2) {
                    val card = slots.getOrNull(row * 2 + col)
                    Box(Modifier.size(slotW, slotH)) {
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
                                    .cardClickable(
                                        onClick = { onCardUndo(card.id) },
                                        onLong = { onCardLongClick(card) },
                                    )
                            } else {
                                Modifier.cardClickable(onCardClick) { onCardLongClick(card) }
                            }
                            BattleCard(
                                card = card,
                                size = CardSize.BOARD,
                                width = slotW,
                                modifier = cardModifier,
                            )
                        } else {
                            EmptySlot(slotW, slotH, showHint)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.cardClickable(onClick: () -> Unit, onLong: () -> Unit): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLong, onLongClickLabel = "Voir la carte")

/** Emplacement de carte vide : plaque de métal biseautée gravée sur la table de jeu. */
@Composable
private fun EmptySlot(w: Dp, h: Dp, highlight: Boolean) {
    val shape = remember { RoundedCornerShape(6.dp) }
    Box(
        modifier = Modifier
            .size(w, h)
            .clearAndSetSemantics { contentDescription = "Emplacement libre" }
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.28f))
            .border(
                width = 1.dp,
                color = if (highlight) BattleColors.ValidDrop.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f),
                shape = shape,
            ),
    )
}
