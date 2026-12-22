package com.saturne.cut.ui.screens.battle

import com.saturne.cut.ui.components.battle.effects.CROWN_IMPACT_MILLIS
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.effects.CHAIN_SLAM_MILLIS
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_LAND_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_BOOST_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_SLAM_MS
import com.saturne.cut.ui.components.battle.effects.SATIRE_LAND_MS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_LAND_MS
import com.saturne.cut.ui.components.battle.effects.INFILTRATION_LAND_MS
import com.saturne.cut.ui.components.battle.effects.RACCORD_LAND_MS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_LAND_MS
import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.TurnAct
import com.saturne.cut.ui.components.battle.actTitle
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Secousse de l'écran au claquement du clap : courte, amortie, de faible amplitude. */
private const val CLAP_SHAKE_MS = 350
private const val CLAP_SHAKE_DP = 3.5f
/** Bobine d'acte : projection, brûlure, éclat, titre et règle de l'acte lisibles avant la sortie. */
private const val ACT_REEL_MILLIS = 4500
/** Ticket de tour : descente, arrêt au centre le temps de lire, déchirure, chute en flottant. */
private const val TURN_TICKET_MILLIS = 3000

/** Annonce plein écran au changement de tour : bobine qui brûle pour un acte, ticket sinon. */
internal sealed interface BattleAnnouncement {
    val durationMillis: Int

    /** [title] nomme l'acte, [tagline] dit en une phrase ce qui change dans le jeu. */
    data class Act(val numeral: String, val title: String, val tagline: String) : BattleAnnouncement {
        override val durationMillis = ACT_REEL_MILLIS
    }

    data class Turn(val turn: Int, val maxTurns: Int) : BattleAnnouncement {
        override val durationMillis = TURN_TICKET_MILLIS
    }
}

/** Secousse de l'écran : lue en phase de rendu seulement, elle ne recompose rien. */
internal fun Modifier.clapShake(shake: Animatable<Float, AnimationVector1D>): Modifier = graphicsLayer {
    val progress = shake.value
    if (progress < 1f) {
        val seconds = progress * CLAP_SHAKE_MS / 1000f
        val decay = exp(-7f * seconds)
        val amplitude = CLAP_SHAKE_DP * this.density * decay
        translationX = sin(seconds * 2f * PI.toFloat() * 22f) * amplitude
        translationY = sin(seconds * 2f * PI.toFloat() * 27f + 1f) * amplitude * 0.6f
    }
}

/** Secousse d'un impact de combat : amortie comme celle du clap, mais son amplitude (dp) dépend des dégâts de l'attaque. */
private const val IMPACT_SHAKE_MS = 420
private const val IMPACT_DECAY = 6f
private const val IMPACT_MIN_DP = 2f
private const val IMPACT_MAX_DP = 9f
private const val IMPACT_DP_PER_DAMAGE = 0.3f
/** Embrasement d'une mythique : instant du choc (après la montée du flash) et amplitude de la secousse. */
private const val IGNITE_IMPACT_MILLIS = 120L
private const val IGNITE_SHAKE_DP = 12f
private const val IGNITE_SHAKE_MS = 1100
private const val IGNITE_DECAY = 3.6f
private const val CROWN_SHAKE_DP = 6f
private const val CROWN_SHAKE_MS = 450
private const val CROWN_DECAY = 6f
/** Vibration légère qui suit le choc quand l'onde traverse l'écran : le choc « roule ». */
private const val IGNITE_ECHO_MILLIS = 260L
/** Claquement du cadenas de Porte fermée : amplitude de la secousse (dp). */
private const val SLAM_SHAKE_DP = 7f
/** Sous ce seuil de dégâts, la vibration est légère. */
private const val HEAVY_HIT_DAMAGE = 5

/** Amplitude de secousse (dp) pour une attaque qui inflige [damage] : proportionnelle, bornée. */
internal fun impactShakeDp(damage: Int): Float = (IMPACT_MIN_DP + damage * IMPACT_DP_PER_DAMAGE).coerceAtMost(IMPACT_MAX_DP)

