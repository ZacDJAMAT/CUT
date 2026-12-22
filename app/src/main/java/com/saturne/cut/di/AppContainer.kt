package com.saturne.cut.di

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.saturne.cut.data.local.OnlinePrefs
import com.saturne.cut.data.account.AccountPrefs
import com.saturne.cut.data.account.InitialShowcaseSnapshot
import com.saturne.cut.data.account.LocalAccountPurge
import com.saturne.cut.data.account.SessionRepository
import com.saturne.cut.data.account.TutorialProgressPublisher
import com.saturne.cut.data.local.PackRefillPrefs
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.data.local.WalletPrefs
import com.saturne.cut.data.account.UnavailableAccountGateway
import com.saturne.cut.data.remote.firebase.CredentialManagerStateCleaner
import com.saturne.cut.data.remote.firebase.FirebaseAuthGateway
import com.saturne.cut.data.remote.firebase.FirebaseAvailability
import com.saturne.cut.data.remote.firebase.FirestoreCollectionStore
import com.saturne.cut.data.remote.firebase.FirestoreFriendsStore
import com.saturne.cut.data.remote.firebase.FirestoreGameInviteStore
import com.saturne.cut.data.remote.firebase.FirestoreOnlineMatchStore
import com.saturne.cut.data.remote.firebase.FirestoreProfileStore
import com.saturne.cut.data.remote.firebase.FirestoreStakeStore
import com.saturne.cut.data.remote.firebase.GoogleSignInConfig
import com.saturne.cut.data.repository.CollectionSyncRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.data.repository.PackStockRepository
import com.saturne.cut.data.repository.WalletRepository
import com.saturne.cut.data.social.GameInviteWatcher
import com.saturne.cut.data.social.PresenceBeacon
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.social.duelOutcome
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSetup
import com.saturne.cut.data.sync.CollectionSyncer
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.CredentialStateCleaner
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.RemoteCollectionStore
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.social.FriendsStore
import com.saturne.cut.domain.social.GameInviteStore
import com.saturne.cut.domain.social.SocialEraser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Singleton manuel (pas de framework d'injection) : crée une seule fois les dépendances
 * partagées par les écrans et par la synchronisation en arrière-plan.
 */
class AppContainer(application: Application) {

    /** Portée de l'application : survit aux écrans, la session et la synchronisation y tournent. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Match en ligne gardé pour la reprise : son règlement est rattrapé même sans reçu de mise. */
    private val savedMatch = OnlinePrefs(application)


    /** Faux si la build n'a pas de configuration Firebase : l'app reste alors en invité. */
    val accountsAvailable: Boolean = FirebaseAvailability.isReady(application)

    // Firebase n'est touché que si la build est configurée : sinon getInstance() planterait
    private val firestore: FirebaseFirestore? = if (accountsAvailable) FirebaseFirestore.getInstance() else null
    private val authGateway: AuthGateway =
        if (accountsAvailable) FirebaseAuthGateway(FirebaseAuth.getInstance()) else UnavailableAccountGateway
    private val remoteCollection: RemoteCollectionStore =
        firestore?.let(::FirestoreCollectionStore) ?: UnavailableAccountGateway

    /**
     * Client OAuth web à présenter à Google pour la connexion avec Google ; null si la build n'est pas
     * configurée pour Google (ou sans comptes) : le bouton Google est alors masqué.
     */
    val googleServerClientId: String? = if (accountsAvailable) GoogleSignInConfig.serverClientId(application) else null

    /** Profils distants : lecture et changement de rôle pour l'écran d'administration. */
    val profileStore: ProfileStore = firestore?.let(::FirestoreProfileStore) ?: UnavailableAccountGateway

    /**
     * Matchs du combat en ligne ; null sans configuration Firebase (le jeu en ligne est alors masqué). Le compte connecté
     * est relu à chaque appel.
     */
    val onlineMatches: OnlineMatchStore? = firestore?.let { store ->
        FirestoreOnlineMatchStore(store, currentUid = { FirebaseAuth.getInstance().currentUser?.uid })
    }

    /** Amis et demandes d'ami ; null sans configuration Firebase. Le compte connecté est relu à chaque appel. */
    val friends: FriendsStore? = firestore?.let { store ->
        FirestoreFriendsStore(store, currentUid = { FirebaseAuth.getInstance().currentUser?.uid })
    }

    /** Invitations à un combat en ligne entre amis ; null sans configuration Firebase. */
    val gameInvites: GameInviteStore? = firestore?.let { store ->
        FirestoreGameInviteStore(store, currentUid = { FirebaseAuth.getInstance().currentUser?.uid })
    }

    /**
     * Catalogue partagé par les écrans de compte : une seule ouverture de la base catalogue
     * (et de ses caches) au lieu d'une par écran.
     */
    val catalog = LocalCardRepository(application)

    /** Collection locale vue par la synchronisation ; [CollectionSyncRepository.observeRanking] alimente la vitrine. */
    val collectionSync = CollectionSyncRepository(application)

    val sessionRepository = SessionRepository(
        accountsAvailable = accountsAvailable,
        auth = authGateway,
        profiles = profileStore,
        remoteCollection = remoteCollection,
        localCollection = collectionSync,
        ownership = AccountPrefs(application),
        scope = applicationScope,
        credentialState = if (googleServerClientId != null) CredentialManagerStateCleaner(application) else CredentialStateCleaner.NONE,
        localData = LocalAccountPurge(application),
        social = friends ?: SocialEraser.NONE,
    )

    /** Billets et statuettes : ceux du compte connecté, ceux de l'appareil sans compte. Seul point d'entrée des gains et dépenses. */
    val walletRepository = WalletRepository(
        session = sessionRepository.state,
        profiles = profileStore,
        local = WalletPrefs(application),
        scope = applicationScope,
        stakes = firestore?.let { store -> FirestoreStakeStore(store, currentUid = { FirebaseAuth.getInstance().currentUser?.uid }) },
    )

    /** Packs ordinaires disponibles (recharge) : ceux du compte connecté, ceux de l'appareil sans compte. */
    val packStock = PackStockRepository(
        session = sessionRepository.state,
        profiles = profileStore,
        local = PackRefillPrefs(application),
        scope = applicationScope,
    )

    /** Avancement du tutoriel recopié sur le compte : un compte déjà formé ne reçoit jamais deux fois les packs de bienvenue. */
    private val tutorialProgress = TutorialProgressPublisher(
        sessions = sessionRepository.activeSession,
        progress = TutorialPrefs(application).observeProgress(),
        push = profileStore::updateTutorialProgress,
        scope = applicationScope,
    )

    private val collectionSyncer = CollectionSyncer(
        sessions = sessionRepository.activeSession,
        local = collectionSync,
        remote = remoteCollection,
        scope = applicationScope,
    )

    /** Vitrine jamais configurée : photo unique des meilleures cartes, enregistrée dans le profil. */
    private val initialShowcase = InitialShowcaseSnapshot(
        sessions = sessionRepository.state,
        activeSession = sessionRepository.activeSession,
        ranking = collectionSync.observeRanking(),
        save = sessionRepository::updateShowcase,
        scope = applicationScope,
    )

    /** Invitations à un combat en ligne reçues et vivantes, pour la pastille du menu Combat ; 0 hors session. */
    val inviteWatcher = GameInviteWatcher(
        sessions = sessionRepository.activeSession,
        store = gameInvites,
        scope = applicationScope,
    )

    /** Présence en ligne : un signal toutes les minutes tant que l'app est au premier plan avec un compte connecté. */
    val presenceBeacon = PresenceBeacon(sessions = sessionRepository.activeSession, store = friends, scope = applicationScope)

    /**
     * Ajoute l'issue du match fini au bilan contre l'adversaire. Au mieux et hors de tout écran : sans Firebase, sans
     * adversaire connu ou sans issue (match arrêté sans vainqueur), rien n'est écrit ; un refus des règles (adversaire
     * qui n'est pas un ami) est ignoré.
     */
    fun recordDuel(setup: OnlineBattleSetup, end: MatchEnd) {
        val store = friends ?: return
        val opponent = setup.opponentUid ?: return
        val outcome = duelOutcome(end, setup.seat) ?: return
        applicationScope.launch { store.recordDuel(opponent, setup.code, outcome) }
    }

    /**
     * Mise du match en ligne [code] (Clap!) ramenée à l'état du match : payée d'avance, puis réglée à la fin. Au mieux et
     * hors de tout écran ; un échec est rattrapé au prochain appel ou au prochain lancement ([start]).
     */
    fun syncStake(code: String) {
        applicationScope.launch { walletRepository.syncStake(code) }
    }

    /** Rattrapage des mises (voir [WalletRepository.settleStakes]), match gardé pour la reprise compris, hors de tout écran. */
    fun settleStakes() {
        applicationScope.launch { catchUpStakes() }
    }

    /**
     * Mises non réglées, match gardé pour la reprise et matchs gagnés aux points en attente de concession (dont le reçu
     * a pu manquer) : chaque mise est réglée ; un match gagné dont le règlement a abouti n'est plus suivi ici (son reçu
     * l'est, par [WalletRepository.settleStakes]).
     */
    private suspend fun catchUpStakes() {
        val wins = savedMatch.pendingWins
        walletRepository.settleStakes(listOfNotNull(savedMatch.current?.code) + wins).onSuccess { synced ->
            (wins intersect synced).forEach(savedMatch::removePendingWin)
        }
    }

    /** Règlement de la mise du match [code], attendu : vrai s'il a abouti. */
    suspend fun syncStakeNow(code: String): Boolean = walletRepository.syncStake(code).isSuccess

    /** Tâche courte qui doit survivre à l'écran qui la lance (fermeture d'un match quitté, par exemple). */
    fun launchInApp(block: suspend () -> Unit) {
        applicationScope.launch { block() }
    }

    /** Démarre les tâches de fond (appelé une fois par [com.saturne.cut.CutApplication]). */
    fun start() {
        // Rattrapage des mises à chaque compte ouvert : matchs finis, disparus ou expirés pendant que l'app était fermée
        applicationScope.launch {
            sessionRepository.activeSession.filterNotNull().map { it.uid }.distinctUntilChanged().collect { catchUpStakes() }
        }
        sessionRepository.start()
        collectionSyncer.start()
        initialShowcase.start()
        tutorialProgress.start()
        inviteWatcher.start()
        presenceBeacon.start()
    }
}
