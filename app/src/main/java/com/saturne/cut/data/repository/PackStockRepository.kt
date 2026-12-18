package com.saturne.cut.data.repository

import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.gacha.LocalPackRefillStore
import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackOwner
import com.saturne.cut.domain.gacha.model.PackStock
import com.saturne.cut.domain.gacha.model.RefillSource
import com.saturne.cut.domain.gacha.model.StockSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Stock de packs ordinaires du joueur (voir [PackRefill]) : celui de son compte ou, sans compte, celui de l'appareil.
 * Testeurs et admins n'ont pas de limite.
 *
 * L'ancre d'un compte est la plus récente entre celle du profil et celle retenue sur l'appareil ([local]) : une ouverture
 * compte même si le serveur refuse l'écriture, et un profil illisible (hors ligne, cache vidé) n'empêche pas de jouer
 * quand l'appareil connaît déjà le compte. Sans profil ni ancre retenue, le stock est inconnu et rien ne s'ouvre.
 * Le stock invité n'est pas repris par un compte, comme les cartes invitées.
 *
 * @param clock heure murale en millisecondes, injectée pour les tests
 */
class PackStockRepository(
    private val session: StateFlow<SessionState>,
    private val profiles: ProfileStore,
    private val local: LocalPackRefillStore,
    private val debuggableBuild: Boolean,
    val clock: () -> Long = System::currentTimeMillis,
    scope: CoroutineScope,
) {
    val source: StateFlow<StockSource> = combine(session, local.anchors, ::sourceOf)
        .stateIn(scope, SharingStarted.Eagerly, currentSource())

    /** Lecture, calcul et écriture à la suite : deux ouvertures simultanées ne partent pas de la même ancre. */
    private val mutex = Mutex()

    init {
        // L'ancre lue sur le profil est retenue sur l'appareil : elle sert si le profil devient illisible
        scope.launch { session.collect(::rememberProfileAnchor) }
    }

    fun stockNow(): PackStock = currentSource().refill.stockAt(clock())

    /**
     * Retire un pack du stock. Vrai si le pack était dû (toujours en illimité, sans rien écrire) ; faux seulement si le
     * stock est vide ou inconnu. L'écriture sur le compte n'est pas attendue au-delà de sa passerelle et son échec ne
     * rend pas le pack : l'ancre est déjà retenue sur l'appareil.
     */
    suspend fun consume(): Boolean = mutex.withLock {
        val state = session.value
        val current = sourceOf(state, local.anchors.value)
        val anchor = when (val refill = current.refill) {
            RefillSource.Unlimited -> return true
            RefillSource.Unknown -> return false
            is RefillSource.Anchored -> refill.anchorMs
        }
        val next = PackRefill.afterOpening(anchor, clock()) ?: return false
        runCatching { local.save(current.owner, next) }
        if (state is SessionState.SignedIn) profiles.updatePackRefill(state.user.uid, next)
        true
    }

    private suspend fun rememberProfileAnchor(state: SessionState) {
        val profile = (state as? SessionState.SignedIn)?.profile ?: return
        val anchor = profile.packsRefillAtMillis ?: return
        val owner = PackOwner.account(profile.uid)
        mutex.withLock {
            val known = local.anchors.value[owner]
            if (known == null || anchor > known) runCatching { local.save(owner, anchor) }
        }
    }

    private fun currentSource(): StockSource = sourceOf(session.value, local.anchors.value)

    private fun sourceOf(state: SessionState, anchors: Map<String, Long>): StockSource {
        if (state !is SessionState.SignedIn) return StockSource(PackOwner.GUEST, RefillSource.Anchored(anchors[PackOwner.GUEST]))
        val owner = PackOwner.account(state.user.uid)
        val known = anchors[owner]
        val profile = state.profile
        val refill = when {
            profile == null -> known?.let(RefillSource::Anchored) ?: RefillSource.Unknown
            AccessPolicy.resolve(profile.role, debuggableBuild).unlimitedPacks -> RefillSource.Unlimited
            else -> RefillSource.Anchored(listOfNotNull(profile.packsRefillAtMillis, known).maxOrNull())
        }
        return StockSource(owner, refill)
    }
}
