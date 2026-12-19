package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.Toast
import com.saturne.cut.ui.components.toast.ToastKind
import kotlinx.coroutines.flow.Flow

/**
 * Toast « X t'invite à un combat » pour chaque invitation qui arrive, où que soit le joueur dans l'app. Celles arrivées
 * pendant [active] = false (tutoriel, partie) ne sont pas annoncées : la pastille du menu Combat les montre. « Voir » ouvre l'onglet Combat ([onView]).
 */
@Composable
internal fun InviteToasts(invites: Flow<List<GameInvite>>, active: Boolean, onView: () -> Unit) {
    val toaster = LocalToaster.current
    val live by invites.collectAsState(initial = emptyList())
    val view by rememberUpdatedState(onView)
    val seen = remember { mutableSetOf<String>() }
    val viewLabel = stringResource(R.string.toast_invite_view)
    val template = stringResource(R.string.online_invite_from, "%1\$s")
    LaunchedEffect(live, active) {
        val fresh = live.filter { seen.add("${it.fromUid}/${it.code}") }
        if (active) fresh.lastOrNull()?.let {
            toaster.show(Toast(template.format(it.fromName), ToastKind.INVITE, viewLabel, onAction = { view() }))
        }
    }
}