/** Secousse de l'écran à l'impact d'une attaque : lue en phase de rendu, à enrouler après [rememberImpactShake]. */
internal class ImpactShake(val progress: Animatable<Float, AnimationVector1D>) {
    var amplitudeDp by mutableFloatStateOf(0f)
    /** Durée de la secousse et vitesse à laquelle elle s'amortit : une attaque est courte et sèche, un embrasement long et profond. */
    var durationMs by mutableIntStateOf(IMPACT_SHAKE_MS)
    var decay by mutableFloatStateOf(IMPACT_DECAY)
}

internal fun Modifier.impactShake(shake: ImpactShake): Modifier = graphicsLayer {
    val progress = shake.progress.value
    if (progress < 1f) {
        val seconds = progress * shake.durationMs / 1000f
        val amplitude = shake.amplitudeDp * this.density * exp(-shake.decay * seconds)
        translationX = sin(seconds * 2f * PI.toFloat() * 19f) * amplitude
        translationY = sin(seconds * 2f * PI.toFloat() * 24f + 1f) * amplitude * 0.7f
    }
}

/**
 * À chaque image d'attaque du déroulé qui inflige des dégâts : une fois l'onde arrivée, l'écran tremble proportionnellement
 * aux dégâts et le téléphone vibre (court si léger, plus net si lourd). Sans effet si les animations sont réduites.
 */
@Composable
internal fun rememberImpactShake(combat: CombatUi?, motion: Boolean, haptic: HapticFeedback): ImpactShake {
    val shake = remember { ImpactShake(Animatable(1f)) }
    val attacking = combat != null && (combat.attack != RoomAttack.NONE || combat.scene != null) && combat.damage > 0
    val igniting = combat?.ignite == true
    // Porte fermée : le cadenas claque ; Jeu mortel : la carte éclate ; Satire : le donut touche le plateau. Dans les deux cas, un choc net à l'instant voulu
    val slamAt = when (combat?.scene?.ability) {
        MythicAbility.PORTE_FERMEE -> CHAIN_SLAM_MILLIS
        MythicAbility.JEU_MORTEL -> combat.scene.shootMs.toLong()
        MythicAbility.SATIRE -> SATIRE_LAND_MS.toLong()
        // Trucage : la fusée se pose dans la salle d'arrivée (rien ne tremble si la carte reste en place)
        MythicAbility.TRUCAGE -> if (combat.scene.trick?.toRoom != null) TRUCAGE_LAND_MS.toLong() else null
        // Raccord invisible : la carte tirée par la corde se pose dans son siège (rien ne tremble si la salle est pleine)
        MythicAbility.RACCORD_INVISIBLE -> if (combat.scene.trick?.toRoom != null) RACCORD_LAND_MS.toLong() else null
        // Produits dérivés : le premier blister touche son siège (rien ne tremble si la salle est pleine)
        MythicAbility.PRODUITS_DERIVES -> if (combat.scene.spawns.isNotEmpty()) PRODUITS_LAND_MS.toLong() else null
        // Infiltration : le premier Navet touche son siège
        MythicAbility.INFILTRATION -> if (combat.scene.spawns.isNotEmpty()) INFILTRATION_LAND_MS.toLong() else null
        // Cliffhanger : le panneau « À SUIVRE… » claque, ou l'ATK est multipliée
        MythicAbility.CLIFFHANGER -> (if (combat.scene.resume) CLIFFHANGER_BOOST_MS else CLIFFHANGER_SLAM_MS).toLong()
        // Choisis ton histoire : le chemin gardé touche la carte
        MythicAbility.CHOISIS_TON_HISTOIRE -> BANDERSNATCH_LAND_MS.toLong()
        else -> null
    }
    val slamming = slamAt != null
    val crowning = combat?.crown == true
    LaunchedEffect(combat?.index, attacking, igniting, crowning, slamming, motion) {
        if (slamming && motion) {
            // Porte fermée : le cadenas claque, l'écran tressaute et le téléphone vibre
            delay(slamAt)
            shake.amplitudeDp = SLAM_SHAKE_DP
            shake.durationMs = IMPACT_SHAKE_MS
            shake.decay = IMPACT_DECAY
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            shake.progress.snapTo(0f)
            shake.progress.animateTo(1f, tween(IMPACT_SHAKE_MS, easing = LinearEasing))
        } else if (igniting && motion) {
            // Embrasement d'une mythique : le choc part au moment du flash, plus fort qu'une attaque ordinaire
            delay(IGNITE_IMPACT_MILLIS)
            shake.amplitudeDp = IGNITE_SHAKE_DP
            shake.durationMs = IGNITE_SHAKE_MS
            shake.decay = IGNITE_DECAY
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            shake.progress.snapTo(0f)
            // Le choc roule : une vibration légère suit pendant que la secousse s'amortit
            coroutineScope {
                launch {
                    delay(IGNITE_ECHO_MILLIS)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                shake.progress.animateTo(1f, tween(IGNITE_SHAKE_MS, easing = LinearEasing))
            }
        } else if (crowning && motion) {
            // Sacre d'une légendaire : un seul choc au claquement, plus doux et plus court qu'un embrasement
            delay(CROWN_IMPACT_MILLIS.toLong())
            shake.amplitudeDp = CROWN_SHAKE_DP
            shake.durationMs = CROWN_SHAKE_MS
            shake.decay = CROWN_DECAY
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            shake.progress.snapTo(0f)
            shake.progress.animateTo(1f, tween(CROWN_SHAKE_MS, easing = LinearEasing))
        } else if (attacking && motion && combat != null) {
            shake.durationMs = IMPACT_SHAKE_MS
            shake.decay = IMPACT_DECAY
            delay(IMPACT_DELAY_MILLIS)
            shake.amplitudeDp = impactShakeDp(combat.damage)
            haptic.performHapticFeedback(if (combat.damage >= HEAVY_HIT_DAMAGE) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
            shake.progress.snapTo(0f)
            shake.progress.animateTo(1f, tween(IMPACT_SHAKE_MS, easing = LinearEasing))
        }
    }
    return shake
}

/** Relance la secousse à chaque claquement ([clapBurst] s'incrémente). Sans effet si les animations sont réduites. */
@Composable
internal fun rememberClapShake(clapBurst: Int, motion: Boolean): Animatable<Float, AnimationVector1D> {
    val shake = remember { Animatable(1f) }
    LaunchedEffect(clapBurst) {
        if (clapBurst > 0 && motion) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(CLAP_SHAKE_MS, easing = LinearEasing))
        }
    }
    return shake
}

