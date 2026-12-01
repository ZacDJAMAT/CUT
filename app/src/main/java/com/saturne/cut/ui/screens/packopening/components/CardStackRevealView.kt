package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.components.battle.rememberMythicTime
import com.saturne.cut.ui.screens.packopening.components.animations.EpicRevealBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.EpicTint
import com.saturne.cut.ui.screens.packopening.components.animations.LegendaryTint
import com.saturne.cut.ui.screens.packopening.components.animations.easeOutCubic
import com.saturne.cut.ui.screens.packopening.components.animations.lerpFloat
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryGoldBackdrop
import com.saturne.cut.ui.screens.packopening.components.reveal.CardRevealController
import com.saturne.cut.ui.screens.packopening.components.reveal.MythicShatter
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundTarget
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealCardBackdrop
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealScene
import com.saturne.cut.ui.screens.packopening.components.reveal.ReportRevealBackground
import com.saturne.cut.ui.screens.packopening.components.reveal.StackCard
import com.saturne.cut.ui.screens.packopening.components.reveal.StackInteractions
import com.saturne.cut.ui.screens.packopening.components.reveal.StackTilt
import com.saturne.cut.ui.screens.packopening.components.reveal.currentRevealMetrics
import com.saturne.cut.ui.screens.packopening.components.reveal.detectStackDrags
import com.saturne.cut.ui.screens.packopening.components.reveal.isHiddenRarity
import com.saturne.cut.ui.screens.packopening.components.reveal.mythicImpactShake
import com.saturne.cut.ui.screens.packopening.components.reveal.onPressedChange
import com.saturne.cut.ui.screens.packopening.components.reveal.play
import com.saturne.cut.ui.screens.packopening.components.reveal.rememberCardBackdropUrl
import com.saturne.cut.ui.screens.packopening.components.reveal.rememberRevealHaptics
import com.saturne.cut.ui.theme.toPalette

/**
 * La pile sort par l'ouverture du sachet et monte au centre en grossissant légèrement, pendant que le corps descend :
 * elle part assez bas pour être cachée derrière le corps (dessiné par-dessus), puis en émerge par le haut.
 */
private const val STACK_ENTRANCE_MS = 300
private const val STACK_ENTRANCE_START_SCALE = 0.92f
/** Départ de la montée, en fraction de la hauteur de la pile sous sa position finale. */
private const val STACK_ENTRANCE_RISE_FRACTION = 0.6f

/**
 * Pile des cartes du pack, effeuillée une à une (appui ou glissement), avec la révélation propre à la rareté de la carte du dessus.
 *
 * @param animateEntrance vrai si la pile doit monter du sachet ouvert ; faux si l'ouverture a été passée.
 * @param onBackgroundChange fond plein écran à afficher derrière la pile, dessiné par l'écran racine.
 */
