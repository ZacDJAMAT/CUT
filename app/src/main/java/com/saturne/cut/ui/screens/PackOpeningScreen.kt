package com.saturne.cut.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.request.ImageRequest
import com.saturne.cut.data.repository.CardRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.BoosterPackResult
import com.saturne.cut.domain.gacha.DrawnCardSlot
import com.saturne.cut.domain.gacha.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.theme.toPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// =========================================================================
// ÉTATS & VIEWMODEL DU GACHA
// =========================================================================

enum class PackPhase {
    LOADING_POOL,
    ERROR,
    SEALED_PACK,   // Le booster attend d'être déchiré
    CARD_REVEAL,   // Le joueur effeuille les 5 cartes une par une
    SUMMARY        // Récapitulatif Bento des 5 cartes + Bouton Rejouer rapide
}

data class PackOpeningUiState(
    val phase: PackPhase = PackPhase.LOADING_POOL,
    val errorMessage: String? = null,
    val playerState: PlayerGachaState = PlayerGachaState(),
    val currentPack: BoosterPackResult? = null,
    val currentCardIndex: Int = 0,
    val isCurrentCardFaceDown: Boolean = false,
    val isGlitchUpgrading: Boolean = false,
    val ownedCounts: Map<String, Int> = emptyMap(), // Compte les doublons pour débloquer le Full Art
    val newCardIdsInCurrentPack: Set<String> = emptySet()
)

