package com.saturne.cut.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft

/** Ce que le badge d'exemplaires affiche. */
sealed interface OwnedCountLabel {
    /** Carte tout juste obtenue : la nouveauté prime sur le nombre. */
    data object New : OwnedCountLabel

    /** Nombre d'exemplaires possédés. */
    data class Count(val count: Int) : OwnedCountLabel

    /** Carte non possédée : rien à afficher. */
    data object Hidden : OwnedCountLabel
}

/** Choix du libellé, séparé du dessin pour être testé. */
internal fun ownedCountLabel(count: Int, isNew: Boolean): OwnedCountLabel = when {
    isNew -> OwnedCountLabel.New
    count >= 1 -> OwnedCountLabel.Count(count)
    else -> OwnedCountLabel.Hidden
}

/** Taille du texte du badge : proportionnelle à la largeur de l'écran (12 sp à 360 dp), bornée. */
private fun badgeTextSize(screenWidthDp: Int) = (screenWidthDp / 30f).coerceIn(10f, 15f).sp

/**
 * Badge d'exemplaires d'une carte (« NOUVELLE » ou « ×3 »), commun à la collection, aux boosters et à l'aperçu.
 * Sans appelant dans le lot 2 : il est consommé aux lots 3, 4 et 7. Distinct de `OwnershipBadge` de l'ouverture de packs.
 */
@Composable
fun OwnedCountBadge(count: Int, isNew: Boolean, modifier: Modifier = Modifier) {
    when (val label = ownedCountLabel(count, isNew)) {
        OwnedCountLabel.New -> BadgeText(stringResource(R.string.owned_badge_new), highlighted = true, modifier)
        is OwnedCountLabel.Count -> BadgeText(stringResource(R.string.owned_badge_count, label.count), highlighted = false, modifier)
        OwnedCountLabel.Hidden -> Unit
    }
}

/** Libellé du badge ; une nouveauté ressort en or. */
@Composable
private fun BadgeText(text: String, highlighted: Boolean, modifier: Modifier) {
    Text(
        text,
        color = if (highlighted) SheetColors.Gold else SheetSoft,
        fontSize = badgeTextSize(LocalConfiguration.current.screenWidthDp),
        fontWeight = if (highlighted) FontWeight.Black else FontWeight.Bold,
        maxLines = 1,
        modifier = modifier,
    )
}
