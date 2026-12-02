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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.domain.collection.ShowcaseSelection
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTopBar

private const val GRID_COLUMNS = 3
private val GRID_SPACING = 10.dp
private val SELECTION_BORDER_WIDTH = 3.dp
private val SELECTION_CORNER = 8.dp
private val RANK_BADGE_SIZE = 26.dp
private val RANK_BADGE_OFFSET = 4.dp
private const val UNAVAILABLE_CARD_ALPHA = 0.45f

/** Éditeur de vitrine : la grille des cartes possédées, où l'on touche jusqu'à cinq cartes dans l'ordre voulu. */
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
        onSave = viewModel::onSave,
        onAutomatic = viewModel::onAutomatic,
        modifier = modifier,
    )
}

@Composable
private fun ShowcaseEditorContent(
    state: ShowcaseEditorUiState,
    onBack: () -> Unit,
    onCardToggle: (String) -> Unit,
    onSave: () -> Unit,
    onAutomatic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(SheetColors.Background).statusBarsPadding()) {
        SheetTopBar("Vitrine", onBack)
        SheetBody(
            "Touchez jusqu'à ${ShowcasePicker.SHOWCASE_SIZE} cartes, dans l'ordre d'affichage " +
                "(${state.selection.size} / ${ShowcasePicker.SHOWCASE_SIZE}).",
            fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal),
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                state.loading -> CircularProgressIndicator(color = BattleColors.Gold)
                state.cards.isEmpty() -> SheetBody("Aucune carte dans votre collection.", fontSize = 15.sp)
                else -> EditorGrid(state, onCardToggle)
            }
        }
        state.error?.let { SheetError(it, Modifier.padding(horizontal = SheetSpacing.Horizontal)) }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = GRID_SPACING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GRID_SPACING),
        ) {
            SheetLinkButton("Automatique", onAutomatic, enabled = !state.saving, color = BattleColors.Gold)
            SheetPrimaryButton("Enregistrer", onSave, Modifier.weight(1f), enabled = !state.loading, busy = state.saving)
        }
    }
}

@Composable
private fun EditorGrid(state: ShowcaseEditorUiState, onCardToggle: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        contentPadding = PaddingValues(SheetSpacing.Horizontal / 2),
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING),
        verticalArrangement = Arrangement.spacedBy(GRID_SPACING),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.cards, key = { it.card.id }) { item ->
            val rank = ShowcaseSelection.rankOf(state.selection, item.card.id)
            EditorCard(item, rank, selectable = rank != null || !state.full) { onCardToggle(item.card.id) }
        }
    }
}

/** Une carte de la grille : cadre doré et rang quand elle est choisie, voilée quand la vitrine est pleine. */
@Composable
private fun EditorCard(item: ShowcaseEditorCard, rank: Int?, selectable: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SELECTION_CORNER)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .alpha(if (selectable) 1f else UNAVAILABLE_CARD_ALPHA)
                .then(if (rank != null) Modifier.border(SELECTION_BORDER_WIDTH, BattleColors.Gold, shape) else Modifier)
                .clickable(enabled = selectable, onClickLabel = if (rank != null) "Retirer de la vitrine" else "Ajouter à la vitrine", onClick = onClick),
        ) {
            ScaledCutCard(card = item.card, modifier = Modifier.fillMaxWidth())
            rank?.let { RankBadge(it, Modifier.align(Alignment.TopEnd).padding(RANK_BADGE_OFFSET)) }
        }
        Text("x${item.count}", color = BattleColors.OnDarkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(RANK_BADGE_SIZE).background(BattleColors.Gold, CircleShape), contentAlignment = Alignment.Center) {
        Text(rank.toString(), color = BattleColors.Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}
