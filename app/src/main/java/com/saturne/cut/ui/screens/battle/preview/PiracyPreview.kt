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
 * Aperçus de Piratage (360 x 800 dp, thème sombre). « en boucle » : la vraie ouverture de tour, la salle du milieu se révèle
 * et les deux cartes les plus chères changent de main. Mode interactif ou appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val HELD_MILLIS = 1200L
private const val AFTER_MILLIS = 1500L

private val previewConfig = BattleConfig()

private fun cards(vararg ids: Pair<Int, String>) = ids.map { (i, id) -> CardInstance(i, RealCardCatalog.card(id)) }

/** Avant l'échange, l'image de l'échange puis l'état d'après, avec leur durée. */
private fun piracyScreens(run: Int): List<Pair<BattleUiState, Long>> {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, emptyList(), emptyList()),
        RoomState(1, RoomEffect.PIRACY, false, emptyList(), emptyList()),
        RoomState(2, RoomEffect.DRIVE_IN, false, emptyList(), emptyList()),
    )
    val held = BattleState(
        1, TurnPhase.IDLE,
        PlayerState(emptyList(), cards(1 to "hulk", 2 to "spectre", 3 to "halle-berry", 4 to "batman-robin"), 1),
        PlayerState(emptyList(), cards(12 to "catwoman", 13 to "suicide-squad", 14 to "joel-schumacher"), 1),
        rooms, null,
    )
    val sink = ListSink()
    val state = BattleEngine.beginTurn(held, previewConfig, sink)
    val frame = CombatSequenceBuilder.buildOpening(held, state, sink.events, previewConfig).single()
    val ui = toUiState(state, TurnPlan.EMPTY, previewConfig, emptyList()).copy(gameId = run)
    val before = ui.copy(hand = held.playerA.hand.map(::handFace), isResolving = true)
    val exchange = ui.copy(
        rooms = frame.rooms, hand = frame.hand ?: ui.hand, isResolving = true,
        combat = CombatUi(0, 1, frame.holdMillis, frame.focusRoom, roomEffect = true, piracy = frame.piracy),
    )
    return listOf(before to HELD_MILLIS, exchange to frame.holdMillis, ui to AFTER_MILLIS)
}

@Composable
private fun PiracyLoop() {
    var run by remember { mutableIntStateOf(0) }
    var step by remember { mutableIntStateOf(0) }
    val screens = remember(run) { piracyScreens(run) }
    LaunchedEffect(run, step) {
        delay(screens[step].second)
        if (step == screens.lastIndex) {
            step = 0
            run++
        } else step++
    }
    // Le même écran d'une image à l'autre, comme en partie ; un écran neuf à chaque boucle
    key(run) { BattleContent(screens[step].first, BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Piratage, en boucle")
@Composable private fun PiracyLoopPreview() = PiracyLoop()

/** Les deux cartes côte à côte : à gauche ce que vous perdez, à droite ce que vous gagnez. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Piratage : côte à côte")
@Composable private fun PiracySidePreview() = BattleContent(piracyScreens(0)[1].first, BattleActions(), scenePreviewProgress = 0.45f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Piratage : le croisement")
@Composable private fun PiracyCrossPreview() = BattleContent(piracyScreens(0)[1].first, BattleActions(), scenePreviewProgress = 0.82f)
