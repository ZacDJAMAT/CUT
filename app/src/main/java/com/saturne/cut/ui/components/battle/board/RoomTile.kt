package com.saturne.cut.ui.components.battle.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.RoomLead
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.components.battle.effects.BOTTOM_GRID_KEY_BASE
import com.saturne.cut.ui.components.battle.effects.DeadlyLaser
import com.saturne.cut.ui.components.battle.effects.INTERMISSION_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.IntermissionCurtain
import com.saturne.cut.ui.components.battle.effects.LocalStelaReport
import com.saturne.cut.ui.components.battle.effects.RemakeOverlay
import com.saturne.cut.ui.components.battle.effects.RoomChains
import com.saturne.cut.ui.components.battle.effects.TOP_GRID_KEY_BASE
import com.saturne.cut.ui.components.battle.effects.intermissionSlide
import com.saturne.cut.ui.components.battle.effects.rememberIntermissionClock
import com.saturne.cut.ui.components.battle.effects.rememberRemakeClock
import com.saturne.cut.ui.components.battle.effects.rememberUnderstudyClock
import com.saturne.cut.ui.components.battle.effects.seatKey
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.components.battle.roomFit
import com.saturne.cut.ui.components.battle.roomStatusText
import com.saturne.cut.ui.components.battle.roomStelaGapDp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
/** Agrandissement de la salle qui se bat (1,0 = taille normale). */
internal const val ACTIVE_ROOM_ZOOM = 1.10f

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
    focus: RoomFocus = RoomFocus.NONE,
    attack: RoomAttack = RoomAttack.NONE,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    /** Toucher la salle hors de la stèle (carte sélectionnée) : pose la carte, sinon ne fait rien. */
    onLaneClick: () -> Unit = {},
    onCardClick: (CardFaceUi) -> Unit = {},
    onCardUndo: (String) -> Unit = {},
    /** Loge : la carte en main est une personne, le siège central peut la recevoir. */
    centerOpen: Boolean = false,
    /** Une carte est choisie ou glissée : les flops remplaçables s'allument. */
    showReplaceable: Boolean = false,
    /** Flop sous le doigt pendant un glisser. */
    hoveredTarget: String? = null,
    /** Enregistre la zone d'un flop remplaçable pour le dépôt. */
    replaceTarget: ((String) -> Modifier)? = null,
    /** Glisser d'une carte du plateau (Cinéma Ambulant). */
    boardDrag: (@Composable (CardFaceUi) -> Modifier)? = null,
    /** Carte choisie au toucher : celle du plateau est mise en évidence. */
    selectedCardId: String? = null,
) {
    val motion = rememberMotionEnabled()
    val stelaReport = LocalStelaReport.current
    // Salle en cours : léger zoom, qui se fond en douceur d'une salle à la suivante
    val zoom by animateFloatAsState(if (focus == RoomFocus.ACTIVE) ACTIVE_ROOM_ZOOM else 1f, tween(if (motion) 250 else 0), label = "zoom")
    val frame by animateFloatAsState(
        if (hover == DragHover.VALID) 1f else 0f,
        tween(if (motion) 120 else 0),
        label = "frame",
    )
    val spent = if (room.effectSpent) " Effet terminé." else ""
    val status = roomStatusText(room.revealed, room.revealTurn, room.mySlots.count { it != null }, room.mySlots.size)
    val compact = density != BattleDensity.COMFORTABLE
    val description = "${if (room.revealed) room.name else "Salle non révélée"}. ${if (room.revealed) room.effectText else ""}$spent $status. " +
        "Vous : ${room.myPv} PV, ${room.myAtk} ATK. Adversaire : ${room.theirPv} PV, ${room.theirAtk} ATK." +
        if (room.locked) " Salle fermée : vous ne pouvez plus y poser de carte." else ""

    BoxWithConstraints(
        modifier = modifier
            .semantics { contentDescription = description }
            // Toucher la salle hors stèle et hors carte : pose la carte sélectionnée. Les cartes et la stèle captent leurs propres touchers.
            .then(if (targetable) Modifier.clickable(indication = null, interactionSource = null, onClick = onLaneClick) else Modifier)
            .padding(horizontal = 2.dp)
            // La salle zoomée passe au-dessus de ses voisines
            .zIndex(if (focus == RoomFocus.ACTIVE) 1f else 0f)
            .graphicsLayer { scaleX = zoom; scaleY = zoom },
    ) {
        val colWidth = maxWidth
        // Entracte : les cartes d'avant restent à l'écran jusqu'à ce que le rideau soit fermé
        val intermission = room.intermission
        val curtainClock = rememberIntermissionClock(intermission, motion)
        val swapped by remember(curtainClock) { derivedStateOf { curtainClock.value >= INTERMISSION_SWAP_MILLIS } }
        val behind = intermission?.takeIf { !swapped }
        val slide = { intermissionSlide(curtainClock.value) }
        val remake = room.remake
        val remakeClock = rememberRemakeClock(remake, motion)
        val understudy = room.understudy
        val understudyClock = rememberUnderstudyClock(understudy, motion)
        // La salle s'adapte à sa hauteur (stèle puis sièges rétrécissent) : son contenu ne déborde jamais sur la main
        val fit = roomFit(maxHeight.value, colWidth.value, roomStelaGapDp(density))
        val slotW = fit.slotWidthDp.dp

        // Tapis du camp qui mène : le tapis sortant s'enroule d'abord, puis celui du vainqueur se déroule
        val winner = if (room.revealed) room.lead.takeIf { it != RoomLead.TIED } else null
        var carpetSide by remember { mutableStateOf<RoomLead?>(null) }
        val carpet = remember { Animatable(0f) }
        LaunchedEffect(winner) {
            if (carpetSide != null) {
                carpet.animateTo(0f, tween(if (motion) 450 else 0, easing = FastOutSlowInEasing))
                carpetSide = null
            }
            if (winner != null) {
                carpetSide = winner
                carpet.animateTo(1f, tween(if (motion) 700 else 0, easing = FastOutSlowInEasing))
            }
        }
        // Dorure gravée autour de la salle, posée sous le tapis : visible sur les bords seulement, et uniquement quand la pose est possible
        if (frame > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val inset = 2.dp.toPx()
                        val band = 4.dp.toPx()
                        val r = CornerRadius(12.dp.toPx())
                        val gilt = Brush.verticalGradient(
                            listOf(GildLight, BattleColors.Gold, GildDark, BattleColors.Gold, GildLight),
                            startY = 0f,
                            endY = size.height,
                        )
                        val rivetStep = 9.dp.toPx()
                        val rivetRadius = 0.9.dp.toPx()
                        val rivetInset = inset + band / 2f
                        onDrawBehind {
                            // Côté joueur seulement : la dorure part du niveau de la stèle vers le bas
                            clipRect(top = size.height / 2f) {
                            // Bande d'or en dégradé mat
                            drawRoundRect(
                                brush = gilt,
                                topLeft = Offset(inset, inset),
                                size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                                cornerRadius = r,
                                style = Stroke(band),
                                alpha = 0.7f * frame,
                            )
                            // Filet sombre intérieur : le métal s'enfonce dans la table
                            val inner = inset + band
                            drawRoundRect(
                                color = Color.Black,
                                topLeft = Offset(inner, inner),
                                size = androidx.compose.ui.geometry.Size(size.width - 2 * inner, size.height - 2 * inner),
                                cornerRadius = r,
                                style = Stroke(0.6.dp.toPx()),
                                alpha = 0.5f * frame,
                            )
                            // Rivets le long des bords gauche et droit
                            var y = 14.dp.toPx()
                            while (y < size.height - 14.dp.toPx()) {
                                for (x in listOf(rivetInset, size.width - rivetInset)) {
                                    drawCircle(GildLight, rivetRadius, Offset(x, y), alpha = 0.8f * frame)
                                }
                                y += rivetStep
                            }
                            }
                        }
                    },
            )
        }
        RoomCarpet(
            mineProgress = if (carpetSide == RoomLead.MINE) carpet.value else 0f,
            theirsProgress = if (carpetSide == RoomLead.THEIRS) carpet.value else 0f,
            modifier = Modifier.matchParentSize(),
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 1. Grille 2×2 des cartes adverses (Haut, miroir de la nôtre : la rangée près de la stèle se remplit en premier)
            SlotGrid(
                slots = behind?.theirSlotsBefore ?: room.theirSlots,
                slotsBefore = intermission?.takeIf { swapped }?.theirSlotsBefore,
                slide = slide,
                quiet = intermission != null,
                remake = remake,
                remakeClock = remakeClock,
                slotW = slotW,
                showSlots = false,
                understudy = understudy,
                understudyClock = understudyClock,
                spotBase = seatKey(room.index, mine = false, index = 0),
                mirrored = true,
                lobby = room.lobby,
                onCardClick = onCardClick,
                modifier = gridMeasure(stelaReport, room.deadly?.mySide == false, TOP_GRID_KEY_BASE - room.index),
            )

            // 2. Totem Central 3D de la Salle avec scores incrustés au sommet et à la base
            CentralRoomStela(
                room = room,
                compact = compact,
                targetable = targetable,
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = Modifier
                    // La stèle et ses médaillons de score passent toujours au-dessus des cartes posées
                    .zIndex(1f)
                    // Marge entre la stèle et les cartes : elles respirent, les médaillons ne les touchent pas
                    .padding(vertical = fit.stelaGapDp.dp)
                    .fillMaxWidth()
                    .height(fit.stelaHeightDp.dp)
                    .padding(vertical = 4.dp)
                    .then(stelaReport?.let { report -> Modifier.onGloballyPositioned { report(room.index, it.boundsInRoot()) } } ?: Modifier),
            )

            // 3. Grille 2×2 des cartes du joueur (Bas)
            SlotGrid(
                slots = behind?.mySlotsBefore ?: room.mySlots,
                slotsBefore = intermission?.takeIf { swapped }?.mySlotsBefore,
                slide = slide,
                quiet = intermission != null,
                remake = remake,
                remakeClock = remakeClock,
                slotW = slotW,
                showSlots = hover == DragHover.VALID,
                understudy = understudy,
                understudyClock = understudyClock,
                replaceable = room.replaceable,
                showReplaceable = showReplaceable,
                hoveredTarget = hoveredTarget,
                replaceTarget = replaceTarget,
                spotBase = seatKey(room.index, mine = true, index = 0),
                movable = room.movable,
                boardDrag = boardDrag,
                selectedCardId = selectedCardId,
                lobby = room.lobby,
                centerOpen = centerOpen,
                onCardClick = onCardClick,
                onCardUndo = onCardUndo,
                // Cinéma Ambulant : les cartes soulevées passent devant la stèle (elle-même devant les grilles) et ses totaux
                modifier = gridMeasure(stelaReport, room.deadly?.mySide == true, BOTTOM_GRID_KEY_BASE - room.index)
                    .zIndex(if (room.movable.isEmpty()) 0f else 2f),
            )
        }

        // Entracte : le rideau passe devant tout ce que contient la colonne
        if (intermission != null && motion) IntermissionCurtain({ curtainClock.value }, Modifier.matchParentSize().zIndex(4f))
        if (remake != null && motion) {
            RemakeOverlay(remake, { remakeClock.value }, slotW, slotW * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp), SlotGap, Modifier.matchParentSize().zIndex(4f))
        }
        // Salle fermée : deux chaînes croisées et un cadenas au centre, les cartes restent visibles dessous
        if (room.chained) RoomChains(room.chainsClosing, Modifier.matchParentSize().zIndex(2f))
        // Jeu mortel : symboles du générique et point laser, dessinés ici pour tomber exactement sur les cartes de la salle
        room.deadly?.let { DeadlyLaser(it, slotW, slotW * (CardSize.BOARD.heightDp / CardSize.BOARD.widthDp), SlotGap, Modifier.matchParentSize().zIndex(3f)) }
        if (focus == RoomFocus.ACTIVE) ShockwaveOverlay(attack, Modifier.matchParentSize().zIndex(2f))
    }
}

