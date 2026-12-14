package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton

/** Action proposée sous un état vide (« Ouvrir un booster »…). */
data class CutStateAction(val label: String, val onClick: () -> Unit)

/** Marge autour du message, pour qu'il ne touche pas les bords sur petit écran. */
private val STATE_PADDING = 24.dp

/** Espace entre le message et son action. */
private val STATE_SPACING = 12.dp

/** Cible tactile minimale de l'action (accessibilité). */
private val STATE_ACTION_MIN_HEIGHT = 48.dp

private val STATE_MESSAGE_SIZE = 15.sp

/**
 * Chargement : indicateur centré dans l'espace disponible et, si [message] est fourni, ce qui se prépare dessous
 * (annoncé poliment par TalkBack).
 */
@Composable
fun CutLoadingState(modifier: Modifier = Modifier, message: String? = null) {
    if (message == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SheetColors.Gold)
        }
        return
    }
    StateColumn(modifier) {
        CircularProgressIndicator(color = SheetColors.Gold)
        SheetBody(message, fontSize = STATE_MESSAGE_SIZE, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/** Rien à afficher : message centré et, si [action] est fourni, le moyen d'en sortir. */
@Composable
fun CutEmptyState(message: String, modifier: Modifier = Modifier, action: CutStateAction? = null) {
    StateColumn(modifier) {
        SheetBody(message, fontSize = STATE_MESSAGE_SIZE)
        action?.let { StateAction(it.label, it.onClick) }
    }
}

/** Échec de chargement : message d'erreur et bouton « Réessayer ». */
@Composable
fun CutErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    StateColumn(modifier) {
        SheetError(message)
        StateAction(stringResource(R.string.action_retry), onRetry)
    }
}

@Composable
private fun StateColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(STATE_PADDING),
        verticalArrangement = Arrangement.spacedBy(STATE_SPACING, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun StateAction(label: String, onClick: () -> Unit) {
    SheetLinkButton(label, onClick, Modifier.heightIn(min = STATE_ACTION_MIN_HEIGHT), color = SheetColors.Gold)
}
