package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.LOBBY_CARD_SCALE
import com.saturne.cut.ui.components.battle.LOBBY_CENTER
import com.saturne.cut.ui.components.battle.ROOM_SLOT_GAP_DP
import com.saturne.cut.ui.components.battle.RoomLead
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.components.battle.effects.BOTTOM_GRID_KEY_BASE
import com.saturne.cut.ui.components.battle.effects.DEADLY_GRID_KEY
import com.saturne.cut.ui.components.battle.effects.DeadlyLaser
import com.saturne.cut.ui.components.battle.effects.DeadlyPlan
import com.saturne.cut.ui.components.battle.effects.INTERMISSION_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.IntermissionCurtain
import com.saturne.cut.ui.components.battle.effects.IntermissionUi
import com.saturne.cut.ui.components.battle.effects.LocalStelaReport
import com.saturne.cut.ui.components.battle.effects.RemakeOverlay
import com.saturne.cut.ui.components.battle.effects.RemakeUi
import com.saturne.cut.ui.components.battle.effects.ReplacingCard
import com.saturne.cut.ui.components.battle.effects.RevivingCard
import com.saturne.cut.ui.components.battle.effects.RoomChains
import com.saturne.cut.ui.components.battle.effects.TOP_GRID_KEY_BASE
import com.saturne.cut.ui.components.battle.effects.UnderstudyUi
import com.saturne.cut.ui.components.battle.effects.floatingCard
import com.saturne.cut.ui.components.battle.effects.intermissionSlide
import com.saturne.cut.ui.components.battle.effects.rememberIntermissionClock
import com.saturne.cut.ui.components.battle.effects.rememberRemakeClock
import com.saturne.cut.ui.components.battle.effects.rememberUnderstudyClock
import com.saturne.cut.ui.components.battle.effects.replaceGlow
import com.saturne.cut.ui.components.battle.effects.seatKey
import com.saturne.cut.ui.components.battle.effects.seatSpot
import com.saturne.cut.ui.components.battle.lobbyOffset
import com.saturne.cut.ui.components.battle.lobbySeat
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.components.battle.roomFit
import com.saturne.cut.ui.components.battle.roomLead
import com.saturne.cut.ui.components.battle.roomStatusText
import com.saturne.cut.ui.components.battle.roomStelaGapDp
import kotlinx.coroutines.launch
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** Visuel de salle choisi par le mapper (découplé de l'énumération du moteur). */
enum class RoomArt { NEUTRAL, IMAX, ART_HOUSE, DRIVE_IN, ARMORED, OPEN_CASTING, SILENT_FILM,
    BIG_SCREEN, MIDNIGHT, MATINEE, MASTERCLASS, RED_CARPET, FESTIVAL, RETROSPECTIVE, MARATHON, EIGHTIES, CLASSIC, NEW_RELEASES, HOMAGE,
    VIDEO_STORE, EDITING_ROOM, RECALL, VIP, POPCORN_BAR, CRITIC, DARK_ROOM, FLOP_ROOM, CONVENTION,
    EXCLUSIVE, BOX_OFFICE, TICKET_BOOTH, PREMIERE, FREE_SCREENING, INTIMATE, LOBBY, INTERMISSION, REMAKE, UNDERSTUDY, REBOOT, SCRIPT_LEAK, PIRACY, RUSHES, TRAVELING_CINEMA,
    HIDDEN,
}

/** Modèle d'affichage d'une salle. Un siège vide vaut `null` ; la liste a la taille du nombre de sièges de la salle. */
/** Totaux ATK et PV d'une salle avant l'effet qui vient de les changer, et délai (ms) avant que la stèle affiche les nouveaux. */
@Immutable
data class RoomTotalsBefore(val myPv: Int, val myAtk: Int, val theirPv: Int, val theirAtk: Int, val delayMillis: Int)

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
    /** L'effet ne s'appliquera plus : le texte de la stèle est grisé. */
    val effectSpent: Boolean = false,
    /** Cartes de la main que l'effet de la salle touche si elles sont posées ici (vide si aucun effet sur les cartes). */
    val handBonuses: List<HandBonusUi> = emptyList(),
    /** Cartes de la main qui activent une saga ou un lien de casting avec les cartes que vous avez déjà dans cette salle (même cachée : ce sont vos cartes). */
    val synergyHints: List<HandBonusUi> = emptyList(),
    /** Porte fermée (Psychose adverse) : vous ne pouvez plus poser de carte dans cette salle. */
    val locked: Boolean = false,
    /** Salle fermée par une Psychose (de l'un ou l'autre camp) : chaînes et cadenas restent sur la salle, cartes visibles. */
    val chained: Boolean = false,
    /** La fermeture a lieu à cet instant (rejeu du tour uniquement) : les chaînes glissent et le cadenas claque. */
    val chainsClosing: Boolean = false,
    /** Totaux d'avant un effet (rejeu du tour uniquement) : la stèle les garde jusqu'à l'arrivée de l'onde ou de la vague. Null : rien n'a bougé. */
    val totalsBefore: RoomTotalsBefore? = null,
    /** Jeu mortel (rejeu du tour uniquement) : parcours du point laser sur les cartes adverses de cette salle, ou null. */
    val deadly: DeadlyPlan? = null,
    /** Loge : cinq sièges en dé, le centre réservé à une personne. */
    val lobby: Boolean = false,
    /** Box-office : le camp qui mène est celui qui a le plus d'ATK. */
    val scoredByAtk: Boolean = false,
    /** Entracte (rejeu du tour uniquement) : le rideau se ferme sur cette salle et cache le départ des flops. */
    val intermission: IntermissionUi? = null,
    /** Remake (rejeu du tour uniquement) : les cartes qui reviennent sous le faisceau et le clap. */
    val remake: RemakeUi? = null,
    /** Doublure : vos cartes flop sur lesquelles une pose peut se faire. */
    val replaceable: Set<String> = emptySet(),
    /** Cinéma Ambulant : vos cartes qui peuvent partir ce tour-ci ; elles flottent au-dessus de leur siège. */
    val movable: Set<String> = emptySet(),
    /** Doublure (rejeu du tour uniquement) : les affiches arrachées sous les cartes qui les remplacent. */
    val understudy: UnderstudyUi? = null,
) {
    val lead: RoomLead get() = if (scoredByAtk) roomLead(myAtk, theirAtk) else roomLead(myPv, theirPv)
    val isMyZoneFull: Boolean get() = mySlots.count { it != null } >= mySlots.size
}

