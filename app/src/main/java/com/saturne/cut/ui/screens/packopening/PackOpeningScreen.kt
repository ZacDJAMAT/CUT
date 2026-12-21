package com.saturne.cut.ui.screens.packopening

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.components.duplicate.DuplicateItem
import com.saturne.cut.ui.screens.packopening.components.duplicate.DuplicateSequence
import com.saturne.cut.ui.components.TouchBlocker
import com.saturne.cut.ui.screens.packopening.components.CardStackRevealView
import com.saturne.cut.ui.screens.packopening.components.animations.SymbolBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.preloadHiddenRarityArt
import com.saturne.cut.ui.screens.packopening.components.animations.preloadRevealSymbols
import com.saturne.cut.ui.screens.packopening.components.reveal.rememberRevealBackground

/**
 * Écran d'ouverture de pack. Orchestrateur : aucune logique complexe ici, juste l'aiguillage entre les phases.
 *
 * @param onFullScreenChange vrai quand l'appelant doit retirer sa barre de navigation pour laisser tout l'écran au pack :
 * dès l'approche du sachet pour la découpe, pendant la révélation des cartes et jusqu'à l'envoi dans la collection, qui
 * la fait revenir pour que les cartes y volent.
 * @param collectionTabCenter centre de l'onglet Collection dans la racine, cible de l'envoi des cartes (null s'il n'est pas mesuré).
 * @param starterPacks vrai quand le tutoriel demande les packs de départ (cartes imposées) à la place des packs ordinaires.
 * @param onStarterPacksDone appelé quand les cartes du dernier pack de départ (premier lancement) sont parties dans la collection.
 * @param hudTitle titre de la barre du bilan en plein écran (celui de l'onglet qui ouvre le pack).
 * @param onPackFinished appelé quand les cartes d'un pack sont parties dans la collection (la boutique reprend alors la main).
 */
