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
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import com.saturne.cut.ui.screens.battle.sequence.REMAKE_FRAME_MILLIS
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçus de Remake (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé : une aura dorée s'éveille autour de la
 * carte flop de chaque camp, le clap claque dans un flash aveuglant, le tampon s'arrache et les PV remontent. Mode interactif ou appareil. Les
 * aperçus figés montrent l'animation à un instant pour régler le dessin.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = REMAKE_FRAME_MILLIS + 1500L

private val previewConfig = BattleConfig()

private fun seat(instanceId: Int, id: String, floppedTurn: Int = 0): SeatedCard {
    val card = CardInstance(instanceId, RealCardCatalog.card(id))
    val pv = (card.def as? FilmDef)?.pv ?: 0
    return if (floppedTurn == 0) SeatedCard(card) else SeatedCard(card, damage = pv, flopped = true, floppedTurn = floppedTurn)
}

/** Ouverture du tour 5 avec un flop par camp dans la salle du milieu : le plateau et l'image viennent du moteur et du déroulé réels. */
private fun remakeFrame(run: Int, frozenAtMs: Int? = null): BattleUiState {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, listOf(seat(0, "hulk")), listOf(seat(12, "green-lantern"))),
        RoomState(
            1, RoomEffect.REMAKE, true,
            listOf(seat(2, "batman-forever"), seat(1, "catwoman", floppedTurn = 3), seat(4, "joel-schumacher")),
            listOf(seat(13, "suicide-squad", floppedTurn = 4), seat(14, "spectre")),
        ),
        RoomState(2, RoomEffect.DRIVE_IN, true, listOf(seat(5, "jurassic-world-fallen-kingdom")), emptyList()),
    )
    val held = BattleState(4, TurnPhase.IDLE, PlayerState(emptyList(), emptyList(), 4), PlayerState(emptyList(), emptyList(), 4), rooms, null)
    val sink = ListSink()
    val state = BattleEngine.beginTurn(held, previewConfig, sink)
    val frame = CombatSequenceBuilder.buildOpening(held, state, sink.events, previewConfig).single()
    val shownRooms = if (frozenAtMs == null) frame.rooms else {
        frame.rooms.map { it.copy(remake = it.remake?.copy(frozenAtMs = frozenAtMs)) }
    }
    return toUiState(state, TurnPlan.EMPTY, previewConfig, emptyList()).copy(
        rooms = shownRooms, isResolving = true,
        combat = CombatUi(run, 1, frame.holdMillis, frame.focusRoom, roomEffect = true),
    )
}

@Composable
private fun RemakeLoop() {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les cartes repartent flop
    key(run) { BattleContent(remakeFrame(run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Remake, en boucle")
@Composable private fun RemakeLoopPreview() = RemakeLoop()

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Remake : aura et clap")
@Composable private fun RemakeAuraPreview() = BattleContent(remakeFrame(0, frozenAtMs = 580), BattleActions())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Remake : le flash")
@Composable private fun RemakeSlamPreview() = BattleContent(remakeFrame(0, frozenAtMs = 870), BattleActions())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Remake : le tampon s'arrache")
@Composable private fun RemakeStampPreview() = BattleContent(remakeFrame(0, frozenAtMs = 1760), BattleActions())
