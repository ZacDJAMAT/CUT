package com.saturne.cut.data.social

import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.social.FriendsStore
import com.saturne.cut.domain.social.PresenceRules
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Signal de présence du compte connecté : écrit toutes les [PresenceRules.HEARTBEAT_S] secondes tant que l'app est au
 * premier plan ([setForeground]), effacé quand elle passe en arrière-plan. Rien sans magasin (build sans Firebase), en
 * invité ou sans session ; un échec d'écriture est ignoré (le prochain signal réessaie).
 */
class PresenceBeacon(
    private val sessions: Flow<ActiveSession?>,
    private val store: FriendsStore?,
    private val scope: CoroutineScope,
    private val heartbeatMs: Long = TimeUnit.SECONDS.toMillis(PresenceRules.HEARTBEAT_S.toLong()),
) {
    private val foreground = MutableStateFlow(false)

    private val busy = MutableStateFlow(false)

    /** Une partie est affichée ([inMatch]) : le signal le dit aux amis, tout de suite. */
    fun setBusy(inMatch: Boolean) {
        busy.value = inMatch
    }

    /** L'app passe au premier plan ([visible] vrai) ou en arrière-plan. */
    fun setForeground(visible: Boolean) {
        foreground.value = visible
    }

    fun start() {
        val store = store ?: return
        scope.launch {
            var wasBeating = false
            combine(sessions.map { it?.uid }.distinctUntilChanged(), foreground, busy) { uid, visible, inMatch -> (uid != null && visible) to inMatch }
                .distinctUntilChanged()
                .collectLatest { (beating, inMatch) ->
                    if (beating) {
                        wasBeating = true
                        while (true) {
                            store.touchPresence(inMatch)
                            delay(heartbeatMs)
                        }
                    } else if (wasBeating) {
                        wasBeating = false
                        store.clearPresence()
                    }
                }
        }
    }
}
