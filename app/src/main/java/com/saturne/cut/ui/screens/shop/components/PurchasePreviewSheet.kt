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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.ShopPrice
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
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

/** Taille du texte d'erreur de [SheetError], reprise pour le manque de statuettes. */
private val ERROR_TEXT_SIZE_SP = 14.sp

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
 * paiement. Seul le bouton du prix y achète ; sans solde suffisant, le bouton est désactivé et l'aperçu dit combien il manque.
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
    ShopSheetFrame(canClose = !purchasing, onDismiss = onDismiss) {
        SheetTitle(name, SheetColors.Accent)
        Row(horizontalArrangement = Arrangement.spacedBy(PREVIEW_SPACING_DP), verticalAlignment = Alignment.CenterVertically) {
            ShopPackImage(order.tier.boosterStyle(), PREVIEW_PACK_WIDTH_DP, description = name)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PREVIEW_ROW_SPACING_DP)) {
                Text(packContentsLabel(order.guaranteed), style = SheetText.HeaderLabel)
                AmountRow(stringResource(R.string.shop_preview_price), order.unitPrice.amount)
                if (order.quantity > 1) AmountRow(stringResource(R.string.shop_preview_total), order.total.amount)
                AmountRow(stringResource(R.string.shop_preview_balance), order.balance)
                if (order.missing <= 0) {
                    AmountRow(stringResource(R.string.shop_preview_balance_after), order.balance - order.total.amount)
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
                order.missing > 0 -> MissingText(order.missing)
                notice != null -> NoticeText(notice)
                else -> Text(
                    pluralStringResource(R.plurals.shop_preview_opens_now, order.quantity, order.quantity),
                    style = SheetText.HeaderDetail,
                    color = SheetSoft,
                    textAlign = TextAlign.Center,
                )
            }
            PayButton(order.total, onClick = onConfirm, enabled = order.missing <= 0, busy = purchasing)
            SheetLinkButton(stringResource(R.string.shop_cancel), onClick = onDismiss, enabled = !purchasing)
        }
    }
}

@Composable
private fun AmountRow(label: String, amount: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = SheetText.HeaderDetail)
        AmountText(amount, style = SheetText.HeaderLabel, color = SheetColors.OnDark)
    }
}

/** « Il manque 12 [icône] pour cet achat. » au style des erreurs de l'aperçu. */
@Composable
private fun MissingText(missing: Int) {
    AmountText(
        missing,
        style = TextStyle(fontSize = ERROR_TEXT_SIZE_SP),
        color = SheetColors.Error,
        textAlign = TextAlign.Center,
        template = R.string.shop_preview_missing,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NoticeText(notice: ShopNotice) = when (notice) {
    is ShopNotice.InsufficientFunds -> MissingText(notice.missing)
    is ShopNotice.Failed -> SheetError(stringResource(if (notice.charged) R.string.shop_error_charged else R.string.shop_error_refunded))
    ShopNotice.BuyerChanged -> SheetError(stringResource(R.string.shop_error_buyer_changed))
}
