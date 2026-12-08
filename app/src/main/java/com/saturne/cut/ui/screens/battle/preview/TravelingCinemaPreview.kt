package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçus de Cinéma Ambulant (360 x 800 dp, thème sombre). « en boucle » : au tour 4 les cartes de la salle du milieu
 * flottent, deux déplacements se préparent, puis à la révélation les cartes des deux camps volent vers leur nouvelle salle.
 * Mode interactif ou appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private val previewConfig = BattleConfig()

private fun seat(instanceId: Int, id: String) = SeatedCard(CardInstance(instanceId, RealCardCatalog.card(id)))

private fun travelState(): BattleState {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, listOf(seat(0, "hulk")), listOf(seat(12, "green-lantern"))),
        RoomState(
            1, RoomEffect.TRAVELING_CINEMA, true,
            listOf(seat(1, "batman-forever"), seat(2, "catwoman"), seat(3, "joel-schumacher")), listOf(seat(13, "spectre"), seat(14, "suicide-squad")),
        ),
        RoomState(2, RoomEffect.DRIVE_IN, true, listOf(seat(5, "jurassic-world-fallen-kingdom")), emptyList()),
    )
    return BattleState(4, TurnPhase.PLANNING, PlayerState(emptyList(), emptyList(), 4), PlayerState(emptyList(), emptyList(), 4), rooms, null)
}

private val MyMoves = listOf(MoveCard(1, 0), MoveCard(2, 2))
private val TheirMoves = listOf(MoveCard(13, 2))

private fun planning(moves: List<MoveCard>) = toUiState(travelState(), TurnPlan(emptyList(), moves = moves), previewConfig, emptyList())

/** Les deux préparations, la révélation avec ses vols, puis le plateau d'après, avec leur durée. */
private fun travelScreens(): List<Pair<BattleUiState, Long>> {
    val before = travelState()
    val sink = ListSink()
    BattleEngine.resolveTurn(before, TurnPlan(emptyList(), moves = MyMoves), TurnPlan(emptyList(), moves = TheirMoves), previewConfig, sink)
    val frame = CombatSequenceBuilder.build(before, sink.events, previewConfig).first()
    val reveal = planning(MyMoves).copy(
        rooms = frame.rooms, isResolving = true,
        combat = CombatUi(0, 1, frame.holdMillis, flights = frame.flights),
    )
    val after = reveal.copy(rooms = frame.rooms.map { r -> r.copy(mySlots = r.mySlots.map { it?.copy(inFlight = false) }, theirSlots = r.theirSlots.map { it?.copy(inFlight = false) }) }, combat = null)
    return listOf(planning(emptyList()) to 2800L, planning(MyMoves) to 2200L, reveal to frame.holdMillis, after to 1500L)
}

@Composable
private fun TravelLoop() {
    val screens = remember { travelScreens() }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(step) {
        delay(screens[step].second)
        step = (step + 1) % screens.size
    }
    BattleContent(screens[step].first, BattleActions())
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Cinéma Ambulant, en boucle")
@Composable private fun TravelLoopPreview() = TravelLoop()

/** Préparation : les cartes déplaçables flottent ; en mode interactif ou sur appareil, elles se glissent. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cinéma Ambulant : cartes qui flottent")
@Composable private fun TravelFloatPreview() = BattleContent(planning(emptyList()), BattleActions())

/** À essayer en mode interactif : glissez une carte qui flotte (ou touchez-la puis la salle) ; touchez une carte en pointillés pour annuler. */
@Composable
private fun TravelPlayground() {
    var moves by remember { mutableStateOf(emptyList<MoveCard>()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    fun legal(id: String, room: Int) =
        MoveValidator.validate(travelState(), Side.A, TurnPlan(emptyList(), moves = moves + MoveCard(id.toInt(), room)), previewConfig) == null
    fun move(id: String, room: Int) {
        if (legal(id, room)) moves = moves + MoveCard(id.toInt(), room)
        selected = null
    }
    BattleContent(
        toUiState(travelState(), TurnPlan(emptyList(), moves = moves), previewConfig, emptyList(), selected),
        BattleActions(
            canPlace = { id, room, _ -> legal(id, room) },
            onDropCard = { id, room, _ -> move(id, room) },
            onSelectCard = { id -> selected = id.toIntOrNull().takeIf { it != selected } },
            onPlaceInRoom = { room -> selected?.let { move(it.toString(), room) } },
            onUndoCard = { id -> moves = moves.filterNot { it.instanceId == id.toIntOrNull() } },
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cinéma Ambulant : à essayer")
@Composable private fun TravelPlaygroundPreview() = TravelPlayground()