/** Carte de la main touchée par l'effet d'une salle, avec le libellé du bonus ou du malus. */
@Immutable
data class HandBonusUi(val cardId: String, val title: String, val label: String, val positive: Boolean)

/** Survol d'un glisser au-dessus de la salle. */
enum class DragHover { NONE, VALID, INVALID }

/** Rôle de la salle pendant le déroulé du combat : la salle en cours est mise en avant, les autres s'estompent. */
enum class RoomFocus { NONE, ACTIVE, DIMMED }

/** Agrandissement de la salle qui se bat (1,0 = taille normale). */
internal const val ACTIVE_ROOM_ZOOM = 1.10f

/** Qui attaque à cet instant dans la salle en cours : l'adversaire (vers nos cartes) ou nous (vers les siennes). */
enum class RoomAttack { NONE, THEIRS, MINE }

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

internal fun roomThemeGradient(art: RoomArt): Brush = when (art) {
    RoomArt.NEUTRAL -> Brush.verticalGradient(listOf(Color(0xFF242C3D), Color(0xFF131722), Color(0xFF0A0D14)))
    RoomArt.IMAX -> Brush.verticalGradient(listOf(Color(0xFF13365E), Color(0xFF0C1B33), Color(0xFF070F1E)))
    RoomArt.ART_HOUSE -> Brush.verticalGradient(listOf(Color(0xFF481B30), Color(0xFF240E1B), Color(0xFF12070D)))
    RoomArt.DRIVE_IN -> Brush.verticalGradient(listOf(Color(0xFF592D1B), Color(0xFF291515), Color(0xFF120A0B)))
    RoomArt.ARMORED -> Brush.verticalGradient(listOf(Color(0xFF323D47), Color(0xFF182026), Color(0xFF0B0E12)))
    RoomArt.OPEN_CASTING -> Brush.verticalGradient(listOf(Color(0xFF523F13), Color(0xFF291E09), Color(0xFF120C03)))
    RoomArt.SILENT_FILM -> Brush.verticalGradient(listOf(Color(0xFF383631), Color(0xFF1E1D1B), Color(0xFF0E0E0D)))
    RoomArt.BIG_SCREEN -> Brush.verticalGradient(listOf(Color(0xFF4A1520), Color(0xFF260A11), Color(0xFF120508)))
    RoomArt.MIDNIGHT -> Brush.verticalGradient(listOf(Color(0xFF1B1F55), Color(0xFF0E102D), Color(0xFF060714)))
    RoomArt.MATINEE -> Brush.verticalGradient(listOf(Color(0xFF5A3F2A), Color(0xFF2E1F18), Color(0xFF150E0B)))
    RoomArt.MASTERCLASS -> Brush.verticalGradient(listOf(Color(0xFF1F4038), Color(0xFF0F211D), Color(0xFF07100E)))
    RoomArt.RED_CARPET -> Brush.verticalGradient(listOf(Color(0xFF5C1620), Color(0xFF300A11), Color(0xFF150407)))
    RoomArt.FESTIVAL -> Brush.verticalGradient(listOf(Color(0xFF4C1E52), Color(0xFF27102A), Color(0xFF120714)))
    RoomArt.RETROSPECTIVE -> Brush.verticalGradient(listOf(Color(0xFF463220), Color(0xFF231910), Color(0xFF100B07)))
    RoomArt.MARATHON -> Brush.verticalGradient(listOf(Color(0xFF1E4426), Color(0xFF102414), Color(0xFF071009)))
    RoomArt.EIGHTIES -> Brush.verticalGradient(listOf(Color(0xFF4A1757), Color(0xFF1A1240), Color(0xFF0A0820)))
    RoomArt.CLASSIC -> Brush.verticalGradient(listOf(Color(0xFF3F3A28), Color(0xFF201D14), Color(0xFF0F0E09)))
    RoomArt.NEW_RELEASES -> Brush.verticalGradient(listOf(Color(0xFF10464C), Color(0xFF092428), Color(0xFF041113)))
    RoomArt.HOMAGE -> Brush.verticalGradient(listOf(Color(0xFF4A2340), Color(0xFF261221), Color(0xFF12080F)))
    RoomArt.VIDEO_STORE -> Brush.verticalGradient(listOf(Color(0xFF12354F), Color(0xFF0A1C2A), Color(0xFF050D14)))
    RoomArt.EDITING_ROOM -> Brush.verticalGradient(listOf(Color(0xFF2F4A1A), Color(0xFF18260D), Color(0xFF0B1206)))
    RoomArt.RECALL -> Brush.verticalGradient(listOf(Color(0xFF522A4A), Color(0xFF2A1526), Color(0xFF130912)))
    RoomArt.VIP -> Brush.verticalGradient(listOf(Color(0xFF4A3A55), Color(0xFF261E2C), Color(0xFF110D15)))
    RoomArt.POPCORN_BAR -> Brush.verticalGradient(listOf(Color(0xFF5C3A10), Color(0xFF2F1D08), Color(0xFF160D03)))
    RoomArt.CRITIC -> Brush.verticalGradient(listOf(Color(0xFF3A1414), Color(0xFF1E0A0A), Color(0xFF0E0404)))
    RoomArt.DARK_ROOM -> Brush.verticalGradient(listOf(Color(0xFF1C1C20), Color(0xFF0E0E11), Color(0xFF050506)))
    RoomArt.FLOP_ROOM -> Brush.verticalGradient(listOf(Color(0xFF4A3318), Color(0xFF261A0C), Color(0xFF120C05)))
    RoomArt.CONVENTION -> Brush.verticalGradient(listOf(Color(0xFF183A5A), Color(0xFF0C1E30), Color(0xFF060E17)))
    RoomArt.EXCLUSIVE -> Brush.verticalGradient(listOf(Color(0xFF4D1A2A), Color(0xFF280D15), Color(0xFF12060A)))
    RoomArt.BOX_OFFICE -> Brush.verticalGradient(listOf(Color(0xFF244A22), Color(0xFF132611), Color(0xFF081108)))
    RoomArt.TICKET_BOOTH -> Brush.verticalGradient(listOf(Color(0xFF553018), Color(0xFF2C180C), Color(0xFF140B05)))
    RoomArt.PREMIERE -> Brush.verticalGradient(listOf(Color(0xFF2B2766), Color(0xFF161434), Color(0xFF0A0918)))
    RoomArt.FREE_SCREENING -> Brush.verticalGradient(listOf(Color(0xFF14504A), Color(0xFF0A2926), Color(0xFF041211)))
    RoomArt.INTIMATE -> Brush.verticalGradient(listOf(Color(0xFF4A2A14), Color(0xFF26150A), Color(0xFF110904)))
    RoomArt.LOBBY -> Brush.verticalGradient(listOf(Color(0xFF3E3350), Color(0xFF201A2A), Color(0xFF0F0C14)))
    RoomArt.INTERMISSION -> Brush.verticalGradient(listOf(Color(0xFF55182E), Color(0xFF2B0B18), Color(0xFF14040B)))
    RoomArt.REMAKE -> Brush.verticalGradient(listOf(Color(0xFF4C4018), Color(0xFF26200C), Color(0xFF110E05)))
    RoomArt.UNDERSTUDY -> Brush.verticalGradient(listOf(Color(0xFF203650), Color(0xFF111D2C), Color(0xFF080E16)))
    RoomArt.REBOOT -> Brush.verticalGradient(listOf(Color(0xFF16453A), Color(0xFF0B241E), Color(0xFF05110E)))
    RoomArt.SCRIPT_LEAK -> Brush.verticalGradient(listOf(Color(0xFF54351C), Color(0xFF2B1B0E), Color(0xFF140C06)))
    RoomArt.PIRACY -> Brush.verticalGradient(listOf(Color(0xFF3F1B1B), Color(0xFF1F0D12), Color(0xFF0E0608)))
    RoomArt.RUSHES -> Brush.verticalGradient(listOf(Color(0xFF2C3A4A), Color(0xFF171F29), Color(0xFF0A0E13)))
    RoomArt.TRAVELING_CINEMA -> Brush.verticalGradient(listOf(Color(0xFF4F2418), Color(0xFF29120C), Color(0xFF130806)))
    RoomArt.HIDDEN -> Brush.verticalGradient(listOf(Color(0xFF351A47), Color(0xFF1A0D24), Color(0xFF0C0612)))
}

