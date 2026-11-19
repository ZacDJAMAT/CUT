package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import com.saturne.cut.R
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LoopingRawVideo
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MYTHIC_BURN_MS
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import android.os.SystemClock
import android.os.VibrationEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.CompletableDeferred
import android.os.Vibrator
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryVibration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.components.battle.rememberMythicTime
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardSurge
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCrawl
import com.saturne.cut.ui.components.LegendaryRevealState
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryReelStrip
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelCenterOffsetY
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelScroller
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelWidth
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryGoldBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.playLegendaryReveal
import com.saturne.cut.ui.screens.packopening.components.animations.EPIC_REVEAL_DURATION_MS
import com.saturne.cut.ui.screens.packopening.components.animations.EpicCardFlashOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.EpicRevealBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.EpicTint
import com.saturne.cut.ui.screens.packopening.components.animations.LegendaryTint
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealRotationY
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealScale
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealShowsBack
import com.saturne.cut.ui.screens.packopening.components.animations.RareCardShineAnimation
import com.saturne.cut.ui.screens.packopening.components.animations.HiddenRarityGlow
import com.saturne.cut.ui.screens.packopening.components.animations.glowSmoothstep
import com.saturne.cut.ui.theme.toPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.random.Random
import kotlin.math.roundToInt
import kotlin.math.sin


/**
 * Joue la vibration demandée (chacune remplace la précédente). Repli sur le retour haptique du système
 * si l'appareil n'a pas de vibreur.
 */
private fun vibrate(vibrator: Vibrator?, kind: LegendaryVibration, fallback: () -> Unit) {
    if (kind == LegendaryVibration.STOP) {
        vibrator?.cancel()
        return
    }
    if (vibrator == null || !vibrator.hasVibrator()) {
        if (kind == LegendaryVibration.IMPACT) fallback()
        return
    }
    val effect = when (kind) {
        // Une seule longue vibration continue qui démarre tout doucement et monte sans palier visible
        LegendaryVibration.START -> smoothRampVibration(durationMs = 3200, from = 12, to = 255)
        LegendaryVibration.IMPACT ->
            VibrationEffect.createWaveform(longArrayOf(0, 45, 35, 80), intArrayOf(0, 255, 0, 255), -1)
        // Gronde qui monte (1,25 s), coup à l'éclat, puis écho qui s'éteint : tout en paliers de 20 ms, sans à-coups
        LegendaryVibration.EPIC -> smoothEpicVibration(leadSteps = 21, riseSteps = 46)
        // Carte épique normale : seulement quatre petits tapotements légers (début de la rotation, milieu de la
        // rotation, éclat blanc, fin), calqués sur la séquence de 2,4 s
        LegendaryVibration.EPIC_CARD -> VibrationEffect.createWaveform(
            longArrayOf(450, 20, 480, 25, 375, 35, 925, 30),
            intArrayOf(0, 50, 0, 70, 0, 110, 0, 90),
            -1
        )
        LegendaryVibration.BURN -> crackleVibration(durationMs = MYTHIC_BURN_MS)
        LegendaryVibration.STOP -> return
    }
    vibrator.vibrate(effect)
}

/**
 * Crépitement du feu : une base qui monte avec l'incendie (paliers de 20 ms), irrégulière, et ponctuée de petits claquements
 * plus forts. Déterministe (graine fixe), donc identique à chaque lecture.
 */
private fun crackleVibration(durationMs: Int): VibrationEffect {
    val stepMs = 20
    val steps = durationMs / stepMs
    val random = Random(5)
    val amplitudes = IntArray(steps) { i ->
        val t = (i + 1) / steps.toFloat()
        val base = 35f + 150f * t
        val amplitude = if (random.nextFloat() < 0.1f) 120f + 135f * t else base * (0.45f + 0.75f * random.nextFloat())
        amplitude.toInt().coerceIn(1, 255)
    }
    return VibrationEffect.createWaveform(LongArray(steps) { stepMs.toLong() }, amplitudes, -1)
}

/**
 * Court silence, montée continue (0,9 s) jusqu'au coup de l'éclat (100 ms à fond, calqué sur le voile blanc
 * à environ 1,35 s), puis décroissance continue (0,4 s).
 */
