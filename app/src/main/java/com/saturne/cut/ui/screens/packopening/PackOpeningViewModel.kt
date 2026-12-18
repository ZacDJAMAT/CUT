package com.saturne.cut.ui.screens.packopening

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.StarterPackDraw
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.gacha.StarterSlot
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.DuplicateReward
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Tirages d'un pack de départ au plus, tant qu'il contient une carte déjà possédée (pack de départ précédent). */
private const val STARTER_DRAW_ATTEMPTS = 3

/** [random] : hasard des packs de départ, injectable pour les tests. */
class PackOpeningViewModel @JvmOverloads constructor(
    application: Application,
    random: Random = Random.Default,
) : AndroidViewModel(application) {

    private val localRepository = LocalCardRepository(application)
    private val collectionRepository = CollectionRepository(application)
    private val engine = BoosterGachaEngine()
    private val starterDraw = StarterPackDraw(random)
    private val tutorialPrefs = TutorialPrefs(application)
    private val walletRepository = application.appContainer.walletRepository

    /** Portefeuille du compte (ou de l'invité) : le bilan y lit le solde de billets. */
    val wallet: StateFlow<Wallet> = walletRepository.wallet

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    /** Le tutoriel a demandé les packs de départ : tant qu'il ne l'a pas fait, les packs restent ordinaires. */
    private var starterRequested = false

    /** Écriture en cours des cartes du dernier pack déchiré. */
    private var persistJob: Job? = null

    /** Dernier pack écrit dans la collection, pour ne jamais l'écrire deux fois. */
    private var persistedPack: BoosterPackResult? = null

    init {
        initializePool()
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
     * Tire les 5 cartes instantanément en mémoire et prépare le sachet scellé. Les cartes ne sont PAS encore dans la
     * collection : elles n'y entrent qu'à la découpe du sachet ([onPackCut]).
     */
    fun prepareNextPack() {
        if (idPoolByRarity.isEmpty()) return
        viewModelScope.launch {
            // Le pack précédent doit être entièrement écrit avant de savoir quelles cartes de celui-ci sont nouvelles
            persistJob?.join()
            val currentState = _uiState.value
            // Premier lancement : les packs de départ, tirés selon leur recette, passent avant le moteur de tirage
            val opened = tutorialPrefs.starterPacksOpened
            val starterRecipe = StarterPacks.PACKS.getOrNull(opened)?.takeIf { starterRequested && StarterPacks.isDue(tutorialPrefs.stage, opened) }
            val pack = if (starterRecipe != null) {
                starterPack(starterRecipe, currentState.playerState)
            } else {
                engine.openBoosterFromSqlPool(
                    state = currentState.playerState,
                    idPoolByRarity = idPoolByRarity,
                    hydrateCards = localRepository::getCardsBySqlIds
                )
            }
            _uiState.value = currentState.withNewPack(pack, ownership(pack, isStarter = starterRecipe != null), starterPackNumber = starterRecipe?.let { opened + 1 })
        }
    }

    /**
     * Le tutoriel veut les packs de départ. Le pack déjà préparé (ordinaire, pas encore coupé) leur cède la place ; un pack
     * en cours d'ouverture, lui, va à son terme.
     */
    fun onStarterPacksRequested() {
        starterRequested = true
        val state = _uiState.value
        if (state.phase == PackPhase.SEALED_PACK && state.starterPackNumber == null && persistedPack !== state.currentPack) prepareNextPack()
    }

    /** Pack de départ : cartes tirées selon [recipe], rangées par rareté croissante comme un pack ordinaire ; la pity n'avance pas. */
    private suspend fun starterPack(recipe: List<StarterSlot>, state: PlayerGachaState): BoosterPackResult {
        val cards = localRepository.getCardsBySqlIds(drawStarterIds(recipe)).sortedBy { it.rarity }
        return BoosterPackResult(
            cards = cards,
            packGlowRarity = cards.maxOfOrNull { it.rarity } ?: CardRarity.COMMON,
            isGodPack = false,
            updatedState = state,
        )
    }

    /**
     * Cartes d'un pack de départ. Une carte déjà possédée (tirée par un pack de départ précédent) est écartée et le pack
     * retiré : les trois packs réunis doivent garder des cartes distinctes pour suffire au premier deck.
     */
    private suspend fun drawStarterIds(recipe: List<StarterSlot>): List<Int> {
        // Cases et leurs versions sans plafond de coût (repli de StarterPackDraw), lues une fois avant le tirage
        val slots = (recipe + recipe.filter { it.maxCost != null }.map { it.copy(maxCost = null) }).distinct()
        val candidates = slots.associateWith { localRepository.starterCandidates(it) }
        var excluded = emptySet<Int>()
        var ids = emptyList<Int>()
        repeat(STARTER_DRAW_ATTEMPTS) {
            ids = starterDraw.draw(recipe, { candidates[it].orEmpty() }, idPoolByRarity, excluded)
            val owned = collectionRepository.getOwnedForIds(ids.map(Int::toString)).keys.mapNotNull(String::toIntOrNull)
            if (owned.isEmpty()) return ids
            excluded = excluded + owned
        }
        return ids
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
        persistJob = viewModelScope.launch { collectionRepository.addCardsToCollection(pack.cards) }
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

    /** Cartes nouvelles du pack et billets de chacun de ses doublons, calculés sans rien écrire (avant la découpe du sachet). */
    private suspend fun ownership(pack: BoosterPackResult, isStarter: Boolean): Ownership {
        val before = collectionRepository.getOwnedCountsForIds(pack.cards.map { it.id })
        val rewards = if (isStarter) emptyMap() else duplicateRewards(pack, before)
        // Nouvelle = jamais possédée et pas un doublon : jamais les deux badges sur la même carte
        val newIds = pack.cards.filter { (before[it.id] ?: 0) == 0 && it.id !in rewards }.mapTo(HashSet()) { it.id }
        return Ownership(newIds, rewards)
    }

    private class Ownership(val newCardIds: Set<String>, val duplicateRewards: Map<String, Int>)

    /** Billets de chaque doublon : une carte est un doublon si elle est déjà possédée. Un pack de départ n'en rapporte jamais. */
    private fun duplicateRewards(pack: BoosterPackResult, before: Map<String, Int>): Map<String, Int> {
        return pack.cards.filter { (before[it.id] ?: 0) > 0 }.associate { it.id to DuplicateReward.billets(it.rarity) }
    }

    private fun showError(error: Throwable) {
        _uiState.update {
            it.copy(phase = PackPhase.ERROR, errorMessage = error.localizedMessage ?: "Erreur base SQLite CUT")
        }
    }

    private fun PackOpeningUiState.withNewPack(pack: BoosterPackResult, ownership: Ownership, starterPackNumber: Int?) = copy(
        phase = PackPhase.SEALED_PACK,
        playerState = pack.updatedState,
        currentPack = pack,
        currentCardIndex = 0,
        isAutoSkipping = false,
        newCardIdsInCurrentPack = ownership.newCardIds,
        duplicateRewards = ownership.duplicateRewards,
        billetsBeforePack = 0,
        starterPackNumber = starterPackNumber,
    )
}
