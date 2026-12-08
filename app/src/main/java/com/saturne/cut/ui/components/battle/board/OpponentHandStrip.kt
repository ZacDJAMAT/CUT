package com.saturne.cut.ui.components.battle.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.PosterImage
import com.saturne.cut.ui.components.battle.card.tmdbSize
import com.saturne.cut.ui.components.battle.cardDescription
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.screens.packopening.components.CutCardBack
import com.saturne.cut.ui.theme.toPalette
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Rapport hauteur / largeur d'une carte de la main adverse. */
private const val RATIO = 1.4f
/** Assez large pour que les pastilles de deux voisines ne se touchent pas. */
private val Gap = 7.dp
/** Écart entre deux départs : assez pour les voir arriver une par une. */
internal const val OPPONENT_STAGGER_MILLIS = 220L
private val Side = 6.dp

/**
 * Fuite de Scénario : la main adverse à découvert, en petites cartes serrées contre le bord de son camp, avec coût, ATK et
 * PV (le bonus d'une personne). Une carte nouvelle arrive comme une pioche, en miroir : du haut à droite, de dos, puis elle
 * se retourne. Toucher une carte ouvre sa fiche.
 */
@Composable
fun OpponentHandStrip(
    cards: List<CardFaceUi>,
    tight: Boolean,
    onCardClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Cartes déjà montrées, gardées par l'appelant : la rangée disparaît pendant les combats sans que ses cartes revolent ensuite. */
    known: MutableSet<String> = remember { HashSet() },
) {
    val motion = rememberMotionEnabled()
    val window = LocalWindowInfo.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        // Taille fixe : les cartes ne grossissent pas pendant que la bande s'ouvre
        val height = (if (tight) BattleLayout.opponentHandTightHeight else BattleLayout.opponentHandHeight) - 10.dp
        val width = minOf(height / RATIO, 42.dp)
        // Serrées contre la droite ; au-delà de la largeur disponible elles se chevauchent
        val room = maxWidth - Side * 2
        val step = if (cards.size <= 1) 0.dp else minOf(width + Gap, (room - width) / (cards.size - 1))
        val start = maxWidth - Side - width - step * (cards.size - 1).coerceAtLeast(0)
        // Noté ici, après la composition des cartes : ce contenu se compose plus tard que la fonction qui l'englobe
        SideEffect { cards.forEach { known += it.id } }
        cards.forEachIndexed { i, card ->
            key(card.id) {
                val arriving = remember { motion && card.id !in known }
                val rank = remember { cards.filter { it.id !in known }.indexOfFirst { it.id == card.id }.coerceAtLeast(0) }
                val enter = remember { Animatable(if (arriving) 0f else 1f) }
                LaunchedEffect(Unit) {
                    if (arriving) {
                        delay((OPPONENT_STAGGER_MILLIS * rank).milliseconds)
                        enter.animateTo(1f, tween(DRAW_FLIGHT_MILLIS, easing = LinearEasing))
                    }
                }
                val x = animateFloatAsState(
                    (start + step * i).value, if (motion) spring(dampingRatio = 0.82f, stiffness = 320f) else snap(), label = "opponentX",
                )
                val flying by remember { derivedStateOf { enter.value < 1f } }
                Box(
                    Modifier
                        .offset { IntOffset(x.value.dp.roundToPx(), 6.dp.roundToPx()) }
                        .size(width, height)
                        .graphicsLayer {
                            val time = enter.value
                            if (time < 1f) {
                                val p = DrawEasing.transform(time)
                                val away = 1f - p
                                // Départ hors de l'écran, en haut à droite
                                val dx = window.containerSize.width - (origin.x + x.value.dp.toPx())
                                val dy = -(origin.y + size.height * 1.2f)
                                translationX = away * away * dx + 2f * away * p * dx * 0.35f
                                translationY = away * away * dy + 2f * away * p * 28.dp.toPx()
                                val s = 0.75f + 0.25f * p + 0.45f * sin(p * PI.toFloat())
                                scaleX = s
                                scaleY = s
                                rotationZ = -28f * away
                            }
                            alpha = if (time > 0f) 1f else 0f
                        }
                        .clickable(onClickLabel = "Voir la fiche", role = Role.Button) { onCardClick(card.id) }
                        .clearAndSetSemantics {
                            contentDescription = "Main adverse : ${cardDescription(card)}"
                            onClick("Voir la fiche") { onCardClick(card.id); true }
                        },
                ) {
                    Box(
                        if (!flying) Modifier.fillMaxSize() else Modifier.fillMaxSize().graphicsLayer {
                            val angle = flipAngle(enter.value)
                            rotationY = angle
                            cameraDistance = 16f * density
                            alpha = if (angle < 90f) 1f else 0f
                        },
                    ) { MiniCard(card, width, height) }
                    // Dos composé à sa taille d'origine puis réduit, hors de la mesure de la carte
                    if (flying) Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                        val scale = width / CardDimensions.Width
                        CutCardBack(
                            card.rarity,
                            Modifier.requiredSize(CardDimensions.Width, CardDimensions.Width * (height / width)).graphicsLayer {
                                val angle = flipAngle(enter.value)
                                scaleX = scale
                                scaleY = scale
                                rotationY = angle - 180f
                                cameraDistance = 16f * density
                                alpha = if (angle >= 90f) 1f else 0f
                            },
                            sized = false,
                        )
                    }
                }
            }
        }
    }
}

/** Affiche cerclée de la couleur de rareté, coût en haut à gauche, ATK et PV (ou le bonus d'une personne) en bas. */
@Composable
private fun MiniCard(card: CardFaceUi, width: Dp, height: Dp) {
    val shape = remember { RoundedCornerShape(5.dp) }
    val palette = remember(card.rarity) { card.rarity.toPalette() }
    val badge = width * 0.44f
    Box(Modifier.fillMaxSize()) {
        PosterImage(
            posterPath = card.posterPath, title = card.title, rarity = card.rarity, kind = card.kind,
            displayWidth = width, displayHeight = height, tmdbSize = CardSize.BOARD.tmdbSize(),
            modifier = Modifier.fillMaxSize().clip(shape).border(1.5.dp, palette.background, shape),
        )
        HexBadge(
            value = card.cost.toString(), color = BattleColors.Energy, contentDescription = "Coût ${card.cost}", size = badge,
            shape = CircleShape, modifier = Modifier.align(Alignment.TopStart).offset((-2).dp, (-2).dp),
        )
        val person = card.personBonus
        if (person != null) {
            val value = if (person.stat == StatKind.ATK) card.atk else card.pv
            StatBadge(
                kind = person.stat, value = value, plus = true, size = badge,
                modifier = Modifier.align(Alignment.BottomEnd).offset(2.dp, 3.dp),
            )
        } else {
            StatBadge(
                kind = StatKind.PV, value = card.pv, size = badge,
                modifier = Modifier.align(Alignment.BottomStart).offset((-2).dp, 3.dp),
            )
            StatBadge(kind = StatKind.ATK, value = card.atk, size = badge, modifier = Modifier.align(Alignment.BottomEnd).offset(2.dp, 3.dp))
        }
    }
}
