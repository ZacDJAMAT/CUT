package com.saturne.cut.ui.screens.deck

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.saturne.cut.domain.deck.DeckSlot
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.icon
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.roundToInt

// Déployées, les cartes ont exactement la taille de celles de la collection : mêmes colonnes, même écart, même marge sur les côtés.
// Ces deux valeurs règlent la taille des cartes de la page : plus elles sont grandes, plus les cartes sont petites
internal val DeckSideMargin = 18.dp
internal val DeckCardGap = 10.dp
private val CompactGap = 6.dp
private val WellOutset = 2.dp
private val CastingDividerHeight = 16.dp
private const val FOLD_MILLIS = 320
private const val FILM_SLOTS = 8
private const val EXPANDED_COLUMNS = 4
private const val COMPACT_COLUMNS = 6

/**
 * Les 12 places du deck. Déployées : 4 colonnes sur 3 rangées (deux de films et séries, une de casting), cartes à la taille de la
 * collection. Repliées ([compact], pendant qu'on fait défiler la collection) : 2 rangées de 6 petites vignettes, pour laisser la place aux cartes.
 * [selectedId] : carte du deck choisie ; [replaceTargets] : non nul quand on cherche quelle carte remplacer, ce sont celles qui peuvent
 * céder leur place (les autres s'éteignent).
 */