/**
 * Grande Stèle 3D de la Salle :
 * - Arche de cinéma biseautée avec encadrement métal & couleur studio épurée.
 * - Titre blanc contouré de noir (sans cadre) et description claire.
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
    // Totaux touchés par un effet : les anciens restent affichés jusqu'à l'arrivée de l'onde ou de la vague, comme les cartes
    val before = room.totalsBefore
    val totalsKey = listOf(room.myPv, room.myAtk, room.theirPv, room.theirAtk, before)
    val animated = rememberMotionEnabled()
    val totalsLanded = remember(totalsKey) { mutableStateOf(before == null || !animated) }
    LaunchedEffect(totalsKey) {
        if (before != null && animated) {
            delay(before.delayMillis.toLong())
            totalsLanded.value = true
        }
    }
    val shown = if (totalsLanded.value || before == null) room else room.copy(
        myPv = before.myPv, myAtk = before.myAtk, theirPv = before.theirPv, theirAtk = before.theirAtk,
    )
    // Appui : la stèle se réduit de 2 % tant que le doigt est dessus, pour un retour tactile et visuel
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(if (motion) 90 else 0), label = "press")
    // Salle non révélée : rien ne s'ouvre, la stèle tremble et le téléphone vibre comme pour un refus
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    val onRejected = {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
        if (motion) scope.launch { RejectShakeDegrees.forEach { shake.snapTo(it); delay(20.milliseconds) } }
    }

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale; rotationZ = shake.value }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = if (targetable) "Poser la carte sélectionnée ici" else "Voir la salle",
                onClick = { if (room.revealed) onClick() else onRejected() },
                onLongClick = { if (room.revealed) onLongClick() else onRejected() },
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

            // Informations de la salle au centre, tailles calculées pour tout afficher sans débordement
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = StelaContentSidePadding, vertical = StelaContentVerticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                val title = if (room.revealed) room.name.uppercase() else "SALLE MYSTÈRE"
                val description = if (room.revealed) room.shortEffect.ifEmpty { room.effectText } else "Révélée tour ${room.revealTurn}"
                val fit = rememberStelaTextFit(
                    title = title,
                    description = description,
                    maxWidth = maxWidth,
                    maxHeight = maxHeight,
                    maxTitleSp = if (compact) 14f else 18f,
                )
                // Effet terminé : le texte se grise, après le temps de le lire et de voir l'effet se jouer
                val spentFraction by animateFloatAsState(
                    targetValue = if (room.effectSpent) 1f else 0f,
                    animationSpec = if (motion && room.effectSpent) tween(StelaSpentFadeMillis, StelaSpentDelayMillis) else tween(0),
                    label = "spent",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Titre blanc à contour noir, sans cadre, toujours sur une ligne
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OutlinedStelaTitle(text = title, sizeSp = fit.titleSp)
                    }

                    Text(
                        text = stelaStatColors(description, spentFraction),
                        color = lerp(Color.White, BattleColors.Flop, spentFraction),
                        style = fit.descriptionStyle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = StelaTextSidePadding, end = StelaTextSidePadding, top = StelaTextTopPadding),
                    )
                }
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
            pv = shown.theirPv,
            atk = shown.theirAtk,
            isMine = false,
            isWinner = room.revealed && shown.lead == RoomLead.THEIRS,
            scoredByAtk = room.scoredByAtk,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .offset(y = (-11).dp),
        )

        // Médaillon de score inférieur (Joueur) incrusté à la base de la stèle
        StelaScoreBadge(
            pv = shown.myPv,
            atk = shown.myAtk,
            isMine = true,
            isWinner = room.revealed && shown.lead == RoomLead.MINE,
            scoredByAtk = room.scoredByAtk,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset(y = 11.dp),
        )
    }
}

/** Montant et sigle d'une statistique : « +1 ATK », « PV ÷2 », « 3 PV ». */
private val StelaStatPattern = Regex("""(?:[+−]?\d+ )?(?:ATK|PV)(?: ÷\d+)?""")

