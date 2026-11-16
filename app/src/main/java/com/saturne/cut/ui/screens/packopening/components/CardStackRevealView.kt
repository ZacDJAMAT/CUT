package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.screens.packopening.components.animations.EPIC_REVEAL_DURATION_MS
import com.saturne.cut.ui.screens.packopening.components.animations.EpicCardFlashOverlay
import com.saturne.cut.ui.screens.packopening.components.animations.EpicRevealBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealRotationY
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealScale
import com.saturne.cut.ui.screens.packopening.components.animations.epicRevealShowsBack
import com.saturne.cut.ui.screens.packopening.components.animations.RareCardShineAnimation
import com.saturne.cut.ui.theme.toPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CardStackRevealView(
    pack: BoosterPackResult,
    currentIndex: Int,
    isAutoSkipping: Boolean,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onCardTapOrSwipe: () -> Unit,
    onInteractionChange: (Boolean) -> Unit = {},
    onAnimationStateChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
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
    val isSpecialCard = currentCardIsEpic || currentCardIsRare
    var isCardRevealAnimating by remember { mutableStateOf(false) }
    val sparkleProgress = remember(currentIndex) { Animatable(0f) }
    val isEpicRevealing = currentCardIsEpic && isCardRevealAnimating

    // Cette séquence est volontairement non-interruptible : le skip reprend à sa fin.
    LaunchedEffect(currentIndex, isSpecialCard) {
        isCardRevealAnimating = isSpecialCard
        onAnimationStateChange(isSpecialCard)
        sparkleProgress.snapTo(0f)
        if (isSpecialCard) {
            sparkleProgress.animateTo(
                targetValue = 1f,
                // La révélation épique gère ses propres courbes à partir d'une progression linéaire
                animationSpec = if (currentCardIsEpic) {
                    tween(durationMillis = EPIC_REVEAL_DURATION_MS, easing = LinearEasing)
                } else {
                    tween(durationMillis = 1100, easing = FastOutSlowInEasing)
                }
            )
        }
        isCardRevealAnimating = false
        onAnimationStateChange(false)
    }

    LaunchedEffect(isAutoSkipping, currentIndex, isCardRevealAnimating) {
        if (isAutoSkipping && !isCardRevealAnimating && currentIndex < pack.slots.size) {
            isEjecting.value = true
            ejectOffsetX.animateTo(
                targetValue = -screenWidth - 100f,
                animationSpec = tween(durationMillis = 200, easing = androidx.compose.animation.core.FastOutLinearInEasing)
            )
            onCardTapOrSwipe()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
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
                            if (isAutoSkipping) return@detectDragGestures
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
                )
            }

            // Dessin des cartes : de la plus profonde (lastIndex) à la carte actuelle (currentIndex)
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
                            rotationY = dragRotationY.value + epicSpin
                            scaleX = depthScale * epicScale
                            scaleY = depthScale * epicScale
                            cameraDistance = 25f * density
                        }
                ) {
                    // 1. La tranche de la carte (simulée avec une surépaisseur de la couleur d'accent de la rareté)
                    if (abs(dragRotationY.value) > 2f) {
                        // On fait déborder le fond coloré du côté où l'on regarde
                        val edgeProtrusion = if (dragRotationY.value < 0) 3.dp else (-3).dp
                        Box(
                            modifier = Modifier
                                .width(240.dp)
                                .aspectRatio(240f / 436f)
                                .offset(x = edgeProtrusion * abs(rotationFraction))
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent)
                        )
                    }

                    // 2. La carte au format standard
                    if (isEpicCardRevealing && epicRevealShowsBack(sparkleProgress.value)) {
                        // Contre-rotation pour que le dos ne soit pas affiché en miroir
                        Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                            CutCardBack(rarity = slot.card.rarity)
                        }
                    } else {
                        CutCard(
                            card = slot.card
                        )
                    }

                    if (isCurrentPage && isCardRevealAnimating) {
                        if (currentCardIsEpic) {
                            EpicCardFlashOverlay(
                                progress = sparkleProgress.value,
                            )
                        } else if (currentCardIsRare) {
                            RareCardShineAnimation(
                                progress = sparkleProgress.value,
                                glowColor = palette.accent,
                            )
                        }
                    }
                    
                    // 3. Le badge d'obtention (affiché uniquement s'il n'y a pas d'interaction et pas d'animation en cours)
                    if (isCurrentPage && !isPointerDown && !isCardRevealAnimating) {
                        OwnershipBadge(
                            isNew = isNew,
                            ownedCount = totalOwned,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 12.dp, y = (-6).dp)
                        )
                    }
                }
            }
        }
    }
}