@Composable
internal fun DeckSlotsPanel(
    deck: DeckSummary,
    compact: Boolean,
    selectedId: Int?,
    replaceTargets: Set<Int>?,
    onCardClick: (DeckCardItem) -> Unit,
    onCardLongClick: (DeckCardItem) -> Unit,
    onEmptySlotClick: (DeckSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    // Les cartes déjà là à l'ouverture du deck n'ont pas à « tomber » : seules celles qu'on ajoute ensuite arrivent en rebondissant.
    // L'ensemble vit ici, hors du changement de disposition : replier ou déployer le deck ne rejoue pas l'arrivée
    val arrived = remember(deck.id) { HashSet(deck.cardIds) }
    val pulse = if (replaceTargets != null && motion) rememberTargetPulse() else null
    val view = SlotsView(deck, selectedId, replaceTargets, arrived, pulse, onCardClick, onCardLongClick, onEmptySlotClick)
    // 0 : déployé, 1 : replié. Lu seulement à la mise en page : la transition ne recompose pas les cartes
    val fold = animateFloatAsState(
        if (compact) 1f else 0f, if (motion) tween(FOLD_MILLIS, easing = FastOutSlowInEasing) else snap(), label = "deckSlotsFold",
    )
    // Pas de cadre ni de `clip` : les places sont creusées à même la scène, et les pastilles débordent des cartes
    Box(modifier.fillMaxWidth()) {
        FoldingSlots(view, fold)
    }
}

/** Tout ce que les deux dispositions ont en commun, pour ne pas répéter dix paramètres. */
private class SlotsView(
    val deck: DeckSummary,
    val selectedId: Int?,
    val replaceTargets: Set<Int>?,
    val arrived: MutableSet<Int>,
    val pulse: State<Float>?,
    val onCardClick: (DeckCardItem) -> Unit,
    val onCardLongClick: (DeckCardItem) -> Unit,
    val onEmptySlotClick: (DeckSlot) -> Unit,
)

/**
 * Une seule disposition pour les deux tailles : chaque place glisse de sa case déployée (4 colonnes) à sa case repliée (6 colonnes)
 * en rétrécissant. Les cartes sont mesurées une fois, à la grande taille, puis réduites par une couche graphique ; la hauteur du
 * panneau suit le même mouvement, si bien qu'aucune carte n'en sort en route.
 */
@Composable
private fun FoldingSlots(view: SlotsView, fold: State<Float>) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            DeckStructure.slots.forEachIndexed { index, slot ->
                val card = view.deck.slots[index]
                key(index, card?.id) {
                    Box(Modifier.slotWell(), propagateMinConstraints = true) {
                        if (card == null) {
                            EmptyDeckSlot(slot, dimmed = view.replaceTargets != null) { view.onEmptySlotClick(slot) }
                        } else {
                            FilledSlot(card, view)
                        }
                    }
                }
            }
            Box(Modifier.graphicsLayer { alpha = (1f - fold.value * 2f).coerceAtLeast(0f) }) { CastingDivider() }
        },
    ) { measurables, constraints ->
        val total = constraints.maxWidth
        val gap = DeckCardGap.toPx()
        val compactGap = CompactGap.toPx()
        val width = (total - gap * (EXPANDED_COLUMNS - 1)) / EXPANDED_COLUMNS
        val height = width / DECK_CARD_RATIO
        val compactWidth = (total - compactGap * (COMPACT_COLUMNS - 1)) / COMPACT_COLUMNS
        val compactHeight = compactWidth / DECK_CARD_RATIO
        val divider = CastingDividerHeight.toPx()

        val card = Constraints.fixed(width.toInt(), height.toInt())
        val slots = measurables.take(DeckStructure.SIZE).map { it.measure(card) }
        val casting = measurables.last().measure(Constraints.fixed(total, divider.roundToInt()))

        val f = fold.value
        val castingTop = 2 * (height + gap)
        val panel = lerp(3 * height + 3 * gap + divider, 2 * compactHeight + compactGap, f)
        layout(total, panel.roundToInt()) {
            casting.place(0, lerp(castingTop, compactHeight, f).roundToInt())
            slots.forEachIndexed { index, placeable ->
                val row = index / EXPANDED_COLUMNS
                val x = (index % EXPANDED_COLUMNS) * (width + gap)
                // La rangée du casting passe sous le séparateur
                val y = row * (height + gap) + if (index >= FILM_SLOTS) divider + gap else 0f
                val compactX = (index % COMPACT_COLUMNS) * (compactWidth + compactGap)
                val compactY = (index / COMPACT_COLUMNS) * (compactHeight + compactGap)
                placeable.placeWithLayer(lerp(x, compactX, f).roundToInt(), lerp(y, compactY, f).roundToInt()) {
                    val scale = lerp(1f, compactWidth / width, f)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }
}

@Composable
private fun FilledSlot(card: DeckCardItem, view: SlotsView) {
    val replacing = view.replaceTargets != null
    val isTarget = replacing && card.id in view.replaceTargets.orEmpty()
    val state = when {
        view.selectedId == card.id -> DeckCardState.SELECTED
        replacing && !isTarget -> DeckCardState.DIMMED
        else -> DeckCardState.NORMAL
    }
    val motion = rememberMotionEnabled()
    val arrive = remember { Animatable(if (card.id in view.arrived || !motion) 1f else 0.55f) }
    LaunchedEffect(Unit) {
        view.arrived += card.id
        if (arrive.value < 1f) arrive.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    val label = when {
        replacing && isTarget -> "Remplacer ${card.title}"
        else -> "Choisir ${card.title}"
    }
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = arrive.value; scaleY = arrive.value }
            .then(if (isTarget) Modifier.targetRing(view.pulse) else Modifier),
    ) {
        DeckBattleCard(card, Modifier.fillMaxWidth().deckCardGestures({ view.onCardClick(card) }, { view.onCardLongClick(card) }, label), state)
    }
}

/**
 * Le creux d'une place, un peu plus grand que la carte qui s'y loge : fond sombre, ombre portée par le bord du haut et arête
 * éclairée en bas, la lumière venant du projecteur.
 */
private fun Modifier.slotWell(): Modifier = drawWithCache {
    val out = WellOutset.toPx()
    val topLeft = Offset(-out, -out)
    val well = Size(size.width + 2 * out, size.height + 2 * out)
    val corner = CornerRadius(9.dp.toPx())
    val shadow = Brush.verticalGradient(
        listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), startY = -out, endY = size.height * 0.28f,
    )
    val edge = Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.85f), 0.6f to Color.Black.copy(alpha = 0.25f), 1f to Color.White.copy(alpha = 0.22f),
        startY = -out, endY = size.height + out,
    )
    val stroke = Stroke(1.5.dp.toPx())
    onDrawBehind {
        drawRoundRect(Color.Black.copy(alpha = 0.38f), topLeft, well, corner)
        drawRoundRect(shadow, topLeft, well, corner)
        drawRoundRect(edge, topLeft, well, corner, style = stroke)
    }
}

