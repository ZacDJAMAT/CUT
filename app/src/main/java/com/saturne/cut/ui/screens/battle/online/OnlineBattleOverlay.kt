package com.saturne.cut.ui.screens.battle.online

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText

/** Largeur maximale du bloc central (réclamation, erreur), pour rester lisible sur tablette. */
private val OverlayMaxWidth = 340.dp

/**
 * Ce que l'écran de combat ajoute en ligne, au centre du plateau : le bouton « Réclamer la victoire » une fois le délai
 * passé, l'erreur réseau avec « Réessayer », et le dialogue des fins sans vainqueur. Les autres fins passent par le
 * panneau de fin du combat ; l'attente de l'adversaire se lit sur le bouton ACTION.
 */
@Composable
internal fun OnlineBattleOverlay(
    online: OnlineBattleUi,
    onClaim: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.widthIn(max = OverlayMaxWidth).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (online.networkError) {
            NetworkErrorCard(onRetry)
        }
        if (online.claimable) ClaimBlock(online.opponentName, online.claiming, onClaim)
    }
    // Victoire et défaite ont leur panneau de fin ; il ne reste ici que les fins sans vainqueur
    online.ending?.takeIf { it.result == OnlineResult.NO_WINNER }?.let { OnlineEndDialog(it, onExit) }
}

@Composable
private fun ClaimBlock(opponentName: String, claiming: Boolean, onClaim: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(BattleColors.Ink.copy(alpha = 0.85f), RoundedCornerShape(14.dp)).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.online_claim_hint, opponentName), color = BattleColors.OnDark, fontSize = 14.sp,
            textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        SlantedButton(
            stringResource(if (claiming) R.string.online_claiming else R.string.online_claim_victory),
            onClick = onClaim, variant = SlantedVariant.ACTION, leaning = false, enabled = !claiming,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        )
    }
}

/** Erreur réseau : le message, et « Réessayer » qui relance l'échange en échec. */
@Composable
private fun NetworkErrorCard(onRetry: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().background(BattleColors.Ink.copy(alpha = 0.9f), shape)
            .border(1.dp, BattleColors.Danger, shape).padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Le texte qui suit dit déjà l'erreur : l'icône n'a rien à ajouter pour TalkBack
            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = BattleColors.Danger, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.online_network_error), color = BattleColors.OnDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.online_retry), color = BattleColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Fin spéciale : même habillage que la confirmation d'abandon ; « Voir le plateau » referme le dialogue. */
@Composable
private fun OnlineEndDialog(ending: OnlineEnding, onExit: () -> Unit) {
    var dismissed by rememberSaveable(ending) { mutableStateOf(false) }
    if (dismissed) return
    AlertDialog(
        onDismissRequest = { dismissed = true },
        containerColor = SheetColors.Background,
        title = { Text(stringResource(titleOf(ending)), style = SheetText.HeaderName) },
        text = { Text(stringResource(messageOf(ending)), color = BattleColors.OnDark) },
        confirmButton = {
            TextButton(onClick = onExit, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.online_end_menu), color = BattleColors.Gold)
            }
        },
        dismissButton = {
            TextButton(onClick = { dismissed = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.online_end_view_board), color = SheetSoft)
            }
        },
    )
}

private fun titleOf(ending: OnlineEnding): Int =
    if (ending.reason == EndReason.ABANDON) R.string.online_end_cancelled else R.string.online_end_stopped

/** Message d'une fin sans vainqueur. */
private fun messageOf(ending: OnlineEnding): Int = when (ending.reason) {
    EndReason.ABANDON -> R.string.online_end_left_before_start
    EndReason.INVALID_MOVE -> R.string.online_end_invalid_none
    EndReason.DESYNC -> R.string.online_end_desync
    // Jamais sans vainqueur ici : une réclamation en désigne un, une fin aux points est présentée par le combat
    EndReason.CLAIM, EndReason.SCORE -> R.string.online_end_stopped
}
