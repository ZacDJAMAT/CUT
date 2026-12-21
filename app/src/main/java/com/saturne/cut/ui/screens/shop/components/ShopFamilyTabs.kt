package com.saturne.cut.ui.screens.shop.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.screens.shop.labelRes
import kotlin.math.roundToInt

private val TAB_MIN_HEIGHT_DP = 48.dp
private val TAB_HORIZONTAL_PADDING_DP = 4.dp
private val INDICATOR_HEIGHT_DP = 3.dp
private val TAB_TEXT_SIZE = 14.sp
private const val DISABLED_ALPHA = 0.4f

/** Largeur du filet doré, en fraction de la largeur d'un onglet. */
private const val INDICATOR_WIDTH_FRACTION = 0.5f

/** Durée du changement de type : glissement du filet doré et entrée des packs du nouveau type. */
internal const val FAMILY_SWITCH_MS = 260

/**
 * Onglets des types de cartes, en haut de la boutique : Films, Séries, Personnages, de largeur égale. Le filet doré
 * glisse sous l'onglet choisi. [enabled] faux pendant un paiement : l'onglet ne change pas sous l'aperçu.
 */
@Composable
internal fun ShopFamilyTabs(selected: PackFamily, enabled: Boolean, onSelect: (PackFamily) -> Unit, modifier: Modifier = Modifier) {
    val families = PackFamily.entries
    val position by animateFloatAsState(selected.ordinal.toFloat(), tween(FAMILY_SWITCH_MS), label = "filet des onglets")
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val tabWidth = maxWidth / families.size
        val indicatorWidth = tabWidth * INDICATOR_WIDTH_FRACTION
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            families.forEach { family ->
                FamilyTab(stringResource(family.labelRes()), family == selected, enabled, Modifier.weight(1f)) { onSelect(family) }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                // Position lue au placement : le glissement ne recompose pas les onglets
                .offset { IntOffset((tabWidth * position + (tabWidth - indicatorWidth) / 2).toPx().roundToInt(), 0) }
                .width(indicatorWidth)
                .height(INDICATOR_HEIGHT_DP)
                .background(SheetColors.Gold),
        )
    }
}

@Composable
private fun FamilyTab(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = TAB_MIN_HEIGHT_DP)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(horizontal = TAB_HORIZONTAL_PADDING_DP),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) SheetColors.Gold else SheetSoft,
            fontSize = TAB_TEXT_SIZE,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
