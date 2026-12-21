package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackOdds
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.ShopPrice
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.screens.shop.nameRes

private val DETAILS_SPACING_DP = 8.dp

/** Hauteur minimale du lien des taux (zone tactile). */
private val RATES_LINK_MIN_HEIGHT_DP = 48.dp

/** Sous le carrousel : nom du pack, ligne de contenu, bouton principal (prix dedans) et lien des taux. */
@Composable
internal fun ShopOfferDetails(
    tier: PackTier,
    guaranteed: CardRarity,
    price: ShopPrice,
    onPay: () -> Unit,
    onShowRates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DETAILS_SPACING_DP),
    ) {
        Text(stringResource(tier.nameRes()), style = SheetText.HeaderName, modifier = Modifier.semantics { heading() })
        Text(packContentsLabel(guaranteed), style = SheetText.HeaderDetail, textAlign = TextAlign.Center)
        PayButton(price, onClick = onPay)
        Box(Modifier.heightIn(min = RATES_LINK_MIN_HEIGHT_DP), contentAlignment = Alignment.Center) {
            SheetLinkButton(stringResource(R.string.shop_rates_link), onClick = onShowRates)
        }
    }
}

/** « 5 cartes · au moins 1 Rare » : la garantie est celle du niveau, lue dans les règles du tirage. */
@Composable
internal fun packContentsLabel(guaranteed: CardRarity): String =
    pluralStringResource(R.plurals.shop_pack_contents, PackOdds.CARDS_PER_PACK, PackOdds.CARDS_PER_PACK, guaranteed.label)

/** Le prix seul, nombre et icône, fait le bouton d'achat ; TalkBack l'annonce « Payer 12 statuettes ». */
@Composable
internal fun PayButton(
    price: ShopPrice,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    SheetPrimaryButton(onClick, modifier, enabled, busy) { labelModifier ->
        AmountText(
            price.amount,
            style = SheetText.Action,
            modifier = labelModifier,
            textAlign = TextAlign.Center,
            spokenTemplate = R.string.shop_pay,
        )
    }
}