/** Texte de stèle où tout ce qui touche l'ATK est en orange et tout ce qui touche les PV en vert. */
internal fun stelaStatColors(text: String, spentFraction: Float = 0f): AnnotatedString = buildAnnotatedString {
    append(text)
    StelaStatPattern.findAll(text).forEach { match ->
        val color = if ("ATK" in match.value) BattleColors.Atk else BattleColors.StatBonus
        addStyle(SpanStyle(color = lerp(color, BattleColors.Flop, spentFraction)), match.range.first, match.range.last + 1)
    }
}

/** Tailles (en sp) retenues pour le titre et la description de la stèle. */
private class StelaTextFit(val titleSp: Float, val descriptionStyle: TextStyle)

private const val MinStelaSp = 5.5f
private const val ComfortStelaSp = 11f
private const val MaxDescriptionSp = 13f
private const val StelaSpentDelayMillis = 1500
private const val StelaSpentFadeMillis = 500
private val StelaOutlineWidth = 3.dp
/** Marges du contenu de la stèle : titre et description restent à distance du bord et des médaillons. */
private val StelaContentSidePadding = 10.dp
private val StelaContentVerticalPadding = 20.dp
private val StelaTextSidePadding = 6.dp
private val StelaTextTopPadding = 6.dp

private fun stelaTitleStyle(sizeSp: Float) = TextStyle(
    fontSize = sizeSp.sp,
    // Sans cela le titre hérite de la hauteur de ligne du thème (24 sp) et prend la place de la description
    lineHeight = (sizeSp * 1.2f).sp,
    fontWeight = FontWeight.Black,
    letterSpacing = 0.8.sp,
    textAlign = TextAlign.Center,
)

