package com.saturne.cut.ui.screens.battle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.HorizontalDivider
import android.content.pm.ApplicationInfo
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.CardSize
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.battleDensity
import com.saturne.cut.ui.components.battle.handAreaHeight
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.components.battle.AbandonButton
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDropState
import com.saturne.cut.ui.components.battle.CardDetailSheet
import com.saturne.cut.ui.components.battle.CardFaceUi
import com.saturne.cut.ui.components.battle.ClapBadge
import com.saturne.cut.ui.components.battle.ClapBurstOverlay
import com.saturne.cut.ui.components.battle.EndTurnButton
import com.saturne.cut.ui.components.battle.EnergyOrb
import com.saturne.cut.ui.components.battle.HandFan
import com.saturne.cut.ui.components.battle.PlayerBanner
import com.saturne.cut.ui.components.battle.RoomTile
import com.saturne.cut.ui.components.battle.RoomUi
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.TurnAct
import com.saturne.cut.ui.components.battle.fixedSp
import com.saturne.cut.ui.components.battle.hexagonPath
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import androidx.compose.runtime.mutableLongStateOf
import com.saturne.cut.ui.components.battle.roomDropTarget
import kotlinx.coroutines.delay

/** Actions de l'écran : l'interface ne contient aucune règle, elle transmet des intentions au ViewModel. */
@Stable
class BattleActions(
    val onSelectCard: (String) -> Unit = {},
    val onPlaceInRoom: (Int) -> Unit = {},
    val onDropCard: (String, Int) -> Unit = { _, _ -> },
    val canPlace: (String, Int) -> Boolean = { _, _ -> true },
    /** Pourquoi la pose est refusée (null = possible) : sert au message de survol. */
    val placementProblem: (String, Int) -> String? = { _, _ -> null },
    val onClearError: () -> Unit = {},
    val onInvalidPlacement: (String, Int) -> Unit = { _, _ -> },
    val onUndo: () -> Unit = {},
    val onUndoCard: (String) -> Unit = {},
    val onEndTurn: () -> Unit = {},
    val onReplayAdvance: () -> Unit = {},
    val onSkipReplay: () -> Unit = {},
    val onShowDetail: (String) -> Unit = {},
    val onDismissDetail: () -> Unit = {},
    val onDismissRecap: () -> Unit = {},
    val onShowRecap: () -> Unit = {},
    val onDismissEndGame: () -> Unit = {},
    val onShowEndGame: () -> Unit = {},
    val onNewGame: () -> Unit = {},
    val onReplaySameSeed: () -> Unit = {},
    val onSelectPlayerDeck: (String) -> Unit = {},
    val onSelectOpponentDeck: (String) -> Unit = {},
    val onExit: () -> Unit = {},
)

/** 0 = fermé, INTRO = trois cartes du premier lancement, HELP = aide complète (bouton « ? »). */
enum class TutorialMode { NONE, INTRO, HELP }

