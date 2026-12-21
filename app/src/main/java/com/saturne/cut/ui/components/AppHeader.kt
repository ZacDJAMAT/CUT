package com.saturne.cut.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled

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
private val LOGO_PACKS_SPACING = 12.dp
private val BADGE_SPACING = 6.dp
private val MIN_TOUCH_TARGET = 48.dp

/**
 * En-tête commun à tous les menus de l'app : logo CUT (qui porte le titre de la page pour TalkBack, sans l'afficher), les packs
 * du joueur juste à côté et, à droite, ses billets et ses statuettes.
 * Transparent : il se pose sur le fond de la page, sans bande ni séparation. Il réserve lui-même la barre d'état et l'encoche ;
 * l'appelant consomme l'inset du haut pour ce qui se trouve dessous et commence la page à [AppHeaderDefaults.totalHeight].
 *
 * @param packs section facultative à droite du logo (packs du joueur) ; la hauteur de l'en-tête ne change pas.
 * @param onWalletClick touche des monnaies (réservée aux administrateurs) ; null : les monnaies ne sont pas cliquables.
 */
@Composable
fun AppHeader(title: String, wallet: Wallet, modifier: Modifier = Modifier, packs: (@Composable () -> Unit)? = null,
    onWalletClick: (() -> Unit)? = null,
) {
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
        // Le titre n'est plus affiché : le logo l'annonce à TalkBack comme titre de la page
        CutLogo(height = LOGO_HEIGHT, contentDescription = title, modifier = Modifier.semantics { heading() })
        if (packs != null) {
            Spacer(Modifier.width(LOGO_PACKS_SPACING))
            packs()
        }
        Spacer(Modifier.weight(1f))
        // Une seule phrase pour TalkBack : « 12 billets, 3 statuettes »
        Row(
            Modifier
                .defaultMinSize(minHeight = MIN_TOUCH_TARGET)
                .then(
                    if (onWalletClick != null) {
                        Modifier.clickable(onClickLabel = stringResource(R.string.wallet_edit_action), role = Role.Button, onClick = onWalletClick)
                    } else Modifier,
                )
                .semantics(mergeDescendants = true) { contentDescription = "$billets, $statuettes" },
            horizontalArrangement = Arrangement.spacedBy(BADGE_SPACING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CurrencyBadge(wallet.billets, CurrencyLook.BILLET, motion)
            CurrencyBadge(wallet.statuettes, CurrencyLook.STATUETTE, motion)
        }
    }
}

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
