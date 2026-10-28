package com.saturne.cut.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CutCard
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(val cards: List<CutCardModel>) : GalleryUiState
    data class Error(val message: String) : GalleryUiState
}

@OptIn(FlowPreview::class)
class CardGalleryViewModel(
    private val repository: LocalCardRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _uiState = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    init {
        // Observe les changements du texte de recherche avec un anti-rebond (debounce) de 400ms
        viewModelScope.launch {
            _searchQuery
                .debounce(400L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    fetchData(query)
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun retry() {
        viewModelScope.launch {
            fetchData(_searchQuery.value)
        }
    }

    private suspend fun fetchData(query: String) {
        _uiState.value = GalleryUiState.Loading
        val result = if (query.isBlank()) {
            repository.fetchSampleCards()
        } else {
            repository.searchCards(query.trim())
        }

        result
            .onSuccess { cards -> _uiState.value = GalleryUiState.Success(cards) }
            .onFailure { error ->
                _uiState.value = GalleryUiState.Error(
                    error.localizedMessage ?: "Erreur de lecture de la base locale"
                )
            }
    }
}

@Composable
fun CardGalleryScreen(
    viewModel: CardGalleryViewModel = run {
        val appContext = LocalContext.current.applicationContext
        viewModel { CardGalleryViewModel(LocalCardRepository(appContext)) }
    }
) {
    val state by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    var isFullArtMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0C14))
            .statusBarsPadding()
    ) {
        // En-tête : Titre + Switch Full Art
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CUT · Galerie locale",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = "Full Art", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Switch(
                    checked = isFullArtMode,
                    onCheckedChange = { isFullArtMode = it }
                )
            }
        }

        // Barre de recherche (Films, Séries, Acteurs, Réalisateurs)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.onSearchQueryChange(it) },
            placeholder = {
                Text(
                    text = "Rechercher un film, une série, un acteur...",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 14.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Rechercher",
                    tint = Color(0xFFBF9A4A)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Effacer",
                            tint = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = Color(0xFF1A1724),
                unfocusedContainerColor = Color(0xFF1A1724),
                focusedBorderColor = Color(0xFFBF9A4A),
                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                cursorColor = Color(0xFFBF9A4A)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Grille de résultats
        when (val currentState = state) {
            is GalleryUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFBF9A4A))
                }
            }

            is GalleryUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Erreur : ${currentState.message}",
                        color = Color(0xFFF0B8B0)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { viewModel.retry() }) {
                        Text("Réessayer")
                    }
                }
            }

            is GalleryUiState.Success -> {
                if (currentState.cards.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Aucune carte trouvée pour \"$searchQuery\"",
                            color = Color.White.copy(alpha = 0.6f)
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
                            key = { it.id },
                            span = { GridItemSpan(if (isFullArtMode) 2 else 1) }
                        ) { card ->
                            Box(contentAlignment = Alignment.Center) {
                                CutCard(
                                    card = card,
                                    isFullArt = isFullArtMode,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}