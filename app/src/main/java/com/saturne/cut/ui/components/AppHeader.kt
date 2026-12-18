package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.components.sheet.SheetText

/** Valeurs de [AppHeader]. */
object AppHeaderDefaults {
    /** Hauteur utile de l'en-tête, sous la barre d'état : fixe, pour que la page dessous sache où commencer. */
    val ContentHeight = 56.dp

    /** Hauteur totale de l'en-tête, barre d'état et encoche comprises. */
    val totalHeight: Dp
        @Composable get() = ContentHeight + WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
}

private val EDGE_PADDING = 16.dp
private val LOGO_HEIGHT = 34.dp
private val LOGO_TITLE_SPACING = 10.dp
private val BADGE_SPACING = 6.dp

/**
 * En-tête commun à tous les menus de l'app : logo CUT, titre de la page et, à droite, les billets et les statuettes du joueur.
 * Transparent : il se pose sur le fond de la page, sans bande ni séparation. Il réserve lui-même la barre d'état et l'encoche ;
 * l'appelant consomme l'inset du haut pour ce qui se trouve dessous et commence la page à [AppHeaderDefaults.totalHeight].
 */
@Composable
fun AppHeader(title: String, wallet: Wallet, modifier: Modifier = Modifier) {
    val motion = rememberSystemMotionEnabled()
    val billets = pluralStringResource(R.plurals.wallet_billets_description, wallet.billets, wallet.billets)
    val statuettes = pluralStringResource(R.plurals.wallet_statuettes_description, wallet.statuettes, wallet.statuettes)
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(AppHeaderDefaults.ContentHeight)
            .padding(horizontal = EDGE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Décoratif : le titre voisin annonce déjà la page
        CutLogo(height = LOGO_HEIGHT, contentDescription = null)
        Spacer(Modifier.width(LOGO_TITLE_SPACING))
        Text(
            title,
            style = SheetText.HeaderName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        // Une seule phrase pour TalkBack : « 12 billets, 3 statuettes »
        Row(
            Modifier.semantics(mergeDescendants = true) { contentDescription = "$billets, $statuettes" },
            horizontalArrangement = Arrangement.spacedBy(BADGE_SPACING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CurrencyBadge(wallet.billets, CurrencyLook.BILLET, motion)
            CurrencyBadge(wallet.statuettes, CurrencyLook.STATUETTE, motion)
        }
    }
}

@Preview(widthDp = 360, backgroundColor = 0xFF0E0C14, showBackground = true, name = "En-tête")
@Composable
private fun AppHeaderPreview() = AppHeader("Collection", Wallet(billets = 1250, statuettes = 7))

@Preview(widthDp = 360, backgroundColor = 0xFF0E0C14, showBackground = true, name = "En-tête : vide")
@Composable
private fun AppHeaderEmptyPreview() = AppHeader("CinéClap", Wallet.EMPTY)

@Preview(widthDp = 360, backgroundColor = 0xFF0E0C14, showBackground = true, name = "En-tête : gros soldes")
@Composable
private fun AppHeaderBigPreview() = AppHeader("Boosters", Wallet(billets = 999_999, statuettes = 12_345))

/** Soldes types, du vide au plafond : sert à juger la largeur des capsules et la lisibilité des chiffres. */
private val PreviewBalances = listOf(
    Wallet.EMPTY,
    Wallet(billets = 5, statuettes = 1),
    Wallet(billets = 42, statuettes = 12),
    Wallet(billets = 350, statuettes = 99),
    Wallet(billets = 1250, statuettes = 7),
    Wallet(billets = 12_480, statuettes = 1_250),
    Wallet(billets = 99_999, statuettes = 9_999),
    Wallet(billets = 999_999, statuettes = 999_999),
)

@Preview(widthDp = 360, heightDp = 640, backgroundColor = 0xFF0E0C14, showBackground = true, name = "Monnaie : toutes les valeurs")
@Composable
private fun AppHeaderBalancesPreview() = Column { PreviewBalances.forEach { AppHeader("Boosters", it) } }

@Preview(widthDp = 360, heightDp = 640, fontScale = 1.5f, backgroundColor = 0xFF0E0C14, showBackground = true, name = "Monnaie : grande police")
@Composable
private fun AppHeaderBalancesLargeFontPreview() = Column { PreviewBalances.takeLast(4).forEach { AppHeader("Collection", it) } }
