package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardGridDefaults
import com.saturne.cut.ui.components.LocalCardZoom
import com.saturne.cut.ui.components.LocalZoomedCardId
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.ZoomedCard
import com.saturne.cut.ui.components.clickableWithBounds
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay
import com.saturne.cut.ui.screens.packopening.components.duplicate.DuplicateSequence
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** Nombre de colonnes supposé tant que la grille du bilan n'a pas été mesurée (téléphone en portrait). */
internal const val SUMMARY_DEFAULT_COLUMNS = 2

private val SEND_BUTTON_TOP_PADDING_DP = 8.dp

/** Marge sous le bouton : il ne colle pas au bas du téléphone. */
private val SEND_BUTTON_BOTTOM_PADDING_DP = 16.dp

/**
 * Place verticale prise par le bouton fixé en bas, marges comprises. Le libellé grandit avec la taille de police du
 * système (jusqu'à deux lignes) : la hauteur minimale du bouton est majorée d'autant. Depuis Android 14, la mise à
 * l'échelle des polices n'est plus linéaire (les grands textes grossissent moins) : multiplier par l'échelle surestime
 * donc la hauteur, ce qui rend la réserve volontairement prudente.
 */
private fun fixedButtonReserve(fontScale: Float): Dp =
    SEND_BUTTON_MIN_HEIGHT_DP * fontScale.coerceAtLeast(1f) + SEND_BUTTON_TOP_PADDING_DP + SEND_BUTTON_BOTTOM_PADDING_DP

/**
 * Bilan du pack : grille des cartes qui défile, et bouton d'envoi dans la collection fixé en bas, toujours à portée.
 * Si la hauteur réellement disponible ne laisse pas une carte entière au-dessus du bouton fixe (téléphone en paysage),
 * le bouton défile avec les cartes, en dernier élément. Pendant l'envoi ([hideCards]), les cartes s'effacent et le
 * bouton disparaît ; leurs positions ne sont plus remontées, l'animation d'envoi part donc des dernières places connues.
 * L'encoche latérale (paysage) est réservée, comme dans la barre du haut, pour que ni carte ni bouton ne passe dessous.
 *
 * @param onColumnCountChanged nombre de colonnes réel de la grille, pour placer les cartes non mesurées pendant l'envoi.
 */
@Composable
internal fun PackSummaryView(
    pack: BoosterPackResult,
    sequence: DuplicateSequence,
    onSendToCollection: () -> Unit,
    modifier: Modifier = Modifier,
    onCardBoundsChanged: (String, Rect) -> Unit = { _, _ -> },
    onColumnCountChanged: (Int) -> Unit = {},
    hideCards: Boolean = false,
) {
    val gridState = rememberLazyGridState()
    ReportColumnCount(gridState, onColumnCountChanged)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))) {
        val buttonInGrid = maxHeight < fixedButtonReserve(fontScale) + summaryMinGridHeight(maxWidth)
        SummaryLayout(pack, sequence, gridState, buttonInGrid, onSendToCollection, onCardBoundsChanged, hideCards)
    }
}

/**
 * Grille du bilan et bouton d'envoi, fixé en bas ou en fin de grille selon [buttonInGrid]. Le bouton change alors de
 * parent : il est recréé quand [buttonInGrid] bascule (redimensionnement de fenêtre), son état interne repart de zéro.
 */
