package com.saturne.cut.ui.components.battle.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.effects.EliminationShatter
import com.saturne.cut.ui.components.battle.effects.FROST_APPEAR_MS
import com.saturne.cut.ui.components.battle.effects.FROST_TOTAL_MS
import com.saturne.cut.ui.components.battle.effects.FrostShield
import com.saturne.cut.ui.components.battle.effects.TIME_FREEZE_CARD_MILLIS
import com.saturne.cut.ui.components.battle.effects.deadlyTotalMs
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Retours visuels posés sur une carte : dégâts, éclair d'impact, givre, élimination, projecteur et bonus qui jaillissent. */
/**
 * Bulle de dégâts : pastille ronde rouge au contour blanc, centrée sur la carte touchée. Elle jaillit avec un petit rebond
 * quand l'onde de choc arrive ([IMPACT_DELAY_MILLIS]) et reste affichée tant que dure l'attaque.
 */
@Composable
internal fun BoxScope.HitNumber(amount: Int, motion: Boolean, sp: Float) {
    val pop = remember(amount) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(amount) {
        if (motion) {
            delay(IMPACT_DELAY_MILLIS)
            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    Box(
        Modifier.align(Alignment.Center)
            .graphicsLayer {
                val s = pop.value
                scaleX = s
                scaleY = s
                alpha = (s * 4f).coerceIn(0f, 1f)
            }
            .size((sp * 2.4f).dp)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFFFF6B5E), BattleColors.PvCritical, Color(0xFF8E1B16))))
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("−$amount", color = Color.White, fontSize = (sp * 1.1f).sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
}

/** Distance (dp) dont une carte déplacée glisse par salle franchie. */
internal const val ENTRY_SLIDE_DP_PER_ROOM = 110

/** Éclair rouge sur une carte qui encaisse des dégâts, juste avant son chiffre « −n ». */
@Composable
internal fun HitFlash(amount: Int, motion: Boolean) {
    val flash = remember(amount) { Animatable(0f) }
    LaunchedEffect(amount) {
        if (motion) {
            delay(IMPACT_DELAY_MILLIS)
            flash.snapTo(0.6f)
            flash.animateTo(0f, tween(450))
        }
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(BattleColors.Mythic.copy(alpha = flash.value)) })
}

/**
 * Temps figé : le bouclier de givre ([FrostShield]) apparaît quand l'onde de gel atteint la carte ([TIME_FREEZE_CARD_MILLIS]),
 * tient, puis se brise en éclats quand le temps reprend. Sans animations : le verre reste intact.
 */
@Composable
internal fun FrostOverlay(motion: Boolean, corner: Dp, seed: Int) {
    val elapsed = remember { Animatable(if (motion) 0f else FROST_APPEAR_MS) }
    LaunchedEffect(Unit) {
        if (motion) {
            delay(TIME_FREEZE_CARD_MILLIS.toLong())
            elapsed.animateTo(FROST_TOTAL_MS, tween(FROST_TOTAL_MS.toInt(), easing = LinearEasing))
        }
    }
    FrostShield({ elapsed.value }, corner, seed)
}

/** Jeu mortel : la carte éclate en pixels au tir du laser ([EliminationShatter]), à l'instant [shootMs] de la scène. */
@Composable
internal fun EliminationOverlay(shootMs: Int, seed: Int, modifier: Modifier) {
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        elapsed.animateTo(deadlyTotalMs(shootMs).toFloat(), tween(deadlyTotalMs(shootMs), easing = LinearEasing))
    }
    EliminationShatter({ elapsed.value }, shootMs, seed, modifier)
}

/** Capacité mythique qui s'active sur cette carte : double cadre rouge qui pulse, pour que l'œil sache où regarder. */
@Composable
internal fun SpotlightHalo(motion: Boolean, corner: Dp, border: Dp) {
    val pulse = if (motion) {
        rememberInfiniteTransition(label = "spotlight").animateFloat(
            initialValue = 0.35f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse), label = "spotlightPulse",
        ).value
    } else 1f
    Box(
        Modifier.fillMaxSize().drawBehind {
            val outer = border.toPx() * 3f
            drawRoundRect(
                color = BattleColors.MythicGlow.copy(alpha = 0.35f * pulse), style = Stroke(outer * 2f),
                cornerRadius = CornerRadius(corner.toPx()),
            )
            drawRoundRect(
                color = BattleColors.Mythic.copy(alpha = pulse), style = Stroke(outer),
                topLeft = Offset(outer / 2f, outer / 2f), size = Size(size.width - outer, size.height - outer),
                cornerRadius = CornerRadius((corner.toPx() - outer / 2f).coerceAtLeast(0f)),
            )
        },
    )
}

/** Bonus donnés par une capacité : pastilles « +n ATK » / « +n PV » qui jaillissent puis montent en s'effaçant. */
@Composable
internal fun BoxScope.BoostNumbers(atk: Int, pv: Int, delayMillis: Int, motion: Boolean, sp: Float) {
    val rise = remember(atk, pv) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(atk, pv) {
        if (motion) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            rise.animateTo(1f, tween(BOOST_RISE_MILLIS, easing = LinearEasing))
        }
    }
    Column(
        Modifier.align(Alignment.Center).graphicsLayer {
            val t = rise.value
            // Jaillit en rebondissant sur le premier quart, puis monte et s'efface sur la fin
            val pop = (t / 0.25f).coerceIn(0f, 1f)
            scaleX = 0.6f + 0.4f * pop; scaleY = scaleX
            translationY = -t * 18.dp.toPx()
            alpha = if (t < 0.7f) pop else (1f - (t - 0.7f) / 0.3f).coerceIn(0f, 1f)
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Mêmes octogones que les stats de la carte (orange ATK, vert PV) : on lit un gain de stat, pas des dégâts
        if (atk != 0) BoostBadge(StatKind.ATK, atk, sp)
        if (pv != 0) BoostBadge(StatKind.PV, pv, sp)
    }
}

private const val BOOST_RISE_MILLIS = 1100

/** Bonus ou malus d'une stat : le [StatBadge] de la carte, « +3 » (chiffre blanc) ou « -3 » (chiffre rouge clair). */
@Composable
private fun BoostBadge(kind: StatKind, amount: Int, sp: Float) {
    StatBadge(kind, amount, size = (sp * 2.2f).dp, plus = amount > 0, textColor = if (amount > 0) Color.White else Color(0xFFFF8A80))
}
