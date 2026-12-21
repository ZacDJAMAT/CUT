package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.shop.ShopCatalog
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText

private val OPTION_SPACING_DP = 8.dp
private val OPTION_MIN_HEIGHT_DP = 48.dp
private val OPTION_CORNER_DP = 10.dp
private val OPTION_BORDER_WIDTH_DP = 1.dp
private val OPTION_SELECTED_BORDER_WIDTH_DP = 2.dp
private const val DISABLED_ALPHA = 0.4f

/**
 * Choix du nombre de packs, de ×1 à ×[ShopCatalog.MAX_PACKS_PER_PURCHASE]. Les quantités au-delà de [maxQuantity]
 * (ce que le solde paie) sont grisées ; [enabled] faux pendant le paiement.
 */
@Composable
internal fun QuantityPicker(
    quantity: Int,
    maxQuantity: Int,
    enabled: Boolean,
    onQuantityChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OPTION_SPACING_DP)) {
        Text(stringResource(R.string.shop_quantity_label), style = SheetText.HeaderLabel)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(OPTION_SPACING_DP)) {
            for (option in 1..ShopCatalog.MAX_PACKS_PER_PURCHASE) {
                QuantityOption(
                    option = option,
                    selected = option == quantity,
                    enabled = enabled && option <= maxQuantity,
                    onClick = { onQuantityChange(option) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuantityOption(option: Int, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(OPTION_CORNER_DP)
    val description = pluralStringResource(R.plurals.shop_quantity_option_description, option, option)
    Box(
        modifier
            .heightIn(min = OPTION_MIN_HEIGHT_DP)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .border(
                if (selected) BorderStroke(OPTION_SELECTED_BORDER_WIDTH_DP, SheetColors.Gold) else BorderStroke(OPTION_BORDER_WIDTH_DP, SheetColors.Outline),
                shape,
            )
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = OPTION_SPACING_DP),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.shop_quantity_option, option),
            color = if (selected) SheetColors.Gold else SheetSoft,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            maxLines = 1,
        )
    }
}
