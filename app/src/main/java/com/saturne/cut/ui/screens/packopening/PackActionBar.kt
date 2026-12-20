package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.formatCountdown
import com.saturne.cut.ui.components.rememberRemainingMs
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton

private val BAR_HORIZONTAL_PADDING_DP = 32.dp
private val BAR_BOTTOM_PADDING_DP = 16.dp

/** Hauteur du bouton : un peu plus haute que le minimum des boutons du Profil, pour l'action principale de l'onglet. */
private val BUTTON_HEIGHT_DP = 52.dp

/** Place prise par la barre en bas de l'écran (bouton et marge basse) : la position de repos du sachet peut s'en écarter. */
internal val PACK_ACTION_BAR_HEIGHT_DP = BUTTON_HEIGHT_DP + BAR_BOTTOM_PADDING_DP

/**
 * Bouton « Ouverture ×N » du bas de l'onglet Boosters : le bouton des actions du Profil (rôles, outils de test), qui ouvre tout le stock (5 packs au
 * plus). Plus aucun pack : grisé, il affiche le temps avant le prochain pack ([PackActions.countdownTargetMs]).
 */
@Composable
internal fun PackActionBar(actions: PackActions, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val remainingMs = rememberRemainingMs(actions.countdownTargetMs)
    val countdown = remainingMs?.let(::formatCountdown)
    val label = stringResource(R.string.pack_open_count, actions.openCount)
    val showCountdown = !actions.enabled && countdown != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = BAR_HORIZONTAL_PADDING_DP, end = BAR_HORIZONTAL_PADDING_DP, bottom = BAR_BOTTOM_PADDING_DP),
        contentAlignment = Alignment.Center,
    ) {
        SheetPrimaryButton(
            text = if (showCountdown) countdown.orEmpty() else label,
            onClick = onOpen,
            enabled = actions.enabled,
            // TalkBack lit le libellé et le temps restant, même quand le bouton n'affiche que le temps
            modifier = Modifier
                .fillMaxWidth()
                .height(BUTTON_HEIGHT_DP)
                .then(
                    if (showCountdown) {
                        val description = "$label, ${stringResource(R.string.pack_open_next_in, countdown.orEmpty())}"
                        Modifier.semantics(mergeDescendants = true) { contentDescription = description }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}
