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
import com.saturne.cut.ui.components.battle.effects.DeadlyGameOverlay
import com.saturne.cut.ui.components.battle.effects.deadlyPlan
import com.saturne.cut.ui.components.battle.effects.deadlyTotalMs
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Jeu mortel, aux couleurs de Squid Game (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé : l'écran plonge
 * dans le noir, seule la salle 2 reste éclairée avec ses trois cartes adverses, les symboles tombent au centre, un point laser rouge passe d'une
 * carte à l'autre et tire sur la dernière, qui éclate en pixels. Les aperçus figés montrent le noir et la légende à un instant (le point laser
 * et les symboles, dessinés par la salle, ne se voient que dans la boucle).
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val TARGET_ROOM = 1
private const val FIRST_ROOM = 0
private const val ROOM_COUNT = 3
/** Trois cartes adverses dans la salle visée (sièges 0, 1, 2) : la dernière, le siège 2, est la victime. */
private val PLAN = deadlyPlan(candidates = listOf(0, 1, 2), target = 2, seed = 5)
private val LOOP_MILLIS = deadlyTotalMs(PLAN.shootMs) + 1500L

/** Plateau de combat dont la salle du milieu a trois cartes adverses : la dernière est visée, le point laser les visite. */
private fun deadlyFrame(run: Int, showLaser: Boolean = true, room: Int = TARGET_ROOM): BattleTestUiState {
    val base = previewCombat()
    val rooms = base.rooms.map { r ->
        if (r.index != room) r else r.copy(
            theirSlots = listOf(
                previewFace(id = "d0", title = "Hulk", atk = 2, pv = 3),
                previewFace(id = "d1", title = "Spectre", atk = 3, pv = 4),
                previewFace(id = "d2", title = "Suicide Squad", atk = 4, pv = 2).copy(eliminatedAtMs = if (showLaser) PLAN.shootMs else 0),
                null,
            ),
            deadly = if (showLaser) PLAN else null,
        )
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, deadlyTotalMs(PLAN.shootMs).toLong(), focusRoom = room,
            scene = AbilityScene(MythicAbility.JEU_MORTEL, mine = true, room = room, roomCount = ROOM_COUNT, shootMs = PLAN.shootMs),
        ),
    )
}

@Composable
private fun DeadlyLoop(room: Int = TARGET_ROOM) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, le laser et la carte repartent de zéro
    key(run) { BattleContent(deadlyFrame(run, room = room), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Jeu mortel, en boucle")
@Composable private fun DeadlyLoopPreview() = DeadlyLoop()

/** Même effet sur la salle 1 (celle de gauche) : le noir vert couvre les deux autres salles, le laser visite ses trois cartes adverses. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Jeu mortel sur la salle 1, en boucle")
@Composable private fun DeadlyFirstRoomLoopPreview() = DeadlyLoop(FIRST_ROOM)

/** Instants figés du noir et de la légende : le noir installé (0,3), la légende après le tir (0,72). */
@Composable
private fun DeadlyFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(deadlyFrame(0, showLaser = false), BattleActions())
    DeadlyGameOverlay(
        centerX = (TARGET_ROOM + 0.5f) / ROOM_COUNT, halfWidth = 0.5f / ROOM_COUNT, mine = true, shootMs = PLAN.shootMs, key = null,
        modifier = Modifier.fillMaxSize(), frozenProgress = progress,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Jeu mortel : la salle seule dans le noir")
@Composable private fun DeadlyDarkPreview() = DeadlyFrozen(0.3f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Jeu mortel : la légende")
@Composable private fun DeadlyCaptionPreview() = DeadlyFrozen(0.72f)
