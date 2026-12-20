package com.saturne.cut.ui.screens.shop

import androidx.annotation.StringRes
import com.saturne.cut.R
import com.saturne.cut.domain.shop.ShopPackId
import com.saturne.cut.ui.components.BoosterStyle
import java.text.NumberFormat
import java.util.Locale

/** Décimales au plus d'un taux affiché : 21,25 % s'écrit en entier, 0,1 % aussi. */
private const val PERCENT_MAX_DECIMALS = 2

/** Montant en français, espace insécable entre les milliers : « 1 000 ». */
internal fun formatAmount(amount: Int): String = NumberFormat.getIntegerInstance(Locale.FRANCE).format(amount)

/** Taux en français, sans zéro inutile : « 70 », « 21,25 », « 0,9 ». */
internal fun formatPercent(percent: Float): String = NumberFormat.getNumberInstance(Locale.FRANCE).apply {
    maximumFractionDigits = PERCENT_MAX_DECIMALS
}.format(percent.toDouble())

/** Nom affiché du pack. */
@StringRes
internal fun ShopPackId.nameRes(): Int = when (this) {
    ShopPackId.STANDARD -> R.string.shop_pack_standard
    ShopPackId.GOLD -> R.string.shop_pack_gold
    ShopPackId.DIAMOND -> R.string.shop_pack_diamond
    ShopPackId.RUBY -> R.string.shop_pack_ruby
}

/** Sachet du pack : le Standard est celui de l'onglet Boosters. */
internal fun ShopPackId.boosterStyle(): BoosterStyle = when (this) {
    ShopPackId.STANDARD -> BoosterStyle.Silver
    ShopPackId.GOLD -> BoosterStyle.Gold
    ShopPackId.DIAMOND -> BoosterStyle.Diamond
    ShopPackId.RUBY -> BoosterStyle.Ruby
}
