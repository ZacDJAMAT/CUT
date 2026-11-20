package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CutCard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Une carte de la galerie. Si elle n'est pas possédée, elle est assombrie. */
@Composable
private fun GalleryCardItem(galleryCard: GalleryCard, showNotorietyScore: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        CutCard(
            card = galleryCard.card,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (galleryCard.owned) 1f else 0.3f)
        )
        if (showNotorietyScore && galleryCard.card.notorietyScore != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Score : ${String.format("%.2f", galleryCard.card.notorietyScore)}",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        // Nombre d'exemplaires possédés
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (galleryCard.owned) "x${galleryCard.count}" else "Non obtenue",
            color = Color.White.copy(alpha = if (galleryCard.owned) 0.8f else 0.35f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Toutes les cartes du jeu, 26 par page, navigation par swipe ou par flèches. */
@Composable
private fun AllCardsPager(
    viewModel: CardGalleryViewModel,
    state: GalleryUiState.AllCards,
    showNotorietyScore: Boolean,
    onCardClick: (GalleryCard) -> Unit
) {
    if (state.totalCount == 0) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Text("Aucun résultat.", color = Color.White.copy(0.6f))
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { state.pageCount })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { it },
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val cards by remember(state.criteria, page) {
                viewModel.observeCatalogPage(state.criteria, page)
            }.collectAsState(initial = null)

            val pageCards = cards
            if (pageCards == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFBF9A4A))
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items = pageCards, key = { it.card.id }) { galleryCard ->
                        GalleryCardItem(galleryCard, showNotorietyScore) { onCardClick(galleryCard) }
                    }
                    // Barre de navigation : tout en bas de la liste, visible une fois descendu
                    item(key = "page_navigation", span = { GridItemSpan(maxLineSpan) }) {
                        PageNavigationBar(
                            currentPage = currentPage,
                            pageCount = state.pageCount,
                            totalCount = state.totalCount,
                            onPrevious = { scope.launch { pagerState.animateScrollToPage(currentPage - 1) } },
                            onNext = { scope.launch { pagerState.animateScrollToPage(currentPage + 1) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageNavigationBar(
    currentPage: Int,
    pageCount: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1724), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, enabled = currentPage > 0) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Page précédente",
                tint = if (currentPage > 0) Color.White else Color.White.copy(0.25f)
            )
        }
        Text(
            text = "Page ${currentPage + 1} / $pageCount  ·  $totalCount cartes",
            color = Color.White.copy(0.8f),
            fontSize = 13.sp
        )
        IconButton(onClick = onNext, enabled = currentPage < pageCount - 1) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Page suivante",
                tint = if (currentPage < pageCount - 1) Color.White else Color.White.copy(0.25f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardGalleryScreen(
    viewModel: CardGalleryViewModel = run {
        val appContext = LocalContext.current.applicationContext as android.app.Application
        viewModel { CardGalleryViewModel(appContext) }
    }
) {
    val state by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filters by viewModel.filterState.collectAsState()
    val progress by viewModel.progress.collectAsState()

    var activeSheet by remember { mutableStateOf(ActiveBottomSheet.NONE) }
    var selectedCard by remember { mutableStateOf<GalleryCard?>(null) }

    // L'en-tête (titre, progression, mode, recherche, filtres) se replie quand on descend dans les cartes
    // et réapparaît dès qu'on remonte : plus de place pour les cartes.
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }
    val collapseConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val newOffset = (headerOffsetPx + available.y).coerceIn(-headerHeightPx.toFloat(), 0f)
                val consumed = newOffset - headerOffsetPx
                headerOffsetPx = newOffset
                return Offset(0f, consumed)
            }
        }
    }
    // Changer de mode ou de liste repart avec l'en-tête déployé
    LaunchedEffect(filters.showAllCards) { headerOffsetPx = 0f }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0C14))
            .statusBarsPadding()
            .nestedScroll(collapseConnection)
    ) {
      Box(
        Modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val offset = headerOffsetPx.roundToInt()
                layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) {
                    placeable.placeRelative(0, offset)
                }
            }
      ) {
       Column(Modifier.onSizeChanged { headerHeightPx = it.height }) {
        // --- 1. EN-TÊTE ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CUT · Collection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        CollectionProgressHeader(
            progress = progress,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // --- MODE : mes cartes / toutes les cartes du jeu ---
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            SegmentedButton(
                selected = !filters.showAllCards,
                onClick = { viewModel.setShowAllCards(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = SegmentedButtonDefaults.colors(activeContainerColor = Color(0xFFBF9A4A).copy(0.25f), activeContentColor = Color(0xFFBF9A4A), inactiveContentColor = Color.White)
            ) { Text("Mes cartes") }
            SegmentedButton(
                selected = filters.showAllCards,
                onClick = { viewModel.setShowAllCards(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(activeContainerColor = Color(0xFFBF9A4A).copy(0.25f), activeContentColor = Color(0xFFBF9A4A), inactiveContentColor = Color.White)
            ) { Text("Toutes les cartes") }
        }

        // --- 2. BARRE DE RECHERCHE ---
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.onSearchQueryChange(it) },
            placeholder = { Text("Rechercher un film, une série...", color = Color.White.copy(0.5f), fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFBF9A4A)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = Color.White.copy(0.7f))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedContainerColor = Color(0xFF1A1724), unfocusedContainerColor = Color(0xFF1A1724),
                focusedBorderColor = Color(0xFFBF9A4A), unfocusedBorderColor = Color.White.copy(0.15f)
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // --- 3. BARRE D'ACTIONS (Filtres, Tri, Refresh) ---
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val buttonPadding = PaddingValues(horizontal = 8.dp)
            val filterActive = filters.selectedKinds.isNotEmpty() || filters.selectedRarities.isNotEmpty()

            // Bouton Filtres
            OutlinedButton(
                onClick = { activeSheet = ActiveBottomSheet.FILTERS },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (filterActive) Color(0xFFBF9A4A).copy(alpha = 0.2f) else Color.Transparent,
                    contentColor = if (filterActive) Color(0xFFBF9A4A) else Color.White
                ),
                border = ButtonDefaults.outlinedButtonBorder.copy(
                    brush = androidx.compose.ui.graphics.SolidColor(if (filterActive) Color(0xFFBF9A4A) else Color.White.copy(0.3f))
                ),
                contentPadding = buttonPadding,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.FilterList, contentDescription = "Filtres", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Filtres")
            }

            // Bouton Tri
            OutlinedButton(
                onClick = { activeSheet = ActiveBottomSheet.SORT },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(Color.White.copy(0.3f))),
                contentPadding = buttonPadding,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Sort, contentDescription = "Trier", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Trier")
            }

        }
       }
      }

        // --- 4. RÉSULTATS (20 Max) ---
        when (val currentState = state) {
            is GalleryUiState.Loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color(0xFFBF9A4A)) }
            }
            is GalleryUiState.Error -> {
                Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text("Erreur : ${currentState.message}", color = Color(0xFFF0B8B0))
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.refresh() }) { Text("Réessayer") }
                }
            }
            is GalleryUiState.Success -> {
                if (currentState.cards.isEmpty()) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        val noFilter = searchQuery.isBlank() && filters.selectedKinds.isEmpty() && filters.selectedRarities.isEmpty()
                        Text(
                            if (noFilter) "Aucune carte pour l'instant : ouvre un booster !" else "Aucun résultat.",
                            color = Color.White.copy(0.6f)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = currentState.cards,
                            key = { it.card.id }
                        ) { galleryCard ->
                            GalleryCardItem(galleryCard, filters.showNotorietyScore) { selectedCard = galleryCard }
                        }
                    }
                }
            }
            is GalleryUiState.AllCards -> {
                AllCardsPager(
                    viewModel = viewModel,
                    state = currentState,
                    showNotorietyScore = filters.showNotorietyScore,
                    onCardClick = { selectedCard = it }
                )
            }
        }
    }

    selectedCard?.let { CollectionCardSheet(it, onDismiss = { selectedCard = null }) }

    // --- 5. BOTTOM SHEETS DYNAMIQUES ---
    if (activeSheet != ActiveBottomSheet.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = ActiveBottomSheet.NONE },
            containerColor = Color(0xFF1A1724)
        ) {
            Column(modifier = Modifier.padding(16.dp).fillMaxWidth().padding(bottom = 32.dp)) {

                when (activeSheet) {
                    ActiveBottomSheet.FILTERS -> {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("Filtres", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            TextButton(onClick = { viewModel.clearFilters() }) {
                                Text("Réinitialiser", color = Color(0xFFF0B8B0))
                            }
                        }
                        Spacer(Modifier.height(16.dp))

                        // Banderole 1 : Types de médias
                        Text("Types de cartes", color = Color.White.copy(0.7f), fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CardKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = filters.selectedKinds.contains(kind),
                                    onClick = { viewModel.toggleKindFilter(kind) },
                                    label = { Text(kind.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFBF9A4A),
                                        selectedLabelColor = Color.Black,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Banderole 2 : Raretés
                        Text("Rareté", color = Color.White.copy(0.7f), fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CardRarity.entries.forEach { rarity ->
                                FilterChip(
                                    selected = filters.selectedRarities.contains(rarity),
                                    onClick = { viewModel.toggleRarityFilter(rarity) },
                                    label = { Text(rarity.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color.White.copy(0.3f),
                                        selectedLabelColor = Color.White,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = Color.White.copy(0.1f))
                        Spacer(Modifier.height(16.dp))

                        // Option Score Caché
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Afficher le Notoriety Score", color = Color.White)
                            Switch(
                                checked = filters.showNotorietyScore,
                                onCheckedChange = { viewModel.toggleNotorietyScore() },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFBF9A4A), checkedTrackColor = Color(0xFFBF9A4A).copy(0.4f))
                            )
                        }
                    }

                    ActiveBottomSheet.SORT -> {
                        Text("Trier par", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(16.dp))

                        SortOption.entries.forEach { option ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.setSortOption(option)
                                    activeSheet = ActiveBottomSheet.NONE
                                }.padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = filters.sortOption == option,
                                    onClick = {
                                        viewModel.setSortOption(option)
                                        activeSheet = ActiveBottomSheet.NONE
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = Color(0xFFBF9A4A), unselectedColor = Color.White.copy(0.5f))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (option) {
                                        SortOption.ALPHABETICAL -> "Ordre Alphabétique"
                                        SortOption.RELEASE_YEAR -> "Année de Sortie (Récent en premier)"
                                        SortOption.NOTORIETY_SCORE_DESC -> "Notoriété (Meilleurs en premier)"
                                        SortOption.NOTORIETY_SCORE_ASC -> "Notoriété (Moins bons en premier)"
                                        SortOption.RARITY_DESC -> "Rareté (Mythiques en premier)"
                                        SortOption.RARITY_ASC -> "Rareté (Communes en premier)"
                                    },
                                    color = Color.White
                                )
                            }
                        }
                    }
                    ActiveBottomSheet.NONE -> {}
                }
            }
        }
    }
}