/** Style de la description, le même pour la mesure et pour l'affichage : sinon le texte est tronqué. */
private fun stelaDescriptionStyle(base: TextStyle, sizeSp: Float) = base.merge(
    TextStyle(
        fontSize = sizeSp.sp,
        lineHeight = (sizeSp * 1.2f).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
        textAlign = TextAlign.Center,
    ),
)

/**
 * Choisit les tailles pour que tout tienne dans la stèle : le titre tient sur une ligne, la description sur 3 au plus.
 * La description rétrécit d'abord ; sous [ComfortStelaSp], c'est le titre qui cède de la place.
 */
@Composable
private fun rememberStelaTextFit(
    title: String,
    description: String,
    maxWidth: Dp,
    maxHeight: Dp,
    maxTitleSp: Float,
): StelaTextFit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = LocalTextStyle.current
    return remember(measurer, density, baseStyle, title, description, maxWidth, maxHeight, maxTitleSp) {
        with(density) {
            fun measureTitle(sp: Float) = measurer.measure(
                text = title,
                style = baseStyle.merge(stelaTitleStyle(sp)),
                softWrap = false,
                maxLines = 1,
                constraints = Constraints(maxWidth = (maxWidth - StelaOutlineWidth).roundToPx()),
            )
            val descriptionWidth = (maxWidth - StelaTextSidePadding * 2).coerceAtLeast(0.dp).roundToPx()
            fun fits(sp: Float, titleHeightPx: Int): Boolean {
                val height = (maxHeight - titleHeightPx.toDp() - StelaTextTopPadding).coerceAtLeast(0.dp).roundToPx()
                val result = measurer.measure(
                    text = description,
                    style = stelaDescriptionStyle(baseStyle, sp),
                    maxLines = 3,
                    constraints = Constraints(maxWidth = descriptionWidth, maxHeight = height),
                )
                // hasVisualOverflow couvre aussi la troncature par maxLines ("...") que les drapeaux de taille ne signalent pas
                return !result.didOverflowWidth && !result.didOverflowHeight && !result.hasVisualOverflow
            }

            var titleSp = maxTitleSp
            while (measureTitle(titleSp).didOverflowWidth && titleSp > MinStelaSp) titleSp -= 0.5f
            var descriptionSp = MaxDescriptionSp
            while (true) {
                if (fits(descriptionSp, measureTitle(titleSp).size.height)) break
                when {
                    descriptionSp > ComfortStelaSp -> descriptionSp -= 0.5f
                    titleSp > ComfortStelaSp -> titleSp -= 0.5f
                    descriptionSp > MinStelaSp -> descriptionSp -= 0.5f
                    else -> break
                }
            }
            StelaTextFit(titleSp, stelaDescriptionStyle(baseStyle, descriptionSp))
        }
    }
}

