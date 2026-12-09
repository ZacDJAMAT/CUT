package com.saturne.cut.ui.screens.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText

/** Demande « Passer le tutoriel ? » en cours ; gardée à la recréation de l'activité. */
@Composable
internal fun rememberSkipRequest(): MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }

/**
 * « Retour » et confirmation de « Passer », communs à la partie scriptée et à la visite. À composer APRÈS le contenu : ce
 * retour passe avant ceux des écrans. Sans « Passer » ([canSkip] faux) : le retour est avalé ; sinon il demande
 * « Passer ? ». [toDeck] : seule la partie scriptée est passée, la création du deck suit (premier lancement).
 * [backKey] : le retour se réinscrit quand elle change, pour repasser devant ceux des écrans qui viennent
 * d'apparaître.
 */
@Composable
internal fun TutorialSkipGate(
    request: MutableState<Boolean>,
    canSkip: Boolean,
    onSkip: () -> Unit,
    backKey: Any? = null,
    toDeck: Boolean = false,
) {
    key(backKey) {
        BackHandler { if (canSkip) request.value = true }
    }
    if (request.value) {
        SkipDialog(
            toDeck = toDeck,
            onConfirm = {
                request.value = false
                onSkip()
            },
            onDismiss = { request.value = false },
        )
    }
}

/** Même habillage que les boîtes du profil (fond de fiche, confirmation dorée, annulation discrète). */
@Composable
private fun SkipDialog(toDeck: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetColors.Background,
        title = { Text(stringResource(if (toDeck) R.string.tuto_skip_match_title else R.string.tuto_skip_title), style = SheetText.HeaderName) },
        text = { Text(stringResource(if (toDeck) R.string.tuto_skip_match_text else R.string.tuto_skip_text), color = BattleColors.OnDark) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.tuto_skip_confirm), color = BattleColors.Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tuto_skip_cancel), color = SheetSoft) }
        },
    )
}
