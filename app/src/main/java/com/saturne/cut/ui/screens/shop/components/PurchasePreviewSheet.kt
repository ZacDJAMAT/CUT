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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.ShopPrice
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.shop.ShopNotice
import com.saturne.cut.ui.components.boosterStyle
import com.saturne.cut.ui.screens.shop.maxQuantity
import com.saturne.cut.ui.screens.shop.nameRes

private val PREVIEW_PACK_WIDTH_DP = 96.dp
private val PREVIEW_SPACING_DP = 12.dp
private val PREVIEW_ROW_SPACING_DP = 6.dp

/** Ce que l'aperçu montre d'un achat : le pack, la quantité et le solde du joueur. */
internal class PreviewOrder(
    val tier: PackTier,
    val guaranteed: CardRarity,
    val unitPrice: ShopPrice,
    val quantity: Int,
    /** Solde actuel dans la monnaie du prix. */
    val balance: Int,
) {
    val total: ShopPrice = unitPrice * quantity
    val missing: Int get() = total.amount - balance
}

/**
 * Aperçu avant paiement : le sachet, son contenu, le choix de 1 à 5 packs, le total, le solde actuel et celui après
 * paiement. Seul « Payer » y achète ; sans solde suffisant, le bouton est désactivé et l'aperçu dit combien il manque.
 */
@Composable
internal fun PurchasePreviewSheet(
    order: PreviewOrder,
    purchasing: Boolean,
    notice: ShopNotice?,
    onQuantityChange: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val name = stringResource(order.tier.nameRes())
    val currency = order.unitPrice.currency
    ShopSheetFrame(canClose = !purchasing, onDismiss = onDismiss) {
        SheetTitle(name, SheetColors.Accent)
        Row(horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING_DP), verticalAlignment = Alignment.CenterVertically) {
            ShopPackImage(order.tier.boosterStyle(), PREVIEW_PACK_WIDTH_DP, description = name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PREVIEW_ROW_SPACING_DP)) {
                Text(packContentsLabel(order.guaranteed), style = SheetText.HeaderLabel)
                AmountRow(stringResource(R.string.shop_preview_price), amountLabel(currency, order.unitPrice.amount))
                if (order.quantity > 1) AmountRow(stringResource(R.string.shop_preview_total), amountLabel(currency, order.total.amount))
                AmountRow(stringResource(R.string.shop_preview_balance), amountLabel(currency, order.balance))
                if (order.missing <= 0) {
                    AmountRow(stringResource(R.string.shop_preview_balance_after), amountLabel(currency, order.balance - order.total.amount))
                }
            }
        }
        QuantityPicker(
            quantity = order.quantity,
            maxQuantity = maxQuantity(order.balance, order.unitPrice.amount),
            enabled = !purchasing,
            onQuantityChange = onQuantityChange,
            modifier = Modifier.padding(top = PREVIEW_SPACING_DP),
        )
        Column(
            Modifier.fillMaxWidth().padding(top = PREVIEW_SPACING_DP),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PREVIEW_SPACING_DP),
        ) {
            when {
                order.missing > 0 -> SheetError(stringResource(R.string.shop_preview_missing, amountLabel(currency, order.missing)))
                notice != null -> SheetError(noticeText(notice, currency))
                else -> Text(
                    pluralStringResource(R.plurals.shop_preview_opens_now, order.quantity, order.quantity),
                    style = SheetText.HeaderDetail,
                    color = SheetSoft,
                    textAlign = TextAlign.Center,
                )
            }
            SheetPrimaryButton(payLabel(order.total), onClick = onConfirm, enabled = order.missing <= 0, busy = purchasing)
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
private fun noticeText(notice: ShopNotice, currency: Currency): String = when (notice) {
    is ShopNotice.InsufficientFunds -> stringResource(R.string.shop_preview_missing, amountLabel(currency, notice.missing))
    is ShopNotice.Failed -> stringResource(if (notice.charged) R.string.shop_error_charged else R.string.shop_error_refunded)
    ShopNotice.BuyerChanged -> stringResource(R.string.shop_error_buyer_changed)
}
