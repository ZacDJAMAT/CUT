package com.saturne.cut.ui.screens.deck

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.deck.DeckAddError
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.domain.deck.DeckSlot
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.CardDetailSheet
import com.saturne.cut.ui.components.battle.board.ClapBurstOverlay
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlinx.coroutines.delay

private val CollectionShadowHeight = 14.dp
private const val GRID_COLUMNS = 4
private const val TOAST_MILLIS = 2_400L
private const val READY_MILLIS = 1_800L

/** En dessous de cette hauteur, la page démarre repliée : les grandes cartes ne laisseraient plus de quoi faire défiler la collection. */
private const val SMALL_SCREEN_DP = 800
private const val SCROLL_THRESHOLD = 60f

/** Ouverture de « À débloquer » : le spinner s'installe, puis les cartes arrivent rangée par rangée pour ne pas figer la page. */
private const val LOCKED_SPINNER_MILLIS = 300L
private const val LOCKED_ROW_MILLIS = 48L
private const val LOCKED_REVEAL_ROWS = 8

/** Tout ce que la page Deck peut demander ; vide par défaut pour les aperçus. */
internal class DeckActions(
    val onSelectDeck: (Long) -> Unit = {},
    val onClear: () -> Unit = {},
    val onAutoBuild: () -> Unit = {},
    val onAdd: (Int) -> Unit = {},
    val onRemove: (Int) -> Unit = {},
    val onReplace: (outId: Int, cardId: Int) -> Unit = { _, _ -> },
    val onShowDetail: (Int) -> Unit = {},
    val onSlot: (DeckSlot) -> Unit = {},
    val filters: FilterActions = FilterActions(),
    val onLockedOpenChange: (Boolean) -> Unit = {},
    val onLoadMore: () -> Unit = {},
)

/**
 * La page Deck : les cinq onglets, les 12 places du deck affiché et la collection au-dessous. On est toujours dans l'éditeur du deck
 * qu'on a choisi, qui est aussi celui avec lequel on joue.
 */
@Composable
fun DeckScreen(viewModel: DeckViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    val detail by viewModel.detail.collectAsState()
    val actions = remember(viewModel) {
        DeckActions(
            onSelectDeck = viewModel::onSelectDeck, onClear = viewModel::onClearDeck, onAutoBuild = viewModel::onAutoBuild, onAdd = viewModel::onAddCard,
            onRemove = viewModel::onRemoveCard, onReplace = viewModel::onReplaceCard, onShowDetail = viewModel::onShowDetail,
            onSlot = { viewModel.onSlotFilter(it.isPerson, it.maxCost) },
            filters = FilterActions(
                onType = viewModel::onToggleType, onToggleCost = viewModel::onToggleCost,
                onNextSort = viewModel::onNextSort, onToggleDirection = viewModel::onToggleSortDirection, onQuery = viewModel::onQueryChange, onClear = viewModel::onClearFilters,
            ),
            onLockedOpenChange = viewModel::onLockedOpenChange, onLoadMore = viewModel::loadMoreLocked,
        )
    }
    DeckContent(state, actions, modifier)
    CardDetailSheet(detail, onDismiss = viewModel::onDismissDetail)
}

/**
 * La page sans ViewModel. [initialSelectedId] et [initialReplacingId] ne servent qu'aux aperçus : ils ouvrent la page avec une
 * carte du deck choisie, ou une carte de la collection en attente d'une place.
 */