// --- Aperçus ------------------------------------------------------------------------------------

private fun sampleRoom(
    revealed: Boolean = true,
    mySlots: List<CardFaceUi?> = listOf(
        previewFace(id = "m1", title = "Inception", rarity = CardRarity.RARE),
        previewFace(id = "m2", title = "Dune", kind = CardKind.SERIES, rarity = CardRarity.EPIC),
        null,
        null,
    ),
    theirSlots: List<CardFaceUi?> = listOf(
        previewFace(id = "t1", title = "Hulk", atk = 2, pv = 3),
        null,
        null,
        null,
    ),
    myPv: Int = 9,
    myAtk: Int = 5,
    theirPv: Int = 6,
    theirAtk: Int = 4,
) = RoomUi(
    index = 0,
    art = RoomArt.IMAX,
    name = "IMAX",
    effectText = "Les films gagnent +1 PV.",
    revealTurn = 2,
    revealed = revealed,
    theirSlots = theirSlots,
    mySlots = mySlots,
    theirPv = theirPv,
    theirAtk = theirAtk,
    myPv = myPv,
    myAtk = myAtk,
    shortEffect = "+1 PV aux films",
)

@Composable
private fun RoomPreview(
    room: RoomUi,
    hover: DragHover = DragHover.NONE,
    targetable: Boolean = false,
    density: BattleDensity = BattleDensity.COMFORTABLE,
) = BattlePreviewSurface {
    RoomTile(
        room = room,
        modifier = Modifier.width(150.dp).height(460.dp),
        hover = hover,
        targetable = targetable,
        density = density,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : révélée, à nous")
@Composable private fun RoomTileRevealedPreview() = RoomPreview(sampleRoom())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : pleine, adversaire mène")
@Composable private fun RoomTileFullPreview() = RoomPreview(
    sampleRoom(
        mySlots = List(4) { previewFace(id = "f$it", title = "Film $it") },
        myPv = 4,
        theirPv = 9,
    ),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : titre et description longs")
@Composable private fun RoomTileLongTextPreview() = RoomPreview(
    sampleRoom().copy(
        name = "Rétrospective Nouvelle Vague",
        shortEffect = "Les films gagnent +1 PV et les séries +1 ATK à chaque tour, les cartes posées ici ne peuvent plus être retirées.",
        effectText = "Les films gagnent +1 PV et les séries +1 ATK à chaque tour, les cartes posées ici ne peuvent plus être retirées.",
    ),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 340, name = "RoomTile : petite salle, description sur 3 lignes")
@Composable private fun RoomTileSmallLongTextPreview() = BattlePreviewSurface {
    RoomTile(
        room = sampleRoom().copy(
            name = "Film muet",
            art = RoomArt.SILENT_FILM,
            shortEffect = "Bonus personnes coupés, cartes posées ici verrouillées",
            effectText = "Film Muet : les bonus des acteurs et réalisateurs sont désactivés ici.",
        ),
        modifier = Modifier.width(110.dp).height(300.dp),
        density = BattleDensity.TIGHT,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : non révélée")
@Composable private fun RoomTileHiddenPreview() = RoomPreview(sampleRoom(revealed = false))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : glisser valide")
@Composable private fun RoomTileValidDropPreview() = RoomPreview(sampleRoom(), hover = DragHover.VALID, targetable = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : glisser invalide")
@Composable private fun RoomTileInvalidDropPreview() = RoomPreview(sampleRoom(), hover = DragHover.INVALID)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : densité compacte")
@Composable private fun RoomTileCompactPreview() = RoomPreview(sampleRoom(), density = BattleDensity.COMPACT)

/** Une carte se pose en boucle dans le premier emplacement : la lueur dorée se joue à chaque pose. Interactive mode pour la voir. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : lueur à la pose")
@Composable private fun RoomTilePlacementGlowPreview() = BattlePreviewSurface {
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            placed = false
            delay(700.milliseconds)
            placed = true
            delay(1800.milliseconds)
        }
    }
    RoomTile(
        room = sampleRoom(
            mySlots = listOf(
                if (placed) previewFace(id = "p1", title = "Inception", rarity = CardRarity.RARE) else null,
                null,
                null,
                null,
            ),
        ),
        modifier = Modifier.width(150.dp).height(460.dp),
    )
}

/** Égalité au départ, puis « nous » mène après 500 ms : le tapis se déroule. Interactive mode pour le voir. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : tapis qui se déroule")
@Composable private fun RoomTileCarpetPreview() = BattlePreviewSurface {
    var mineLeads by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(500.milliseconds)
        mineLeads = true
    }
    RoomTile(
        room = sampleRoom(myPv = if (mineLeads) 9 else 6),
        modifier = Modifier.width(150.dp).height(460.dp),
    )
}

/** « Nous » mène, puis l'adversaire prend la salle après 1 s : le tapis se rembobine d'un côté et se déroule de l'autre. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 520, name = "RoomTile : tapis change de camp")
@Composable private fun RoomTileCarpetSwitchPreview() = BattlePreviewSurface {
    var theirsLead by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1000.milliseconds)
        theirsLead = true
    }
    RoomTile(
        room = if (theirsLead) sampleRoom(myPv = 4, theirPv = 9) else sampleRoom(myPv = 9, theirPv = 6),
        modifier = Modifier.width(150.dp).height(460.dp),
    )
}
