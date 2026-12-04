package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTitle
import kotlinx.coroutines.launch

/** Espace entre les deux actions du bas, empilées comme celles du Profil. */
private val ACTION_SPACING = 12.dp

/** Opacité de la poignée de la feuille, discrète sur le fond sombre. */
private const val DRAG_HANDLE_ALPHA = 0.4f

/** En dessous de cette hauteur de fenêtre, la feuille se fait compacte. */
private val COMPACT_HEIGHT = 480.dp

/** Marge verticale de la feuille en hauteur compacte. */
private val COMPACT_VERTICAL_MARGIN = 6.dp

/**
 * Feuille « Trier » du bouton de l'en-tête, au style de la fiche d'une carte (titre doré à filet, actions de la fiche).
 * Types et raretés restent dans l'en-tête. Le tri choisi reste un brouillon local : il ne s'applique qu'avec « Appliquer »
 * et est abandonné à la fermeture, mais survit à une rotation.
 * Les actions restent visibles sous la liste, qui défile seule sur petit écran.
 * Les insets du bas viennent de `BottomSheetDefaults.windowInsets` ; ceux des côtés sont ajoutés pour le paysage.
 * @param applied réglages en vigueur, point de départ du brouillon
 * @param onApply reçoit le tri choisi
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionSortSheet(
    applied: GalleryFilterState,
    onApply: (SortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    // Seul le tri est un brouillon : types, raretés et mode viennent toujours des réglages en vigueur.
    // Un SortOption est une enum, sauvegardable telle quelle à travers une rotation.
    var draftSort by rememberSaveable { mutableStateOf(applied.sortOption) }
    val draft = applied.withSort(draftSort)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Hauteur réduite (paysage) : sans poignée et avec moins de marge, pour laisser voir le plus de réglages
    val compactHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < COMPACT_HEIGHT

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetColors.Background,
        contentColor = SheetColors.OnDark,
        dragHandle = if (compactHeight) null else {
            { BottomSheetDefaults.DragHandle(color = SheetSoft.copy(alpha = DRAG_HANDLE_ALPHA)) }
        },
        // En paysage, la caméra et la barre de navigation peuvent se trouver sur les côtés
        contentWindowInsets = { BottomSheetDefaults.windowInsets.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)) },
    ) {
        val verticalMargin = if (compactHeight) COMPACT_VERTICAL_MARGIN else SheetSpacing.Section
        Column(Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = verticalMargin)) {
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SheetTitle(stringResource(R.string.collection_sort), SheetColors.Accent)
                SortOptionList(
                    options = availableSorts(draft.showAllCards),
                    selected = draft.effectiveSort(),
                    onSelect = { draftSort = it },
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(top = verticalMargin),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ACTION_SPACING),
            ) {
                SheetPrimaryButton(
                    stringResource(R.string.collection_filter_apply),
                    onClick = {
                        onApply(draftSort)
                        // La feuille descend avant de disparaître, comme lorsqu'on la ferme d'un geste
                        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                    },
                )
                SheetLinkButton(
                    stringResource(R.string.collection_filter_reset),
                    onClick = { draftSort = SortOption.DEFAULT },
                    enabled = !draft.isSortDefault(),
                )
            }
        }
    }
}