@Composable
fun PackOpeningScreen(
    onCatalogTransferStateChange: (Boolean) -> Unit = {},
    onFullScreenChange: (Boolean) -> Unit = {},
    collectionTabCenter: Offset? = null,
    starterPacks: Boolean = false,
    onStarterPacksDone: () -> Unit = {},
    hudTitle: String = stringResource(R.string.tab_boosters),
    onPackFinished: () -> Unit = {},
    viewModel: PackOpeningViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val wallet by viewModel.wallet.collectAsState()
    // Centre du sticker du badge de billets de la barre du haut : là où volent les billets des doublons
    var billetsTarget by remember { mutableStateOf<Offset?>(null) }
    val sequence = remember(state.revealPack, state.duplicateRewards, state.billetsBeforePack) {
        val items = state.revealPack?.cards.orEmpty().mapNotNull { card ->
            state.duplicateRewards[card.id]?.let { DuplicateItem(card.id, card.rarity, it) }
        }
        DuplicateSequence(items, state.billetsBeforePack)
    }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var isSendingToCatalog by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Map<String, Rect>>(emptyMap()) }
    // Pack dont le sachet est approché pour la découpe : l'écran lui appartient déjà. Lié au pack plutôt qu'un booléen
    // à remettre à faux : le pack suivant (nouvel objet, dans la même émission que la phase) n'est jamais « approché »,
    // et la révélation prend le relais sans image intermédiaire, donc la barre de navigation ne clignote pas.
    var focusedPack by remember { mutableStateOf<BoosterPackResult?>(null) }
    // Pack dont l'approche est demandée par un bouton (ou un groupe prêt) ; remis à null au retour en lévitation
    var focusRequestedFor by remember { mutableStateOf<BoosterPackResult?>(null) }
    val isPackFocused = state.phase == PackPhase.SEALED_PACK && focusedPack != null && focusedPack === state.currentPack
    // Sachet encore à l'écran après sa découpe, et ouverture passée d'un appui (la pile arrive alors sans entrée)
    var isPackExiting by remember { mutableStateOf(false) }
    var skippedOpening by remember { mutableStateOf(false) }
    // La pellicule légendaire se joue pendant la révélation : la barre y est déjà retirée
    val fullScreen = isPackFocused ||
        state.phase == PackPhase.CARD_REVEAL || (state.phase == PackPhase.SUMMARY && !isSendingToCatalog)
    LaunchedEffect(fullScreen) { onFullScreenChange(fullScreen) }

    // Si on quitte l'écran en pleine animation, la barre de navigation doit revenir, et ne pas rester bloquée
    DisposableEffect(Unit) {
        onDispose {
            onFullScreenChange(false)
            onCatalogTransferStateChange(false)
        }
    }
    LaunchedEffect(starterPacks) { if (starterPacks) viewModel.onStarterPacksRequested() }
    // Retour au premier plan : la recharge a pu avancer pendant que l'app dormait
    LifecycleResumeEffect(Unit) {
        viewModel.refreshStock()
        onPauseOrDispose {}
    }
    // Chrome des cartes cachées décodé dès l'ouverture de l'écran, bien avant l'arrivée de la première carte
    LaunchedEffect(Unit) {
        preloadHiddenRarityArt(context)
        // Tuile du fond à symboles, prête bien avant le premier fondu
        preloadRevealSymbols(context)
    }
    val revealBackground = rememberRevealBackground(state.phase)
    LaunchedEffect(state.phase) {
        if (state.phase == PackPhase.SEALED_PACK) {
            isSendingToCatalog = false
            // Positions du bilan précédent : une carte de même id dans le pack suivant partirait d'une place périmée
            cardBounds = emptyMap()
            skippedOpening = false
        }
    }
    LaunchedEffect(state.revealPack) {
        state.revealPack?.let { preloadPackAssets(context, it) }
    }
    // Groupe prêt (« Ouverture ×N ») : le sachet s'approche pour la découpe. Un lot payé arrive sans jeton (0) : il
    // attend le bouton
    LaunchedEffect(state.bundleRequest) {
        if (state.bundleRequest > 0 && state.bundleSize > 1 && state.phase == PackPhase.SEALED_PACK) focusRequestedFor = state.currentPack
    }

    // Mêmes gestes que les boutons « PASSER » et « Envoyer dans la collection », partagés avec « Retour »
    val skipToSummary = haptic.then(HapticFeedbackType.LongPress, viewModel::skipToSummary)
    val startSendToCollection = haptic.then(HapticFeedbackType.LongPress) {
        // « Retour » pendant l'explosion des doublons : elle se termine d'un coup avant l'envoi
        sequence.skip()
        isSendingToCatalog = true
        onCatalogTransferStateChange(true)
    }
    // Composé dès l'entrée dans l'écran : l'aperçu en grand d'une carte, ouvert plus tard, garde la priorité
    val backAction = packBackAction(state.phase, isPackExiting, state.isAutoSkipping, isSendingToCatalog)
    BackHandler(enabled = backAction != null) {
        when (backAction) {
            PackBackAction.SKIP_TO_SUMMARY -> skipToSummary()
            PackBackAction.SEND_TO_COLLECTION -> startSendToCollection()
            PackBackAction.CONSUME, null -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PackOpeningColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // En premier : sous tout le reste, et débordant sous les barres système
        SymbolBackdrop(revealBackground.state, screenColor = PackOpeningColors.Background)
        var isInteracting by remember { mutableStateOf(false) }
        var isCardAnimating by remember { mutableStateOf(false) }

        when (state.phase) {
            PackPhase.LOADING_POOL -> LoadingPoolView(Modifier.align(Alignment.Center))
            PackPhase.ERROR -> PoolErrorView(
                message = state.errorMessage,
                onRetry = viewModel::initializePool,
                modifier = Modifier.align(Alignment.Center)
            )
            // Le sachet est composé hors de l'aiguillage : il doit survivre au passage en révélation le temps de sortir
            PackPhase.RECHARGING, PackPhase.SEALED_PACK -> Unit
            PackPhase.CARD_REVEAL -> {
                val pack = state.revealPack ?: return@Box
                CardStackRevealView(
                    pack = pack,
                    currentIndex = state.currentCardIndex,
                    isAutoSkipping = state.isAutoSkipping,
                    newCardIds = state.newCardIdsInCurrentPack,
                    animateEntrance = !skippedOpening,
                    onCardTapOrSwipe = haptic.then(HapticFeedbackType.TextHandleMove, viewModel::nextCardOrSummary),
                    onInteractionChange = { isInteracting = it },
                    onAnimationStateChange = { isCardAnimating = it },
                    onBackgroundChange = revealBackground.onBackgroundChange,
                    modifier = Modifier.fillMaxSize()
                )
            }
            PackPhase.SUMMARY -> {
                val pack = state.revealPack ?: return@Box
                SummaryPhase(
                    pack = pack,
                    sequence = sequence,
                    billetsTarget = billetsTarget,
                    isSendingToCatalog = isSendingToCatalog,
                    cardBounds = cardBounds,
                    collectionTabCenter = collectionTabCenter,
                    onCardBoundsChanged = { cardId, bounds ->
                        if (cardBounds[cardId] != bounds) cardBounds = cardBounds + (cardId to bounds)
                    },
                    onSendToCollection = startSendToCollection,
                    onTransferFinished = {
                        onCatalogTransferStateChange(false)
                        if (state.starterPackNumber == StarterPacks.COUNT) onStarterPacksDone()
                        viewModel.prepareNextPack()
                        onPackFinished()
                    },
                )
            }
        }

        // Par-dessus la pile pendant sa sortie : le corps descend pendant que la première carte monte
        val sealedPack = state.currentPack
        val actions = packActions(state.phase, state.stock, state.starterPackNumber != null, state.preparingBundle, state.purchasedCount)
        SealedStage(
            phase = state.phase,
            pack = sealedPack,
            revealPack = state.revealPack,
            bundleSize = state.bundleSize,
            tier = state.packTier,
            isPackExiting = isPackExiting,
            focusRequested = sealedPack != null && focusRequestedFor === sealedPack,
            actions = actions,
            showBar = !isPackFocused && !isPackExiting,
            callbacks = SealedStageCallbacks(
                onCutTick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                onCut = haptic.then(HapticFeedbackType.LongPress, viewModel::onPackCut),
                onOpened = { skipped ->
                    skippedOpening = skipped
                    isPackExiting = true
                    viewModel.onPackTornOpen()
                },
                onExited = { isPackExiting = false },
                onFocusChange = { focused ->
                    focusedPack = sealedPack.takeIf { focused }
                    // Retour en lévitation sans découpe : une nouvelle demande d'approche doit être vue, le groupe est abandonné
                    if (!focused) {
                        focusRequestedFor = null
                        viewModel.dropBundle()
                    }
                },
                // Un pack ou un lot déjà tiré (boutique) : le sachet s'approche tout de suite ; sinon quand le groupe est prêt
                onOpen = {
                    if (actions.isBundle && state.bundleSize < actions.openCount) viewModel.prepareBundle() else focusRequestedFor = state.currentPack
                },
            ),
        )

        val starterTitle = state.starterPackNumber?.let { stringResource(R.string.pack_starter_title, it, StarterPacks.COUNT) }
        Overlays(
            title = starterTitle ?: hudTitle,
            // Pendant la découpe et la révélation, l'écran appartient au booster puis aux cartes : ni titre ni barre.
            // Hors plein écran, l'en-tête de l'app porte le logo et le titre : la barre ne sert qu'au bilan en plein écran.
            showHud = state.phase != PackPhase.CARD_REVEAL && !isPackFocused && fullScreen,
            billets = sequence.shownBillets(wallet.billets),
            onBilletsTargetChange = { billetsTarget = it },
            // Seul le titre des packs de bienvenue reste au-dessus du sachet : le stock est dans l'en-tête de l'app
            starterTitle = if (fullScreen) null else starterTitle,
            showSkip = state.phase == PackPhase.CARD_REVEAL && !isPackExiting && !state.isAutoSkipping &&
                !isInteracting && !isCardAnimating,
            onSkip = skipToSummary,
        )

        // En dernier : pendant le vol des cartes vers la collection, rien dans l'écran du pack ne réagit (la barre est bloquée par la coque)
        if (state.phase == PackPhase.SUMMARY && isSendingToCatalog) TouchBlocker()
    }
}

/** Retour haptique [type] puis [action]. */
private fun HapticFeedback.then(type: HapticFeedbackType, action: () -> Unit): () -> Unit = {
    performHapticFeedback(type)
    action()
}
