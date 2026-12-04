package com.saturne.cut.ui.screens.profile.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.sheet.SheetLinkButton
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
import com.saturne.cut.domain.collection.ShowcaseSelection
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.AppTopBarNavigation
import com.saturne.cut.ui.components.CutEmptyState
import com.saturne.cut.ui.components.CutLoadingState
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSpacing

private const val GRID_COLUMNS = 4
private val GRID_SPACING = 8.dp
private val SLOT_SPACING = 6.dp
private val SEARCH_HEIGHT = 48.dp
private val SELECTION_BORDER_WIDTH = 3.dp
private val SELECTION_CORNER = 8.dp
private val RANK_BADGE_SIZE = 20.dp
private val RANK_BADGE_OFFSET = 4.dp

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
            Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GRID_SPACING),
        ) {
            ActiveSlots(state.slotCards, swapping = replacing != null, onSlotClick)
            replacing?.let {
                SheetBody(stringResource(R.string.showcase_editor_swap, it.name), fontSize = 14.sp, modifier = Modifier.fillMaxWidth())
                SheetLinkButton("Annuler", onCancelReplace)
            }
        }
        CollectionHeader(state.query, onQueryChange, Modifier.padding(horizontal = SheetSpacing.Horizontal, vertical = GRID_SPACING))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                state.loading -> CutLoadingState()
                state.cards.isEmpty() -> CutEmptyState(stringResource(R.string.showcase_editor_empty))
                state.visibleCards.isEmpty() -> CutEmptyState(stringResource(R.string.showcase_editor_no_match))
                else -> EditorGrid(state, onCardToggle)
            }
        }
        state.error?.let { SheetError(it, Modifier.padding(horizontal = SheetSpacing.Horizontal)) }
        SheetPrimaryButton(
            "Enregistrer", onSave,
            Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = GRID_SPACING),
            enabled = !state.loading, busy = state.saving,
        )
    }
}

/**
 * Les cinq places de la vitrine, chacune à sa position ; une place vide reste en contour discret.
 * [swapping] : une carte attend un échange, chaque carte de la vitrine est cerclée d'or et la remplace au toucher.
 */
@Composable
private fun ActiveSlots(cards: List<CutCardModel?>, swapping: Boolean, onSlotClick: (Int) -> Unit) {
    val shape = RoundedCornerShape(SELECTION_CORNER)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SLOT_SPACING)) {
        cards.forEachIndexed { index, card ->
            Box(Modifier.weight(1f)) {
                if (card == null) {
                    EmptySlot()
                } else {
                    Box(
                        Modifier
                            .then(if (swapping) Modifier.border(SELECTION_BORDER_WIDTH, BattleColors.Gold, shape) else Modifier)
                            .clickable(onClickLabel = if (swapping) "Échanger avec cette carte" else "Retirer de la vitrine") { onSlotClick(index) },
                    ) { CardWithAura(card) }
                }
            }
        }
    }
}

/** Carte à l'échelle de sa place, avec l'aura animée des mythiques comme partout ailleurs. */
@Composable
private fun CardWithAura(card: CutCardModel) {
    Box {
        ScaledCutCard(card = card, modifier = Modifier.fillMaxWidth())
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
            Text("Ma collection", color = BattleColors.OnDarkMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searching = true }) {
                Icon(Icons.Filled.Search, contentDescription = "Rechercher une carte", tint = BattleColors.Gold)
            }
        }
    }
}

@Composable
private fun EditorGrid(state: ShowcaseEditorUiState, onCardToggle: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        contentPadding = PaddingValues(start = SheetSpacing.Horizontal, end = SheetSpacing.Horizontal, bottom = GRID_SPACING),
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING),
        verticalArrangement = Arrangement.spacedBy(GRID_SPACING),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.visibleCards, key = { it.id }) { card ->
            val rank = ShowcaseSelection.rankOf(state.selection, card.id)
            EditorCard(card, rank, waiting = card.id == state.replacingId) { onCardToggle(card.id) }
        }
    }
}

/**
 * Une carte de la collection : cadre doré et place quand elle est en vitrine, cadre argenté quand elle attend un échange
 * (vitrine pleine). Toutes restent touchables : une vitrine pleine propose l'échange.
 */
@Composable
private fun EditorCard(card: CutCardModel, rank: Int?, waiting: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SELECTION_CORNER)
    val border = when {
        rank != null -> Modifier.border(SELECTION_BORDER_WIDTH, BattleColors.Gold, shape)
        waiting -> Modifier.border(SELECTION_BORDER_WIDTH, BattleColors.CinemaSilver, shape)
        else -> Modifier
    }
    Box(
        Modifier
            .then(border)
            .clickable(onClickLabel = if (rank != null) "Retirer de la vitrine" else "Ajouter à la vitrine", onClick = onClick),
    ) {
        CardWithAura(card)
        rank?.let { RankBadge(it, Modifier.align(Alignment.TopEnd).padding(RANK_BADGE_OFFSET)) }
    }
}

@Composable
private fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(RANK_BADGE_SIZE).background(BattleColors.Gold, CircleShape), contentAlignment = Alignment.Center) {
        Text(rank.toString(), color = BattleColors.Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
    }
}
