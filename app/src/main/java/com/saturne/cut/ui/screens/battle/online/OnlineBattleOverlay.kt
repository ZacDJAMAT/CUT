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
import androidx.compose.material3.CircularProgressIndicator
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

/** Largeur maximale du bloc central (bandeau d'attente, réclamation, erreur), pour rester lisible sur tablette. */
private val OverlayMaxWidth = 340.dp

/**
 * Ce que l'écran de combat ajoute en ligne, au centre du plateau : « En attente de <pseudo> », le bouton « Réclamer la
 * victoire » une fois le délai passé, l'erreur réseau avec « Réessayer », et le dialogue des fins spéciales (abandon,
 * délai, coup invalide, désynchronisation). Les fins aux points restent celles du combat.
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
        } else if (online.waiting) {
            WaitingBadge(stringResource(R.string.online_waiting_for, online.opponentName))
        }
        if (online.claimable) ClaimBlock(online.opponentName, online.claiming, onClaim)
    }
    online.ending?.let { OnlineEndDialog(it, online.opponentName, onExit) }
}

/** Même pastille que « L'adversaire réfléchit… » du solo, avec le pseudo de l'adversaire. */
@Composable
private fun WaitingBadge(text: String) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .background(BattleColors.Ink.copy(alpha = 0.85f), shape)
            .border(1.dp, BattleColors.Gold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), color = BattleColors.Gold, strokeWidth = 2.dp)
        Text(text, color = BattleColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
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
private fun OnlineEndDialog(ending: OnlineEnding, opponentName: String, onExit: () -> Unit) {
    var dismissed by rememberSaveable(ending) { mutableStateOf(false) }
    if (dismissed) return
    AlertDialog(
        onDismissRequest = { dismissed = true },
        containerColor = SheetColors.Background,
        title = { Text(stringResource(titleOf(ending)), style = SheetText.HeaderName) },
        text = { Text(stringResource(messageOf(ending), opponentName), color = BattleColors.OnDark) },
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

private fun titleOf(ending: OnlineEnding): Int = when (ending.result) {
    OnlineResult.WON -> R.string.online_end_victory
    OnlineResult.LOST -> R.string.online_end_defeat
    OnlineResult.NO_WINNER -> if (ending.reason == EndReason.ABANDON) R.string.online_end_cancelled else R.string.online_end_stopped
}

/** Message de la fin ; ceux qui nomment l'adversaire prennent son pseudo en argument (les autres l'ignorent). */
private fun messageOf(ending: OnlineEnding): Int = when (ending.reason) {
    EndReason.ABANDON -> when (ending.result) {
        OnlineResult.WON -> R.string.online_end_opponent_left
        OnlineResult.LOST -> R.string.online_end_i_left
        OnlineResult.NO_WINNER -> R.string.online_end_left_before_start
    }
    EndReason.CLAIM -> if (ending.result == OnlineResult.LOST) R.string.online_end_claim_lost else R.string.online_end_claim_won
    EndReason.INVALID_MOVE -> when (ending.result) {
        OnlineResult.WON -> R.string.online_end_invalid_won
        OnlineResult.LOST -> R.string.online_end_invalid_lost
        OnlineResult.NO_WINNER -> R.string.online_end_invalid_none
    }
    EndReason.DESYNC -> R.string.online_end_desync
    // Une fin aux points n'arrive jamais ici (l'écran de fin du combat la présente)
    EndReason.SCORE -> R.string.online_end_stopped
}
