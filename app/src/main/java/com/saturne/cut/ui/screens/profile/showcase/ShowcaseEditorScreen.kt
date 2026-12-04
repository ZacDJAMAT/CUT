package com.saturne.cut.ui.screens.profile.showcase

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.min
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.saturne.cut.ui.components.CardDimensions
import androidx.activity.compose.BackHandler
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.screens.deck.SearchField
import com.saturne.cut.ui.screens.profile.components.EmptySlot
import com.saturne.cut.ui.screens.profile.components.showcaseStage
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.AppTopBarNavigation
import com.saturne.cut.ui.components.CutEmptyState
import com.saturne.cut.ui.components.CutLoadingState
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton

private const val GRID_COLUMNS = 4
private val GRID_SPACING = 10.dp
private val SLOT_SPACING = 12.dp
private val SEARCH_HEIGHT = 48.dp

/** Contour d'échange : blanc, pour ne pas se confondre avec le cadre doré des cartes déjà en vitrine. */
private val SWAP_COLOR = BattleColors.OnDark

/** Carte en attente d'échange : voile, taille maximale et entrée courte. */
private const val SWAP_SCRIM_ALPHA = 0.85f
private const val SWAP_CARD_WIDTH_FRACTION = 0.6f
private const val SWAP_CARD_HEIGHT_FRACTION = 0.85f
private const val SWAP_INITIAL_SCALE = 0.92f
private const val SWAP_FADE_MILLIS = 180
private val EDITOR_PADDING = 16.dp
private val STAGE_PADDING = 12.dp
private val SECTION_GAP = 16.dp
/** Contour d'une carte : un filet posé à l'extérieur de la carte, séparé d'elle par un fin espace, coins concentriques aux siens. */
private val OUTLINE_WIDTH = 2.dp
private val OUTLINE_GAP = 2.dp

/**
 * Éditeur de vitrine, sur le modèle de l'éditeur de deck : les cinq places en haut (toucher une carte la retire),
 * puis la collection avec sa recherche, où l'on touche une carte pour l'ajouter ou la retirer.
 */
@Composable
fun ShowcaseEditorScreen(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: ShowcaseEditorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    // Une seule fois par ouverture : une rotation ne doit pas effacer la sélection en cours
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onOpened()
        }
    }
    // Enregistrement réussi : retour au profil, qui montre déjà la nouvelle vitrine
    LaunchedEffect(state.finished) {
        if (state.finished) {
            viewModel.onFinishHandled()
            onClose()
        }
    }
    ShowcaseEditorContent(
        state = state,
        onBack = onClose,
        onCardToggle = viewModel::onCardToggle,
        onSlotClick = viewModel::onSlotClick,
        onCancelReplace = viewModel::onCancelReplace,
        onQueryChange = viewModel::onQueryChange,
        onSave = viewModel::onSave,
        modifier = modifier,
    )
}

@Composable
private fun ShowcaseEditorContent(
    state: ShowcaseEditorUiState,
    onBack: () -> Unit,
    onCardToggle: (String) -> Unit,
    onSlotClick: (Int) -> Unit,
    onCancelReplace: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val replacing = state.replacingId?.let { id -> state.cards.firstOrNull { it.id == id } }
    BackHandler(enabled = replacing != null, onBack = onCancelReplace)
    CutTabScaffold(
        modifier,
        topBar = { AppTopBar(stringResource(R.string.showcase_editor_title), navigation = AppTopBarNavigation.Back(onBack)) },
    ) {
        // Places de la vitrine, comme celles du deck : toucher une carte vide sa place, ou y pose la carte en attente d'échange
        Column(
            Modifier
                .padding(horizontal = EDITOR_PADDING)
                .fillMaxWidth()
                .showcaseStage()
                .padding(STAGE_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GRID_SPACING),
        ) {
            ActiveSlots(state.slotCards, swapping = replacing != null, onSlotClick)
        }
        // Pendant un échange, la carte à placer couvre la collection et le bouton : seules les places du haut restent touchables
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize()) {
            CollectionHeader(
                state.query, onQueryChange,
                Modifier.padding(start = EDITOR_PADDING, end = EDITOR_PADDING / 2, top = SECTION_GAP, bottom = GRID_SPACING),
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    state.loading -> CutLoadingState()
                    state.cards.isEmpty() -> CutEmptyState(stringResource(R.string.showcase_editor_empty))
                    state.visibleCards.isEmpty() -> CutEmptyState(stringResource(R.string.showcase_editor_no_match))
                    else -> EditorGrid(state, onCardToggle)
                }
            }
            state.error?.let { SheetError(it, Modifier.padding(horizontal = EDITOR_PADDING)) }
            SheetPrimaryButton(
                "Enregistrer", onSave,
                Modifier.fillMaxWidth().padding(horizontal = EDITOR_PADDING, vertical = GRID_SPACING),
                enabled = !state.loading, busy = state.saving,
            )
            }
            SwapPreview(replacing, onCancel = onCancelReplace)
        }
    }
}

/**
 * Carte en attente d'échange, en grand au centre et sans contour, sur un voile qui couvre la collection : elle se passe
 * de texte. Toucher le voile ou la carte annule l'échange ; TalkBack annonce la consigne.
 */