@Composable
internal fun DeckContent(
    state: DeckUiState,
    actions: DeckActions,
    modifier: Modifier = Modifier,
    initialSelectedId: Int? = null,
    initialReplacingId: Int? = null,
    initialCompact: Boolean = LocalConfiguration.current.screenHeightDp < SMALL_SCREEN_DP,
) {
    val deck = state.selectedDeck
    val haptic = LocalHapticFeedback.current
    var message by remember { mutableStateOf<String?>(null) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    var compact by rememberSaveable { mutableStateOf(initialCompact) }
    // Une carte du deck choisie (pour la retirer ou l'échanger), ou une carte de la collection qui cherche sa place
    var selectedId by rememberSaveable(deck?.id) { mutableStateOf(initialSelectedId) }
    var replacingId by rememberSaveable(deck?.id) { mutableStateOf(initialReplacingId) }
    var burst by remember { mutableIntStateOf(0) }
    var burstOrigin by remember { mutableStateOf(Offset.Unspecified) }
    // Centre des places, tenu hors de l'état : il bouge à chaque image d'un glissement et ne doit pas recomposer la page
    val slotsCenter = remember { object { var value = Offset.Unspecified } }
    var readyShown by remember { mutableStateOf(false) }

    // Le deck devient complet pendant qu'on le regarde : une explosion d'étoiles, une vibration et la bannière
    var wasComplete by remember(deck?.id) { mutableStateOf(deck?.isComplete) }
    LaunchedEffect(deck?.isComplete) {
        if (wasComplete == false && deck?.isComplete == true) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            burstOrigin = slotsCenter.value
            burst++
            readyShown = true
            delay(READY_MILLIS)
            readyShown = false
        }
        wasComplete = deck?.isComplete
    }
    LaunchedEffect(message) { if (message != null) { delay(TOAST_MILLIS); message = null } }
    // Une carte choisie qui a quitté le deck, ou une carte en attente qui n'est plus affichée : on oublie le choix
    LaunchedEffect(deck?.cardIds, state.owned) {
        if (selectedId != null && deck?.cardIds?.contains(selectedId) != true) selectedId = null
        if (replacingId != null && state.owned.none { it.id == replacingId }) replacingId = null
    }

    // Faire défiler la collection replie le deck ; ne le redéployer que par un geste vers le bas arrivé en haut de liste
    val connection = remember {
        object : NestedScrollConnection {
            /** Distances parcourues par le geste en cours, vers le haut et (une fois en haut de liste) vers le bas. */
            var up = 0f
            var down = 0f

            /** Le geste en cours a replié le deck : la liste ne défile pas en plus, sinon les cartes montent deux fois. */
            var folding = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f) {
                    up -= available.y
                    down = 0f
                    if (up > SCROLL_THRESHOLD && !compact) {
                        compact = true
                        folding = true
                    }
                } else if (available.y > 0f) {
                    up = 0f
                }
                return if (folding) available else Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    down += available.y
                    if (down > SCROLL_THRESHOLD) compact = false
                }
                return Offset.Zero
            }

            /** Fin du geste : le suivant repart de zéro. */
            override suspend fun onPreFling(available: Velocity): Velocity {
                val consumed = if (folding) available else Velocity.Zero
                up = 0f
                down = 0f
                folding = false
                return consumed
            }
        }
    }
    BackHandler(enabled = selectedId != null || replacingId != null) { selectedId = null; replacingId = null }

    Box(modifier.fillMaxSize()) {
        if (state.isLoading || deck == null) {
            CircularProgressIndicator(color = BattleColors.Gold, modifier = Modifier.align(Alignment.Center))
            return@Box
        }
        val deckRules = remember(deck) { deck.cards.map { it.rules } }
        val replacing = replacingId?.let { id -> state.owned.firstOrNull { it.id == id } }
        val selected = selectedId?.let { id -> deck.cards.firstOrNull { it.id == id } }
        val replaceTargets = remember(deckRules, replacing) {
            replacing?.let { card -> DeckRules.replaceableBy(deckRules, card.rules).mapTo(HashSet()) { it.id } }
        }

        Column(Modifier.fillMaxSize()) {
            DeckTabs(state.decks, onSelect = { id ->
                if (id != deck.id) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onSelectDeck(id)
            }, onClear = { clearing = true })
            val headerHeight = remember { mutableIntStateOf(0) }
            FoldingPage(
                headerHeight,
                Modifier.weight(1f).nestedScroll(connection),
                header = {
                    // La scène du deck est opaque : la fumée du décor ne vient pas buter contre le bord de la collection
                    Column(Modifier.fillMaxWidth().deckStage()) {
                        DeckSlotsPanel(
                            deck, compact, selectedId, replaceTargets,
                            onCardClick = { card ->
                                when {
                                    replacing != null -> if (replaceTargets?.contains(card.id) == true) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onReplace(card.id, replacing.id)
                                        replacingId = null
                                    } else {
                                        message = "Cette carte ne peut pas céder sa place."
                                    }
                                    else -> selectedId = if (selectedId == card.id) null else card.id
                                }
                            },
                            onCardLongClick = { actions.onShowDetail(it.id) },
                            onEmptySlotClick = { slot -> replacingId = null; selectedId = null; actions.onSlot(slot) },
                            modifier = Modifier.padding(horizontal = DeckSideMargin, vertical = 14.dp).onGloballyPositioned { slotsCenter.value = it.boundsInRoot().center },
                        )
                        DeckInfoBar(
                            deck, compact, selected, replacing,
                            onToggleCompact = { compact = !compact },
                            onRemove = {
                                selected?.let {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onRemove(it.id)
                                }
                                selectedId = null
                            },
                            onDetail = { selected?.let { actions.onShowDetail(it.id) } },
                            onCancel = { replacingId = null; selectedId = null },
                            canAutoBuild = state.canAutoBuild,
                            isAutoBuilding = state.isAutoBuilding,
                            onAutoBuild = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                actions.onAutoBuild()
                            },
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                        )
                    }
                },
            ) {
                CardCollection(
                    state, deck, actions, replacingId, selectedId, selected, headerHeight,
                    onCardClick = { card, tile ->
                        when {
                            tile == DeckCardState.LOCKED -> actions.onShowDetail(card.id)
                            // Toucher une carte déjà dans le deck la choisit (retirer et fiche sont dans la bande d'info) : jamais de retrait accidentel
                            tile == DeckCardState.IN_DECK -> selectedId = if (selectedId == card.id) null else card.id
                            selected != null -> {
                                // Une carte du deck est choisie : la carte touchée la remplace
                                val swapped = DeckRules.replace(deckRules, selected.rules, card.rules)
                                if (swapped != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onReplace(selected.id, card.id)
                                    selectedId = null
                                } else {
                                    message = "« ${card.title} » ne peut pas prendre la place de « ${selected.title} »."
                                }
                            }
                            else -> when (val error = DeckRules.addError(deckRules, card.rules)) {
                                null -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    actions.onAdd(card.id)
                                }
                                DeckAddError.NO_FREE_SLOT, DeckAddError.TOO_MANY_MYTHICS ->
                                    if (DeckRules.replaceableBy(deckRules, card.rules).isEmpty()) message = error.message() else {
                                        compact = false
                                        replacingId = if (replacingId == card.id) null else card.id
                                    }
                                else -> message = error.message()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        message?.let { DeckToast(it, BattleColors.Danger, Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)) }
        if (readyShown) DeckReadyBanner(Modifier.align(Alignment.Center))
        ClapBurstOverlay(trigger = burst, origin = burstOrigin)
    }
    if (clearing && deck != null) {
        ClearDeckDialog(deck.number, onConfirm = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            actions.onClear()
            clearing = false
            selectedId = null
        }, onDismiss = { clearing = false })
    }
}