/** Titre doré à contour noir, sur une seule ligne, lisible sur toutes les couleurs de salle. */
@Composable
private fun OutlinedStelaTitle(text: String, sizeSp: Float, modifier: Modifier = Modifier) {
    val style = stelaTitleStyle(sizeSp)
    val outlineWidth = with(LocalDensity.current) { StelaOutlineWidth.toPx() }
    Box(modifier) {
        Text(
            text = text,
            style = style.copy(drawStyle = Stroke(width = outlineWidth, join = StrokeJoin.Round)),
            color = Color.Black,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = text,
            style = style,
            color = BattleColors.Gold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Médaillon 3D incrusté au bord de la stèle :
 * Affiche la vie (grand chiffre central) et l'attaque dans un écusson métallique biseauté.
 */
@Composable
private fun StelaScoreBadge(
    pv: Int,
    atk: Int,
    isMine: Boolean,
    isWinner: Boolean,
    modifier: Modifier = Modifier,
    scoredByAtk: Boolean = false,
) {
    // Le chiffre qui décide la salle (PV, ou ATK en Box-office), pour le camp qui mène, grossit puis revient à sa taille normale
    val motion = rememberMotionEnabled()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(isWinner) {
        if (isWinner && motion) {
            pulse.animateTo(1.3f, tween(180))
            pulse.animateTo(1f, tween(260))
        }
    }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Mêmes HexBadge ATK et PV que sur les cartes, en plus grand : PV aux bords gauche, ATK au bord droit
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatBadge(
                kind = StatKind.PV,
                value = pv,
                size = 30.dp,
                textColor = if (isWinner && !scoredByAtk) BattleColors.Gold else Color.White,
                modifier = Modifier.graphicsLayer {
                    scaleX = if (scoredByAtk) 1f else pulse.value
                    scaleY = if (scoredByAtk) 1f else pulse.value
                },
            )
            StatBadge(
                kind = StatKind.ATK,
                value = atk,
                size = 30.dp,
                textColor = if (isWinner && scoredByAtk) BattleColors.Gold else Color.White,
                modifier = Modifier.graphicsLayer {
                    scaleX = if (scoredByAtk) pulse.value else 1f
                    scaleY = if (scoredByAtk) pulse.value else 1f
                },
            )
        }
    }
}

/**
 * Tapis rouge de chaque moitié de salle : il part de la stèle et se déroule vers le bord de son camp,
 * le rouleau en tête d'avance. [mineProgress] et [theirsProgress] vont de 0 (roulé) à 1 (déroulé).
 */
@Composable
private fun RoomCarpet(mineProgress: Float, theirsProgress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        // Le tapis rentre de 12 dp sous la stèle : les coins coupés du haut et du bas ne laissent plus de vide
        val stelaHalf = (42.dp - 12.dp).toPx()
        val carpetW = size.width * 0.9f
        val left = (size.width - carpetW) / 2f
        val centerY = size.height / 2f
        drawCarpetHalf(left, carpetW, centerY + stelaHalf, towardBottom = true, progress = mineProgress)
        drawCarpetHalf(left, carpetW, centerY - stelaHalf, towardBottom = false, progress = theirsProgress)
    }
}

