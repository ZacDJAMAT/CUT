package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçus de Rushes (360 x 800 dp, thème sombre). « en boucle » : les annonces passent, les deux cartes arrivent, puis le
 * choix attend. En mode
 * interactif ou sur appareil, touchez la carte à garder ; sans toucher, la boucle recommence.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val WAIT_MILLIS = 10_000L

private val previewConfig = BattleConfig()

private fun cards(vararg ids: Pair<Int, String>) = ids.map { (i, id) -> CardInstance(i, RealCardCatalog.card(id)) }

/** Tour 2 : la salle du milieu vient de se révéler, deux cartes de la pioche attendent le choix. */
private fun rushesState(): BattleState {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, emptyList(), emptyList()),
        RoomState(1, RoomEffect.RUSHES, false, emptyList(), emptyList()),
        RoomState(2, RoomEffect.DRIVE_IN, false, emptyList(), emptyList()),
    )
    val held = BattleState(
        1, TurnPhase.IDLE,
        PlayerState(cards(10 to "spectre", 11 to "halle-berry", 12 to "catwoman", 13 to "ang-lee"), cards(1 to "hulk", 2 to "batman-robin"), 1),
        PlayerState(emptyList(), emptyList(), 1), rooms, null,
    )
    return BattleEngine.beginTurn(held, previewConfig)
}

private fun screen(state: BattleState, run: Int) = toUiState(state, TurnPlan.EMPTY, previewConfig, emptyList()).copy(gameId = run)

@Composable
private fun RushesLoop() {
    var run by remember { mutableIntStateOf(0) }
    var state by remember(run) { androidx.compose.runtime.mutableStateOf(rushesState()) }
    var chosen by remember(run) { mutableIntStateOf(0) }
    LaunchedEffect(run, chosen) {
        delay(if (chosen == 0) WAIT_MILLIS else 2000L)
        run++
    }
    key(run) {
        BattleContent(
            screen(state, run),
            BattleActions(onChooseRushes = { id ->
                state = BattleEngine.chooseRushes(state, Side.A, id.toInt())
                chosen++
            }),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Rushes, en boucle")
@Composable private fun RushesLoopPreview() = RushesLoop()