/**
 * Le deck au-dessus, la collection au-dessous. La collection a toujours la hauteur de toute la page et ne fait que glisser sous le
 * deck : pendant qu'il se replie, elle n'est ni remesurée ni complétée de nouvelles cartes. [headerHeight] reçoit la hauteur du deck.
 */
@Composable
private fun FoldingPage(
    headerHeight: MutableIntState,
    modifier: Modifier,
    header: @Composable () -> Unit,
    body: @Composable () -> Unit,
) {
    Layout(contents = listOf(header, body), modifier = modifier.fillMaxWidth().clipToBounds()) { (headers, bodies), constraints ->
        val top = headers.map { it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
        val height = top.sumOf { it.height }
        headerHeight.intValue = height
        val bottom = bodies.map { it.measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            bottom.forEach { it.place(0, height) }
            top.forEach { it.place(0, 0) }
        }
    }
}

private fun DeckAddError.message(): String = when (this) {
    DeckAddError.ALREADY_IN_DECK -> "Cette carte est déjà dans le deck."
    DeckAddError.TOO_MANY_MYTHICS -> "Ce deck a déjà sa mythique."
    DeckAddError.COST_NOT_ALLOWED -> "Aucune place n'accepte ce coût."
    DeckAddError.NO_FREE_SLOT -> "Plus de place pour ce coût : retire d'abord une carte."
}

/** Refus d'une carte : un bandeau au centre, au liseré de la couleur du danger. */
@Composable
private fun DeckToast(text: String, border: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text, color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = modifier.padding(horizontal = 24.dp).background(BattleColors.Panel, shape).border(2.dp, border, shape)
            .padding(horizontal = 18.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** « DECK PRÊT ! » : arrive en rebondissant puis s'efface avec l'explosion d'étoiles. */
@Composable
private fun DeckReadyBanner(modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    val scale = remember { Animatable(if (motion) 0.4f else 1f) }
    LaunchedEffect(Unit) { if (motion) scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
    val shape = RoundedCornerShape(16.dp)
    Text(
        "DECK PRÊT !", style = TextStyle(brush = MythTitleBrush, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp),
        modifier = modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .background(BattleColors.Ink.copy(alpha = 0.85f), shape).border(2.dp, BattleColors.Gold, shape).padding(horizontal = 22.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Comment la carte [card] de la collection se présente par rapport au [deck] affiché. */
private fun tileState(deck: DeckSummary, deckRules: List<com.saturne.cut.domain.deck.DeckCard>, card: DeckCardItem): DeckCardState = when {
    card.id in deck.cardIds -> DeckCardState.IN_DECK
    DeckRules.addError(deckRules, card.rules) == null -> DeckCardState.NORMAL
    // Pas de place libre, mais une carte du deck peut lui céder la sienne : elle reste utilisable
    DeckRules.replaceableBy(deckRules, card.rules).isNotEmpty() -> DeckCardState.NORMAL
    else -> DeckCardState.UNFIT
}

@Composable
private fun CardCollection(
    state: DeckUiState,
    deck: DeckSummary,
    actions: DeckActions,
    replacingId: Int?,
    selectedId: Int?,
    selected: DeckCardItem?,
    hiddenBelow: IntState,
    onCardClick: (DeckCardItem, DeckCardState) -> Unit,
    modifier: Modifier,
) {
    val deckRules = remember(deck) { deck.cards.map { it.rules } }
    val grid = rememberLazyGridState()
    var lockedOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(lockedOpen) { actions.onLockedOpenChange(lockedOpen) }
    // Nombre de cartes à débloquer montrées ; Int.MAX_VALUE une fois les premières rangées en place
    var revealed by remember { mutableIntStateOf(0) }
    val lockedLoaded = state.locked.isNotEmpty() || state.lockedExhausted
    LaunchedEffect(lockedOpen, lockedLoaded) {
        revealed = 0
        if (!lockedOpen || !lockedLoaded) return@LaunchedEffect
        delay(LOCKED_SPINNER_MILLIS)
        repeat(LOCKED_REVEAL_ROWS) {
            revealed += GRID_COLUMNS
            delay(LOCKED_ROW_MILLIS)
        }
        revealed = Int.MAX_VALUE
    }
    val shownLocked = remember(state.locked, revealed) { state.locked.take(revealed) }
    // Un nouveau filtre ou un nouveau tri repart du haut de la liste
    LaunchedEffect(state.filter) { grid.scrollToItem(0) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        state = grid,
        modifier = modifier.fillMaxWidth().collectionEdge(),
        contentPadding = PaddingValues(start = DeckSideMargin, end = DeckSideMargin, top = CollectionShadowHeight, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(DeckCardGap),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        fullLine("controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DeckFilterBar(state.filter, actions.filters)
                SectionTitle("COLLECTION · ${state.owned.size}" + if (state.owned.size != state.ownedTotal) " / ${state.ownedTotal}" else "")
            }
        }
        if (state.owned.isEmpty()) fullLine("owned_empty") {
            EmptyCollection(state.ownedTotal == 0, state.filter, actions.filters.onClear)
        }
        items(state.owned, key = { "o${it.id}" }, contentType = { "card" }) { card ->
            val tile = remember(deckRules, card) { tileState(deck, deckRules, card) }
            // Une carte du deck est choisie : seules celles qui peuvent prendre sa place restent allumées
            val cannotSwap = selected != null && tile == DeckCardState.NORMAL && DeckRules.replace(deckRules, selected.rules, card.rules) == null
            val shownState = when {
                replacingId == card.id -> DeckCardState.SELECTED
                cannotSwap -> DeckCardState.DIMMED
                else -> tile
            }
            val label = when {
                tile == DeckCardState.IN_DECK -> "Choisir cette carte du deck"
                tile == DeckCardState.UNFIT -> "Voir pourquoi elle ne peut pas entrer"
                selectedId != null -> "Échanger"
                else -> "Ajouter au deck"
            }
            DeckBattleCard(card, Modifier.deckCardGestures({ onCardClick(card, tile) }, { actions.onShowDetail(card.id) }, label), shownState)
        }
        fullLine("locked_title") {
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = if (lockedOpen) "Replier" else "Déplier", role = Role.Button) { lockedOpen = !lockedOpen },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { SectionTitle("À DÉBLOQUER") }
                Text(if (lockedOpen) "▴" else "▾", color = BattleColors.Gold, fontSize = 20.sp, modifier = Modifier.padding(start = 10.dp, top = 12.dp, bottom = 12.dp, end = 6.dp))
            }
        }
        if (lockedOpen) {
            items(shownLocked, key = { "l${it.id}" }, contentType = { "card" }) { card ->
                DeckBattleCard(
                    card, Modifier.deckCardGestures({ onCardClick(card, DeckCardState.LOCKED) }, { actions.onShowDetail(card.id) }, "Voir la fiche"),
                    DeckCardState.LOCKED,
                )
            }
            val allRevealed = revealed == Int.MAX_VALUE
            if (!allRevealed || !state.lockedExhausted) fullLine("locked_more") {
                // Visible en bas de liste, les premières rangées en place : demande la suite
                if (allRevealed) LaunchedEffect(state.locked.size) { actions.onLoadMore() }
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator(color = BattleColors.Gold) }
            }
        }
        // La grille dépasse en bas de l'écran de la hauteur du deck : ce vide final permet d'amener la dernière rangée en vue
        fullLine("below_screen") {
            Spacer(Modifier.layout { _, constraints -> layout(constraints.maxWidth, hiddenBelow.intValue) {} })
        }
    }
}

/** Fond uni de la scène du deck : le pétrole des onglets, éclairé par un projecteur discret venu du haut. */
private fun Modifier.deckStage(): Modifier = drawWithCache {
    val base = Brush.verticalGradient(listOf(BattleColors.CinemaPetrol, BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol))
    val light = Brush.radialGradient(
        listOf(BattleColors.CinemaAmber.copy(alpha = 0.16f), Color.Transparent),
        center = Offset(size.width / 2f, 0f), radius = size.width * 0.75f,
    )
    onDrawBehind {
        drawRect(base)
        drawRect(light)
    }
}

/** Bord haut de la collection : un liseré doré et son ombre, sous lesquels les cartes disparaissent au défilement. */
private fun Modifier.collectionEdge(): Modifier = drawWithCache {
    val line = 2.dp.toPx()
    val shadow = Brush.verticalGradient(
        listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), startY = line, endY = CollectionShadowHeight.toPx(),
    )
    onDrawWithContent {
        drawContent()
        drawRect(shadow, topLeft = Offset(0f, line), size = Size(size.width, CollectionShadowHeight.toPx() - line))
        drawRect(BattleColors.Gold, size = Size(size.width, line))
    }
}

@Composable
private fun EmptyCollection(noCards: Boolean, filter: DeckFilter, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (noCards) "Aucune carte pour l'instant : ouvre un booster !" else "Aucune de tes cartes ne correspond.",
            color = BattleColors.OnDarkMuted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        if (!noCards && filter.isRestricting) PillButton("EFFACER LES FILTRES", PillStyle.NEUTRAL, onClear)
    }
}

private fun LazyGridScope.fullLine(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "full") { content() }

/** Titre de section de la fiche de combat : lettres d'or et filet qui s'éteint. */
@Composable
private fun SectionTitle(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title, style = TextStyle(brush = MythTitleBrush, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp),
            modifier = Modifier.semantics { heading() },
        )
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(BattleColors.Gold.copy(alpha = 0.7f), Color.Transparent))))
    }
}

