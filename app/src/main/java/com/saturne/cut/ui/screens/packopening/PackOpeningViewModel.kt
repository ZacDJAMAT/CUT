package com.saturne.cut.ui.screens.packopening

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.StarterPackDraw
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PackStock
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.gacha.model.StockSource
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * [random] : hasard des packs de départ, injectable pour les tests.
 *
 * [purchases] : mode boutique. L'écran montre alors les packs payés qui y arrivent, déjà écrits dans la collection par
 * l'achat : ni stock, ni tirage, ni écriture ici, et rien après le bilan (l'appelant reprend la main).
 */
class PackOpeningViewModel internal constructor(
    application: Application,
    random: Random,
    private val purchases: StateFlow<DrawnPack?>?,
) : AndroidViewModel(application) {

    @JvmOverloads constructor(application: Application, random: Random = Random.Default) : this(application, random, null)

    private val localRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)
    private val starterPacks = StarterPackSource(localRepository, collectionRepository, StarterPackDraw(random))
    private val tutorialPrefs = TutorialPrefs(application)
    private val gachaPrefs = GachaStatePrefs(application)
    private val ordinaryDraw = OrdinaryPackDraw(localRepository, collectionRepository, gachaPrefs)
    private val walletRepository = application.appContainer.walletRepository
    private val packStock = application.appContainer.packStock

    /** Portefeuille du compte (ou de l'invité) : le bilan y lit le solde de billets. */
    val wallet: StateFlow<Wallet> = walletRepository.wallet

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    /** Le tutoriel a demandé les packs de départ : tant qu'il ne l'a pas fait, les packs restent ordinaires. */
    private var starterRequested = false

    /** Écriture en cours des cartes (et de la pity) du dernier pack déchiré. */
    private var persistJob: Job? = null

    /** Retrait en cours du dernier pack ordinaire déchiré dans le stock. */
    private var consumeJob: Job? = null

    /** Préparation en cours du prochain sachet. */
    private var prepareJob: Job? = null

    /** Propriétaires (`PackOwner`) pour qui le sachet affiché et celui en préparation ont été tirés. */
    private var currentPackOwner: String? = null
    private var preparingOwner: String? = null

    /** Pity dont le sachet ordinaire affiché est parti ; null pour un pack de bienvenue. */
    private var currentDrawnFrom: PlayerGachaState? = null

    /** Dernier pack écrit dans la collection, pour ne jamais l'écrire deux fois. */
    private var persistedPack: BoosterPackResult? = null

    init {
        if (purchases != null) {
            viewModelScope.followPurchases(purchases, ::showPurchased)
        } else {
            observeStock()
            viewModelScope.watchPityWrites(gachaPrefs, ::onPityWritten)
            initializePool()
        }
    }

    private fun showPurchased(drawn: DrawnPack) {
        if (persistedPack === drawn.pack) return
        // Déjà écrit par l'achat : la découpe n'écrit, ne crédite ni ne consomme plus rien
        persistedPack = drawn.pack
        _uiState.update { it.withPurchasedPack(drawn) }
    }

    /** Pity écrite ailleurs (achat en boutique) : une préparation en cours est relancée, un sachet périmé est retiré puis tiré à nouveau. */
    private suspend fun onPityWritten() {
        if (prepareJob?.isActive == true) return prepareNextPack()
        val pack = _uiState.value.currentPack ?: return
        val owner = currentPackOwner ?: return
        val pity = gachaPrefs.load(owner)
        // Relu après la lecture : un sachet coupé entre-temps va à son terme
        if (!shouldWithdrawStaleDraw(_uiState.value, pack, persistedPack, currentDrawnFrom, pity)) return
        _uiState.update { it.withdrawnForRedraw() }
        prepareNextPack()
    }

    fun initializePool() {
        viewModelScope.launch {
            _uiState.update { it.copy(phase = PackPhase.LOADING_POOL, errorMessage = null) }
            localRepository.getOrLoadRarityIdPool()
                .onSuccess { pool ->
                    idPoolByRarity = pool
                    prepareNextPack()
                }
                .onFailure { error -> showError(error) }
        }
    }

    /**
     * Stock de packs suivi en continu : recalculé à chaque changement de source (compte, ouverture) et à l'heure exacte
     * du prochain pack, pour que l'écran de recharge laisse place au sachet sans attendre.
     */
    private fun observeStock() {
        viewModelScope.launch {
            packStock.source.collectLatest { source ->
                while (true) {
                    val stock = applyStock(source)
                    val nextPackAtMs = (stock as? PackStock.Limited)?.nextPackAtMs ?: break
                    delay((nextPackAtMs - packStock.clock()).coerceAtLeast(0L))
                }
            }
        }
    }

    /** Retour sur l'écran (appli remise au premier plan) : l'attente a pu être suspendue avec l'appareil. */
    fun refreshStock() {
        if (purchases != null) return
        applyStock(packStock.source.value)
    }

    /** Affiche le stock de [source] et y adapte le sachet (voir [stockReaction]) ; renvoie le stock calculé. */
    private fun applyStock(source: StockSource): PackStock {
        val stock = source.refill.stockAt(packStock.clock())
        _uiState.update { it.copy(stock = stock) }
        val state = _uiState.value
        val preparing = prepareJob?.isActive == true
        val reaction = stockReaction(
            phase = state.phase,
            ordinaryUncut = state.starterPackNumber == null && persistedPack !== state.currentPack,
            canOpen = stock.canOpen,
            ownerChanged = (state.phase == PackPhase.SEALED_PACK && currentPackOwner != source.owner) ||
                (preparing && preparingOwner != source.owner),
            preparing = preparing,
        )
        when (reaction) {
            StockReaction.NONE -> Unit
            StockReaction.PREPARE -> prepareNextPack()
            StockReaction.WITHDRAW -> _uiState.update { it.recharging() }
            StockReaction.WITHDRAW_AND_PREPARE -> {
                _uiState.update { it.recharging() }
                prepareNextPack()
            }
        }
        return stock
    }

    /**
     * Tire les 5 cartes instantanément en mémoire et prépare le sachet scellé. Les cartes ne sont PAS encore dans la
     * collection : elles n'y entrent qu'à la découpe du sachet ([onPackCut]). Un pack préparé ne consomme rien ; sans
     * pack ordinaire en réserve, rien n'est tiré et l'écran attend la recharge. La dernière demande remplace une
     * préparation en cours : jamais deux sachets tirés pour un seul affiché.
     */
    fun prepareNextPack() {
        if (purchases != null || idPoolByRarity.isEmpty()) return
        prepareJob?.cancel()
        val owner = packStock.source.value.owner
        preparingOwner = owner
        prepareJob = viewModelScope.launch {
            // Le pack précédent doit être entièrement écrit (cartes, pity, stock) avant de tirer celui-ci
            persistJob?.join()
            consumeJob?.join()
            // Premier lancement : les packs de départ, tirés selon leur recette, passent avant le moteur de tirage, hors stock
            val opened = tutorialPrefs.starterPacksOpened
            val starterRecipe = StarterPacks.PACKS.getOrNull(opened)?.takeIf { starterRequested && StarterPacks.isDue(tutorialPrefs.stage, opened) }
            if (starterRecipe == null && !packStock.stockNow().canOpen) {
                _uiState.update { it.recharging() }
                return@launch
            }
            // Anti-doublon sur la vraie collection, pity reprise de l'appareil
            val drawn = if (starterRecipe != null) {
                val pack = starterPacks.pack(starterRecipe, gachaPrefs.load(owner), idPoolByRarity)
                DrawnPack(pack, pack.updatedState, collectionRepository.packOwnership(pack, isStarter = true))
            } else {
                ordinaryDraw.draw(owner, idPoolByRarity)
            }
            currentPackOwner = owner
            currentDrawnFrom = drawn.drawnFrom.takeIf { starterRecipe == null }
            _uiState.update { it.withNewPack(drawn.pack, drawn.ownership, starterPackNumber = starterRecipe?.let { opened + 1 }) }
        }
    }

    /**
     * Le tutoriel veut les packs de départ. Le pack déjà préparé (ordinaire, pas encore coupé) ou en préparation leur cède
     * la place, comme l'attente de la recharge (les packs de bienvenue sont hors stock) ; un pack coupé va à son terme.
     */
    fun onStarterPacksRequested() {
        starterRequested = true
        val state = _uiState.value
        val ordinaryWaiting = state.phase == PackPhase.SEALED_PACK && state.starterPackNumber == null && persistedPack !== state.currentPack
        if (ordinaryWaiting || state.phase == PackPhase.RECHARGING || prepareJob?.isActive == true) prepareNextPack()
    }

    /**
     * Appelé dès que le joueur a coupé le booster, avant la lumière qui annonce la meilleure carte : c'est ici que les
     * cartes entrent dans la collection, une seule fois par pack.
     */
    fun onPackCut() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        if (state.phase != PackPhase.SEALED_PACK || persistedPack === pack) return
        persistedPack = pack
        // Une préparation en cours (packs de bienvenue demandés) ne remplace jamais le pack qui s'ouvre
        prepareJob?.cancel()
        val isStarter = state.starterPackNumber != null
        val owner = currentPackOwner
        persistJob = viewModelScope.launch {
            collectionRepository.addCardsToCollection(pack.cards)
            // Seul un pack ordinaire fait avancer la pity, celle du propriétaire pour qui il a été tiré
            if (!isStarter && owner != null) gachaPrefs.save(pack.updatedState, owner)
        }
        // Un pack ordinaire coupé sort du stock ; sans attendre : l'animation ne dépend pas du réseau
        if (!isStarter) consumeJob = viewModelScope.launch { packStock.consume() }
        // Les billets des doublons sont crédités maintenant, comme les cartes : quitter en plein bilan ne fait rien perdre
        val billets = state.duplicateRewards.values.sum()
        _uiState.update { it.copy(billetsBeforePack = walletRepository.wallet.value.billets) }
        if (billets > 0) viewModelScope.launch { walletRepository.credit(Currency.BILLET, billets) }
        // Compté à la découpe, comme l'entrée en collection : le pack suivant est le prochain de la liste
        state.starterPackNumber?.let { tutorialPrefs.starterPacksOpened = it }
    }

    /** Appelé à la fin de l'ouverture du booster : place aux cartes (acquises au plus tard maintenant). */
    fun onPackTornOpen() {
        if (_uiState.value.phase != PackPhase.SEALED_PACK) return
        onPackCut()
        _uiState.update { it.copy(phase = PackPhase.CARD_REVEAL, currentCardIndex = 0, isAutoSkipping = false) }
    }

    /** Passe à la carte suivante de la pile (ou au récapitulatif après la 5ème). */
    fun nextCardOrSummary() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        val nextIndex = state.currentCardIndex + 1
        _uiState.value = if (nextIndex < pack.cards.size) {
            state.copy(currentCardIndex = nextIndex)
        } else {
            state.copy(phase = PackPhase.SUMMARY, isAutoSkipping = false)
        }
    }

    /** Bouton Skip Rapide : va directement au récapitulatif des 5 cartes avec une animation d'éjection. */
    fun skipToSummary() {
        _uiState.update { state ->
            if (state.phase == PackPhase.CARD_REVEAL) state.copy(isAutoSkipping = true)
            else state.copy(phase = PackPhase.SUMMARY)
        }
    }

    private fun showError(error: Throwable) {
        _uiState.update {
            it.copy(phase = PackPhase.ERROR, errorMessage = error.localizedMessage ?: "Erreur base SQLite CUT")
        }
    }
}
