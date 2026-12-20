package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackOdds
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.ShopOffer
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.shop.formatPercent
import com.saturne.cut.ui.screens.shop.nameRes
import com.saturne.cut.ui.theme.toPalette

private val SECTION_SPACING_DP = 10.dp
private val SWATCH_WIDTH_DP = 10.dp
private val SWATCH_HEIGHT_DP = 14.dp
private val LABEL_WIDTH_DP = 92.dp
private val BAR_HEIGHT_DP = 6.dp
private val PERCENT_WIDTH_DP = 64.dp
private val BAR_SHAPE = RoundedCornerShape(3.dp)
private const val FULL_PERCENT = 100f

/**
 * Taux et garanties du pack, lus dans [PackOdds] (la source du tirage) : rien n'y est recopié. Les taux d'une carte
 * sont ceux du tirage avant les garanties, qui sont listées à part, comme le god pack.
 */
@Composable
internal fun PackRatesSheet(offer: ShopOffer, onDismiss: () -> Unit) {
    ShopSheetFrame(canClose = true, onDismiss = onDismiss) {
        SheetTitle(stringResource(offer.id.nameRes()), SheetColors.Accent)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(SECTION_SPACING_DP)) {
            Text(stringResource(R.string.shop_rates_per_card), style = SheetText.HeaderDetail)
            RarityRates(PackOdds.cardChancesPercent())
            SectionTitle(stringResource(R.string.shop_rates_guarantees))
            Text(stringResource(R.string.shop_rates_guaranteed, PackOdds.guaranteedRarity.label), style = SheetText.HeaderDetail)
            Text(pluralStringResource(R.plurals.shop_rates_pity, PackOdds.EPIC_PITY_PACKS, PackOdds.EPIC_PITY_PACKS, CardRarity.EPIC.label), style = SheetText.HeaderDetail)
            SectionTitle(stringResource(R.string.shop_rates_god_pack, formatPercent(PackOdds.GOD_PACK_CHANCE_PERCENT)))
            Text(stringResource(R.string.shop_rates_god_pack_detail, PackOdds.godPackMinRarity.label), style = SheetText.HeaderDetail)
            RarityRates(PackOdds.godPackCardChancesPercent())
        }
        SheetLinkButton(stringResource(R.string.shop_cancel_close), onClick = onDismiss, modifier = Modifier.padding(top = SECTION_SPACING_DP))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = SheetText.HeaderLabel, color = SheetColors.OnDark, modifier = Modifier.padding(top = SECTION_SPACING_DP).semantics { heading() })
}

/** Une ligne par rareté, de la plus commune à la plus rare. */
@Composable
private fun RarityRates(chances: Map<CardRarity, Float>) {
    chances.entries.sortedBy { it.key }.forEach { (rarity, percent) -> RarityRateRow(rarity, percent) }
}

@Composable
private fun RarityRateRow(rarity: CardRarity, percent: Float) {
    val value = stringResource(R.string.shop_rates_percent, formatPercent(percent))
    val color = rarity.toPalette().background
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${rarity.label} $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(SWATCH_WIDTH_DP, SWATCH_HEIGHT_DP).background(color, BAR_SHAPE))
        Text(rarity.label, style = SheetText.HeaderDetail, modifier = Modifier.padding(start = SECTION_SPACING_DP).width(LABEL_WIDTH_DP))
        Box(Modifier.weight(1f).height(BAR_HEIGHT_DP).background(SheetColors.Outline, BAR_SHAPE)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(percent / FULL_PERCENT).background(color, BAR_SHAPE))
        }
        Text(value, style = SheetText.HeaderLabel, color = SheetColors.OnDark, modifier = Modifier.width(PERCENT_WIDTH_DP).padding(start = SECTION_SPACING_DP))
    }
}