class PackOpeningViewModel(
    application: android.app.Application
) : androidx.lifecycle.AndroidViewModel(application) {

    private val localRepository = LocalCardRepository(application)
    private val engine = BoosterGachaEngine()

    private val _uiState = MutableStateFlow(PackOpeningUiState())
    val uiState: StateFlow<PackOpeningUiState> = _uiState.asStateFlow()

    private var idPoolByRarity: Map<CardRarity, List<Int>> = emptyMap()

    init {
        initializePool()
    }

    fun initializePool() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(phase = PackPhase.LOADING_POOL, errorMessage = null)
            localRepository.getOrLoadRarityIdPool()
                .onSuccess { pool ->
                    idPoolByRarity = pool
                    prepareNextPack()
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        phase = PackPhase.ERROR,
                        errorMessage = err.localizedMessage ?: "Erreur base SQLite CUT"
                    )
                }
        }
    }

    /**
     * Tire les 5 cartes instantanément en mémoire et prépare le sachet scellé.
     * Garantit au moins 1 carte bleue (CardRarity.RARE) par pack.
     */
    fun prepareNextPack() {
        if (idPoolByRarity.isEmpty()) return
        viewModelScope.launch {
            val currentState = _uiState.value
            var result = engine.openBoosterFromSqlPool(
                state = currentState.playerState,
                idPoolByRarity = idPoolByRarity,
                hydrateCards = { ids: List<Int> -> localRepository.getCardsBySqlIds(ids) }
            )

            // Garantie : Au moins une carte bleue (CardRarity.RARE) par booster
            val hasBlueCard = result.slots.any { it.card.rarity == CardRarity.RARE }
            if (!hasBlueCard) {
                val rareIds = idPoolByRarity[CardRarity.RARE]
                if (!rareIds.isNullOrEmpty()) {
                    val randomRareId = rareIds.random()
                    val rareCard = localRepository.getCardsBySqlIds(listOf(randomRareId)).firstOrNull()
                    if (rareCard != null) {
                        val updatedSlots = result.slots.toMutableList()
                        // Remplace de préférence une carte commune
                        val replaceIndex = updatedSlots.indexOfFirst { it.card.rarity == CardRarity.COMMON }
                            .takeIf { it != -1 } ?: 0

                        updatedSlots[replaceIndex] = updatedSlots[replaceIndex].copy(
                            card = rareCard,
                            fakeInitialRarity = if (updatedSlots[replaceIndex].hasUpgradeGlitch) CardRarity.COMMON else rareCard.rarity
                        )
                        result = result.copy(slots = updatedSlots)
                    }
                }
            }

            // Détecte quelles cartes sont nouvelles vs doublons
            val updatedCounts = currentState.ownedCounts.toMutableMap()
            val newlyDiscovered = mutableSetOf<String>()

            result.slots.forEach { slot ->
                val previousCount = updatedCounts[slot.card.id] ?: 0
                if (previousCount == 0) {
                    newlyDiscovered.add(slot.card.id)
                }
                updatedCounts[slot.card.id] = previousCount + 1
            }

            _uiState.value = currentState.copy(
                phase = PackPhase.SEALED_PACK,
                playerState = result.updatedState,
                currentPack = result,
                currentCardIndex = 0,
                isCurrentCardFaceDown = result.slots.first().startsFaceDown,
                isGlitchUpgrading = false,
                ownedCounts = updatedCounts,
                newCardIdsInCurrentPack = newlyDiscovered
            )
        }
    }

    /**
     * Appelé quand le joueur a déchiré le booster.
     */
    fun onPackTornOpen() {
        val pack = _uiState.value.currentPack ?: return
        _uiState.value = _uiState.value.copy(
            phase = PackPhase.CARD_REVEAL,
            currentCardIndex = 0,
            isCurrentCardFaceDown = pack.slots[0].startsFaceDown,
            isGlitchUpgrading = false
        )
    }

    /**
     * Retourne une carte face cachée (avec gestion du Fake-Out Glitch si actif).
     */
    fun flipCurrentCard() {
        val state = _uiState.value
        val slot = state.currentPack?.slots?.getOrNull(state.currentCardIndex) ?: return
        if (!state.isCurrentCardFaceDown) return

        viewModelScope.launch {
            if (slot.hasUpgradeGlitch && !state.isGlitchUpgrading) {
                // Phase 1 du Fake-Out : tremblement + explosion de couleur pendant 550ms
                _uiState.value = state.copy(isGlitchUpgrading = true)
                delay(550L)
            }
            // Phase 2 : Retournement 3D de la carte
            _uiState.value = _uiState.value.copy(
                isCurrentCardFaceDown = false,
                isGlitchUpgrading = false
            )
        }
    }

    /**
     * Passe à la carte suivante de la pile (ou au récapitulatif après la 5ème).
     */
    fun nextCardOrSummary() {
        val state = _uiState.value
        val pack = state.currentPack ?: return

        // Si la carte actuelle est encore de dos, un clic la retourne d'abord !
        if (state.isCurrentCardFaceDown) {
            flipCurrentCard()
            return
        }

        val nextIdx = state.currentCardIndex + 1
        if (nextIdx < pack.slots.size) {
            val nextSlot = pack.slots[nextIdx]
            _uiState.value = state.copy(
                currentCardIndex = nextIdx,
                isCurrentCardFaceDown = nextSlot.startsFaceDown,
                isGlitchUpgrading = false
            )
        } else {
            _uiState.value = state.copy(phase = PackPhase.SUMMARY)
        }
    }

    /**
     * Bouton Skip Rapide : va directement au récapitulatif des 5 cartes.
     */
    fun skipToSummary() {
        _uiState.value = _uiState.value.copy(phase = PackPhase.SUMMARY)
    }
}

// =========================================================================
// COMPOSANT PRINCIPAL : PACK OPENING SCREEN
// =========================================================================

