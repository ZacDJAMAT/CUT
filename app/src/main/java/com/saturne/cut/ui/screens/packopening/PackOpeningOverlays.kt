package com.saturne.cut.ui.screens.packopening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.CurrencyBadge
import com.saturne.cut.ui.components.CurrencyLook
import com.saturne.cut.ui.components.CurrencyStickerSize
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.components.sheet.SheetText

/** Marges du bouton « PASSER » par rapport au coin bas droit de l'écran. */
private val SKIP_END_PADDING_DP = 16.dp
private val SKIP_BOTTOM_PADDING_DP = 18.dp

/**
 * Hauteur visible du bouton portée à la cible tactile de 48 dp : Material 3 étend déjà la zone tactile, mais le bouton
 * texte n'est dessiné que sur 40 dp par défaut.
 */
private val SKIP_MIN_TOUCH_HEIGHT_DP = 48.dp

private val HEADER_LABEL_TOP_PADDING_DP = 4.dp
private val SKIP_ICON_SPACING_DP = 4.dp
private val SKIP_ICON_HEIGHT_DP = 16.dp
private val SKIP_FONT_SIZE_SP = 12.sp

/**
 * Barre du haut et bouton « PASSER », affichés par-dessus le contenu principal. La barre (logo, titre) ne sert qu'en plein écran,
 * quand l'en-tête de l'app est retiré ; sinon l'en-tête porte déjà le logo et le titre, et [starterTitle] ajoute seulement
 * la progression des packs de bienvenue (le stock de packs est dans l'en-tête de l'app). La barre porte le badge de billets seul : c'est sa cible quand les billets des
 * doublons y volent ([onBilletsTargetChange] reçoit le centre de son sticker dans la racine).
 */
@Composable
internal fun BoxScope.Overlays(
    title: String,
    showHud: Boolean,
    billets: Int,
    onBilletsTargetChange: (Offset) -> Unit,
    starterTitle: String?,
    showSkip: Boolean,
    onSkip: () -> Unit,
) {
    FadingHud(title, visible = showHud, billets, onBilletsTargetChange, modifier = Modifier.align(Alignment.TopCenter))
    if (starterTitle != null) {
        Text(
            starterTitle,
            style = SheetText.HeaderLabel,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = HEADER_LABEL_TOP_PADDING_DP),
        )
    }
    SkipToSummaryButton(
        visible = showSkip,
        onClick = onSkip,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = SKIP_END_PADDING_DP, bottom = SKIP_BOTTOM_PADDING_DP)
    )
}

/**
 * Barre du haut commune à tous les onglets, en fondu. Seule l'encoche latérale (paysage) est réservée : la racine de
 * l'écran a déjà réservé la barre d'état, la barre ne l'ajoute pas une seconde fois, et les insets déjà consommés par
 * la racine (barre de navigation latérale) sont retirés par windowInsetsPadding.
 */
@Composable
private fun FadingHud(title: String, visible: Boolean, billets: Int, onBilletsTargetChange: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val stickerCenter = with(LocalDensity.current) { CurrencyStickerSize.toPx() / 2f }
    val motion = rememberSystemMotionEnabled()
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        AppTopBar(
            title,
            windowInsets = WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
            actions = {
                CurrencyBadge(
                    balance = billets,
                    look = CurrencyLook.BILLET,
                    motion = motion,
                    modifier = Modifier.onGloballyPositioned {
                        val position = it.positionInRoot()
                        onBilletsTargetChange(Offset(position.x + stickerCenter, position.y + it.size.height / 2f))
                    },
                )
            },
        )
    }
}

@Composable
private fun SkipToSummaryButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        TextButton(
            onClick = onClick,
            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
            modifier = Modifier.heightIn(min = SKIP_MIN_TOUCH_HEIGHT_DP),
        ) {
            Text(stringResource(R.string.pack_skip), fontSize = SKIP_FONT_SIZE_SP, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(SKIP_ICON_SPACING_DP))
            // Décorative : le texte voisin annonce déjà l'action
            Icon(
                imageVector = Icons.Default.FastForward,
                contentDescription = null,
                modifier = Modifier.height(SKIP_ICON_HEIGHT_DP),
            )
        }
    }
}