private fun smoothEpicVibration(leadSteps: Int, riseSteps: Int): VibrationEffect {
    val stepMs = 20L
    val peakSteps = 5
    val fallSteps = 20
    val amplitudes = IntArray(leadSteps + riseSteps + peakSteps + fallSteps) { i ->
        if (i < leadSteps) return@IntArray 0
        val j = i - leadSteps
        when {
            j < riseSteps -> {
                val t = (j + 1) / riseSteps.toFloat()
                (20 + 190 * t * t).toInt()
            }
            j < riseSteps + peakSteps -> 255
            else -> {
                val t = (j - riseSteps - peakSteps + 1) / fallSteps.toFloat()
                (200 * (1f - t) * (1f - t)).toInt()
            }
        }.coerceIn(1, 255)
    }
    return VibrationEffect.createWaveform(LongArray(amplitudes.size) { stepMs }, amplitudes, -1)
}

/**
 * Rampe d'amplitude lisse : des paliers de 20 ms seulement (imperceptibles), sur une courbe qui reste douce au début
 * et s'accélère vers la fin, pour que la vibration « démarre doucement et va de plus en plus fort ».
 */
private fun smoothRampVibration(durationMs: Int, from: Int, to: Int): VibrationEffect {
    val stepMs = 20
    val steps = durationMs / stepMs
    val amplitudes = IntArray(steps) { i ->
        val t = (i + 1) / steps.toFloat()
        (from + (to - from) * t * t).toInt().coerceIn(1, 255)
    }
    return VibrationEffect.createWaveform(LongArray(steps) { stepMs.toLong() }, amplitudes, -1)
}

/** Les raretés mythique et légendaire sont masquées par la lumière et indiscernables avant la révélation. */
internal fun CardRarity.isHiddenRarity() = this == CardRarity.LEGENDARY || this == CardRarity.MYTHIC

/** Délai maximal entre deux appuis pour qu'ils comptent comme une rafale de trois. */
private const val SKIP_TAP_WINDOW_MS = 700L

/** Chute de la carte mythique, puis durée de la vidéo de verre cassé (3,1 s) dont les 400 dernières ms sont un fondu. */
private const val MYTHIC_FALL_MS = 420
private const val MYTHIC_SHATTER_MS = 3100L
private const val MYTHIC_SHATTER_FADE_MS = 400

/** Tremblement de tout l'écran à l'impact de la carte mythique. */
private const val MYTHIC_SHAKE_MS = 1100

/** Fondu de sortie du titre et de la description du mythe, quand la carte va tomber. */
private const val MYTHIC_CRAWL_FADE_MS = 400

/**
 * Temps de lecture ajouté après la fin du feu, avant la chute de la carte : le texte continue de défiler lentement sur le fond noir.
 * Il dépend de la longueur de la description (63 à 145 caractères dans la base), borné entre le minimum et le maximum.
 */
private const val MYTHIC_READ_BASE_MS = 1200
private const val MYTHIC_READ_PER_CHAR_MS = 18
private const val MYTHIC_READ_MIN_MS = 1500
private const val MYTHIC_READ_MAX_MS = 4000

/** Durée de l'embrasement de la carte mythique à l'atterrissage (flash et éclairs). */
private const val MYTHIC_SURGE_MS = 1900

/** Demi-hauteur d'une carte (436 dp), pour la placer juste hors de l'écran avant sa chute. */
private const val MYTHIC_CARD_HALF_HEIGHT_DP = 218f

