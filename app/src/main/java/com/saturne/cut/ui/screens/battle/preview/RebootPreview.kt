package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.handFace
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçu de Reboot (360 x 800 dp, thème sombre) : la vraie ouverture de tour en boucle. La main repart dans la pioche carte
 * par carte, puis la nouvelle main arrive. Mode interactif ou appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val HELD_MILLIS = 1200L
private const val AFTER_MILLIS = 1200L

private val previewConfig = BattleConfig()

private fun cards(vararg ids: Pair<Int, String>) = ids.map { (i, id) -> CardInstance(i, RealCardCatalog.card(id)) }

/** Tour 2, la salle du milieu se révèle : le plateau et les images viennent du moteur et du déroulé réels. */
private fun rebootScreens(): List<Pair<BattleUiState, Long>> {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, emptyList(), emptyList()),
        RoomState(1, RoomEffect.REBOOT, false, emptyList(), emptyList()),
        RoomState(2, RoomEffect.DRIVE_IN, false, emptyList(), emptyList()),
    )
    val held = BattleState(
        1, TurnPhase.IDLE,
        PlayerState(
            cards(1 to "batman-forever", 2 to "catwoman", 3 to "joel-schumacher", 4 to "spectre", 5 to "ang-lee"),
            cards(6 to "hulk", 7 to "halle-berry", 8 to "george-clooney", 9 to "batman-robin"), 1,
        ),
        PlayerState(emptyList(), emptyList(), 1), rooms, null, reshuffleSeed = 3L,
    )
    val sink = ListSink()
    val state = BattleEngine.beginTurn(held, previewConfig, sink)
    val frames = CombatSequenceBuilder.buildOpening(held, state, sink.events, previewConfig)
    val ui = toUiState(state, TurnPlan.EMPTY, previewConfig, emptyList())
    val before = ui.copy(hand = held.playerA.hand.map(::handFace), isResolving = true)
    val played = frames.mapIndexed { i, frame ->
        ui.copy(
            rooms = frame.rooms, hand = frame.hand ?: ui.hand, drawnIds = frame.drawn, returningIds = frame.returning,
            isResolving = true, combat = CombatUi(i, frames.size, frame.holdMillis, frame.focusRoom, roomEffect = true),
        ) to frame.holdMillis
    }
    return listOf(before to HELD_MILLIS) + played + (ui to AFTER_MILLIS)
}

@Composable
private fun RebootLoop() {
    val screens = remember { rebootScreens() }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(step) {
        delay(screens[step].second)
        step = (step + 1) % screens.size
    }
    // Le même écran d'une image à l'autre : la main anime le passage, comme en partie
    BattleContent(screens[step].first, BattleActions())
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Reboot, en boucle")
@Composable private fun RebootLoopPreview() = RebootLoop()