private fun DrawScope.drawCarpetHalf(left: Float, width: Float, anchorY: Float, towardBottom: Boolean, progress: Float) {
    if (progress <= 0f) return
    val reach = if (towardBottom) size.height - anchorY else anchorY
    val length = reach * progress
    val leadY = if (towardBottom) anchorY + length else anchorY - length
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFA11C2C), Color(0xFF6E0F1A))),
        topLeft = Offset(left, minOf(anchorY, leadY)),
        size = androidx.compose.ui.geometry.Size(width, length),
    )
    // Ornementure dorée : filets sur les bords gauche et droit uniquement (pas de bord contre la stèle)
    val gold = BattleColors.Gold
    val top = minOf(anchorY, leadY)
    val inset = 3.dp.toPx()
    for (x in listOf(left, left + width)) {
        drawLine(gold, Offset(x, top), Offset(x, top + length), strokeWidth = 1.5.dp.toPx())
    }
    for (x in listOf(left + inset, left + width - inset)) {
        drawLine(gold.copy(alpha = 0.6f), Offset(x, top), Offset(x, top + length), strokeWidth = 0.6.dp.toPx())
    }
    drawCarpetRoll(left, width, leadY, towardBottom)
}

/**
 * Rouleau de tapis vu de côté : cylindre horizontal ombré de haut en bas, ombre portée sur le tapis,
 * et galons dorés près des extrémités.
 */
private fun DrawScope.drawCarpetRoll(left: Float, width: Float, centerY: Float, towardBottom: Boolean) {
    val radius = 8.dp.toPx()
    val right = left + width
    val dir = if (towardBottom) 1f else -1f

    // Ombre portée sur le tapis, côté stèle
    val shadowH = 12.dp.toPx()
    val shadowFar = centerY - dir * (radius + shadowH)
    val shadowNear = centerY - dir * radius
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (towardBottom) listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))
            else listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
            startY = minOf(shadowFar, shadowNear),
            endY = maxOf(shadowFar, shadowNear),
        ),
        topLeft = Offset(left, minOf(shadowFar, shadowNear)),
        size = Size(width, shadowH),
    )

    // Corps cylindrique : ombre, reflet net près du haut, retour de lumière en bas
    val top = centerY - radius
    val bodyBrush = Brush.verticalGradient(
        0f to Color(0xFF3A060D),
        0.22f to Color(0xFFB8283A),
        0.34f to Color(0xFFF0586A),
        0.5f to Color(0xFFB01C2E),
        0.82f to Color(0xFF560A14),
        0.93f to Color(0xFF7A1424),
        1f to Color(0xFF2A0409),
        startY = top,
        endY = centerY + radius,
    )
    drawRoundRect(
        brush = bodyBrush,
        topLeft = Offset(left, top),
        size = Size(width, radius * 2f),
        cornerRadius = CornerRadius(1.5.dp.toPx()),
    )

    // Mêmes filets dorés que le tapis (bord 1,5 dp + filet fin à 3 dp), ombrés comme le cylindre
    val inset = 3.dp.toPx()
    val gildBrush = Brush.verticalGradient(
        0f to GildDark,
        0.3f to GildLight,
        0.6f to BattleColors.Gold,
        1f to GildDark,
        startY = top,
        endY = centerY + radius,
    )
    for (x in listOf(left, right)) {
        drawLine(gildBrush, Offset(x, top), Offset(x, top + radius * 2f), strokeWidth = 1.5.dp.toPx())
    }
    for (x in listOf(left + inset, right - inset)) {
        drawLine(gildBrush, Offset(x, top), Offset(x, top + radius * 2f), strokeWidth = 0.6.dp.toPx(), alpha = 0.6f)
    }

    // Fine ligne de lumière sur le dessus
    drawLine(
        color = Color.White.copy(alpha = 0.28f),
        start = Offset(left + radius * 0.6f, top + radius * 0.62f),
        end = Offset(right - radius * 0.6f, top + radius * 0.62f),
        strokeWidth = 1.dp.toPx(),
    )
}

/** Secousse d'une stèle refusée : légère rotation qui s'amortit, en degrés. */
internal val RejectShakeDegrees = floatArrayOf(-1.5f, 1.5f, -1f, 1f, -0.5f, 0.5f, 0f)

