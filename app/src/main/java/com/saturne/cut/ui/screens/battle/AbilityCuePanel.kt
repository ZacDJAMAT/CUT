package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.CardSize
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Délai avant la première puce, puis entre deux puces : les effets se lisent l'un après l'autre. */
private const val CHIP_FIRST_DELAY_MILLIS = 500L
private const val CHIP_STEP_MILLIS = 220L
/** Écran assez haut pour la carte en grand format (sinon taille main). */
private const val TALL_SCREEN_DP = 700

/**
 * Annonce d'une capacité mythique : panneau au centre de l'écran sur un voile sombre, le temps de la lire.
 * Garde la dernière capacité affichée pour que le panneau puisse se retirer en fondu au lieu de disparaître d'un coup.
 */
@Composable
internal fun AbilityCueHost(cue: AbilityCueUi?, modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    var last by remember { mutableStateOf(cue) }
    SideEffect { if (cue != null) last = cue }
    AnimatedVisibility(
        visible = cue != null,
        modifier = modifier,
        enter = if (motion) fadeIn(tween(240)) + scaleIn(tween(300), initialScale = 0.88f) else EnterTransition.None,
        exit = if (motion) fadeOut(tween(220)) else ExitTransition.None,
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xB3120505)), contentAlignment = Alignment.Center) {
            (cue ?: last)?.let { AbilityCuePanel(it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AbilityCuePanel(cue: AbilityCueUi) {
    val motion = rememberMotionEnabled()
    // La carte arrive en rebondissant, puis les puces d'effets se posent une à une
    val pop = remember(cue) { Animatable(if (motion) 0.6f else 1f) }
    LaunchedEffect(cue) { if (motion) pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    val description = remember(cue) {
        buildString {
            append(if (cue.mine) "Votre capacité" else "Capacité adverse").append(" : ").append(cue.card.title).append(", ").append(cue.abilityName)
            append(". ").append(cue.abilityText)
            if (cue.chips.isNotEmpty()) append(" Effets : ").append(cue.chips.joinToString(", ") { it.text })
        }
    }
    val shape = RoundedCornerShape(20.dp)
    val tall = LocalConfiguration.current.screenHeightDp >= TALL_SCREEN_DP
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = description; liveRegion = LiveRegionMode.Polite }
            .background(Brush.verticalGradient(listOf(Color(0xFF3A1210), Color(0xFF1B0807))), shape)
            .border(2.dp, Brush.verticalGradient(listOf(BattleColors.MythicGlow, BattleColors.MythicDeep)), shape)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            if (cue.mine) "CAPACITÉ MYTHIQUE" else "CAPACITÉ MYTHIQUE ADVERSE",
            color = BattleColors.MythicGlow, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp, maxLines = 1,
        )
        BattleCard(
            cue.card.copy(boostAtk = 0, boostPv = 0, hitAmount = 0, spotlight = false),
            if (tall) CardSize.DETAIL else CardSize.HAND,
            Modifier.padding(vertical = 8.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
        Text(
            cue.abilityName, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            lineHeight = 30.sp,
        )
        Text(
            cue.abilityText, color = BattleColors.MythicPale, fontSize = 14.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
        )
        if (cue.chips.isNotEmpty()) FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            cue.chips.forEachIndexed { index, chip -> EffectChip(chip, delayMillis = CHIP_FIRST_DELAY_MILLIS + index * CHIP_STEP_MILLIS, motion) }
        }
    }
}

/** Puce d'effet : remplie de rouge quand elle donne quelque chose, cerclée de rouge quand elle retire. Entre en grossissant. */
@Composable
private fun EffectChip(chip: AbilityChip, delayMillis: Long, motion: Boolean) {
    val shown = remember(chip) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(chip) {
        if (motion) {
            delay(delayMillis.milliseconds)
            shown.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    val shape = RoundedCornerShape(50)
    Text(
        chip.text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
        modifier = Modifier
            .graphicsLayer { scaleX = shown.value; scaleY = shown.value; alpha = (shown.value * 3f).coerceIn(0f, 1f) }
            .height(30.dp)
            .background(
                if (chip.positive) Brush.horizontalGradient(listOf(BattleColors.MythicDeep, BattleColors.Mythic))
                else Brush.horizontalGradient(listOf(Color(0x99000000), Color(0x99000000))),
                shape,
            )
            .border(1.dp, if (chip.positive) BattleColors.MythicPale else BattleColors.Mythic, shape)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    )
}
