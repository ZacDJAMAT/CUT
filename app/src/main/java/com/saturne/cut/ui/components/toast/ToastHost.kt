package com.saturne.cut.ui.components.toast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.social.PlayerAvatar
import kotlinx.coroutines.delay

private val TOAST_CORNER = 14.dp
private val TOAST_MAX_WIDTH = 520.dp
private val TOAST_BACKGROUND = Color(0xFF1A1823)
private const val SLIDE_MILLIS = 250
private val TOAST_TOP_MARGIN = 8.dp

/**
 * Hôte des toasts : une bande en haut de l'écran, sous la barre d'état, par-dessus tout le reste. Touché, le toast se
 * ferme ; sinon il part seul (durée rallongée si un service d'accessibilité le demande). Il ne capte aucun toucher en dehors
 * de lui-même.
 */
@Composable
fun ToastHost(toaster: Toaster, modifier: Modifier = Modifier) {
    val toast = toaster.current
    val accessibility = LocalAccessibilityManager.current
    // Toast puis minuterie relancée à chaque affichage (même texte deux fois de suite)
    LaunchedEffect(toast, toaster.shown) {
        val shown = toast?.takeUnless { it.persistent } ?: return@LaunchedEffect
        val base = shown.durationMillis
        delay(accessibility?.calculateRecommendedTimeoutMillis(base, containsIcons = false, containsText = true, containsControls = shown.actionLabel != null) ?: base)
        toaster.dismiss(shown)
    }
    var last by remember { mutableStateOf<Toast?>(null) }
    if (toast != null && toast !== last) last = toast
    Box(modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 16.dp, vertical = TOAST_TOP_MARGIN), contentAlignment = Alignment.TopCenter) {
        // Il descend du haut de l'écran, et remonte tout droit en sortant : le dernier toast reste en place pendant sa sortie
        // Départ et arrivée hors de l'écran : la hauteur du toast plus la barre d'état et la marge au-dessus de lui
        val above = WindowInsets.statusBars.getTop(LocalDensity.current) + with(LocalDensity.current) { TOAST_TOP_MARGIN.roundToPx() }
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically(tween(SLIDE_MILLIS)) { -(it + above) } + fadeIn(tween(SLIDE_MILLIS)),
            exit = slideOutVertically(tween(SLIDE_MILLIS)) { -(it + above) } + fadeOut(tween(SLIDE_MILLIS)),
        ) {
            last?.let { shown -> ToastCard(shown, onTap = { toaster.dismiss(shown) }, onAction = { toaster.act(shown) }) }
        }
    }
}

@Composable
private fun ToastCard(toast: Toast, onTap: () -> Unit, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val accent = when (toast.kind) {
        ToastKind.ERROR -> SheetColors.Error
        ToastKind.SUCCESS -> SUCCESS_GREEN
        ToastKind.INVITE -> SheetColors.Gold
        ToastKind.INFO -> SheetColors.Outline
    }
    val icon = when (toast.kind) {
        ToastKind.ERROR -> Icons.Filled.ErrorOutline
        ToastKind.SUCCESS -> Icons.Filled.CheckCircle
        ToastKind.INVITE -> Icons.Filled.SportsMartialArts
        ToastKind.INFO -> Icons.Filled.Info
    }
    val shape = RoundedCornerShape(TOAST_CORNER)
    val dismissLabel = toast.dismissLabel ?: stringResource(R.string.toast_dismiss)
    Row(
        modifier.widthIn(max = TOAST_MAX_WIDTH).fillMaxWidth()
            .background(TOAST_BACKGROUND, shape).border(BorderStroke(1.dp, accent), shape)
            .padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Icône décorative : le texte dit déjà la nature du message
        val avatar = toast.avatarName
        if (avatar != null) PlayerAvatar(avatar, size = 36.dp) else Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        // Seul le texte est annoncé : une erreur tout de suite, le reste poliment
        Text(
            toast.text, color = SheetColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f).padding(vertical = 12.dp).semantics {
                liveRegion = if (toast.kind == ToastKind.ERROR) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        )
        toast.actionLabel?.let { SheetLinkButton(it, onAction, Modifier.heightIn(min = 48.dp), color = SheetColors.Gold) }
        IconButton(onClick = onTap) {
            Icon(Icons.Filled.Close, contentDescription = dismissLabel, tint = SheetColors.OnDark.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
    }
}

private val SUCCESS_GREEN = Color(0xFF59D69A)

@Preview(widthDp = 360, name = "Toasts")
@Composable
private fun ToastCardsPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ToastCard(Toast("Demande envoyée.", ToastKind.SUCCESS), {}, {})
        ToastCard(Toast("Pas de connexion. Réessaie dans un instant.", ToastKind.ERROR, "Réessayer"), {}, {})
        ToastCard(Toast("Jean-Baptiste Cinéma t'invite à un combat.", ToastKind.INVITE, "Rejoindre", avatarName = "Jean-Baptiste Cinéma"), {}, {})
        ToastCard(Toast("Salon annulé.", ToastKind.INFO), {}, {})
    }
}