/** Tons de la dorure : reflet clair et creux sombre, déclinés de l'or de la salle. */
private val GildLight = Color(0xFFF3DB94)
private val GildDark = Color(0xFF5E4214)

/** Espace entre les cartes d'une grille 2×2. */
private val SlotGap = ROOM_SLOT_GAP_DP.dp

/**
 * 2×2 sièges de cartes avec emplacements biseautés façon tapis de jeu.
 * Ordre de remplissage : HAUT/GAUCHE, HAUT/DROITE, BAS/GAUCHE, BAS/DROITE, où HAUT est la rangée près de la stèle.
 * [mirrored] : la grille adverse, retournée pour que sa rangée près de la stèle soit aussi remplie en premier.
 */
@Composable
private fun SlotGrid(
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
private fun gridMeasure(report: ((Int, androidx.compose.ui.geometry.Rect) -> Unit)?, active: Boolean, key: Int): Modifier =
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

/** Shader AGSL : anneau d'or qui se propage, halo qui s'éteint et rayons tournants. Android 13+ uniquement. */
private const val PlacementGlowSkSL = """
uniform float2 size;
uniform float2 card;
uniform float progress;
half4 main(float2 coord) {
    float2 c = coord - size * 0.5;
    // Distance signée au bord de la carte (négative dessous, positive au dehors)
    float2 q = abs(c) - card;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
    float reach = size.x * 0.5 - card.x;
    float rays = pow(0.5 + 0.5 * cos(atan(c.y, c.x) * 10.0 + progress * 2.0), 4.0);
    float ring = exp(-pow((d - progress * reach) / 5.0, 2.0));
    float halo = exp(-max(d, 0.0) / (reach * 0.45)) * (1.0 - progress);
    float a = clamp(ring * 0.9 + halo * (0.35 + 0.85 * rays), 0.0, 1.0) * (1.0 - progress * progress);
    float3 col = mix(float3(1.0, 0.55, 0.15), float3(1.0, 0.92, 0.55), exp(-max(d, 0.0) / (reach * 0.3)));
    return half4(col * a, a);
}
"""

/**
 * Lueur dorée qui jaillit de l'emplacement quand une carte s'y pose (ajout d'un id entre deux compositions).
 * Pas de lueur au premier affichage, ni quand une carte est retirée. Repli en dégradé radial sous Android 13.
 */
@Composable
private fun placementGlowModifier(cardId: String?, quiet: Boolean = false): Modifier {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    var firstComposition by remember { mutableStateOf(true) }
    LaunchedEffect(cardId) {
        if (firstComposition) {
            firstComposition = false
            return@LaunchedEffect
        }
        if (cardId != null && motion && !quiet) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(PlacementGlowSkSL) else null }
    // Dessinée dans l'emplacement lui-même : le centre de la lueur est exactement le centre de la carte
    return Modifier.drawBehind {
        val p = progress.value
        if (p >= 1f) return@drawBehind
        // Marge de 70 % de la carte de chaque côté pour laisser la lueur déborder
        val marginX = size.width * 0.7f
        val marginY = size.height * 0.7f
        val glowW = size.width + 2 * marginX
        val glowH = size.height + 2 * marginY
        translate(left = -marginX, top = -marginY) {
            if (Build.VERSION.SDK_INT >= 33 && shader != null) {
                drawGlowShader(shader, p, glowW, glowH, size.width / 2f, size.height / 2f)
            } else {
                drawGlowFallback(p, glowW, glowH)
            }
        }
    }
}

@RequiresApi(33)
private fun DrawScope.drawGlowShader(
    shader: RuntimeShader,
    progress: Float,
    glowW: Float,
    glowH: Float,
    cardHalfW: Float,
    cardHalfH: Float,
) {
    shader.setFloatUniform("size", glowW, glowH)
    shader.setFloatUniform("card", cardHalfW, cardHalfH)
    shader.setFloatUniform("progress", progress)
    drawRect(brush = ShaderBrush(shader), size = Size(glowW, glowH), blendMode = BlendMode.Plus)
}

private fun DrawScope.drawGlowFallback(progress: Float, glowW: Float, glowH: Float) {
    val fade = (1f - progress) * (1f - progress)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE08A).copy(alpha = 0.7f * fade), Color.Transparent),
            center = Offset(glowW / 2f, glowH / 2f),
            radius = minOf(glowW, glowH) / 2f * (0.35f + 0.65f * progress),
        ),
        size = Size(glowW, glowH),
        blendMode = BlendMode.Plus,
    )
}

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