@Composable
private fun BoxScope.SwapPreview(card: CutCardModel?, onCancel: () -> Unit) {
    // La dernière carte reste dessinée pendant la sortie du voile
    var shown by remember { mutableStateOf(card) }
    if (card != null) shown = card
    val instruction = shown?.let { stringResource(R.string.showcase_editor_swap, it.name) }.orEmpty()
    AnimatedVisibility(
        visible = card != null,
        enter = fadeIn(tween(SWAP_FADE_MILLIS)) + scaleIn(tween(SWAP_FADE_MILLIS), initialScale = SWAP_INITIAL_SCALE),
        exit = fadeOut(tween(SWAP_FADE_MILLIS)),
        modifier = Modifier.matchParentSize(),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(BattleColors.Ink.copy(alpha = SWAP_SCRIM_ALPHA))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Annuler l'échange",
                    onClick = onCancel,
                )
                .semantics { contentDescription = instruction; liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center,
        ) {
            // La plus grande carte qui tient dans la zone, avec de l'air autour
            val width = min(maxWidth * SWAP_CARD_WIDTH_FRACTION, maxHeight * SWAP_CARD_HEIGHT_FRACTION * CardDimensions.ASPECT_RATIO)
            shown?.let { preview ->
                Box(Modifier.width(width)) {
                    ScaledCutCard(card = preview, modifier = Modifier.fillMaxWidth())
                    if (preview.rarity == CardRarity.MYTHIC) MythicCardAuraOverlay(cardId = preview.id, modifier = Modifier.matchParentSize())
                }
            }
        }
    }
}

/**
 * Les cinq places de la vitrine, chacune à sa position ; une place vide reste en contour discret.
 * [swapping] : une carte attend un échange ; chaque carte de la vitrine prend le contour blanc d'échange, distinct du
 * contour doré « en vitrine » de la grille, et la remplace au toucher.
 */
@Composable
private fun ActiveSlots(cards: List<CutCardModel?>, swapping: Boolean, onSlotClick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SLOT_SPACING)) {
        cards.forEachIndexed { index, card ->
            Box(Modifier.weight(1f)) {
                if (card == null) {
                    EmptySlot()
                } else {
                    OutlinedCard(
                        card,
                        outline = if (swapping) SWAP_COLOR else null,
                        onClickLabel = if (swapping) "Échanger avec cette carte" else "Retirer de la vitrine",
                    ) { onSlotClick(index) }
                }
            }
        }
    }
}

/**
 * Carte à l'échelle de sa place, avec son [outline] éventuel et l'aura animée des mythiques comme partout ailleurs.
 * Seule la carte est découpée à sa forme (l'onde du toucher en suit les coins) : l'aura déborde librement, comme dans le profil.
 */
@Composable
private fun OutlinedCard(card: CutCardModel, outline: Color?, onClickLabel: String, onClick: () -> Unit) {
    Box(Modifier.cardOutline(outline)) {
        ScaledCutCard(
            card = card,
            modifier = Modifier.fillMaxWidth().clip(ScaledCardShape).clickable(onClickLabel = onClickLabel, onClick = onClick),
        )
        if (card.rarity == CardRarity.MYTHIC) MythicCardAuraOverlay(cardId = card.id, modifier = Modifier.matchParentSize())
    }
}

/** Titre de la collection et recherche par titre, repliée derrière une loupe comme dans l'éditeur de deck. */
@Composable
private fun CollectionHeader(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    Row(modifier.fillMaxWidth().heightIn(min = SEARCH_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
        if (searching) {
            SearchField(query, onQueryChange, onClose = { searching = false; onQueryChange("") }, Modifier.weight(1f))
        } else {
            Text(
                "Ma collection", color = BattleColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searching = true }) {
                Icon(Icons.Filled.Search, contentDescription = "Rechercher une carte", tint = BattleColors.CinemaSilver)
            }
        }
    }
}

@Composable
private fun EditorGrid(state: ShowcaseEditorUiState, onCardToggle: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        contentPadding = PaddingValues(start = EDITOR_PADDING, end = EDITOR_PADDING, top = OUTLINE_WIDTH + OUTLINE_GAP, bottom = GRID_SPACING),
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING),
        verticalArrangement = Arrangement.spacedBy(GRID_SPACING),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.visibleCards, key = { it.id }) { card ->
            EditorCard(card, inShowcase = card.id in state.selection) { onCardToggle(card.id) }
        }
    }
}

/**
 * Une carte de la collection : contour doré quand elle est en vitrine. Toutes restent touchables ; dans une vitrine
 * pleine, une nouvelle carte passe en grand au centre ([SwapPreview]) en attendant sa place.
 */
@Composable
private fun EditorCard(card: CutCardModel, inShowcase: Boolean, onClick: () -> Unit) {
    OutlinedCard(card, if (inShowcase) BattleColors.Gold else null, if (inShowcase) "Retirer de la vitrine" else "Ajouter à la vitrine", onClick)
}

/** Forme d'une carte à sa taille d'affichage : le coin de [CardDimensions.Corner] réduit dans la même proportion que la carte. */
private val ScaledCardShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val corner = with(density) { CardDimensions.Corner.toPx() * size.width / CardDimensions.Width.toPx() }
        return Outline.Rounded(RoundRect(size.toRect(), CornerRadius(corner)))
    }
}

/**
 * Contour de [color] autour d'une carte (rien si null) : dessiné à l'extérieur, à [OUTLINE_GAP] du bord, pour ne rien
 * masquer de la carte ; ses coins restent concentriques à ceux de la carte quelle que soit sa taille.
 */
private fun Modifier.cardOutline(color: Color?): Modifier = if (color == null) this else drawWithContent {
    drawContent()
    val stroke = OUTLINE_WIDTH.toPx()
    val offset = OUTLINE_GAP.toPx() + stroke / 2
    val cardCorner = CardDimensions.Corner.toPx() * size.width / CardDimensions.Width.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-offset, -offset),
        size = Size(size.width + 2 * offset, size.height + 2 * offset),
        cornerRadius = CornerRadius(cardCorner + offset),
        style = Stroke(stroke),
    )
}
