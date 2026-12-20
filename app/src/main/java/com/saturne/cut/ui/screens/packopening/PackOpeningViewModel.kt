package com.saturne.cut.ui.screens.packopening

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.StarterPackDraw
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.gacha.model.StockReading
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * [random] : hasard des packs de départ, injectable pour les tests. [purchases] : mode boutique (voir `followPurchases`),
 * l'écran montre les packs payés, déjà écrits par l'achat : ni stock, ni tirage, ni écriture ici.
 */
class PackOpeningViewModel internal constructor(
    application: Application,
    random: Random,
    private val purchases: StateFlow<DrawnPack?>?,
) : AndroidViewModel(application) {

    @JvmOverloads constructor(application: Application, random: Random = Random.Default) : this(application, random, null)

    private val localRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)
    private val engine = BoosterGachaEngine()
    private val starterPacks = StarterPackSource(localRepository, collectionRepository, StarterPackDraw(random))
    private val bundles = PackBundleSource(engine, localRepository, collectionRepository)
    private val tutorialPrefs = TutorialPrefs(application)
    private val gachaPrefs = GachaStatePrefs(application)
    private val ordinaryDraw = OrdinaryPackDraw(localRepository, collectionRepository, gachaPrefs, engine)
    private val walletRepository = application.appContainer.walletRepository
    private val packStock = application.appContainer.packStock
    private val commit = PackCommit(collectionRepository, gachaPrefs, packStock, walletRepository)

    /** Portefeuille du compte (ou de l'invité) : le bilan y lit le solde de billets. */
    val wallet: StateFlow<Wallet> = walletRepository.wallet

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    /** Le tutoriel a demandé les packs de départ : tant qu'il ne l'a pas fait, les packs restent ordinaires. */
    private var starterRequested = false

    /** Écritures en cours du dernier sachet coupé (cartes, pity, stock). */
    private var persistJob: Job? = null

    /** Préparation en cours du prochain sachet, et du groupe de « Ouverture ×N ». */
    private var prepareJob: Job? = null
    private var bundleJob: Job? = null

    /** Propriétaires (`PackOwner`) pour qui le sachet affiché et celui en préparation ont été tirés. */
    private var currentPackOwner: String? = null
    private var preparingOwner: String? = null

    /** Pity dont le sachet affiché est parti : un achat qui l'a changée depuis le rend périmé. */
    private var currentDrawnFrom: PlayerGachaState? = null

    /** Dernier sachet coupé (pack du premier plan), pour ne jamais écrire deux fois ses cartes. */
    private var persistedPack: BoosterPackResult? = null

    /** Nouveautés et doublons du pack du premier plan seul : rétablis quand un groupe est abandonné. */
    private var singleOwnership: PackOwnership? = null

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

    /** Pity écrite ailleurs (achat en boutique) : préparation relancée, sachet périmé (et son groupe) remplacé. */
    private suspend fun onPityWritten() {
        if (prepareJob?.isActive == true) return prepareNextPack()
        val pack = _uiState.value.currentPack ?: return
        val pity = gachaPrefs.load(currentPackOwner ?: return)
        // Relu après la lecture : un sachet coupé entre-temps va à son terme
        if (!shouldWithdrawStaleDraw(_uiState.value, pack, persistedPack, currentDrawnFrom, pity)) return
        withdraw()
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

    /** Stock suivi en continu (voir `PackStockRepository.stockUpdates`) : l'attente laisse place au sachet sans tarder. */
    private fun observeStock() {
        viewModelScope.launch { packStock.stockUpdates.collect(::applyStock) }
    }

    /** Retour sur l'écran (appli remise au premier plan) : l'attente a pu être suspendue avec l'appareil. */
    fun refreshStock() {
        if (purchases != null) return
        applyStock(packStock.readingNow())
    }

    /** Affiche le stock lu et y adapte le sachet (voir [stockReaction]). */
    private fun applyStock(reading: StockReading) {
        val (source, stock) = reading
        _uiState.update { it.copy(stock = stock) }
        val state = _uiState.value
        val preparing = prepareJob?.isActive == true
        val reaction = stockReaction(
            phase = state.phase,
            ordinaryUncut = state.starterPackNumber == null && persistedPack !== state.currentPack,
            canOpen = stock.canOpen,
            coversBundle = stock.covers(state.bundleSize),
            ownerChanged = (state.phase == PackPhase.SEALED_PACK && currentPackOwner != source.owner) ||
                (preparing && preparingOwner != source.owner),
            preparing = preparing,
        )
        when (reaction) {
            StockReaction.NONE -> Unit
            StockReaction.PREPARE -> prepareNextPack()
            StockReaction.DROP_BUNDLE -> dropBundle()
            StockReaction.WITHDRAW -> withdraw()
            StockReaction.WITHDRAW_AND_PREPARE -> {
                withdraw()
                prepareNextPack()
            }
        }
    }

    private fun withdraw() {
        bundleJob?.cancel()
        _uiState.update { it.recharging() }
    }

    /**
     * Tire les cartes du sachet instantanément en mémoire et prépare le sachet scellé. Les cartes ne sont PAS encore dans la
     * collection : elles n'y entrent qu'à la découpe du sachet ([onPackCut]). Un pack préparé ne consomme rien ; sans
     * pack ordinaire en réserve, rien n'est tiré et l'écran attend la recharge. La dernière demande remplace une
     * préparation en cours : jamais deux sachets tirés pour un seul affiché.
     */
    fun prepareNextPack() {
        if (purchases != null || idPoolByRarity.isEmpty()) return
        prepareJob?.cancel()
        bundleJob?.cancel()
        val owner = packStock.source.value.owner
        preparingOwner = owner
        prepareJob = viewModelScope.launch {
            // Le sachet précédent doit être entièrement écrit (cartes, pity, stock) avant de tirer celui-ci
            persistJob?.join()
            // Premier lancement : les packs de départ, tirés selon leur recette, passent avant le moteur de tirage, hors stock
            val opened = tutorialPrefs.starterPacksOpened
            val starterRecipe = StarterPacks.PACKS.getOrNull(opened)?.takeIf { starterRequested && StarterPacks.isDue(tutorialPrefs.stage, opened) }
            if (starterRecipe == null && !packStock.stockNow().canOpen) {
                _uiState.update { it.recharging() }
                return@launch
            }
            // Anti-doublon sur la vraie collection, pity reprise de l'appareil
            val drawn = starterRecipe?.let { starterPacks.drawn(it, gachaPrefs.load(owner), idPoolByRarity) }
                ?: ordinaryDraw.draw(owner, idPoolByRarity)
            currentPackOwner = owner
            currentDrawnFrom = drawn.drawnFrom
            singleOwnership = drawn.ownership
            _uiState.update { it.withNewPack(drawn.pack, drawn.ownership, starterPackNumber = starterRecipe?.let { opened + 1 }) }
        }
    }

    /**
     * « Ouverture ×N » : le sachet affiché et autant de packs de plus que le stock en couvre (au plus
     * `PackRefill.MAX_STOCK`), tirés en mémoire. Rien n'est écrit ni montré avant la découpe ; prêt, le groupe fait
     * avancer `bundleRequest` pour que l'écran approche le sachet.
     */
    fun prepareBundle() {
        val state = _uiState.value
        val first = state.currentPack ?: return
        val actions = packActions(state.phase, state.stock, state.starterPackNumber != null, state.preparingBundle)
        if (!actions.enabled || !actions.isBundle || persistedPack === first) return
        _uiState.update { it.copy(preparingBundle = true) }
        bundleJob = viewModelScope.launch {
            val prepared = bundles.bundle(first, actions.openCount, idPoolByRarity)
            // Sachet coupé seul ou remplacé pendant le tirage : le groupe est abandonné sans avoir été montré
            if (_uiState.value.currentPack !== first || persistedPack === first) return@launch
            _uiState.update { it.withBundle(prepared) }
        }
    }

    /**
     * Groupe abandonné avant la découpe (sachet renvoyé en lévitation, stock baissé) : le sachet redevient un pack seul.
     * Les packs supplémentaires n'ont jamais été montrés ni écrits. Sans effet une fois le sachet coupé.
     */
    fun dropBundle() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        if (persistedPack === pack || (state.bundleSize == 1 && !state.preparingBundle)) return
        bundleJob?.cancel()
        val ownership = singleOwnership ?: return
        _uiState.update { it.withSinglePack(pack, ownership) }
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
     * cartes (toutes celles du groupe) entrent dans la collection, une seule fois par sachet.
     */
    fun onPackCut() {
        val state = _uiState.value
        val pack = state.currentPack ?: return
        if (state.phase != PackPhase.SEALED_PACK || persistedPack === pack) return
        persistedPack = pack
        // Une préparation en cours (packs de bienvenue demandés) ne remplace jamais le pack qui s'ouvre
        prepareJob?.cancel()
        // Un groupe encore en tirage est abandonné : c'est le pack seul affiché qui a été coupé
        if (state.preparingBundle) {
            bundleJob?.cancel()
            _uiState.update { it.copy(preparingBundle = false) }
        }
        val reveal = state.revealPack ?: pack
        val order = PackCommitOrder(
            pack = reveal,
            packCount = state.bundleSize,
            owner = currentPackOwner,
            isStarter = state.starterPackNumber != null,
            duplicateBillets = state.duplicateRewards.values.sum(),
        )
        _uiState.update { it.copy(billetsBeforePack = walletRepository.wallet.value.billets) }
        persistJob = commit.launch(viewModelScope, order)
        // Compté à la découpe, comme l'entrée en collection : le pack suivant est le prochain de la liste
        state.starterPackNumber?.let { tutorialPrefs.starterPacksOpened = it }
    }

    /** Appelé à la fin de l'ouverture du booster : place aux cartes (acquises au plus tard maintenant). */
    fun onPackTornOpen() {
        if (_uiState.value.phase != PackPhase.SEALED_PACK) return
        onPackCut()
        _uiState.update { it.copy(phase = PackPhase.CARD_REVEAL, currentCardIndex = 0, isAutoSkipping = false) }
    }

    /** Passe à la carte suivante de la pile (ou au récapitulatif après la dernière). */
    fun nextCardOrSummary() = _uiState.update { it.nextCardOrSummary() }

    /** Bouton Skip Rapide : va directement au récapitulatif des cartes avec une animation d'éjection. */
    fun skipToSummary() = _uiState.update { it.skippedToSummary() }

    private fun showError(error: Throwable) {
        _uiState.update {
            it.copy(phase = PackPhase.ERROR, errorMessage = error.localizedMessage ?: "Erreur base SQLite CUT")
        }
    }
}
