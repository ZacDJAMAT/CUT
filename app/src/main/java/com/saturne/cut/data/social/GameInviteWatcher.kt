package com.saturne.cut.data.social

import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.GameInviteStore
import com.saturne.cut.domain.social.liveOnly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

/**
 * Invitations à un combat en ligne reçues et encore vivantes : une seule écoute pour toute l'app, liée à la session
 * ouverte. [invites] alimente l'accueil du salon, [count] la pastille de l'entrée « En ligne ». Vide sans magasin (build
 * sans Firebase), en invité ou sans session. Une écoute en échec donne une liste vide, puis reprend après
 * [RETRY_DELAY_MS].
 */
class GameInviteWatcher(
    private val sessions: Flow<ActiveSession?>,
    private val store: GameInviteStore?,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _invites = MutableStateFlow<List<GameInvite>>(emptyList())
    val invites: StateFlow<List<GameInvite>> = _invites.asStateFlow()

    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    fun start() {
        val store = store ?: return
        scope.launch {
            sessions.map { it?.uid }.distinctUntilChanged().collectLatest { uid ->
                publish(emptyList())
                if (uid != null) {
                    store.observeIncoming()
                        .retryWhen { _, _ ->
                            publish(emptyList())
                            delay(RETRY_DELAY_MS)
                            true
                        }
                        .liveOnly(now).collect(::publish)
                }
            }
        }
    }

    private fun publish(live: List<GameInvite>) {
        _invites.value = live
        _count.value = live.size
    }

    companion object {
        /** Attente avant de rouvrir une écoute en échec (réseau coupé, refus passager), en millisecondes. */
        const val RETRY_DELAY_MS = 30_000L
    }
}
