package com.saturne.cut.ui.screens.battle

import com.saturne.cut.ui.screens.battle.online.IdleForfeit
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.saturne.cut.R
import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.battleDensity
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.board.BattleDropState
import com.saturne.cut.ui.components.battle.board.BattleSmoke
import com.saturne.cut.ui.components.battle.board.CLAP_BURST_MS
import com.saturne.cut.ui.components.battle.board.ClapBurstOverlay
import com.saturne.cut.ui.components.battle.board.HandCardSpot
import com.saturne.cut.ui.components.battle.board.HandCardSpots
import com.saturne.cut.ui.components.battle.card.CardDetailSheet
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.effects.DraggedBoardCard
import com.saturne.cut.ui.components.battle.effects.LocalSeatReport
import com.saturne.cut.ui.components.battle.effects.LocalStelaReport
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_LIFT_MS
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_MILLIS
import com.saturne.cut.ui.components.battle.effects.PiracyOverlay
import com.saturne.cut.ui.components.battle.effects.RemakeFlashWash
import com.saturne.cut.ui.components.battle.effects.RushesOverlay
import com.saturne.cut.ui.components.battle.effects.StoryChoiceLayer
import com.saturne.cut.ui.components.battle.effects.TravelOverlay
import com.saturne.cut.ui.components.battle.effects.desaturate
import com.saturne.cut.ui.components.battle.mythic.IgniteBlastOverlay
import com.saturne.cut.ui.components.battle.mythic.IgniteBlastState
import com.saturne.cut.ui.components.battle.mythic.LocalIgniteBlast
import com.saturne.cut.ui.components.battle.mythic.LocalStageSeat
import com.saturne.cut.ui.components.battle.mythic.MythicIntroOverlay
import com.saturne.cut.ui.components.battle.mythic.StageSeat
import com.saturne.cut.ui.components.battle.mythic.heatRefraction
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.endgame.EndGameAnnouncement
import com.saturne.cut.ui.screens.battle.endgame.EndGamePanel
import com.saturne.cut.ui.screens.battle.online.OnlineBattleOverlay
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun BattleScreen(
    onExit: () -> Unit = {},
    viewModel: BattleViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    // UN seul observateur du réglage « réduire les animations » pour tout l'écran
    val motion = rememberSystemMotionEnabled()
    LaunchedEffect(motion) { viewModel.setMotionEnabled(motion) }
    // Quitter le mode combat termine la partie : le retour au menu repart toujours d'une partie propre
    val exit = remember(viewModel, onExit) { { viewModel.onLeaveBattle(); onExit() } }
    val actions = remember(viewModel, exit) {
        BattleActions(
            onSelectCard = viewModel::onSelectCard, onPlaceInRoom = viewModel::onPlaceInRoom, onDropCard = viewModel::onDropCard,
            canPlace = viewModel::canPlace, onClearError = viewModel::onClearError,
            onUndoCard = viewModel::onUndoCard,
            onEndTurn = viewModel::onEndTurn, onCombatAdvance = viewModel::onCombatAdvance, onTurnAnnounced = viewModel::onTurnAnnounced,
            onTurnClockStarted = viewModel::onTurnClockStarted,
            onShowDetail = viewModel::onShowDetail, onDismissDetail = viewModel::onDismissDetail,
            onDismissEndGame = viewModel::onDismissEndGame, onShowEndGame = viewModel::onShowEndGame,
            onNewGame = { viewModel.onNewGame() },
            onChooseStat = viewModel::onChooseStat, onChooseRushes = viewModel::onChooseRushes, onExit = exit, onRoomTestStep = viewModel::onRoomTestStep,
            onIdleForfeit = viewModel::onIdleForfeit, onIdleClockOpened = viewModel::onIdleClockOpened, onActionPressed = viewModel::onActionPressed, onRetryOnline = viewModel::onRetryOnline,
            onClap = viewModel::onClap, onAbandon = viewModel::onAbandonOnline,
        )
    }
    PreloadPosters(state.posterPaths)
    ProvideMotionEnabled(motion) {
        BattleContent(state = state, actions = actions)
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

/** Plateau de tournage (plateau_de_tournage.png) : ratio largeur / hauteur et position de son centre de jeu (fraction de la hauteur). */
private const val BOARD_IMAGE_RATIO = 1408f / 2073f
private const val BOARD_IMAGE_CENTER = 0.49f

/** Part de couleur retirée pendant Porte fermée (1 : noir et blanc complet) : il reste une trace de couleur, comme un vieux tirage. */
private const val NOIR_AMOUNT = 0.92f

/** Scènes de capacité qui ont besoin de la place mesurée des stèles et des sièges. */
private val MEASURED_SCENES = setOf(
    MythicAbility.JEU_MORTEL, MythicAbility.SATIRE, MythicAbility.TRUCAGE, MythicAbility.RACCORD_INVISIBLE, MythicAbility.PRODUITS_DERIVES,
    MythicAbility.INFILTRATION, MythicAbility.CLIFFHANGER, MythicAbility.SANS_PELLICULE, MythicAbility.CHOISIS_TON_HISTOIRE,
)

/** I3 : l'erreur disparaît seule, elle ne s'accumule pas. */
private const val ERROR_VISIBLE_MILLIS = 4000L

/** Une présentation de mythique ne bloque jamais la partie : elle se referme seule (15 s au plus, entrée comprise). */
private const val INTRO_AUTO_MILLIS = 12_000L

/** En ligne, la présentation d'une mythique se referme seule après ce délai : l'adversaire n'attend pas un toucher. */
private const val ONLINE_INTRO_AUTO_MILLIS = 4000L

/**
 * Fond du plateau : lueurs et fumée derrière, l'image du plateau de tournage centrée sur les salles, et la fumée de ses bords
 * devant. [boardCenterY] et [containerTop] ne sont lus qu'au placement (pas de recomposition quand ils changent).
 */
@Composable
private fun BoardBackground(boardCenterY: () -> Float, containerTop: () -> Float) {
    // Fond animé (lueurs rose et bleue, fumée) : derrière le plateau, visible autour et à travers ses bords transparents
    BattleBackdrop(Modifier.fillMaxSize())
    // Fumée épaisse : au fond, derrière le plateau (elle n'est visible qu'autour de lui et à travers ses bords transparents)
    BattleSmoke(Modifier.fillMaxSize())
    // Plateau de tournage : image entière à toute la largeur, son centre de jeu posé sur le centre des salles
    Image(
        painter = painterResource(R.drawable.plateau_de_tournage),
        contentDescription = null,
        modifier = Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(
                constraints.copy(minWidth = constraints.maxWidth, minHeight = 0, maxHeight = Constraints.Infinity),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                val centerY = boardCenterY().let { if (it.isNaN()) constraints.maxHeight / 2f else it - containerTop() }
                placeable.place(0, (centerY - placeable.height * BOARD_IMAGE_CENTER).toInt())
            }
        }.fillMaxWidth().aspectRatio(BOARD_IMAGE_RATIO),
        contentScale = ContentScale.FillBounds,
    )
    // Même fumée, mais devant le plateau et seulement sur ses bords (rectangle de l'image, calculé comme à son placement)
    val plateauBounds = remember {
        { width: Float, height: Float ->
            val imageHeight = width / BOARD_IMAGE_RATIO
            val centerY = boardCenterY().let { if (it.isNaN()) height / 2f else it - containerTop() }
            val top = centerY - imageHeight * BOARD_IMAGE_CENTER
            Rect(0f, top, width, top + imageHeight)
        }
    }
    BattleSmoke(Modifier.fillMaxSize(), edgeBounds = plateauBounds)
}

/** Écran de partie : orchestre les zones (barre, salles, main, barre du bas) et les superpositions. */
@Composable
fun BattleContent(
    state: BattleUiState,
    actions: BattleActions,
    modifier: Modifier = Modifier,
    /** Aperçus seulement : fige l'animation de la capacité à cet instant (0 à 1), sur le vrai plateau mesuré. */
    scenePreviewProgress: Float? = null,
    /** Aperçus seulement : le panneau de fin s'affiche d'emblée, sans l'annonce qui le précède. */
    skipEndAnnouncement: Boolean = false,
) {
    val dropState = remember { BattleDropState() }
    // Ondes de choc enflammées des mythiques révélées : les cartes les déclenchent, l'overlay les dessine, le plateau se déforme à leur passage
    val blastState = remember { IgniteBlastState() }
    var confirmAbandon by rememberSaveable { mutableStateOf(false) }
    var roomInfo by rememberSaveable { mutableIntStateOf(-1) }
    val motion = rememberMotionEnabled()
    // Explosion d'étoiles au clic sur le clap : le compteur la relance, le centre du clap est son point de départ
    var clapBurst by remember { mutableIntStateOf(0) }
    var clapCenter by remember { mutableStateOf(Offset.Unspecified) }
    val haptic = LocalHapticFeedback.current
    val shake = rememberClapShake(clapBurst, motion)
    // Dernier tour annoncé : le bouton ACTION n'affiche le nouveau numéro qu'une fois le ticket du tour passé
    var announcedTurn by rememberSaveable { mutableIntStateOf(0) }
    // Nouvelle partie (le tour repart de 1) : le numéro repasse tout de suite à 0, sans attendre l'annonce
    val shownTurn = if (state.turn < announcedTurn) 0 else announcedTurn
    val announcement = rememberTurnAnnouncement(state, motion) {
        announcedTurn = state.turn
        actions.onTurnAnnounced()
    }
    // Annonce de fin (2 s, passable d'un toucher) puis panneau ; une nouvelle fin rejoue l'annonce
    val end = state.endGame
    var introDone by remember(end) { mutableStateOf(skipEndAnnouncement) }
    // Panneau de fin apparu : la barre du bas disparaît et le titre de fin remplace la main
    val endPanelShown = end != null && introDone

    // Partie finie : les fenêtres ouvertes se ferment sous le panneau de fin
    LaunchedEffect(end != null && state.endGameVisible) {
        if (end != null && state.endGameVisible) {
            confirmAbandon = false
            roomInfo = -1
        }
    }

    // En ligne, quitter un match en cours l'abandonne : toujours confirmé ; un match fini se quitte sans confirmation
    val online = state.online
    // La mise : démarre à 0, les billets de ma cagnotte et de la bannière adverse la remplissent quand le tour commence
    val stakeUi = online?.stake
    val stakeOn = stakeUi != null
    val stakeTransfer = remember(stakeOn) { StakeTransfer(if (stakeUi != null && (state.turn > 1 || online?.resumedTurn == state.turn)) stakeUi.stake * 2 else 0) }
    val stakeAnchors = remember { StakeAnchors() }
    // Clap! adverse : même choc que le mien, le joueur comprend que la mise va changer
    val opponentClap = online?.stake?.opponentClapTurn
    LaunchedEffect(opponentClap) {
        if (opponentClap == null) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        clapBurst++
    }
    val askAbandon = { if (online?.over == true) actions.onExit() else confirmAbandon = true }
    // Le geste retour ferme d'abord ce qui est ouvert, puis demande confirmation avant d'abandonner une partie entamée.
    BackHandler {
        when {
            state.detail != null -> actions.onDismissDetail()
            state.endGame != null && state.endGameVisible -> actions.onDismissEndGame()
            state.hasProgress || (online != null && !online.over) -> confirmAbandon = true
            else -> actions.onExit()
        }
    }

    // Les salles se battent une par une : chaque image du plateau reste affichée son temps, puis l'écran passe à la suivante
    val combat = state.combat
    val impactShake = rememberImpactShake(combat, motion, haptic)
    val onAdvance by rememberUpdatedState(actions.onCombatAdvance)
    // La présentation d'une mythique n'avance pas seule : elle attend le toucher du joueur
    if (combat != null && combat.intro == null) {
        LaunchedEffect(combat.index, combat.count) {
            delay(combat.holdMillis.milliseconds)
            onAdvance()
        }
    }

    LaunchedEffect(state.errorText) {
        if (state.errorText != null) {
            delay(ERROR_VISIBLE_MILLIS.milliseconds)
            actions.onClearError()
        }
    }

    // Hauteur du centre visuel des salles (repère de la fenêtre) et haut de cet écran : lues seulement à la mise en page du fond
    var boardCenterY by remember { mutableFloatStateOf(Float.NaN) }
    var containerTop by remember { mutableFloatStateOf(0f) }
    // Porte fermée (Psychose) : tout l'écran passe en noir et blanc le temps de l'animation
    val noir by animateFloatAsState(if (motion && combat?.scene?.ability == MythicAbility.PORTE_FERMEE) NOIR_AMOUNT else 0f, tween(500), label = "noir")
    // Jeu mortel : chaque salle annonce sa stèle, un symbole du générique y tombe (rien n'est mesuré le reste du temps)
    val stelas = remember { mutableStateMapOf<Int, Rect>() }
    val reportStela = remember { { room: Int, bounds: Rect -> if (stelas[room] != bounds) stelas[room] = bounds } }
    val measuring = combat?.scene?.ability in MEASURED_SCENES
    // Premiers mots adverse : notre carte quitte vraiment notre main, elle est cachée dans l'éventail le temps que l'animation la montre
    val handSpots = remember { HandCardSpots() }
    // La vraie carte revient dans la main un instant avant la fin, pendant que celle de l'animation se pose et s'efface (fondu enchaîné)
    var lentCardLanded by remember(combat?.index) { mutableStateOf(false) }
    val previewLanded = scenePreviewProgress?.let { it * PREMIERS_MOTS_MILLIS >= PREMIERS_MOTS_MILLIS - PREMIERS_MOTS_LIFT_MS } == true
    // Piratage : la carte volée entre en main au moment où l'animation l'y dépose
    val stolenCardId = combat?.piracy?.gained?.id?.takeIf { motion && !lentCardLanded }
    // Rushes : la carte gardée n'apparaît dans la main que lorsque l'écran de choix l'y dépose
    var rushesFlying by remember(state.gameId) { mutableStateOf<String?>(null) }
    val lentCardId = rushesFlying
        ?: stolenCardId
        ?: combat?.scene?.takeIf { motion && !lentCardLanded && !previewLanded && it.ability == MythicAbility.PREMIERS_MOTS && !it.mine }?.seen?.id
    // Siège de la mythique présentée : d'où elle part et où elle revient
    val stageSeat = remember { StageSeat() }
    // Cinéma Ambulant : les sièges n'annoncent leur place que pendant les vols
    val seatSpots = remember { mutableStateMapOf<Int, Rect>() }
    val reportSeat = remember { { key: Int, bounds: Rect -> if (seatSpots[key] != bounds) seatSpots[key] = bounds } }
    CompositionLocalProvider(
        LocalSeatReport provides if (combat?.flights.isNullOrEmpty()) null else reportSeat,
        LocalIgniteBlast provides blastState, LocalStelaReport provides if (measuring) reportStela else null, LocalStageSeat provides stageSeat,
    ) {
    Box(modifier.fillMaxSize().background(BattleColors.Ink).desaturate { noir }.onGloballyPositioned { containerTop = it.positionInRoot().y }) {
        BoardBackground(boardCenterY = { boardCenterY }, containerTop = { containerTop })
        BoxWithConstraints(Modifier.fillMaxSize().clapShake(shake).impactShake(impactShake).heatRefraction(blastState).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val density = battleDensity(maxHeight.value, LocalDensity.current.fontScale)
            val compact = density != BattleDensity.COMFORTABLE
            val tight = density == BattleDensity.TIGHT
            // Aucun clip dans cette colonne : la carte glissée passe par-dessus les salles (la main est dessinée après elles)
            Column(Modifier.fillMaxSize()) {
                BattleTopBar(
                    state = state, tight = tight,
                    onClapPositioned = { clapCenter = it },
                    transfer = stakeTransfer.takeIf { stakeOn }, anchors = stakeAnchors.takeIf { stakeOn },
                    onClapClick = click@{
                        // Match misé, Clap! impossible : le clap grisé ne réagit pas
                        if (online?.stake?.canClap == false) return@click
                        // Le choc du clapet : vibration du téléphone, secousse de l'écran et explosion partent ensemble
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        clapBurst++
                        // Match misé : le Clap! ajoute 50 à la mise de chaque joueur (sans mise, l'effet seul)
                        actions.onClap()
                    },
                )
                BannerZone(state, combat, tight, motion, actions)

                val interactive = !state.isResolving && !state.isFinished
                // Le chrono du tour ne court que pendant que le joueur joue : pas pendant une annonce, un déroulé ou une fenêtre ouverte
                // En pause aussi pendant le choix des Rushes
                // En ligne, lire une fiche ou hésiter à abandonner n'arrête pas le temps : l'adversaire attend
                val windowOpen = online == null && (state.detail != null || confirmAbandon)
                val turnClockRunning = interactive && announcement == null && !windowOpen && state.rushes.isEmpty() && state.choicePrompt == null
                // Pose d'une carte choisie au toucher (le dépôt par glisser a son propre retour, dans la main)
                val placeInRoom = { room: Int ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onPlaceInRoom(room)
                }
                RoomsRow(
                    state, dropState, density, interactive,
                    canPlace = actions.canPlace,
                    onRoomClick = { room ->
                        // Une carte est choisie et la pose est légale : on la pose. Sinon, la salle s'explique (rien de refusé en silence).
                        val selected = state.selectedCardId
                        if (interactive && selected != null && actions.canPlace(selected, room, null)) placeInRoom(room) else roomInfo = room
                    },
                    onRoomLongClick = { roomInfo = it },
                    onLaneClick = { room ->
                        // Toucher le couloir d'une salle ne fait que poser la carte sélectionnée ; l'information passe par la stèle
                        val selected = state.selectedCardId
                        if (interactive && selected != null && actions.canPlace(selected, room, null)) placeInRoom(room)
                    },
                    // Une carte choisie, toucher un flop remplaçable la pose dessus (Doublure) ; sinon la carte touchée s'ouvre
                    onCardClick = { touched ->
                        val selected = state.selectedCardId
                        val room = state.rooms.firstOrNull { touched.id in it.replaceable }
                        // Cinéma Ambulant : un toucher choisit la carte à déplacer, un second ouvre sa fiche
                        if (interactive && selected != touched.id && state.rooms.any { touched.id in it.movable }) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onSelectCard(touched.id)
                        } else if (interactive && selected != null && room != null && actions.canPlace(selected, room.index, touched.id)) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onDropCard(selected, room.index, touched.id)
                        } else actions.onShowDetail(touched.id)
                    },
                    onCardUndo = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onUndoCard(it)
                    },
                    onBoardCenter = { boardCenterY = it },
                    combat = combat,
                    onMoveCard = { card, room ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onDropCard(card, room, null)
                    },
                    // clipToBounds : l'effet 3D des salles ne peut jamais déborder sur les bandeaux ni sur la main
                    modifier = Modifier.weight(1f).clipToBounds(),
                )

                // Main puis barre du bas en colonne : jamais l'une par-dessus l'autre
                // Au-dessus de la barre du bas : les cartes piochées arrivent du coin bas droit en passant devant elle
                Box(Modifier.zIndex(1f)) {
                    key(state.gameId) {
                        HandArea(state, dropState, density, actions, showEndMessage = endPanelShown, spots = handSpots, hiddenCardId = lentCardId)
                    }
                }
                if (!endPanelShown) BottomBar(state, shownTurn, compact, tight, turnClockRunning, busy = announcement != null, confirmAbandon = askAbandon, actions)
            }
        }

        IgniteBlastOverlay(blastState, Modifier.fillMaxSize())
        // Remake : le flash du clap éblouit tout l'écran, pas seulement sa salle
        if (motion) state.rooms.firstOrNull { it.remake != null }?.remake?.let { RemakeFlashWash(it, Modifier.fillMaxSize()) }
        // Animation sur mesure de la capacité dont on voit les effets (Sortie estivale : vague de chaleur)
        combat?.scene?.let { scene ->
            AbilitySceneOverlay(
                scene, key = combat.index, stelas = stelas, top = containerTop, handSpots = handSpots,
                frozenProgress = scenePreviewProgress, onLentCardLanded = { lentCardLanded = true },
            )
        }

        if (end != null && state.endGameVisible) {
            if (introDone) {
                // En ligne, pas de nouvelle partie : le match est joué, une revanche passe par le salon
                EndGamePanel(
                    end, onViewBoard = actions.onDismissEndGame, onNewGame = actions.onNewGame.takeIf { online == null }, onMenu = actions.onExit,
                    billets = online?.stake?.net,
                )
            } else {
                EndGameAnnouncement(end, motion, onDone = { introDone = true })
            }
        }
        // Pendant une annonce ou un déroulé de combat, aucun toucher n'atteint le plateau, la main ni la barre du bas
        // Match en ligne terminé pendant une annonce : elle disparaît, le panneau de fin reste touchable
        val shownAnnouncement = announcement.takeIf { online?.over != true }
        if (shownAnnouncement != null || state.isResolving) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            })
        }
        // Le joueur a fini son tour, l'adversaire réfléchit encore : une pastille le dit, le plateau reste figé dessous
        if (state.opponentThinking) OpponentThinkingBadge(Modifier.align(Alignment.Center))
        // En ligne : attente nommée, réclamation, erreur réseau et fins spéciales, au-dessus du plateau figé
        online?.let { OnlineBattleOverlay(it, actions.onRetryOnline, actions.onExit, Modifier.align(Alignment.Center)) }
        // Choisis ton histoire : le panneau noir du choix monte du bas, par-dessus le plateau et la main
        state.choicePrompt?.let { title -> StoryChoiceLayer(title, onChoose = actions.onChooseStat) }
        // Cinéma Ambulant : la carte glissée suit le doigt, puis les vols à la révélation
        dropState.boardCard?.takeUnless { state.isFinished }?.let { DraggedBoardCard(it) { dropState.boardAt.copy(y = dropState.boardAt.y - containerTop) } }
        combat?.flights?.takeIf { motion && it.isNotEmpty() }?.let { flights ->
            key(combat.index) { TravelOverlay(flights, spot = { seatSpots[it]?.translate(0f, -containerTop) }, Modifier.fillMaxSize()) }
        }
        // Rushes : le choix, par-dessus le plateau ; la main reste lisible dessous
        key(state.gameId) {
            RushesOverlay(
                // Après les annonces de l'acte et du tour : le numéro n'est « montré » qu'une fois les deux passées
                if (announcement == null && shownTurn == state.turn) state.rushes else emptyList(), spot = { id -> handSpots[id]?.let { HandCardSpot(it.bounds.translate(0f, -containerTop), it.rotationDeg) } },
                onChoose = { id ->
                    if (motion) rushesFlying = id
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.onChooseRushes(id)
                },
                onLanding = { rushesFlying = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Piratage : les deux cartes se croisent au-dessus de tout, de votre main vers l'adversaire et inversement
        combat?.piracy?.let { piracy ->
            fun spot(id: String?) = id?.let { handSpots[it] }?.let { HandCardSpot(it.bounds.translate(0f, -containerTop), it.rotationDeg) }
            key(combat.index, state.gameId) {
                PiracyOverlay(
                    piracy, lostSpot = { spot(piracy.lost?.id) }, gainedSpot = { spot(piracy.gained?.id) },
                    modifier = Modifier.fillMaxSize(), frozenProgress = scenePreviewProgress, onLanding = { lentCardLanded = true },
                )
            }
        }
        // Première apparition d'une mythique : « La Projection », par-dessus tout l'écran, jusqu'au toucher
        combat?.intro?.let { intro ->
            key(combat.index) {
                MythicIntroOverlay(
                    intro, onDone = { onAdvance() }, frozenProgress = scenePreviewProgress,
                    autoDismissMillis = if (online != null) ONLINE_INTRO_AUTO_MILLIS else INTRO_AUTO_MILLIS,
                )
            }
        }
        // En ligne, trop longtemps sans action de jeu : compte à rebours puis défaite
        online?.let { match ->
            IdleForfeit(
                over = match.over, turn = state.turn,
                // Le chrono du bouton « ACTION ! » court : annonces passées, aucun déroulé ni choix en attente
                clockRunning = !match.waiting && !state.isResolving && !state.isFinished && announcement == null &&
                    shownTurn == state.turn && state.rushes.isEmpty() && state.choicePrompt == null,
                alertAtMillis = state.online?.idleAlertAtMillis,
                onClockOpened = actions.onIdleClockOpened,
                // Les fenêtres passeraient devant l'alerte : elles se ferment
                onWarning = { confirmAbandon = false; roomInfo = -1; actions.onDismissDetail() },
                onForfeit = actions.onIdleForfeit,
            )
        }
        // Le tour commence (annonces passées, rien en attente) : les billets de la mise partent une première fois
        val turnLive = state.turn >= 1 && !state.isResolving && !state.isFinished && announcement == null &&
            shownTurn == state.turn && state.rushes.isEmpty() && state.choicePrompt == null
        // Remplissage fait (ou mise déjà en place à la reprise) : les hausses suivantes n'attendent plus le début d'un tour
        var stakeFilled by remember(stakeTransfer) { mutableStateOf(stakeTransfer.pot > 0) }
        // Le bonus du dernier tour se joue quand ce tour est live, après son annonce ; jamais défait ensuite
        var bonusLive by remember(stakeTransfer) { mutableStateOf(stakeTransfer.pot > 0 && stakeUi?.lastTurnBonus == true) }
        LaunchedEffect(turnLive, stakeUi?.lastTurnBonus) { if (turnLive && stakeUi?.lastTurnBonus == true) bonusLive = true }
        val stakeBase = (stakeUi?.base ?: 0) * 2
        val stakeTarget = if (stakeUi?.lastTurnBonus == true && bonusLive) stakeUi.stake * 2 else stakeBase
        val stakeReady = turnLive || stakeFilled
        LaunchedEffect(stakeTarget, stakeBase, stakeReady, stakeOn) {
            if (!stakeOn || !stakeReady) return@LaunchedEffect
            // Un Clap! (le mien ou l'adverse) a monté la mise : les billets partent dès que son animation est finie, sans
            // attendre ni ACTION ni le tour suivant. Premier remplissage et bonus du dernier tour : tout de suite.
            if (motion && stakeBase > stakeTransfer.pot && stakeTransfer.pot > 0) delay(CLAP_BURST_MS.milliseconds)
            stakeFilled = true
            stakeTransfer.play(stakeTarget, stakeAnchors, animate = motion)
        }
        shownAnnouncement?.let { BattleAnnouncementOverlay(it) }
        // Tout en haut de la pile : l'explosion traverse l'écran sans bloquer les touchers
        if (stakeOn) StakeBillsOverlay(stakeTransfer, Modifier.fillMaxSize())
        ClapBurstOverlay(trigger = clapBurst, origin = clapCenter)
    }
    }

    CardDetailSheet(state.detail, onDismiss = actions.onDismissDetail)

    if (confirmAbandon) {
        AbandonDialog(
            onConfirm = { confirmAbandon = false; if (online != null) actions.onAbandon() else actions.onExit() }, onDismiss = { confirmAbandon = false },
            online = online != null,
        )
    }
    state.rooms.getOrNull(roomInfo)?.let { room -> RoomInfoDialog(room, onClose = { roomInfo = -1 }) }
}