@Composable
fun BattleTestScreen(onExit: () -> Unit = {}, viewModel: BattleTestViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    // UN seul observateur du réglage « réduire les animations » pour tout l'écran
    val motion = rememberSystemMotionEnabled()
    LaunchedEffect(motion) { viewModel.setMotionEnabled(motion) }
    val context = LocalContext.current
    var tutorial by rememberSaveable { mutableStateOf(if (TutorialPrefs.hasSeen(context)) TutorialMode.NONE else TutorialMode.INTRO) }
    val debugTools = remember(context) { (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 }
    val actions = remember(viewModel, onExit) {
        BattleActions(
            onSelectCard = viewModel::onSelectCard, onPlaceInRoom = viewModel::onPlaceInRoom, onDropCard = viewModel::onDropCard,
            canPlace = viewModel::canPlace, placementProblem = viewModel::placementProblem, onClearError = viewModel::onClearError,
            onInvalidPlacement = viewModel::onInvalidPlacement, onUndo = viewModel::onUndo,
            onUndoCard = viewModel::onUndoCard,
            onEndTurn = viewModel::onEndTurn, onReplayAdvance = viewModel::onReplayAdvance, onSkipReplay = viewModel::onSkipReplay,
            onShowDetail = viewModel::onShowDetail, onDismissDetail = viewModel::onDismissDetail,
            onDismissRecap = viewModel::onDismissRecap, onShowRecap = viewModel::onShowRecap,
            onDismissEndGame = viewModel::onDismissEndGame, onShowEndGame = viewModel::onShowEndGame,
            onNewGame = { viewModel.onNewGame() }, onReplaySameSeed = viewModel::onReplaySameSeed,
            onSelectPlayerDeck = viewModel::onSelectPlayerDeck, onSelectOpponentDeck = viewModel::onSelectOpponentDeck, onExit = onExit,
        )
    }
    PreloadPosters(state.posterPaths)
    ProvideMotionEnabled(motion) {
        BattleTestContent(
            state = state, actions = actions, tutorial = tutorial, tutorialText = viewModel.tutorialText, debugTools = debugTools,
            onTutorialOpen = { tutorial = TutorialMode.HELP },
            onTutorialClose = { tutorial = TutorialMode.NONE; TutorialPrefs.markSeen(context) },
        )
    }
}

/**
 * Précharge les affiches des deux decks avant la partie (une requête à la taille de la main, une à celle du plateau).
 * Les images de remplacement restent affichées tant que le chargement n'est pas fini (PosterImage).
 */
@Composable
private fun PreloadPosters(paths: List<String>) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(paths) {
        val loader = context.imageLoader
        val sizes = listOf(CardSize.HAND, CardSize.BOARD).map { with(density) { Size(it.widthDp.dp.roundToPx(), it.heightDp.dp.roundToPx()) } }
        for (path in paths) {
            val url = TmdbNetworkClient.buildPosterUrl(path, TmdbImageSize.W342) ?: continue
            for (size in sizes) loader.enqueue(ImageRequest.Builder(context).data(url).size(size).build())
        }
    }
}

