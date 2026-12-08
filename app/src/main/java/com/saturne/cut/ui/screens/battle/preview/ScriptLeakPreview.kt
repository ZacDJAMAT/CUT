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
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçus de Fuite de Scénario (360 x 800 dp, thème sombre). « en boucle » : la salle du milieu se révèle, la main adverse
 * arrive du haut à droite, puis l'adversaire pioche une carte. Mode interactif ou appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private val previewConfig = BattleConfig()
private val OpponentCards = listOf("spectre", "halle-berry", "green-lantern", "joel-schumacher", "suicide-squad", "catwoman")

private fun card(instanceId: Int, id: String) = CardInstance(instanceId, RealCardCatalog.card(id))

/** [opponent] : nombre de cartes en main adverse ; [revealed] : la Fuite de Scénario agit. */
private fun leakScreen(opponent: Int, revealed: Boolean, run: Int = 0): BattleUiState {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, listOf(SeatedCard(card(0, "hulk"))), listOf(SeatedCard(card(30, "green-lantern")))),
        RoomState(1, RoomEffect.SCRIPT_LEAK, revealed, emptyList(), emptyList()),
        RoomState(2, RoomEffect.DRIVE_IN, false, emptyList(), emptyList()),
    )
    val mine = listOf(card(1, "batman-forever"), card(2, "george-clooney"), card(3, "ang-lee"), card(4, "batman-robin"))
    val theirs = OpponentCards.take(opponent).mapIndexed { i, id -> card(100 + i, id) }
    val state = BattleState(2, TurnPhase.PLANNING, PlayerState(emptyList(), mine, 2), PlayerState(emptyList(), theirs, 2), rooms, null)
    return toUiState(state, TurnPlan.EMPTY, previewConfig, emptyList()).copy(gameId = run)
}

@Composable
private fun LeakLoop() {
    var step by remember { mutableIntStateOf(0) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1200)
            step = 1
            delay(2600)
            step = 2
            delay(2200)
            step = 0
            run++
        }
    }
    // key(run) : chaque boucle repart d'un écran neuf, main adverse secrète
    key(run) { BattleContent(leakScreen(if (step == 2) 6 else 5, revealed = step > 0, run = run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Fuite de Scénario, en boucle")
@Composable private fun LeakLoopPreview() = LeakLoop()

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Fuite de Scénario : main adverse")
@Composable private fun LeakShownPreview() = BattleContent(leakScreen(6, revealed = true), BattleActions())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Fuite de Scénario : petit écran")
@Composable private fun LeakSmallPreview() = BattleContent(leakScreen(6, revealed = true), BattleActions())
