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
import com.saturne.cut.domain.battle.model.PlaceCard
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
import com.saturne.cut.ui.screens.battle.sequence.UNDERSTUDY_FRAME_MILLIS
import com.saturne.cut.ui.screens.battle.toUiState
import kotlinx.coroutines.delay

/*
 * Aperçus de Doublure (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image de révélation : de chaque côté,
 * l'affiche du flop s'arrache et la remplaçante se plaque sur son siège. Mode interactif ou appareil. Les aperçus figés
 * montrent la préparation (flops remplaçables, pose en attente) et l'animation à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = UNDERSTUDY_FRAME_MILLIS + 1500L
private const val NEW_MINE = 7
private const val NEW_THEIRS = 20

private val previewConfig = BattleConfig()

private fun card(instanceId: Int, id: String) = CardInstance(instanceId, RealCardCatalog.card(id))

private fun seat(instanceId: Int, id: String, flopped: Boolean = false): SeatedCard {
    val card = card(instanceId, id)
    return SeatedCard(card, damage = if (flopped) (card.def as? FilmDef)?.pv ?: 0 else 0, flopped = flopped)
}

/** Tour 4 : deux flops de votre côté et un en face dans la salle du milieu ; une carte en main de chaque côté. */
private fun understudyState(): BattleState {
    val rooms = listOf(
        RoomState(0, RoomEffect.IMAX, true, listOf(seat(0, "hulk")), listOf(seat(12, "green-lantern"))),
        RoomState(
            1, RoomEffect.UNDERSTUDY, true,
            listOf(seat(1, "catwoman", flopped = true), seat(2, "batman-forever"), seat(3, "batman-robin", flopped = true)),
            listOf(seat(13, "suicide-squad", flopped = true), seat(14, "spectre")),
        ),
        RoomState(2, RoomEffect.DRIVE_IN, true, listOf(seat(5, "jurassic-world-fallen-kingdom")), emptyList()),
    )
    val mine = listOf(card(NEW_MINE, "hulk"), card(8, "george-clooney"))
    val theirs = listOf(card(NEW_THEIRS, "green-lantern"))
    return BattleState(4, TurnPhase.PLANNING, PlayerState(emptyList(), mine, 20), PlayerState(emptyList(), theirs, 20), rooms, null)
}

/** Révélation du tour : le plateau et l'image viennent du moteur et du déroulé réels. */
private fun understudyFrame(run: Int, frozenAtMs: Int? = null): BattleUiState {
    val before = understudyState()
    val sink = ListSink()
    BattleEngine.resolveTurn(
        before, TurnPlan(listOf(PlaceCard(NEW_MINE, 1, replaces = 1))), TurnPlan(listOf(PlaceCard(NEW_THEIRS, 1, replaces = 13))),
        previewConfig, sink,
    )
    val frame = CombatSequenceBuilder.build(before, sink.events, previewConfig).first()
    val rooms = if (frozenAtMs == null) frame.rooms else {
        frame.rooms.map { it.copy(understudy = it.understudy?.copy(frozenAtMs = frozenAtMs)) }
    }
    // La carte jouée n'est plus dans la main à la révélation
    return toUiState(before, TurnPlan(listOf(PlaceCard(NEW_MINE, 1, replaces = 1))), previewConfig, emptyList()).copy(
        rooms = rooms, isResolving = true, combat = CombatUi(run, 1, frame.holdMillis),
    )
}

@Composable
private fun UnderstudyLoop() {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les affiches repartent entières
    key(run) { BattleContent(understudyFrame(run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Doublure, en boucle")
@Composable private fun UnderstudyLoopPreview() = UnderstudyLoop()

/** Préparation : une carte en attente couvre un flop (son coin dépasse), l'autre flop s'allume pour la carte choisie. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Doublure : préparation")
@Composable private fun UnderstudyPlanningPreview() = BattleContent(
    toUiState(understudyState(), TurnPlan(listOf(PlaceCard(NEW_MINE, 1, replaces = 1))), previewConfig, emptyList(), selectedInstanceId = 8),
    BattleActions(),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Doublure : la déchirure")
@Composable private fun UnderstudyCrackPreview() = BattleContent(understudyFrame(0, frozenAtMs = 300), BattleActions())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Doublure : les moitiés tombent")
@Composable private fun UnderstudyFallPreview() = BattleContent(understudyFrame(0, frozenAtMs = 640), BattleActions())

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Doublure : l'impact")
@Composable private fun UnderstudyLandPreview() = BattleContent(understudyFrame(0, frozenAtMs = 1080), BattleActions())