/** Anneau doré qui bat autour d'une carte qui peut céder sa place. [pulse] n'est lu qu'au dessin. */
private fun Modifier.targetRing(pulse: State<Float>?): Modifier = drawBehind {
    val a = pulse?.value ?: 1f
    drawRoundRect(
        BattleColors.Gold.copy(alpha = a), topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
        cornerRadius = CornerRadius(9.dp.toPx()), style = Stroke(2.5.dp.toPx()),
    )
}

@Composable
private fun rememberTargetPulse(): State<Float> =
    rememberInfiniteTransition(label = "targets").animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "targetPulse",
    )

/** Séparation entre les films et le casting : un filet doré, le mot CASTING au milieu. */
@Composable
private fun CastingDivider() {
    Row(
        Modifier.fillMaxWidth().height(CastingDividerHeight).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val line = Modifier.weight(1f).height(1.dp)
        Box(line.background(Brush.horizontalGradient(listOf(Color.Transparent, BattleColors.Gold.copy(alpha = 0.7f)))))
        Text("CASTING", color = BattleColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Box(line.background(Brush.horizontalGradient(listOf(BattleColors.Gold.copy(alpha = 0.7f), Color.Transparent))))
    }
}

/**
 * Place libre : le creux laissé vide, l'icône de ce qu'elle reçoit (film ou personne) et son coût maximum. La toucher
 * règle la collection sur ce qui peut y entrer.
 */
@Composable
internal fun EmptyDeckSlot(slot: DeckSlot, modifier: Modifier = Modifier, dimmed: Boolean = false, onClick: () -> Unit) {
    val type = if (slot.isPerson) "casting" else "film ou série"
    val tint = if (slot.isPerson) BattleColors.Gold else BattleColors.Mine
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier
            .aspectRatio(DECK_CARD_RATIO)
            .alpha(if (dimmed) 0.4f else 1f)
            .clip(shape)
            .clickable(onClickLabel = "Voir les cartes qui entrent ici", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Place libre, $type, coût ${slot.maxCost} au plus" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            (if (slot.isPerson) CardKind.ACTOR else CardKind.MOVIE).icon(), contentDescription = null,
            tint = tint.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth(0.46f).aspectRatio(1f),
        )
        Text(
            "≤${slot.maxCost}", color = BattleColors.EnergyGlow, fontWeight = FontWeight.Black, fontSize = 17.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
        )
    }
}

@Preview(widthDp = 400, name = "Places : vide, déployées")
@Composable
private fun SlotsEmptyPreview() = BattlePreviewSurface {
    DeckSlotsPanel(DeckPreviewData.emptyDeck, false, null, null, {}, {}, {})
}

@Preview(widthDp = 400, name = "Places : en cours, déployées")
@Composable
private fun SlotsPartialPreview() = BattlePreviewSurface {
    DeckSlotsPanel(DeckPreviewData.partialDeck, false, DeckPreviewData.partialDeck.slots.filterNotNull().first().id, null, {}, {}, {})
}

@Preview(widthDp = 400, name = "Places : complet, déployées")
@Composable
private fun SlotsFullPreview() = BattlePreviewSurface {
    DeckSlotsPanel(DeckPreviewData.fullDeck, false, null, null, {}, {}, {})
}

@Preview(widthDp = 400, name = "Places : à remplacer (3 cartes éligibles)")
@Composable
private fun SlotsReplacePreview() = BattlePreviewSurface {
    val deck = DeckPreviewData.fullDeck
    DeckSlotsPanel(deck, false, null, deck.slots.filterNotNull().take(3).map { it.id }.toSet(), {}, {}, {})
}

@Preview(widthDp = 400, name = "Places : repliées, en cours puis complet")
@Composable
private fun SlotsCompactPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DeckSlotsPanel(DeckPreviewData.partialDeck, true, null, null, {}, {}, {})
        DeckSlotsPanel(DeckPreviewData.fullDeck, true, null, null, {}, {}, {})
    }
}

@Preview(widthDp = 340, name = "Places : petit écran")
@Composable
private fun SlotsSmallPreview() = BattlePreviewSurface {
    DeckSlotsPanel(DeckPreviewData.partialDeck, false, null, null, {}, {}, {})
}
