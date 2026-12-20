package com.saturne.cut.data.repository

import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.gacha.LocalPackRefillStore
import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackOwner
import com.saturne.cut.domain.gacha.model.PackStock
import com.saturne.cut.domain.gacha.model.RefillSource
import com.saturne.cut.domain.gacha.model.StockReading
import com.saturne.cut.domain.gacha.model.StockSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Stock de packs ordinaires du joueur (voir [PackRefill]) : celui de son compte ou, sans compte, celui de l'appareil.
 * Testeurs et admins ont le même stock, mais ancré sur l'appareil seul : le profil n'est jamais écrit, pour que
 * « Recharger » ([refillFull]) puisse reculer l'ancre, ce que les règles du serveur refusent.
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

    /**
     * Stock courant et sa source, recalculés à chaque changement de source (compte, ouverture) et à l'heure exacte du
     * prochain pack. Partagé par l'écran d'ouverture et l'en-tête : une seule attente pour toute l'app. L'attente est
     * découpée ([STOCK_RECHECK_MAX_MS]) : après une mise en veille, le stock se remet à l'heure sans tarder.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val stockUpdates: StateFlow<StockReading> = source
        .transformLatest { current ->
            while (true) {
                val stock = current.refill.stockAt(clock())
                emit(StockReading(current, stock))
                val nextPackAtMs = (stock as? PackStock.Limited)?.nextPackAtMs ?: break
                delay((nextPackAtMs - clock()).coerceIn(0L, STOCK_RECHECK_MAX_MS))
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(), readingNow())

    /** Lecture, calcul et écriture à la suite : deux ouvertures simultanées ne partent pas de la même ancre. */
    private val mutex = Mutex()

    init {
        // L'ancre lue sur le profil est retenue sur l'appareil : elle sert si le profil devient illisible
        scope.launch { session.collect(::rememberProfileAnchor) }
    }

    fun stockNow(): PackStock = currentSource().refill.stockAt(clock())

    /** Stock et source à l'instant, sans attendre la prochaine émission de [stockUpdates] (retour de veille). */
    fun readingNow(): StockReading = currentSource().let { StockReading(it, it.refill.stockAt(clock())) }

    /**
     * Retire jusqu'à [count] packs du stock en une seule écriture d'ancre ; renvoie le nombre retiré : 0 si le stock est
     * vide ou inconnu, sinon autant que le stock en couvre. L'écriture sur le compte n'est pas attendue au-delà de sa
     * passerelle et son échec ne rend pas les packs : l'ancre est déjà retenue sur l'appareil.
     */
    suspend fun consume(count: Int = 1): Int = mutex.withLock {
        require(count > 0) { "Au moins un pack à retirer : $count" }
        val state = session.value
        val current = sourceOf(state, local.anchors.value)
        val anchor = when (val refill = current.refill) {
            RefillSource.Unknown -> return 0
            is RefillSource.Anchored -> refill.anchorMs
        }
        val now = clock()
        val taken = minOf(count, PackRefill.stockAt(anchor, now).available)
        if (taken == 0) return 0
        val next = PackRefill.afterOpening(anchor, now, taken) ?: return 0
        runCatching { local.save(current.owner, next) }
        if (state is SessionState.SignedIn && !state.canRefillPacks()) profiles.updatePackRefill(state.user.uid, next)
        taken
    }

    /**
     * Testeurs et admins : remet le stock au maximum en posant l'ancre locale à `now - FULL_WINDOW_MS`. Renvoie faux,
     * sans rien changer, pour tout autre compte ou tant que le profil (donc le rôle) n'est pas lu.
     */
    suspend fun refillFull(): Boolean = mutex.withLock {
        val state = session.value as? SessionState.SignedIn ?: return false
        if (!state.canRefillPacks()) return false
        runCatching { local.save(PackOwner.account(state.user.uid), clock() - PackRefill.FULL_WINDOW_MS) }.isSuccess
    }

    private suspend fun rememberProfileAnchor(state: SessionState) {
        val signedIn = state as? SessionState.SignedIn ?: return
        val profile = signedIn.profile ?: return
        // Testeurs et admins : l'ancre du profil ramènerait le stock qu'ils viennent de recharger
        if (signedIn.canRefillPacks()) return
        val anchor = profile.packsRefillAtMillis ?: return
        val owner = PackOwner.account(profile.uid)
        mutex.withLock {
            val known = local.anchors.value[owner]
            if (known == null || anchor > known) runCatching { local.save(owner, anchor) }
        }
    }

    private fun currentSource(): StockSource = sourceOf(session.value, local.anchors.value)

    /** Testeur ou admin dont le profil est lu : son stock ne dépend que de l'appareil. */
    private fun SessionState.SignedIn.canRefillPacks(): Boolean =
        profile?.let { AccessPolicy.resolve(it.role, debuggableBuild).canRefillPacks } == true

    private fun sourceOf(state: SessionState, anchors: Map<String, Long>): StockSource {
        if (state !is SessionState.SignedIn) return StockSource(PackOwner.GUEST, RefillSource.Anchored(anchors[PackOwner.GUEST]))
        val owner = PackOwner.account(state.user.uid)
        val known = anchors[owner]
        val profile = state.profile
        val refill = when {
            profile == null -> known?.let(RefillSource::Anchored) ?: RefillSource.Unknown
            state.canRefillPacks() -> RefillSource.Anchored(known)
            else -> RefillSource.Anchored(listOfNotNull(profile.packsRefillAtMillis, known).maxOrNull())
        }
        return StockSource(owner, refill)
    }
}

/** Attente maximale entre deux calculs du stock, en ms : borne le retard après une mise en veille de l'appareil. */
private const val STOCK_RECHECK_MAX_MS = 30_000L