@Composable
fun CardStackRevealView(
    pack: BoosterPackResult,
    currentIndex: Int,
    isAutoSkipping: Boolean,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onCardTapOrSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    onInteractionChange: (Boolean) -> Unit = {},
    onAnimationStateChange: (Boolean) -> Unit = {},
    /** Vrai pendant l'animation légendaire, qui prend tout l'écran (la barre de navigation se masque). */
    onImmersiveChange: (Boolean) -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val dragRotationY = remember { Animatable(0f) }
    // Clé unique pour currentIndex pour réinitialiser le décalage quand on passe à la carte suivante
    val ejectOffsetX = remember(currentIndex) { Animatable(0f) }
    val isEjecting = remember(currentIndex) { mutableStateOf(false) }
    val screenWidth = LocalContext.current.resources.displayMetrics.widthPixels.toFloat()
    var isPointerDown by remember { mutableStateOf(false) }
    val currentCardIsEpic = pack.slots.getOrNull(currentIndex)?.card?.rarity == CardRarity.EPIC
    val currentCardIsRare = pack.slots.getOrNull(currentIndex)?.card?.rarity == CardRarity.RARE
    // Les mythiques jouent la séquence des légendaires, mais la pellicule brûle avant le dézoom et la carte tombe en brisant du verre
    val currentCardIsLegendary = pack.slots.getOrNull(currentIndex)?.card?.rarity?.isHiddenRarity() == true
    val currentCardIsMythic = pack.slots.getOrNull(currentIndex)?.card?.rarity == CardRarity.MYTHIC
    val isSpecialCard = currentCardIsEpic || currentCardIsRare || currentCardIsLegendary
    // La carte légendaire démarre vide dès la première frame, pour ne rien dévoiler avant la séquence
    var legendaryState by remember(currentIndex, currentCardIsLegendary) {
        mutableStateOf(if (currentCardIsLegendary) LegendaryRevealState(playVideo = false) else null)
    }
    // Vrai pendant la partie « épique » (carte qui tourne, en doré) qui suit la pellicule plein écran
    var legendaryIntro by remember(currentIndex, currentCardIsLegendary) { mutableStateOf(false) }
    // Zoom de la caméra sur la pellicule : 0 = carte entière, 1 = la bobine remplit la largeur de l'écran
    val filmProgress = remember(currentIndex, currentCardIsLegendary) { Animatable(0f) }
    val reelScroller = remember(currentIndex) { ReelScroller() }
    // Mythique : avancée du feu sur la pellicule (0..1), carte masquée entre la brûlure et sa chute, chute (0 = au-dessus de l'écran,
    // 1 = en place), tremblement à l'impact, puis vidéo de verre cassé
    val burnProgress = remember(currentIndex) { Animatable(0f) }
    // Titre et description du mythe, qui défilent derrière la pellicule pendant qu'elle brûle. Invisible (0) tant que la brûlure n'a pas
    // démarré : si on saute la pellicule, elle n'a jamais lieu et le texte ne doit pas apparaître ; 1 pendant la brûlure, puis fondu vers 0
    // Initialisé à 0 : le texte n'est rendu visible qu'au démarrage de burnFilm.
    // Ainsi, si on skippe avant la brûlure, crawlAlpha reste à 0 et la description n'apparaît jamais.
    val crawlAlpha = remember(currentIndex) { Animatable(0f) }
    // Avancement du texte (0..1) : il dure la combustion plus le temps de lecture, donc plus que [burnProgress]
    val crawlProgress = remember(currentIndex) { Animatable(0f) }
    var mythicHidden by remember(currentIndex) { mutableStateOf(false) }
    val mythicFall = remember(currentIndex) { Animatable(1f) }
    val mythicShake = remember(currentIndex) { Animatable(0f) }
    var shatterPlaying by remember(currentIndex) { mutableStateOf(false) }
    val shatterAlpha = remember(currentIndex) { Animatable(1f) }
    // Écran noir derrière la pellicule qui brûle (et jusqu'à la chute de la carte) : il cache tout le reste de l'écran
    var mythicBlackout by remember(currentIndex) { mutableStateOf(false) }
    val blackoutAlpha = remember(currentIndex) { Animatable(1f) }
    // Décharge rubis (flash, éclairs rouges, lueur) de la carte mythique révélée : active dès que la carte tombe, puis permanente
    // tant que la carte est affichée
    var mythicAura by remember(currentIndex) { mutableStateOf(false) }
    // Avancement de l'embrasement à l'atterrissage : 0 avant l'impact, 1 une fois terminé (les éclairs et la lueur continuent)
    val surgeProgress = remember(currentIndex) { Animatable(0f) }
    val auraTime = rememberMythicTime(active = currentCardIsMythic, motion = true)
    // 0 = carte masquée par la lumière, 1 = dévoilée : la lumière s'efface au début du dézoom de la pellicule
    val glowReveal = remember(currentIndex) { Animatable(0f) }
    var filmActive by remember(currentIndex, currentCardIsLegendary) { mutableStateOf(currentCardIsLegendary) }
    // Trois appuis rapides pendant la pellicule : on saute directement à la séquence épique
    val skipFilm = remember(currentIndex) { CompletableDeferred<Unit>() }
    var skipTapCount by remember(currentIndex) { mutableIntStateOf(0) }
    var lastSkipTapMs by remember(currentIndex) { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val vibrator = remember(context) { context.getSystemService(Vibrator::class.java) }
    val displayMetrics = LocalContext.current.resources.displayMetrics
    val screenWidthDp = displayMetrics.widthPixels / displayMetrics.density
    val screenHeightDp = displayMetrics.heightPixels / displayMetrics.density
    val reelZoom = screenWidthDp / ReelWidth.value
    // Hauteur de pellicule qui, une fois zoomée, dépasse l'écran en haut et en bas
    val reelExtendedHeight = (screenHeightDp / reelZoom * 1.4f).dp
    // Vrai dès la première frame d'une carte spéciale (et pas seulement quand le LaunchedEffect démarre) : sinon le chrome qui masque
    // une carte légendaire/mythique disparaît une frame, laissant voir la carte vide, avant de revenir
    var isCardRevealAnimating by remember(currentIndex, isSpecialCard) { mutableStateOf(isSpecialCard) }
    val sparkleProgress = remember(currentIndex) { Animatable(0f) }
    val isEpicRevealing = (currentCardIsEpic || (currentCardIsLegendary && legendaryIntro)) && isCardRevealAnimating

    // Cette séquence est volontairement non-interruptible : le skip reprend à sa fin.
    LaunchedEffect(currentIndex, isSpecialCard) {
        isCardRevealAnimating = isSpecialCard
        onAnimationStateChange(isSpecialCard)
        sparkleProgress.snapTo(0f)
        if (currentCardIsLegendary) {
            onImmersiveChange(true)
            try {
            playLegendaryReveal(
                card = pack.slots[currentIndex].card,
                scroller = reelScroller,
                skip = skipFilm,
                filmIn = { filmProgress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) },
                filmOut = { fast ->
                    // Mythique : la pellicule est consumée, la carte disparaît le temps du dézoom puis retombe
                    if (currentCardIsMythic) {
                        mythicHidden = true
                        mythicBlackout = true
                        coroutineScope.launch { crawlAlpha.animateTo(0f, tween(MYTHIC_CRAWL_FADE_MS, easing = LinearEasing)) }
                    }
                    if (currentCardIsMythic) {
                        // L'écran est noir : pas de dézoom visible, la carte doit tomber presque aussitôt après la brûlure
                        glowReveal.snapTo(1f)
                        filmProgress.snapTo(0f)
                    } else {
                        coroutineScope.launch {
                            glowReveal.animateTo(1f, tween(if (fast) 350 else 800, easing = FastOutSlowInEasing))
                        }
                        filmProgress.animateTo(0f, tween(if (fast) 350 else 900, easing = FastOutSlowInEasing))
                    }
                    filmActive = false
                },
                burnFilm = if (currentCardIsMythic) {
                    {
                        mythicBlackout = true
                        // Le texte devient visible maintenant (et seulement maintenant) : si on a sauté la
                        // brûlure, crawlAlpha est resté à 0 et la description n'aura jamais été affichée.
                        crawlAlpha.snapTo(1f)
                        // Crépitement du feu pendant toute la combustion
                        vibrate(vibrator, LegendaryVibration.BURN) { }
                        // Le texte du mythe défile pendant la combustion et continue ensuite le temps de le lire
                        val readMs = (MYTHIC_READ_BASE_MS + MYTHIC_READ_PER_CHAR_MS * (pack.slots[currentIndex].card.mythDescription?.length ?: 0))
                            .coerceIn(MYTHIC_READ_MIN_MS, MYTHIC_READ_MAX_MS)
                        coroutineScope.launch { crawlProgress.animateTo(1f, tween(MYTHIC_BURN_MS + readMs, easing = LinearEasing)) }
                        burnProgress.animateTo(1f, tween(MYTHIC_BURN_MS, easing = LinearEasing))
                        delay(readMs.toLong())
                    }
                } else null,
                playEpic = {
                    if (currentCardIsMythic) {
                        // La carte tombe du haut de l'écran sur le fond noir ; à l'impact, tout l'écran tremble, coup sec et verre qui éclate
                        mythicFall.snapTo(0f)
                        mythicHidden = false
                        mythicAura = true
                        mythicFall.animateTo(1f, tween(MYTHIC_FALL_MS, easing = FastOutLinearInEasing))
                        vibrate(vibrator, LegendaryVibration.IMPACT) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                        shatterPlaying = true
                        coroutineScope.launch { surgeProgress.animateTo(1f, tween(MYTHIC_SURGE_MS, easing = LinearEasing)) }
                        coroutineScope.launch {
                            mythicShake.snapTo(1f)
                            mythicShake.animateTo(0f, tween(MYTHIC_SHAKE_MS, easing = LinearEasing))
                        }
                        delay(MYTHIC_SHATTER_MS - MYTHIC_SHATTER_FADE_MS)
                        // Le fond noir et le verre s'effacent ensemble, la carte reste
                        coroutineScope.launch { blackoutAlpha.animateTo(0f, tween(MYTHIC_SHATTER_FADE_MS, easing = LinearEasing)) }
                        shatterAlpha.animateTo(0f, tween(MYTHIC_SHATTER_FADE_MS, easing = LinearEasing))
                        shatterPlaying = false
                        mythicBlackout = false
                    } else {
                        legendaryIntro = true
                        sparkleProgress.snapTo(0f)
                        sparkleProgress.animateTo(
                            1f,
                            tween(EPIC_REVEAL_DURATION_MS, easing = LinearEasing)
                        )
                        legendaryIntro = false
                    }
                },
                onVibrate = { kind ->
                    vibrate(vibrator, kind) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                },
                onState = { newState -> legendaryState = newState }
            )
            } finally {
                vibrator?.cancel()
                onImmersiveChange(false)
            }
        } else if (isSpecialCard) {
            try {
                // Carte épique : même vibration que la séquence épique d'une légendaire, et même « poc » final
                if (currentCardIsEpic) vibrate(vibrator, LegendaryVibration.EPIC_CARD) { }
                sparkleProgress.animateTo(
                    targetValue = 1f,
                    // La révélation épique gère ses propres courbes à partir d'une progression linéaire
                    animationSpec = if (currentCardIsEpic) {
                        tween(durationMillis = EPIC_REVEAL_DURATION_MS, easing = LinearEasing)
                    } else {
                        tween(durationMillis = 1100, easing = FastOutSlowInEasing)
                    }
                )
            } finally {
                if (currentCardIsEpic) vibrator?.cancel()
            }
        }
        isCardRevealAnimating = false
        onAnimationStateChange(false)
    }

    // Skip global (bouton « PASSER ») : on complète skipFilm pour que playLegendaryReveal saute
    // immédiatement la phase pellicule sans jouer burnFilm ni afficher la description mythique.
    LaunchedEffect(isAutoSkipping) {
        if (isAutoSkipping && currentCardIsLegendary) {
            skipFilm.complete(Unit)
        }
    }

    LaunchedEffect(isAutoSkipping, currentIndex, isCardRevealAnimating) {
        if (isAutoSkipping && !isCardRevealAnimating && currentIndex < pack.slots.size) {
            isEjecting.value = true
            ejectOffsetX.animateTo(
                targetValue = -screenWidth - 100f,
                animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing)
            )
            onCardTapOrSwipe()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                // Tout l'écran tremble à l'impact de la carte mythique, de plus en plus faiblement
                val shake = mythicShake.value
                if (shake > 0f) {
                    val amplitude = shake * shake * 24f * density
                    translationX = sin(shake * 83f) * amplitude
                    translationY = cos(shake * 67f + 1f) * amplitude
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val down = event.changes.any { it.pressed }
                        if (isPointerDown != down) {
                            isPointerDown = down
                            onInteractionChange(down)
                        }
                    }
                }
            }
            .background(if (isPointerDown) Color(0xFF0A090F).copy(alpha = 0.95f) else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // Pendant la pellicule légendaire : 3 appuis rapides = on saute à la séquence épique
                if (isCardRevealAnimating && currentCardIsLegendary && !legendaryIntro) {
                    val now = SystemClock.uptimeMillis()
                    skipTapCount = if (now - lastSkipTapMs <= SKIP_TAP_WINDOW_MS) skipTapCount + 1 else 1
                    lastSkipTapMs = now
                    if (skipTapCount >= 3) skipFilm.complete(Unit)
                    return@clickable
                }
                if (isAutoSkipping || isCardRevealAnimating) return@clickable
                
                // Éjection permise UNIQUEMENT si le paquet est quasiment de face et non en cours d'éjection
                if (abs(dragRotationY.value) < 10f && currentIndex < pack.slots.size) {
                    if (isEjecting.value) return@clickable
                    isEjecting.value = true
                    
                    coroutineScope.launch {
                        dragRotationY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 150f))
                    }
                    
                    val isCurrentCardNew = newCardIds.contains(pack.slots[currentIndex].card.id)
                    val duration = if (isCurrentCardNew) 400 else 100
                    
                    coroutineScope.launch {
                        ejectOffsetX.animateTo(-screenWidth - 100f, tween(duration, easing = FastOutSlowInEasing))
                        onCardTapOrSwipe()
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!isPointerDown && !isCardRevealAnimating) {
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
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(470.dp)
                .fillMaxWidth()
                .padding(vertical = 18.dp)
                .pointerInput(currentIndex) {
                    val velocityTracker = VelocityTracker()
                    detectDragGestures(
                        onDragStart = { 
                            velocityTracker.resetTracking() 
                        },
                        onDragEnd = {
                            val velocity = velocityTracker.calculateVelocity().x
                            
                            // On remet systématiquement le paquet de face dès qu'on relâche
                            coroutineScope.launch {
                                dragRotationY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 150f))
                            }

                            if (abs(velocity) > 800f && currentIndex < pack.slots.size && !isEjecting.value && !isAutoSkipping && !isCardRevealAnimating) {
                                isEjecting.value = true
                                val isCurrentCardNew = newCardIds.contains(pack.slots[currentIndex].card.id)
                                val duration = if (isCurrentCardNew) 400 else 150
                                val targetX = if (velocity > 0) screenWidth + 100f else -screenWidth - 100f
                                
                                coroutineScope.launch {
                                    ejectOffsetX.animateTo(targetX, tween(duration, easing = FastOutSlowInEasing))
                                    onCardTapOrSwipe()
                                }
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                dragRotationY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 150f))
                            }
                        },
                        onDrag = { change, dragAmount ->
                            // Pendant l'animation (pellicule comprise), le paquet ne doit pas bouger
                            if (isAutoSkipping || isCardRevealAnimating) return@detectDragGestures
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            coroutineScope.launch {
                                // Contrôle de la rotation avec le swipe horizontal
                                val newRot = (dragRotationY.value + dragAmount.x * 0.12f).coerceIn(-65f, 65f)
                                dragRotationY.snapTo(newRot)
                            }
                        }
                    )
                }
        ) {
            if (isEpicRevealing) {
                EpicRevealBackdrop(
                    progress = sparkleProgress.value,
                    modifier = Modifier.matchParentSize(),
                    tint = if (currentCardIsLegendary) LegendaryTint else EpicTint,
                )
            }

            // Seulement pendant la phase pellicule : après l'épique, rien ne doit réapparaître puis disparaître d'un coup
            if (currentCardIsLegendary && isCardRevealAnimating && !legendaryIntro && filmActive) {
                legendaryState?.let {
                    LegendaryGoldBackdrop(state = it, modifier = Modifier.matchParentSize())
                }
            }

            // Dessin des cartes : de la plus profonde (lastIndex) à la carte actuelle (currentIndex)
            // (la vidéo de verre cassé est dessinée après, par-dessus)
            // Pendant la révélation épique, seule la carte actuelle est visible (elle tourne sur elle-même)
            val deepestIndex = if (isEpicRevealing) currentIndex else pack.slots.lastIndex
            for (i in deepestIndex downTo currentIndex) {
                val slot = pack.slots[i]
                val depth = i - currentIndex
                val isCurrentPage = (i == currentIndex)

                val isNew = newCardIds.contains(slot.card.id)
                val totalOwned = ownedCounts[slot.card.id] ?: 1
                val palette = slot.card.rarity.toPalette()

                // Calcul des décalages pour reproduire l'effet d'épaisseur de TCG Pocket
                val rotationFraction = dragRotationY.value / 65f
                
                // Quand rotationY < 0 (swipe vers la gauche, on regarde la tranche droite), 
                // les cartes à l'arrière doivent se décaler vers la droite (X positif) pour former un éventail.
                val edgeRevealShiftX = depth * 12f * -rotationFraction
                val depthScale = 1f - (depth * 0.005f)
                val currentEjectX = if (isCurrentPage) ejectOffsetX.value else 0f
                val isEpicCardRevealing = isCurrentPage && isEpicRevealing
                val epicSpin = if (isEpicCardRevealing) epicRevealRotationY(sparkleProgress.value) else 0f
                val epicScale = if (isEpicCardRevealing) epicRevealScale(sparkleProgress.value) else 1f

                // L'état de chaque carte (halo chromé, graine aléatoire, dessin chargé) la suit quand la pile avance :
                // sans clé, il restait attaché à la position et le halo changeait d'aspect en devenant la carte actuelle
                key(i) {
                // Écran noir : au-dessus de la pile et du fond, sous la pellicule et la carte actuelle
                if (isCurrentPage && currentCardIsMythic && mythicBlackout) {
                    Box(
                        Modifier
                            .requiredSize((screenWidthDp * 1.3f).dp, (screenHeightDp * 1.3f).dp)
                            .graphicsLayer { alpha = blackoutAlpha.value }
                            .background(Color.Black)
                    )
                    // Titre et description du mythe (lus dans la base), en texte défilant : visibles par le trou que le feu perce
                    slot.card.mythRecord?.takeIf { it.isNotBlank() }?.let { mythTitle ->
                        MythicCrawl(
                            title = mythTitle,
                            description = slot.card.mythDescription,
                            widthDp = screenWidthDp,
                            progress = { crawlProgress.value },
                            alpha = { crawlAlpha.value },
                            modifier = Modifier.requiredSize(screenWidthDp.dp, screenHeightDp.dp),
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (edgeRevealShiftX + currentEjectX).roundToInt(),
                                y = 0
                            )
                        }
                        .graphicsLayer {
                            val zoom = if (isCurrentPage && currentCardIsLegendary) {
                                1f + (reelZoom - 1f) * filmProgress.value
                            } else 1f
                            // Le zoom se centre sur la bobine (légèrement sous le centre de la carte)
                            transformOrigin = if (zoom > 1f) {
                                TransformOrigin(0.5f, 0.5f + ReelCenterOffsetY.toPx() / size.height)
                            } else TransformOrigin.Center
                            if (isCurrentPage && currentCardIsMythic) {
                                alpha = if (mythicHidden) 0f else 1f
                                // Départ juste au-dessus du bord haut de l'écran (carte entièrement hors champ) : elle apparaît tout de suite
                                translationY = -(1f - mythicFall.value) * (screenHeightDp / 2f + MYTHIC_CARD_HALF_HEIGHT_DP + 20f) * density
                            }
                            rotationY = dragRotationY.value + epicSpin
                            scaleX = depthScale * epicScale * zoom
                            scaleY = depthScale * epicScale * zoom
                            cameraDistance = 25f * density
                        }
                ) {
                    // 1. La tranche de la carte (surépaisseur de la couleur d'accent de la rareté ; noire pour mythique/légendaire)
                    if (abs(dragRotationY.value) > 2f) {
                        // On fait déborder le fond coloré du côté où l'on regarde
                        val edgeProtrusion = if (dragRotationY.value < 0) 3.dp else (-3).dp
                        Box(
                            modifier = Modifier
                                .width(240.dp)
                                .aspectRatio(240f / 436f)
                                .offset(x = edgeProtrusion * abs(rotationFraction))
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (slot.card.rarity.isHiddenRarity()) Color.Black else palette.accent)
                        )
                    }

                    // Aura enflammée de la mythique révélée (flammes et braises dessinées plus bas, devant la carte)
                    val auraSeed = (slot.card.id.hashCode() and 0xFFFF) / 65535f
                    val showAura = isCurrentPage && currentCardIsMythic && mythicAura

                    // Pellicule derrière la carte (visible par la fenêtre de la bobine et au-delà des bords)
                    if (isCurrentPage && filmActive) {
                        LegendaryReelStrip(
                            state = legendaryState ?: LegendaryRevealState(),
                            scroller = reelScroller,
                            progress = { filmProgress.value },
                            extendedHeight = reelExtendedHeight,
                            burn = if (currentCardIsMythic) ({ burnProgress.value }) else null,
                        )
                    }

                    // 2. La carte au format standard
                    if (isEpicCardRevealing && (currentCardIsEpic || currentCardIsLegendary) && epicRevealShowsBack(sparkleProgress.value)) {
                        // Contre-rotation pour que le dos ne soit pas affiché en miroir
                        Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                            CutCardBack(rarity = slot.card.rarity)
                        }
                    } else {
                        val isFilmCard = isCurrentPage && currentCardIsLegendary && filmActive
                        CutCard(
                            card = slot.card,
                            modifier = if (isFilmCard) {
                                // Le cadre de la carte s'efface quand la caméra plonge dans la pellicule, et revient au dézoom
                                Modifier.graphicsLayer { alpha = (1f - filmProgress.value / 0.2f).coerceIn(0f, 1f) }
                            } else Modifier,
                            windowCutout = if (isFilmCard) {
                                { (filmProgress.value / 0.25f).coerceIn(0f, 1f) }
                            } else null,
                            legendary = when {
                                isCurrentPage -> legendaryState
                                // Les légendaires encore dans la pile restent vides, sans lecteur vidéo
                                slot.card.rarity.isHiddenRarity() -> LegendaryRevealState(playVideo = false)
                                else -> null
                            }
                        )
                    }

                    // Embrasement puis décharge rubis de la carte : flash, éclairs rouges, lueur qui pulse (devant la carte)
                    if (showAura) {
                        MythicCardSurge(auraSeed, auraTime, { surgeProgress.value }, Modifier.size(240.dp, 436.dp))
                    }

                    // Lumière qui émane de la carte mythique/légendaire et la rend illisible, jusqu'au début du dézoom
                    if (slot.card.rarity.isHiddenRarity()) {
                        HiddenRarityGlow(
                            seedKey = i,
                            tilt = { dragRotationY.value / 65f },
                            // Cartes de la pile : aura plus discrète pour que leur somme ne fasse pas un fond blanc
                            spillScale = if (isCurrentPage) 1f else 0.6f,
                            alpha = {
                                when {
                                    !isCurrentPage -> 1f
                                    !isCardRevealAnimating -> 0f
                                    // Elle s'ouvre sur la pellicule quand la caméra plonge
                                    filmActive -> (1f - glowSmoothstep(0f, 0.25f, filmProgress.value)) * (1f - glowReveal.value)
                                    // Dévoilée dès le début du dézoom, avant la séquence épique
                                    else -> 1f - glowReveal.value
                                }
                            }
                        )
                    }

                    if (isCurrentPage && isCardRevealAnimating) {
                        if (currentCardIsEpic) {
                            EpicCardFlashOverlay(
                                progress = sparkleProgress.value,
                            )
                        } else if (currentCardIsLegendary && legendaryIntro) {
                            EpicCardFlashOverlay(
                                progress = sparkleProgress.value,
                                tint = LegendaryTint,
                            )
                        } else if (currentCardIsRare) {
                            RareCardShineAnimation(
                                progress = sparkleProgress.value,
                                glowColor = palette.accent,
                            )
                        }
                    }
                    
                    // 3. Le badge d'obtention (affiché uniquement s'il n'y a pas d'interaction, pas d'animation en cours, et seulement pour les nouvelles cartes)
                    if (isCurrentPage && !isPointerDown && !isCardRevealAnimating && isNew) {
                        OwnershipBadge(
                            isNew = true,
                            ownedCount = totalOwned,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 10.dp)
                        )
                    }
                }
                } // key(i)
            }

            // Verre brisé en plein écran à l'impact de la carte mythique (le noir de la vidéo est rendu transparent)
            if (shatterPlaying) {
                LoopingRawVideo(
                    resId = R.raw.mythic_shatter,
                    loop = false,
                    screenBlend = true,
                    alpha = { shatterAlpha.value },
                    modifier = Modifier.requiredSize(screenWidthDp.dp, screenHeightDp.dp),
                )
            }
        }
    }
}