@Composable
fun PackOpeningScreen(
    viewModel: PackOpeningViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // Pré-charge les 5 affiches TMDB dans le cache de Coil dès que le sachet apparaît !
    LaunchedEffect(state.currentPack) {
        val pack = state.currentPack ?: return@LaunchedEffect
        val imageLoader = ImageLoader(context)
        pack.slots.forEach { slot ->
            slot.card.imageUrl?.let { url ->
                imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
            slot.card.backdropUrl?.let { url ->
                imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A090F))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Compteur de packs & Jauge de Pity en haut
        TopGachaHud(
            playerState = state.playerState,
            showSkip = state.phase == PackPhase.CARD_REVEAL,
            onSkip = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.skipToSummary()
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        )

        when (state.phase) {
            PackPhase.LOADING_POOL -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color(0xFFBF9A4A))
                    Text(
                        text = "Préparation des bobines TMDB...",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }

            PackPhase.ERROR -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.errorMessage ?: "Erreur inconnue",
                        color = Color(0xFFF0B8B0),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.initializePool() }) {
                        Text("Réessayer")
                    }
                }
            }

            PackPhase.SEALED_PACK -> {
                val pack = state.currentPack ?: return@Box
                SealedBoosterPackView(
                    glowRarity = pack.packGlowRarity,
                    isGodPack = pack.isGodPack,
                    onTearOpen = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onPackTornOpen()
                    },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            PackPhase.CARD_REVEAL -> {
                val pack = state.currentPack ?: return@Box
                CardStackRevealView(
                    pack = pack,
                    currentIndex = state.currentCardIndex,
                    isFaceDown = state.isCurrentCardFaceDown,
                    isGlitching = state.isGlitchUpgrading,
                    ownedCounts = state.ownedCounts,
                    newCardIds = state.newCardIdsInCurrentPack,
                    onCardTapOrSwipe = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.nextCardOrSummary()
                    },
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            PackPhase.SUMMARY -> {
                val pack = state.currentPack ?: return@Box
                PackSummaryView(
                    pack = pack,
                    ownedCounts = state.ownedCounts,
                    newCardIds = state.newCardIdsInCurrentPack,
                    onOpenAnother = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.prepareNextPack()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp)
                )
            }
        }
    }
}

// =========================================================================
// 1. HUD SUPÉRIEUR (COMPTEUR DE PACKS & PITY)
// =========================================================================

@Composable
private fun TopGachaHud(
    playerState: PlayerGachaState,
    showSkip: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "CUT · STUDIO PACKS",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            val untilEpic = (7 - playerState.packsSinceLastEpic).coerceAtLeast(1)
            Text(
                text = "Packs ouverts : ${playerState.totalPacksOpened}  •  Épique+ garantie dans : $untilEpic",
                color = Color(0xFFBF9A4A),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (showSkip) {
            TextButton(
                onClick = onSkip,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Text("PASSER", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.FastForward, contentDescription = "Passer", modifier = Modifier.size(16.dp))
            }
        }
    }
}

// =========================================================================
// 2. LE BOOSTER SCELLÉ ("TEAR TO OPEN" + LUEUR DE PRÉ-RÉVÉLATION)
// =========================================================================

