package com.saturne.cut.data.account

import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.ShowcasePicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/**
 * Photo initiale de la vitrine : un compte dont la vitrine n'a jamais été configurée reçoit, une seule fois,
 * ses 5 meilleures cartes du moment, enregistrées dans son profil. Ensuite la vitrine ne bouge plus toute seule :
 * c'est au joueur de la changer. Une seule tentative par session, réussie ou non (pas de relance en boucle).
 *
 * @param save enregistrement de la vitrine du compte connecté
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InitialShowcaseSnapshot(
    private val sessions: Flow<SessionState>,
    private val activeSession: Flow<ActiveSession?>,
    private val ranking: Flow<List<OwnedCard>>,
    private val save: suspend (List<String>) -> Result<Unit>,
    private val scope: CoroutineScope,
) {
    /** Session pour laquelle la photo a déjà été tentée ; lue et écrite dans la seule collecte de [start]. */
    private var attemptedForSession: String? = null

    fun start() {
        scope.launch {
            // La collection n'est lue qu'une fois la session ouverte : la fusion de la collection invitée est faite
            activeSession
                .flatMapLatest { active ->
                    if (active == null) emptyFlow() else combine(sessions, ranking) { state, owned -> Triple(active, state, owned) }
                }
                .collect { (active, state, owned) -> snapshotIfNeeded(active, state, owned) }
        }
    }

    private suspend fun snapshotIfNeeded(active: ActiveSession, state: SessionState, owned: List<OwnedCard>) {
        val signedIn = state as? SessionState.SignedIn ?: return
        // Profil pas encore lu : on ne sait pas encore si la vitrine a déjà été configurée
        val profile = signedIn.profile ?: return
        if (signedIn.user.uid != active.uid || attemptedForSession == active.sessionId) return
        val cardIds = ShowcasePicker.initialSnapshot(profile.showcase, owned) ?: return
        attemptedForSession = active.sessionId
        save(cardIds)
    }
}