@Composable
internal fun CardStackRevealView(
    pack: BoosterPackResult,
    currentIndex: Int,
    isAutoSkipping: Boolean,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    animateEntrance: Boolean,
    onCardTapOrSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    onInteractionChange: (Boolean) -> Unit = {},
    onAnimationStateChange: (Boolean) -> Unit = {},
    onBackgroundChange: (RevealBackgroundTarget) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val tilt = remember { StackTilt() }
    val currentCard = pack.cards.getOrNull(currentIndex)
    val controller = remember(currentIndex, currentCard) { CardRevealController(currentCard, scope) }
    var isPointerDown by remember { mutableStateOf(false) }
    val haptics = rememberRevealHaptics()
    val metrics = currentRevealMetrics()
    val entrance = rememberStackEntrance(animateEntrance)
    val scene = RevealScene(currentIndex, controller, tilt, metrics, rememberMythicTime(active = controller.isMythic, motion = true))

    LaunchedEffect(controller) {
        // La première carte ne se révèle qu'une fois sortie du sachet ; sans attente si l'ouverture a été passée
        if (entrance.value < 1f) entrance.animateTo(1f, tween(STACK_ENTRANCE_MS, easing = LinearEasing))
        controller.play(haptics, onAnimationStateChange)
    }
    // Skip global (bouton « PASSER ») : la pellicule est sautée immédiatement, sans brûlure ni description mythique
    LaunchedEffect(isAutoSkipping) {
        if (isAutoSkipping) controller.legendary?.skip?.complete(Unit)
    }
    LaunchedEffect(isAutoSkipping, currentIndex, controller.isAnimating) {
        if (isAutoSkipping && !controller.isAnimating && currentIndex < pack.cards.size) {
            controller.ejection.autoEject(metrics.widthPx, onCardTapOrSwipe)
        }
    }

    ReportRevealBackground(pack, currentIndex, controller, isAutoSkipping, onBackgroundChange)

    val interactions = StackInteractions(
        pack, currentIndex, controller, tilt, scope, metrics.widthPx, newCardIds, isAutoSkipping, onCardTapOrSwipe
    )
    // Image de fond d'une légendaire ou d'une mythique : une fois sa révélation terminée, jamais pendant le saut automatique
    val backdropUrl = rememberCardBackdropUrl(currentCard)
    val revealed = currentCard?.rarity?.isHiddenRarity() == true && !controller.isAnimating && !isAutoSkipping
    val showBackdrop = revealed && backdropUrl != null
    Box(modifier = modifier.fillMaxSize()) {
        RevealCardBackdrop(url = backdropUrl, visible = showBackdrop)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mythicImpactShake { controller.mythic?.shake?.value ?: 0f }
                .onPressedChange(isPressed = { isPointerDown }) { down ->
                    isPointerDown = down
                    onInteractionChange(down)
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = interactions::onTap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!isPointerDown && !controller.isAnimating) RevealProgressDots(pack, currentIndex) else Spacer(Modifier.height(10.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(470.dp)
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
                    .graphicsLayer {
                        val rise = easeOutCubic(entrance.value)
                        translationY = (1f - rise) * size.height * STACK_ENTRANCE_RISE_FRACTION
                        scaleX = lerpFloat(STACK_ENTRANCE_START_SCALE, 1f, rise)
                        scaleY = scaleX
                    }
                    .pointerInput(currentIndex) { detectStackDrags(interactions) }
            ) {
                RevealBackdrops(controller)
                // Des cartes les plus profondes à la carte actuelle ; pendant la révélation épique, seule la carte actuelle est visible
                val deepestIndex = if (controller.isEpicRevealing) currentIndex else pack.cards.lastIndex
                for (i in deepestIndex downTo currentIndex) {
                    val card = pack.cards[i]
                    // L'état de chaque carte (halo chromé, graine aléatoire, dessin chargé) la suit quand la pile avance :
                    // sans clé, il restait attaché à la position et le halo changeait d'aspect en devenant la carte actuelle
                    key(i) {
                        StackCard(
                            card = card,
                            index = i,
                            scene = scene,
                            isNew = card.id in newCardIds,
                            ownedCount = ownedCounts[card.id] ?: 1,
                            isPointerDown = isPointerDown,
                        )
                    }
                }
                // Dessinée par-dessus la pile
                controller.mythic?.takeIf { it.shatterPlaying }?.let { MythicShatter(it, metrics) }
            }
        }
    }
}

/**
 * Progression linéaire (0..1) de l'entrée de la pile : 0 si elle doit monter du sachet ouvert, 1 si l'ouverture a été
 * passée. Jouée avant la révélation de la première carte (voir `LaunchedEffect(controller)`), l'accélération au dessin.
 */
@Composable
private fun rememberStackEntrance(animate: Boolean): Animatable<Float, AnimationVector1D> =
    remember { Animatable(if (animate) 0f else 1f) }

/** Fond de la séquence épique (violet, ou doré pour une légendaire) puis décor doré pendant la pellicule. */
@Composable
private fun BoxScope.RevealBackdrops(controller: CardRevealController) {
    if (controller.isEpicRevealing) {
        EpicRevealBackdrop(
            progress = controller.sparkleProgress.value,
            modifier = Modifier.matchParentSize(),
            tint = if (controller.isLegendary) LegendaryTint else EpicTint,
        )
    }
    // Seulement pendant la phase pellicule : après l'épique, rien ne doit réapparaître puis disparaître d'un coup
    val film = controller.legendary
    if (film != null && controller.isAnimating && !film.intro && film.filmActive) {
        LegendaryGoldBackdrop(state = film.revealState, modifier = Modifier.matchParentSize())
    }
}

/** Une pastille par carte : couleur de sa rareté une fois révélée, plus grande pour la carte actuelle. */
@Composable
private fun RevealProgressDots(pack: BoosterPackResult, currentIndex: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        pack.cards.forEachIndexed { index, card ->
            val dotColor = if (index <= currentIndex) card.rarity.toPalette().accent else Color.White.copy(alpha = 0.2f)
            Box(
                modifier = Modifier
                    .size(if (index == currentIndex) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}
