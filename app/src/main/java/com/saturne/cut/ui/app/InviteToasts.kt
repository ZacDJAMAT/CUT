package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.Toast
import com.saturne.cut.ui.components.toast.ToastKind
import kotlinx.coroutines.flow.Flow

/**
 * Toast « X t'invite à un combat », où que soit le joueur dans l'app : « Rejoindre », ou la croix pour refuser. Il reste
 * tant que l'invitation est vivante (un autre message le remplace un instant, puis il revient). Rien pendant
 * [active] = false (tutoriel, match en ligne, salon en train d'être rejoint) : il s'affiche ensuite.
 */
@Composable
internal fun InviteToasts(invites: Flow<List<GameInvite>>, active: Boolean, onJoin: (GameInvite) -> Unit, onDecline: (GameInvite) -> Unit) {
    val toaster = LocalToaster.current
    val live by invites.collectAsState(initial = emptyList())
    val join by rememberUpdatedState(onJoin)
    val decline by rememberUpdatedState(onDecline)
    // Refusées : le toast ne revient pas le temps que le retrait arrive
    val declined = remember { mutableSetOf<String>() }
    val announced = remember { mutableSetOf<String>() }
    var shown by remember { mutableStateOf<Pair<String, Toast>?>(null) }

    val invite = live.lastOrNull { it.key !in declined }?.takeIf { active }
    val free = toaster.current == null
    val text = invite?.let { stringResource(R.string.online_invite_from, it.fromName) }.orEmpty()
    val joinLabel = stringResource(R.string.online_invite_join)
    val declineLabel = invite?.let { stringResource(R.string.online_invite_decline_description, it.fromName) }

    LaunchedEffect(invite?.key, free) {
        val mine = shown
        if (invite == null) {
            mine?.let { toaster.hide(it.second) }
            shown = null
            return@LaunchedEffect
        }
        if (mine?.first == invite.key && toaster.current === mine.second) return@LaunchedEffect
        // Une invitation nouvelle passe devant le message affiché ; une invitation déjà annoncée attend qu'il parte
        if (!announced.add(invite.key) && !free) return@LaunchedEffect
        val toast = Toast(
            text, ToastKind.INVITE, joinLabel,
            onAction = { join(invite) },
            onDismiss = { declined += invite.key; decline(invite) },
            persistent = true, avatarName = invite.fromName, dismissLabel = declineLabel,
        )
        shown = invite.key to toast
        toaster.show(toast)
    }
}

private val GameInvite.key: String get() = "$fromUid/$code"
