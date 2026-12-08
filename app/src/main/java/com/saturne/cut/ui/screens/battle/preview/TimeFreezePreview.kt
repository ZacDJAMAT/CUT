package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.effects.TIME_FREEZE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TimeFreezeOverlay
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import kotlinx.coroutines.delay

/*
 * Aperçus de Temps figé, aux couleurs de Matrix (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé :
 * la pluie de code tombe, l'onde part de la salle 2 et fige tout sur son passage, les cartes de la salle se couvrent de verre vert.
 * Mode interactif ou appareil. Les aperçus figés montrent l'effet à un instant pour régler couleurs et densité.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = TIME_FREEZE_MILLIS + 1500L
private const val FROZEN_ROOM = 1
private const val ROOM_COUNT = 3

/** Plateau de combat dont la salle du milieu est figée : toutes ses cartes portent le verre vert. */
private fun freezeFrame(run: Int): BattleTestUiState {
    val base = previewCombat()
    val rooms = base.rooms.map { r ->
        if (r.index == FROZEN_ROOM) r.copy(theirSlots = r.theirSlots.map { it?.copy(frozen = true) }, mySlots = r.mySlots.map { it?.copy(frozen = true) }) else r
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, CombatSequenceBuilder.FREEZE_SCENE_MILLIS, focusRoom = FROZEN_ROOM,
            scene = AbilityScene(MythicAbility.TEMPS_FIGE, mine = true, room = FROZEN_ROOM, roomCount = ROOM_COUNT),
        ),
    )
}

@Composable
private fun FreezeLoop() {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, le verre des cartes repart de zéro
    key(run) { BattleContent(freezeFrame(run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Temps figé, en boucle")
@Composable private fun FreezeLoopPreview() = FreezeLoop()

/** Instants figés : la pluie seule (0,25), l'onde naît au centre et éblouit (0,48), tout est figé avec la légende (0,72). */
@Composable
private fun FreezeFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(freezeFrame(0), BattleActions())
    TimeFreezeOverlay(
        centerX = (FROZEN_ROOM + 0.5f) / ROOM_COUNT, halfWidth = 0.5f / ROOM_COUNT, key = null,
        modifier = Modifier.fillMaxSize(), frozenProgress = progress,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Temps figé : la pluie de code")
@Composable private fun FreezeStartPreview() = FreezeFrozen(0.25f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Temps figé : l'onde traverse")
@Composable private fun FreezeMiddlePreview() = FreezeFrozen(0.48f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Temps figé : tout est figé")
@Composable private fun FreezeFrozenPreview() = FreezeFrozen(0.72f)
