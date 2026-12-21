package com.saturne.cut.ui.screens.online

import android.content.Context
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.OnlinePrefs
import com.saturne.cut.data.repository.DeckRepository
import com.saturne.cut.data.repository.OnlineDeckLoader
import com.saturne.cut.domain.account.SessionState
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * Salon de l'app : magasin des matchs, compte connecté, deck actif et match enregistré ; amis et invitations quand la
 * build a Firebase (sinon le salon reste tel quel, sans sections d'invitation).
 */
fun OnlineLobbyViewModel.Companion.create(context: Context): OnlineLobbyViewModel {
    val app = context.applicationContext
    val container = app.appContainer
    val decks = DeckRepository(app)
    val loader = OnlineDeckLoader(decks)
    val friends = container.friends
    return OnlineLobbyViewModel(
        store = container.onlineMatches,
        accountName = { (container.sessionRepository.state.value as? SessionState.SignedIn)?.shownDisplayName },
        myDeckIds = { activeDeckIds(decks, loader) },
        loadDeck = loader::load,
        saved = OnlinePrefs(app),
        invites = container.gameInvites,
        // Écoute unique de l'app, liée à la session (celle de la pastille « En ligne »)
        incomingInvites = container.inviteWatcher.invites,
        // Écoute ouverte à la collecte : le compte connecté est lu à ce moment-là
        friends = friends?.let { store -> flow { emitAll(store.observeFriends()) } } ?: emptyFlow(),
        myUid = { container.sessionRepository.activeSession.value?.uid },
        recordDuel = container::recordDuel,
        // Profil lu d'abord : son portefeuille vide d'avant la lecture ne refuse pas la recherche à tort
        billets = { container.walletRepository.loadedBillets(PROFILE_WAIT_MS) },
        syncStake = container::syncStake,
        syncStakeNow = container::syncStakeNow,
        settleStakes = container::settleStakes,
        background = container::launchInApp,
    )
}

/** Ids du deck actif, s'il forme un deck jouable (même vérification que pour le deck de l'adversaire). */
private suspend fun activeDeckIds(decks: DeckRepository, loader: OnlineDeckLoader): List<String>? {
    val active = decks.observeDecks().first().firstOrNull { it.isActive } ?: return null
    val ids = active.cardIdList().map(Int::toString)
    return ids.takeIf { loader.load(it, DECK_CHECK_ID, active.name) != null }
}

private const val DECK_CHECK_ID = "online-check"

/** Attente du profil avant de lire le solde pour la mise, en millisecondes (comme une lecture réseau bornée). */
private const val PROFILE_WAIT_MS = 20_000L