@Composable
private fun SealedBoosterPackView(
    glowRarity: CardRarity,
    isGodPack: Boolean,
    onTearOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = glowRarity.toPalette()
    val haptic = LocalHapticFeedback.current

    // Progression de la déchirure (de 0f à 1f)
    var tearProgress by remember { mutableFloatStateOf(0f) }

    // Animation de pulsation de l'aura lumineuse derrière le pack
    val infiniteTransition = rememberInfiniteTransition(label = "packGlow")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 270.dp, height = 420.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (tearProgress > 0.45f) {
                                onTearOpen()
                            } else {
                                tearProgress = 0f
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val delta = abs(dragAmount) / (size.width * 0.55f)
                            tearProgress = (tearProgress + delta).coerceIn(0f, 1f)
                            if (tearProgress > 0.15f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (tearProgress >= 0.95f) {
                                onTearOpen()
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onTearOpen()
                }
        ) {
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .scale(pulseScale + (tearProgress * 0.4f))
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.background.copy(alpha = 0.45f + tearProgress * 0.45f),
                                palette.accent.copy(alpha = 0.15f + tearProgress * 0.35f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(24.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1E1B2E), Color(0xFF0F0D18))
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                palette.accent.copy(alpha = 0.85f),
                                palette.background.copy(alpha = 0.4f)
                            )
                        ),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .graphicsLayer {
                            translationX = tearProgress * 120f
                            translationY = -tearProgress * 40f
                            rotationZ = tearProgress * 14f
                            alpha = 1f - (tearProgress * 0.8f)
                        }
                        .background(Color(0xFF27233A)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "GLISSER OU TOUCHER POUR DÉCHIRER",
                            color = palette.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                        drawLine(
                            color = palette.accent.copy(alpha = 0.6f),
                            start = Offset(0f, size.height / 2),
                            end = Offset(size.width, size.height / 2),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dash
                        )
                        if (tearProgress > 0.02f) {
                            drawLine(
                                color = palette.accent,
                                start = Offset(0f, size.height / 2),
                                end = Offset(size.width * tearProgress, size.height / 2),
                                strokeWidth = (6.dp.toPx() * (1f + tearProgress))
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isGodPack) "★ ÉDITION COLLECTOR ★" else "ÉDITION OFFICIELLE TMDB",
                        color = palette.accent.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(palette.background.copy(alpha = 0.25f))
                                .border(2.dp, palette.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieFilter,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Text(
                            text = "CUT",
                            color = Color.White,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = 4.sp
                        )

                        Text(
                            text = "BOOSTER 5 CARTES",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                    }

                    Text(
                        text = "FILMS • SÉRIES • ACTEURS • RÉALISATEURS",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Text(
            text = "Touchez le pack ou glissez sur les pointillés",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp
        )
    }
}

// =========================================================================
// 3. LA PILE DE 5 CARTES (FAST SWIPE + FLIP 3D + FAKE-OUT GLITCH)
// =========================================================================

@Composable
private fun CardStackRevealView(
    pack: BoosterPackResult,
    currentIndex: Int,
    isFaceDown: Boolean,
    isGlitching: Boolean,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onCardTapOrSwipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentSlot = pack.slots[currentIndex]
    val nextSlot = pack.slots.getOrNull(currentIndex + 1)

    var swipeOffsetX by remember(currentIndex) { mutableFloatStateOf(0f) }

    val flipRotationY by animateFloatAsState(
        targetValue = if (isFaceDown) 180f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "cardFlip3D"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "glitchShake")
    val glitchShakeX by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(45, easing = LinearEasing), RepeatMode.Reverse),
        label = "shake"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pack.slots.forEachIndexed { index, slot ->
                val dotColor = if (index <= currentIndex) {
                    slot.card.rarity.toPalette().accent
                } else {
                    Color.White.copy(alpha = 0.2f)
                }
                Box(
                    modifier = Modifier
                        .size(if (index == currentIndex) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.height(470.dp)
        ) {
            if (nextSlot != null) {
                val nextPreviewRarity = if (nextSlot.startsFaceDown) nextSlot.fakeInitialRarity else nextSlot.card.rarity
                Box(
                    modifier = Modifier
                        .scale(0.93f)
                        .offset(y = 14.dp)
                        .alpha(0.65f)
                ) {
                    CutCardBack(rarity = nextPreviewRarity)
                }
            }

            val isNew = newCardIds.contains(currentSlot.card.id)
            val totalOwned = ownedCounts[currentSlot.card.id] ?: 1
            val unlockedFullArt = totalOwned >= 3

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (swipeOffsetX + if (isGlitching) glitchShakeX else 0f).roundToInt(),
                            y = 0
                        )
                    }
                    .graphicsLayer {
                        rotationY = flipRotationY
                        rotationZ = (swipeOffsetX / 35f).coerceIn(-12f, 12f)
                        cameraDistance = 16f * density
                    }
                    .pointerInput(currentIndex, isFaceDown) {
                        detectDragGestures(
                            onDragEnd = {
                                if (abs(swipeOffsetX) > 110f) {
                                    swipeOffsetX = 0f
                                    onCardTapOrSwipe()
                                } else {
                                    swipeOffsetX = 0f
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                swipeOffsetX += dragAmount.x
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onCardTapOrSwipe()
                    }
            ) {
                if (flipRotationY > 90f) {
                    val displayedBackRarity = if (isGlitching) currentSlot.card.rarity else currentSlot.fakeInitialRarity
                    CutCardBack(
                        rarity = displayedBackRarity,
                        isGlitching = isGlitching
                    )
                } else {
                    CutCard(
                        card = currentSlot.card,
                        isFullArt = false
                    )
                }
            }

            if (!isFaceDown) {
                OwnershipBadge(
                    isNew = isNew,
                    ownedCount = totalOwned,
                    unlockedFullArt = unlockedFullArt,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 12.dp, y = (-6).dp)
                )
            }
        }

        Text(
            text = when {
                isGlitching -> "⚡ RUPTURE DE RARETÉ EN COURS... ⚡"
                isFaceDown -> "✨ Touchez pour révéler cette carte spéciale ! ✨"
                currentIndex < pack.slots.lastIndex -> "Touchez ou balayez pour la carte suivante (${currentIndex + 1}/5)"
                else -> "Touchez pour voir le récapitulatif du pack"
            },
            color = if (isFaceDown || isGlitching) Color(0xFFFFF1CF) else Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            fontWeight = if (isFaceDown) FontWeight.Bold else FontWeight.Normal
        )
    }
}

// =========================================================================
// 4. DOS DE CARTE "BOBINE CUT"
// =========================================================================

@Composable
private fun CutCardBack(
    rarity: CardRarity,
    isGlitching: Boolean = false
) {
    val palette = rarity.toPalette()

    Box(
        modifier = Modifier
            .width(240.dp)
            .aspectRatio(240f / 436f)
            .shadow(18.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background)
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF0C0A12))
                .border(2.dp, palette.accent.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isGlitching) "SURCHARGE !" else "CARTE MYSTÈRE",
                color = palette.accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )

            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(palette.background.copy(alpha = 0.3f))
                    .border(2.dp, palette.accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CUT",
                    color = palette.accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Serif
                )
            }

            Text(
                text = rarity.label.uppercase(),
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
private fun OwnershipBadge(
    isNew: Boolean,
    ownedCount: Int,
    unlockedFullArt: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        unlockedFullArt -> Color(0xFFBF9A4A)
        isNew -> Color(0xFF2E7D32)
        else -> Color(0xFF373547)
    }
    val text = when {
        unlockedFullArt -> "★ FULL ART DÉBLOQUÉ (x$ownedCount)"
        isNew -> "NOUVEAU !"
        else -> "DOUBLON ($ownedCount/3 Full Art)"
    }

    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

// =========================================================================
// 5. ÉCRAN RÉCAPITULATIF DES 5 CARTES & OUVERTURE EN CHAÎNE
// =========================================================================

@Composable
private fun PackSummaryView(
    pack: BoosterPackResult,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onOpenAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    var previewFullArt by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (pack.isGodPack) "🔥 GOD PACK LÉGENDAIRE !" else "Bilan du Booster (5 cartes)",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Full Art", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Switch(checked = previewFullArt, onCheckedChange = { previewFullArt = it })
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(if (previewFullArt) 1 else 2),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(pack.slots, key = { it.card.id }) { slot ->
                val isNew = newCardIds.contains(slot.card.id)
                val count = ownedCounts[slot.card.id] ?: 1

                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f)
                ) {
                    Box(contentAlignment = Alignment.TopCenter) {
                        CutCard(
                            card = slot.card,
                            isFullArt = previewFullArt,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OwnershipBadge(
                            isNew = isNew,
                            ownedCount = count,
                            unlockedFullArt = count >= 3,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        Button(
            onClick = onOpenAnother,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFBF9A4A),
                contentColor = Color(0xFF0A090F)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .height(56.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "OUVRIR UN AUTRE PACK",
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
    }
}