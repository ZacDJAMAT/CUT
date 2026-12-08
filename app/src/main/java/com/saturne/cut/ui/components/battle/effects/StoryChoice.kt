package com.saturne.cut.ui.components.battle.effects

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.ui.components.battle.StatBadge
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * « Choisis ton histoire » (Black Mirror: Bandersnatch), à l'image du film : un panneau noir monte du bas de l'écran, une fine barre blanche au sommet
 * se resserre vers son centre pendant [STORY_CHOICE_SECONDS] secondes, et deux boutons au contour blanc se partagent la largeur. À gauche les PV (le choix
 * par défaut, pris si le temps s'écoule), à droite l'ATK ; chaque bouton montre le badge de la statistique avec le bonus, sans texte. Toucher un bouton le remplit en
 * blanc et verrouille le choix, le panneau redescend [STORY_CHOICE_LOCK_MS] ms plus tard.
 */
const val STORY_CHOICE_SECONDS = 10
const val STORY_CHOICE_LOCK_MS = 400L
private const val SLIDE_MS = 300
private const val TIMER_BAR_DP = 4

/** Bonus que Bandersnatch donne, affiché sur les badges. */
const val STORY_CHOICE_BONUS = MythicValues.BANDERSNATCH_BONUS

/**
 * Calque du choix, plein écran : un voile léger qui retient les touchers, et le panneau en bas. [onChoose] est appelé une fois, après le verrouillage.
 * [title] : titre de la carte, lu par les lecteurs d'écran. [frozenRemaining] (0 à 1, temps restant) et [startPicked] figent l'état pour les aperçus.
 */
@Composable
internal fun StoryChoiceLayer(
    title: String, onChoose: (StatChoice) -> Unit, modifier: Modifier = Modifier,
    frozenRemaining: Float? = null, startPicked: StatChoice? = null,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            // Le choix est modal : aucun toucher n'atteint le plateau tant qu'il n'est pas fait
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .semantics { contentDescription = "Choisis ton histoire : $title" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        StoryChoicePanel(onChoose, frozenRemaining = frozenRemaining, startPicked = startPicked)
    }
}

@Composable
internal fun StoryChoicePanel(
    onChoose: (StatChoice) -> Unit, modifier: Modifier = Modifier, frozenRemaining: Float? = null, startPicked: StatChoice? = null,
) {
    val motion = rememberMotionEnabled()
    val live = frozenRemaining == null
    var picked by remember { mutableStateOf(startPicked) }
    val remaining = remember { Animatable(frozenRemaining ?: 1f) }
    val slide = remember { Animatable(if (motion && live) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion && live) slide.animateTo(1f, tween(SLIDE_MS, easing = FastOutSlowInEasing)) }
    // Le temps s'écoule ; à zéro, le film choisit pour vous (les PV, à gauche)
    LaunchedEffect(Unit) {
        if (!live) return@LaunchedEffect
        remaining.animateTo(0f, tween(STORY_CHOICE_SECONDS * 1000, easing = LinearEasing))
        if (picked == null) picked = StatChoice.PV
    }
    // Choix verrouillé : la barre s'arrête, le panneau reste le temps de voir le bouton se remplir, puis il redescend
    LaunchedEffect(picked) {
        val choice = picked ?: return@LaunchedEffect
        if (!live) return@LaunchedEffect
        remaining.stop()
        delay(STORY_CHOICE_LOCK_MS)
        onChoose(choice)
    }
    val secondsLeft by remember { derivedStateOf { ceil(remaining.value * STORY_CHOICE_SECONDS).toInt() } }
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = (1f - slide.value) * size.height }
            .background(Color.Black),
    ) {
        // Barre de temps : un liseré blanc qui se resserre vers le centre
        Box(
            Modifier.fillMaxWidth().height(TIMER_BAR_DP.dp).drawBehind {
                val w = size.width * remaining.value
                drawRect(Color.White, Offset((size.width - w) / 2f, 0f), Size(w, size.height))
            },
        )
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoryChoiceButton(StatKind.PV, picked, Modifier.weight(1f)) { if (picked == null) picked = StatChoice.PV }
            StoryChoiceButton(StatKind.ATK, picked, Modifier.weight(1f)) { if (picked == null) picked = StatChoice.ATK }
        }
        // Animations réduites : un compte à rebours en chiffres remplace le mouvement de la barre
        if (!motion) {
            Text(
                "$secondsLeft s", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).navigationBarsPadding(),
            )
        }
    }
}

/** Un des deux boutons du choix : touchable tant que rien n'est choisi, rempli en blanc une fois choisi, éteint si l'autre l'a été. */
@Composable
private fun StoryChoiceButton(kind: StatKind, picked: StatChoice?, modifier: Modifier, onClick: () -> Unit) {
    val mine = if (kind == StatKind.ATK) StatChoice.ATK else StatChoice.PV
    StoryChoiceButtonFace(
        kind, chosen = picked == mine, dimmed = picked != null && picked != mine,
        modifier = modifier.clickable(
            enabled = picked == null, role = Role.Button,
            onClickLabel = if (kind == StatKind.ATK) "Choisir plus $STORY_CHOICE_BONUS d'attaque" else "Choisir plus $STORY_CHOICE_BONUS de points de vie",
            onClick = onClick,
        ),
    )
}

/** Le dessin d'un bouton du choix (sans toucher), repris par l'animation de révélation. */
@Composable
internal fun StoryChoiceButtonFace(kind: StatKind, chosen: Boolean, dimmed: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier
            .height(84.dp)
            .alpha(if (dimmed) 0.4f else 1f)
            .clip(shape)
            .background(if (chosen) Color.White else Color.Transparent)
            .border(1.5.dp, Color.White, shape),
        contentAlignment = Alignment.Center,
    ) {
        StatBadge(kind, STORY_CHOICE_BONUS, plus = true, size = 48.dp)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 240, name = "Choix : en attente")
@Composable
private fun StoryChoiceWaitingPreview() = StoryChoicePanel(onChoose = {}, frozenRemaining = 0.6f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 240, name = "Choix : ATK touchée")
@Composable
private fun StoryChoicePickedPreview() = StoryChoicePanel(onChoose = {}, frozenRemaining = 0.35f, startPicked = StatChoice.ATK)