/**
 * Annonce du changement de tour, une fois par tour : l'acte d'abord s'il ouvre (bobine), puis toujours le ticket du tour.
 * [onDone] est appelé quand le tour est annoncé (aussi en mode animations réduites, où il n'y a rien à montrer).
 */
@Composable
internal fun rememberTurnAnnouncement(state: BattleUiState, motion: Boolean, onDone: () -> Unit): BattleAnnouncement? {
    var announcedTurn by rememberSaveable { mutableIntStateOf(-1) }
    var announcedGame by rememberSaveable { mutableIntStateOf(0) }
    var announcement by remember { mutableStateOf<BattleAnnouncement?>(null) }
    LaunchedEffect(state.gameId, state.turn, state.isResolving, state.isFinished) {
        if (state.isResolving || state.isFinished || state.turn < 1) return@LaunchedEffect
        // Partie reprise dans ce tour : il a déjà été annoncé avant la coupure, pas de rejeu
        val resumed = state.online?.resumedTurn == state.turn
        if ((announcedTurn == state.turn && announcedGame == state.gameId) || !motion || resumed) {
            onDone()
            return@LaunchedEffect
        }
        announcedTurn = state.turn
        announcedGame = state.gameId
        try {
            // Une seule coroutine : chaque annonce attend la fin de la précédente, jamais deux en même temps
            for (next in turnAnnouncements(state.actStart, state.act, state.turn, state.maxTurns)) {
                announcement = next
                delay(next.durationMillis.toLong())
            }
        } finally {
            announcement = null
        }
        onDone()
    }
    return announcement
}

/** Bobine d'un acte, titre et phrase issus de [actTitle] (partagés avec le libellé au-dessus du clap). */
private fun actAnnouncement(act: TurnAct): BattleAnnouncement.Act {
    val title = actTitle(act)
    return BattleAnnouncement.Act(title.numeral, title.title, title.tagline)
}

/** Annonces d'un changement de tour, dans l'ordre : l'acte d'abord s'il ouvre, puis toujours le ticket du tour. */
internal fun turnAnnouncements(actStart: Boolean, act: TurnAct, turn: Int, maxTurns: Int): List<BattleAnnouncement> {
    val ticket = BattleAnnouncement.Turn(turn, maxTurns)
    return if (actStart) listOf(actAnnouncement(act), ticket) else listOf(ticket)
}
