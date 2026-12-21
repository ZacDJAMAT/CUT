package com.saturne.cut.ui.screens.shop

import androidx.annotation.StringRes
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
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
internal fun PackTier.nameRes(): Int = when (this) {
    PackTier.STANDARD -> R.string.shop_pack_standard
    PackTier.GOLD -> R.string.shop_pack_gold
    PackTier.DIAMOND -> R.string.shop_pack_diamond
    PackTier.RUBY -> R.string.shop_pack_ruby
}

/** Nom de l'onglet du type de cartes. */
@StringRes
internal fun PackFamily.labelRes(): Int = when (this) {
    PackFamily.MOVIES -> R.string.shop_family_movies
    PackFamily.SERIES -> R.string.shop_family_series
    PackFamily.PEOPLE -> R.string.shop_family_people
}