@Composable
private fun SummaryLayout(
    pack: BoosterPackResult,
    sequence: DuplicateSequence,
    gridState: LazyGridState,
    buttonInGrid: Boolean,
    onSendToCollection: () -> Unit,
    onCardBoundsChanged: (String, Rect) -> Unit,
    hideCards: Boolean,
) {
    val zoomCard = LocalCardZoom.current
    val sendButton: @Composable () -> Unit = {
        SendToCollectionButton(
            bestRarity = pack.packGlowRarity,
            // Invisible et inerte tant que les doublons n'ont pas fini d'exploser : la place reste réservée, la grille ne saute pas
            onClick = { if (sequence.done) onSendToCollection() },
            modifier = Modifier.alpha(if (sequence.done) 1f else 0f).padding(
                // Dans la grille, le contentPadding fournit déjà les marges latérales
                start = if (buttonInGrid) 0.dp else SUMMARY_HORIZONTAL_PADDING_DP,
                top = SEND_BUTTON_TOP_PADDING_DP,
                end = if (buttonInGrid) 0.dp else SUMMARY_HORIZONTAL_PADDING_DP,
                bottom = SEND_BUTTON_BOTTOM_PADDING_DP,
            ),
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(CardGridDefaults.MinCellWidth),
            state = gridState,
            verticalArrangement = Arrangement.spacedBy(SUMMARY_GRID_VERTICAL_SPACING_DP),
            horizontalArrangement = Arrangement.spacedBy(SUMMARY_GRID_HORIZONTAL_SPACING_DP),
            contentPadding = PaddingValues(
                start = SUMMARY_HORIZONTAL_PADDING_DP,
                top = SUMMARY_GRID_TOP_PADDING_DP,
                end = SUMMARY_HORIZONTAL_PADDING_DP,
                bottom = SUMMARY_GRID_BOTTOM_PADDING_DP,
            ),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer { alpha = if (hideCards) 0f else 1f }
        ) {
            // Un clic ouvre l'aperçu en grand
            // Un doublon qui a explosé quitte la grille : les cartes restantes glissent pour combler sa place
            items(pack.cards.filter { it.id !in sequence.removed }, key = { it.id }) { card ->
                SummaryCard(
                    card = card,
                    exploding = card.id in sequence.exploding,
                    clickable = sequence.done,
                    hidden = hideCards,
                    modifier = Modifier.animateItem(),
                    onBoundsChanged = onCardBoundsChanged,
                    onClick = { bounds -> zoomCard(ZoomedCard(card, bounds)) },
                )
            }
            if (buttonInGrid && !hideCards) {
                item(key = SEND_BUTTON_ITEM_KEY, span = { GridItemSpan(maxLineSpan) }) { sendButton() }
            }
        }
        if (!buttonInGrid && !hideCards) sendButton()
    }
}

/** Durée de la dissolution d'une carte doublon ; l'enchaînement est réglé par la séquence. */
private const val EXPLODE_ANIMATION_MS = 260

/** Gonflement maximal d'une carte qui explose (0,6 × 0,25 = 0,15 au plus, à mi-course). */
private const val EXPLODE_SWELL = 0.6f

/** Clé de l'élément « bouton d'envoi » de la grille, distincte des identifiants de cartes. */
private const val SEND_BUTTON_ITEM_KEY = "pack_summary_send_button"

/** Remonte le nombre de colonnes de la grille dès qu'il est connu, puis à chaque changement (rotation). */
@Composable
private fun ReportColumnCount(gridState: LazyGridState, onColumnCountChanged: (Int) -> Unit) {
    val callback by rememberUpdatedState(onColumnCountChanged)
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.maxSpan }
            .filter { it > 0 }
            .distinctUntilChanged()
            .collect { callback(it) }
    }
}

/** Carte du bilan ; sa position est remontée pour que l'animation vers le catalogue parte de là. */
@Composable
private fun SummaryCard(
    card: CutCardModel,
    exploding: Boolean,
    clickable: Boolean,
    hidden: Boolean,
    onBoundsChanged: (String, Rect) -> Unit,
    onClick: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Une carte qui explose gonfle un instant puis se dissout
    val burst by animateFloatAsState(if (exploding) 1f else 0f, tween(EXPLODE_ANIMATION_MS), label = "duplicateBurst")
    AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn(initialScale = 0.85f), modifier = modifier) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = (if (hidden) Modifier else Modifier.onGloballyPositioned { onBoundsChanged(card.id, it.rectInRoot()) })
                .graphicsLayer {
                    val scale = 1f + EXPLODE_SWELL * burst * (1f - burst)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - burst * burst
                },
        ) {
            if (!hidden) {
                // La carte ouverte en grand a quitté sa place
                val zoomed = LocalZoomedCardId.current == card.id
                ScaledCutCard(
                    card = card,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (zoomed) 0f else 1f)
                        .then(if (clickable) Modifier.clickableWithBounds(onClick) else Modifier),
                )
                if (card.rarity == CardRarity.MYTHIC && !zoomed) MythicCardAuraOverlay(card.id, Modifier.matchParentSize())
            }
        }
    }
}

/** Rectangle occupé dans la racine (position + taille, sans rognage par les parents). */
private fun LayoutCoordinates.rectInRoot(): Rect {
    val position = positionInRoot()
    return Rect(
        left = position.x,
        top = position.y,
        right = position.x + size.width,
        bottom = position.y + size.height,
    )
}