@Composable
fun BattleTestContent(
    state: BattleTestUiState,
    actions: BattleActions,
    tutorial: TutorialMode,
    onTutorialOpen: () -> Unit,
    onTutorialClose: () -> Unit,
    modifier: Modifier = Modifier,
    tutorialText: TutorialText = remember { TutorialText(com.saturne.cut.domain.battle.model.BattleConfig()) },
    /** Outils de test (graine, choix des decks, journal complet) : build de débogage seulement. */
    debugTools: Boolean = false,
) {
    val dropState = remember { BattleDropState() }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var confirmAbandon by rememberSaveable { mutableStateOf(false) }
    var decksOpen by rememberSaveable { mutableStateOf(false) }
    var logOpen by rememberSaveable { mutableStateOf(false) }
    var seedOpen by rememberSaveable { mutableStateOf(false) }
    var roomInfo by rememberSaveable { mutableIntStateOf(-1) }
    val motion = rememberMotionEnabled()
    // Explosion d'étoiles au clic sur le clap : le compteur la relance, le centre du clap est son point de départ
    var clapBurst by remember { mutableIntStateOf(0) }
    var clapCenter by remember { mutableStateOf(Offset.Unspecified) }
    val haptic = LocalHapticFeedback.current
    // Secousse brève et amortie de l'écran au claquement : avance de 0 à 1 sur toute sa durée
    val shake = remember { Animatable(1f) }
    LaunchedEffect(clapBurst) {
        if (clapBurst > 0 && motion) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(CLAP_SHAKE_MS, easing = LinearEasing))
        }
    }

    // Le geste retour ferme d'abord ce qui est ouvert, puis demande confirmation avant d'abandonner une partie entamée.
    BackHandler(enabled = true) {
        when {
            tutorial != TutorialMode.NONE -> onTutorialClose()
            state.detail != null -> actions.onDismissDetail()
            state.recap != null -> actions.onDismissRecap()
            state.endGame != null && state.endGameVisible -> actions.onDismissEndGame()
            state.replay != null -> actions.onSkipReplay()
            state.hasProgress -> confirmAbandon = true
            else -> actions.onExit()
        }
    }

    val replay = state.replay
    val onAdvance by rememberUpdatedState(actions.onReplayAdvance)
    if (replay != null) {
        LaunchedEffect(replay.index, replay.count) {
            delay(replay.holdMillis)
            onAdvance()
        }
    }

    // I3 : l'erreur disparaît seule, elle ne s'accumule pas
    LaunchedEffect(state.errorText) {
        if (state.errorText != null) {
            delay(ERROR_VISIBLE_MILLIS)
            actions.onClearError()
        }
    }

    // Annonce plein écran au début du dernier jour (ignorée si les animations sont réduites)
    var bannerTurn by rememberSaveable { mutableIntStateOf(-1) }
    var bannerVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.turn, state.lastDay, state.replay == null, state.isFinished) {
        if (state.lastDay && state.replay == null && !state.isFinished && bannerTurn != state.turn && motion) {
            bannerTurn = state.turn
            try { bannerVisible = true; delay(LAST_DAY_BANNER_MILLIS) } finally { bannerVisible = false }
        }
    }

    // Animation de transition des Actes (Tours 1, 3 et 6) : projection cinéma percutante avec projecteur
    var actBannerTurn by rememberSaveable { mutableIntStateOf(-1) }
    var actBannerVisible by remember { mutableStateOf(false) }
    var currentActTitle by remember { mutableStateOf("") }
    var currentActSubtitle by remember { mutableStateOf("") }

    LaunchedEffect(state.turn, state.replay == null, state.isFinished) {
        if (state.replay == null && !state.isFinished && actBannerTurn != state.turn && motion) {
            val (title, subtitle) = when (state.turn) {
                1 -> "ACTE I" to "PRÉPARATION"
                3 -> "ACTE II" to "COMBAT"
                6 -> "ACTE III" to "LE CLIMAX"
                else -> null to null
            }
            if (title != null && subtitle != null) {
                actBannerTurn = state.turn
                currentActTitle = title
                currentActSubtitle = subtitle
                try {
                    actBannerVisible = true
                    delay(1800L)
                } finally {
                    actBannerVisible = false
                }
            }
        }
    }

    Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Lu en phase de rendu seulement : la secousse ne recompose rien
                    val progress = shake.value
                    if (progress < 1f) {
                        val seconds = progress * CLAP_SHAKE_MS / 1000f
                        val decay = exp(-7f * seconds)
                        val amplitude = CLAP_SHAKE_DP * this.density * decay
                        translationX = sin(seconds * 2f * PI.toFloat() * 22f) * amplitude
                        translationY = sin(seconds * 2f * PI.toFloat() * 27f + 1f) * amplitude * 0.6f
                    }
                }
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val density = battleDensity(maxHeight.value, LocalDensity.current.fontScale)
            val compact = density != BattleDensity.COMFORTABLE
            val tight = density == BattleDensity.TIGHT
            // Aucun clip dans cette colonne : la carte glissée passe par-dessus les salles (la main est dessinée après elles)
            Column(Modifier.fillMaxSize()) {
                TopBar(state, tight, menuOpen, { menuOpen = it }, debugTools, onTutorialOpen, actions,
                    onNewGame = { menuOpen = false; if (state.hasProgress) confirmAbandon = true else actions.onNewGame() },
                    onDecks = { menuOpen = false; decksOpen = true },
                    onLog = { menuOpen = false; logOpen = true },
                    onSeed = { menuOpen = false; seedOpen = true },
                    onClapPositioned = { clapCenter = it },
                    onClapClick = {
                        // Le choc du clapet : vibration du téléphone, secousse de l'écran et explosion partent ensemble
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        clapBurst++
                    },
                )
                AnimatedVisibility(
                    visible = state.lastDay && !state.isFinished && !compact,
                    enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
                ) {
                    Text(
                        "Dernier jour · bonus renforcés", color = BattleColors.Ink, fontSize = 12.sp, fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(BattleColors.Gold).padding(vertical = 3.dp),
                    )
                }

                val interactive = !state.isResolving && !state.isFinished
                RoomsRow(
                    state, dropState, density, interactive,
                    onRoomClick = { room ->
                        // Une carte est choisie : on la pose. Sinon, la salle s'explique au lieu de produire une erreur.
                        if (interactive && state.selectedCardId != null) actions.onPlaceInRoom(room) else roomInfo = room
                    },
                    onRoomLongClick = { roomInfo = it },
                    onCardLongClick = { actions.onShowDetail(it.id) },
                    onCardUndo = { actions.onUndoCard(it) },
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            // Effet 3D isométrique
                            rotationX = 16f
                            cameraDistance = 14f * this.density
                            translationY = -15f * this.density
                        },
                )

                if (state.errorText != null) {
                    ErrorBanner(state.errorText)
                }

                Box(contentAlignment = Alignment.BottomCenter) {
                    HandArea(state, replay, dropState, density, actions)
                    BottomBar(state, replay, compact, tight, confirmAbandon = { confirmAbandon = true }, actions)
                }
            }
        }

        state.recap?.let { TurnRecapPanel(it, onDismiss = actions.onDismissRecap) }
        val end = state.endGame
        if (end != null && state.endGameVisible) {
            EndGamePanel(end, onViewBoard = actions.onDismissEndGame, onReplay = actions.onReplaySameSeed, onNewGame = actions.onNewGame)
        }
        if (tutorial != TutorialMode.NONE) TutorialPage(onClose = onTutorialClose, full = tutorial == TutorialMode.HELP, text = tutorialText)
        if (actBannerVisible) CinemaActSpotlight(currentActTitle, currentActSubtitle)
        if (bannerVisible) LastDayBanner(state.maxTurns)
        // Tout en haut de la pile : l'explosion traverse l'écran sans bloquer les touchers
        ClapBurstOverlay(trigger = clapBurst, origin = clapCenter)
    }

    CardDetailSheet(state.detail, onDismiss = actions.onDismissDetail)

    if (confirmAbandon) {
        AlertDialog(
            onDismissRequest = { confirmAbandon = false },
            title = { Text("Abandonner la partie ?") },
            text = { Text("La partie en cours sera perdue et une nouvelle partie commencera.") },
            confirmButton = { TextButton(onClick = { confirmAbandon = false; actions.onNewGame() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abandonner") } },
            dismissButton = { TextButton(onClick = { confirmAbandon = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Continuer à jouer") } },
        )
    }
    if (debugTools && decksOpen) DecksDialog(state, actions, onClose = { decksOpen = false })
    if (debugTools && logOpen) {
        AlertDialog(
            onDismissRequest = { logOpen = false },
            title = { Text("Journal complet") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(state.log) { line ->
                        Text(line, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp), fontWeight = if (line.startsWith("Tour")) FontWeight.Black else FontWeight.Normal)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { logOpen = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
        )
    }
    if (debugTools && seedOpen) {
        AlertDialog(
            onDismissRequest = { seedOpen = false },
            title = { Text("Graine de la partie") },
            text = { Text("Graine : ${state.seed}\nLa même graine redonne les mêmes salles, les mêmes pioches et la même IA.") },
            confirmButton = { TextButton(onClick = { seedOpen = false; actions.onReplaySameSeed() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Relancer avec cette graine") } },
            dismissButton = { TextButton(onClick = { seedOpen = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
        )
    }
    state.rooms.getOrNull(roomInfo)?.let { room -> RoomInfoDialog(room, onClose = { roomInfo = -1 }) }
}

private const val ERROR_VISIBLE_MILLIS = 4000L

/** Secousse de l'écran au claquement du clap : courte, amortie, de faible amplitude. */
private const val CLAP_SHAKE_MS = 350
private const val CLAP_SHAKE_DP = 3.5f
private const val LAST_DAY_BANNER_MILLIS = 700L

// --- Salles --------------------------------------------------------------------------------------

/** Les trois salles. Lit l'état de survol ici (et pas dans l'écran entier) : un survol ne recompose que cette rangée. */
@Composable
private fun RoomsRow(
    state: BattleTestUiState,
    dropState: BattleDropState,
    density: BattleDensity,
    interactive: Boolean,
    onRoomClick: (Int) -> Unit,
    onRoomLongClick: (Int) -> Unit,
    onCardLongClick: (CardFaceUi) -> Unit,
    onCardUndo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        state.rooms.forEach { room ->
            androidx.compose.runtime.key(room.index) {
                RoomTile(
                    room,
                    Modifier.weight(1f).fillMaxHeight().roomDropTarget(dropState, room.index),
                    hover = dropState.hoverFor(room.index),
                    targetable = interactive && state.selectedCardId != null,
                    density = density,
                    onClick = { onRoomClick(room.index) },
                    onLongClick = { onRoomLongClick(room.index) },
                    onCardLongClick = onCardLongClick,
                    onCardUndo = onCardUndo,
                )
            }
        }
    }
}

// --- Barre du haut ------------------------------------------------------------------------------

@Composable
private fun TopBar(
    state: BattleTestUiState,
    tight: Boolean,
    menuOpen: Boolean,
    setMenuOpen: (Boolean) -> Unit,
    debugTools: Boolean,
    onTutorialOpen: () -> Unit,
    actions: BattleActions,
    onNewGame: () -> Unit,
    onDecks: () -> Unit,
    onLog: () -> Unit,
    onSeed: () -> Unit,
    onClapPositioned: (Offset) -> Unit,
    onClapClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) 56.dp else 62.dp)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Bannière joueur (gauche)
        PlayerBanner(state.playerName, isMine = true)

        // Centre : Clap de cinéma 3D stylisé ("Clap!")
        ClapBadge(
            size = if (tight) 46.dp else 52.dp,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .onGloballyPositioned { onClapPositioned(it.boundsInRoot().center) },
            onClick = onClapClick,
        )

        // Bannière adversaire (droite) + Menu
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerBanner(state.opponentName, isMine = false)
            Box {
                IconButton(onClick = { setMenuOpen(true) }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = BattleColors.OnDarkMuted)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { setMenuOpen(false) }) {
                    DropdownMenuItem(text = { Text("Aide") }, onClick = { setMenuOpen(false); onTutorialOpen() })
                    DropdownMenuItem(text = { Text("Nouvelle partie") }, onClick = onNewGame)
                    if (state.hasRecap) DropdownMenuItem(text = { Text("Dernier récapitulatif") }, onClick = { setMenuOpen(false); actions.onShowRecap() })
                    DropdownMenuItem(text = { Text("Quitter le mode combat") }, onClick = { setMenuOpen(false); actions.onExit() })
                    if (debugTools) {
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Test : choix des decks") }, onClick = onDecks)
                        DropdownMenuItem(text = { Text("Test : journal complet") }, onClick = onLog)
                        DropdownMenuItem(text = { Text("Test : graine ${state.seed}") }, onClick = onSeed)
                    }
                }
            }
        }
    }
}

// --- Bandeau d'erreur --------------------------------------------------------------------------

@Composable
private fun ErrorBanner(text: String) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Danger.copy(alpha = 0.35f)).padding(horizontal = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = "Erreur", tint = Color.White, modifier = Modifier.size(20.dp))
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

// --- Main, rejeu, fin ---------------------------------------------------------------------------

@Composable
private fun HandArea(state: BattleTestUiState, replay: ReplayUi?, dropState: BattleDropState, density: BattleDensity, actions: BattleActions) {
    val areaHeight = handAreaHeight(density)
    when {
        replay != null -> Column(
            Modifier.fillMaxWidth().height(areaHeight).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                replay.caption, color = BattleColors.OnDark, fontSize = 17.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text("${replay.index + 1}/${replay.count}", color = BattleColors.OnDarkMuted, fontSize = 12.sp)
        }
        state.isFinished -> Column(
            Modifier.fillMaxWidth().height(areaHeight).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(state.endGame?.title ?: "Partie terminée", color = BattleColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            TextButton(onClick = actions.onShowEndGame, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Revoir le résultat", color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        else -> HandFan(
            cards = state.hand,
            energyAvailable = state.energyLeft,
            selectedCardId = state.selectedCardId,
            dropState = dropState,
            density = density,
            canDropOn = { card, room -> actions.canPlace(card.id, room) },
            onTap = { actions.onSelectCard(it.id) },
            onDragStart = {},
            onDrop = { card, room -> actions.onDropCard(card.id, room) },
            onInvalidDrop = { card, room -> actions.onInvalidPlacement(card.id, room) },
            onLongPress = { actions.onShowDetail(it.id) },
        )
    }
}

@Composable
private fun BottomBar(state: BattleTestUiState, replay: ReplayUi?, compact: Boolean, tight: Boolean, confirmAbandon: () -> Unit, actions: BattleActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) 66.dp else if (compact) 74.dp else 80.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Bouton ABANDON adaptatif sans déborder
        AbandonButton(
            onClick = confirmAbandon,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            EnergyOrb(
                remaining = state.energyLeft,
                total = state.energyTotal,
                size = if (tight) 56.dp else if (compact) 64.dp else 68.dp,
            )
        }
        if (replay != null) {
            SlantedButton(
                "Passer",
                onClick = actions.onSkipReplay,
                variant = SlantedVariant.ACTION,
                leaning = false,
                modifier = Modifier.weight(1f),
            )
        } else {
            // Bouton ACTION adaptatif sans déborder
            EndTurnButton(
                onClick = actions.onEndTurn,
                enabled = !state.isResolving && !state.isFinished,
                turn = maxOf(state.turn, 1),
                maxTurns = state.maxTurns,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Animation d'intro d'acte percutante façon cinéma :
 * Extinction des lumières, projecteur en cône lumineux braqué sur l'écran et titre percutant.
 */
@Composable
private fun CinemaActSpotlight(title: String, subtitle: String) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .drawWithCache {
                val w = size.width
                val h = size.height
                
                // Flicker effect au démarrage, se stabilise ensuite
                val flicker = if (progress.value < 0.2f) {
                    kotlin.math.sin(progress.value * 50f) * 0.5f + 0.5f
                } else 1f
                
                val intensity = if (progress.value > 0.8f) (1f - progress.value) * 5f else 1f
                val activeAlpha = (flicker * intensity).coerceIn(0f, 1f)
                
                // Le halo s'agrandit
                val spotRadius = (w * 0.7f) * (0.8f + 0.2f * progress.value)
                
                val spotBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF6D6).copy(alpha = 0.95f * activeAlpha),
                        Color(0x99FFE899).copy(alpha = 0.6f * activeAlpha),
                        Color.Transparent,
                    ),
                    center = androidx.compose.ui.geometry.Offset(w / 2f, h / 2f),
                    radius = spotRadius
                )
                
                onDrawBehind {
                    drawRect(spotBrush)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    val s = 0.8f + 0.3f * progress.value
                    scaleX = s
                    scaleY = s
                    // Le texte apparaît après le flicker et s'estompe à la fin
                    alpha = if (progress.value < 0.25f) 0f else if (progress.value > 0.8f) (1f - progress.value) * 5f else 1f
                }
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = title,
                    color = Color.Black,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        drawStyle = Stroke(width = 8f, join = StrokeJoin.Round)
                    ),
                )
                // Texte doré
                Text(
                    text = title,
                    color = BattleColors.Gold,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Box(
                Modifier
                    .width(220.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                BattleColors.CinemaChrome,
                                BattleColors.Gold,
                                BattleColors.CinemaChrome,
                                Color.Transparent,
                            )
                        )
                    )
            )
            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = subtitle,
                    color = Color.Black,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 8.sp,
                    textAlign = TextAlign.Center,
                    style = androidx.compose.ui.text.TextStyle(
                        drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)
                    ),
                )
                // Texte blanc
                Text(
                    text = subtitle,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 8.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Annonce du dernier jour : plein écran, ~700 ms, sans bloquer le jeu (ignorée si animations réduites). */
@Composable
private fun LastDayBanner(totalTurns: Int) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)).graphicsLayer { alpha = (p.value * 2f).coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer { scaleX = 0.7f + 0.3f * p.value; scaleY = 0.7f + 0.3f * p.value }.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("DERNIER JOUR", color = BattleColors.Gold, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, softWrap = false)
            Text("Bonus des personnes renforcés", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

// --- Dialogues ---------------------------------------------------------------------------------

@Composable
private fun DecksDialog(state: BattleTestUiState, actions: BattleActions, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Choix des decks") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Changer de deck relance la partie.", fontSize = 13.sp)
                DeckGroup("Votre deck", state.decks, state.playerDeckId, actions.onSelectPlayerDeck)
                DeckGroup("Deck de l'adversaire", state.decks, state.opponentDeckId, actions.onSelectOpponentDeck)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}

@Composable
private fun DeckGroup(title: String, decks: List<DeckOption>, selectedId: String, onSelect: (String) -> Unit) {
    Text(title, fontWeight = FontWeight.Black, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    decks.forEach { deck ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = deck.id == selectedId, role = Role.RadioButton, onClick = { onSelect(deck.id) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = deck.id == selectedId, onClick = null)
            Text(deck.name, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RoomInfoDialog(room: RoomUi, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (room.revealed) room.name else "Salle mystère") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (room.revealed) room.effectText.replaceFirstChar { it.uppercase() } else "Révélée au tour ${room.revealTurn}",
                    fontSize = 14.sp,
                )
                Text("Vous : ${room.myPv} PV · ${room.myAtk} ATK", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Adversaire : ${room.theirPv} PV · ${room.theirAtk} ATK", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Le plus de PV capture la salle.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}