@Composable
private fun PreviewPage(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(BattleColors.Ink)) { content() }

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : en cours")
@Composable
private fun DeckPartialPreview() = PreviewPage { DeckContent(DeckPreviewData.editorState, DeckActions()) }

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : deck vide")
@Composable
private fun DeckEmptyPreview() = PreviewPage { DeckContent(DeckPreviewData.editorState(activeIndex = 2), DeckActions()) }

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : complet")
@Composable
private fun DeckFullPreview() = PreviewPage { DeckContent(DeckPreviewData.editorState(activeIndex = 0), DeckActions()) }

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : repliée (collection défilée)")
@Composable
private fun DeckCompactPreview() = PreviewPage { DeckContent(DeckPreviewData.editorState(activeIndex = 1), DeckActions(), initialCompact = true) }

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : une carte du deck choisie")
@Composable
private fun DeckSelectedPreview() = PreviewPage {
    DeckContent(DeckPreviewData.editorState(activeIndex = 1), DeckActions(), initialSelectedId = DeckPreviewData.films[2].id)
}

@Preview(widthDp = 400, heightDp = 780, name = "Page Deck : deck plein, une carte cherche sa place")
@Composable
private fun DeckReplacingPreview() = PreviewPage {
    DeckContent(DeckPreviewData.editorState(activeIndex = 0), DeckActions(), initialReplacingId = DeckPreviewData.extraFilms.first().id)
}

@Preview(widthDp = 360, heightDp = 690, name = "Page Deck : petit écran")
@Composable
private fun DeckSmallPreview() = PreviewPage { DeckContent(DeckPreviewData.editorState(activeIndex = 1), DeckActions()) }
