package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.shop.ShopOffer
import com.saturne.cut.domain.shop.ShopPrice
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.shop.ShopNotice
import com.saturne.cut.ui.screens.shop.boosterStyle
import com.saturne.cut.ui.screens.shop.nameRes

private val PREVIEW_PACK_WIDTH_DP = 96.dp
private val PREVIEW_SPACING_DP = 12.dp
private val PREVIEW_ROW_SPACING_DP = 6.dp

/**
 * Aperçu avant paiement : le sachet, son contenu, le prix, le solde actuel et celui après paiement. Seul « Payer » y
 * achète ; sans solde suffisant, le bouton est désactivé et l'aperçu dit combien il manque.
 *
 * @param balance solde actuel dans la monnaie du prix
 */
@Composable
internal fun PurchasePreviewSheet(
    offer: ShopOffer,
    price: ShopPrice,
    balance: Int,
    purchasing: Boolean,
    notice: ShopNotice?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = stringResource(offer.id.nameRes())
    val missing = price.amount - balance
    ShopSheetFrame(canClose = !purchasing, onDismiss = onDismiss) {
        SheetTitle(name, SheetColors.Accent)
        Row(horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING_DP), verticalAlignment = Alignment.CenterVertically) {
            ShopPackImage(offer.id.boosterStyle(), PREVIEW_PACK_WIDTH_DP, description = name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PREVIEW_ROW_SPACING_DP)) {
                Text(packContentsLabel(), style = SheetText.HeaderLabel)
                AmountRow(stringResource(R.string.shop_preview_price), amountLabel(price.currency, price.amount))
                AmountRow(stringResource(R.string.shop_preview_balance), amountLabel(price.currency, balance))
                if (missing <= 0) {
                    AmountRow(stringResource(R.string.shop_preview_balance_after), amountLabel(price.currency, balance - price.amount))
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(top = PREVIEW_SPACING_DP),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PREVIEW_SPACING_DP),
        ) {
            when {
                missing > 0 -> SheetError(stringResource(R.string.shop_preview_missing, amountLabel(price.currency, missing)))
                notice != null -> SheetError(noticeText(notice, price))
                else -> Text(
                    stringResource(R.string.shop_preview_opens_now),
                    style = SheetText.HeaderDetail,
                    color = SheetSoft,
                    textAlign = TextAlign.Center,
                )
            }
            SheetPrimaryButton(payLabel(price), onClick = onConfirm, enabled = missing <= 0, busy = purchasing)
            SheetLinkButton(stringResource(R.string.shop_cancel), onClick = onDismiss, enabled = !purchasing)
        }
    }
}

@Composable
private fun AmountRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = SheetText.HeaderDetail)
        Text(value, style = SheetText.HeaderLabel, color = SheetColors.OnDark)
    }
}

@Composable
private fun noticeText(notice: ShopNotice, price: ShopPrice): String = when (notice) {
    is ShopNotice.InsufficientFunds -> stringResource(R.string.shop_preview_missing, amountLabel(price.currency, notice.missing))
    is ShopNotice.Failed -> stringResource(if (notice.charged) R.string.shop_error_charged else R.string.shop_error_refunded)
    ShopNotice.BuyerChanged -> stringResource(R.string.shop_error_buyer_changed)
}
