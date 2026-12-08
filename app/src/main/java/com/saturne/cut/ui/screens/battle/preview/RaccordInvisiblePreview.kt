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
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.RACCORD_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.RACCORD_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.TrickMove
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import kotlinx.coroutines.delay

/*
 * Aperçus de Raccord invisible, aux couleurs de « La Corde » (Hitchcock, 360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du déroulé
 * sur le vrai plateau : La Corde est posée en salle 1, une corde part d'elle, s'enroule autour de notre film le plus fort
 * (salle 2) et le tire jusqu'à un siège libre, sans que rien ne l'indique. Variantes : capacité adverse (la corde attrape leur film, grille du haut) et repli salle pleine (La Corde rougit,
 * le nœud lâche et le film revient à sa place). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val SOURCE_ROOM = 1
private const val STRONG_SEAT = 1

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

/**
 * Plateau d'avant Raccord invisible : La Corde est en salle 1 (siège 1, notre camp) avec un siège libre au moins ; la salle 2 a notre film le plus fort
 * (Catwoman, siège 2) et celui de l'adversaire ; la salle 3 a des cartes des deux camps. [fullRoom] remplit la salle 1 : plus de siège libre.
 */
private fun cordRooms(fullRoom: Boolean = false): List<RoomUi> = previewCombat().rooms.map { r ->
    when (r.index) {
        0 -> r.copy(
            mySlots = if (fullRoom) listOf(face("m0", "La Corde", 1, 9), face("m1", "Hulk", 2, 3), face("m6", "Ang Lee", 1, 4), face("m7", "Jurassic Park", 4, 4))
            else listOf(face("m0", "La Corde", 1, 9), face("m1", "Hulk", 2, 3), null, null),
            theirSlots = listOf(face("t0", "Green Lantern", 2, 4), null, null, null),
        )
        SOURCE_ROOM -> r.copy(
            mySlots = listOf(face("m2", "Batman Forever", 3, 5), face("m3", "Catwoman", 6, 6), face("m4", "Joel Schumacher", 1, 3), null),
            theirSlots = listOf(face("t1", "Hulk", 2, 3), face("t2", "Spectre", 6, 6), null, null),
        )
        else -> r.copy(
            mySlots = listOf(face("m5", "Jurassic World", 3, 5), null, null, null),
            theirSlots = listOf(face("t4", "Batman & Robin", 3, 5), face("t5", "La Corde", 1, 9), null, null),
        )
    }
}

/** Notre capacité : notre film le plus fort (bas, salle 2, siège 2) rejoint le siège libre de la salle 1, au siège 3. */
private fun ourMove(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = 0, toSeat = 2, inTopGrid = false, face = rooms[SOURCE_ROOM].mySlots[STRONG_SEAT]!!)

/** Capacité adverse : leur film le plus fort (haut, salle 2, siège 2) rejoint la salle 3, au siège 3. */
private fun theirMove(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = 2, toSeat = 2, inTopGrid = true, face = rooms[SOURCE_ROOM].theirSlots[STRONG_SEAT]!!)

/** Salle 1 pleine : notre film reste en place, la corde glisse. */
private fun fullMove(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = null, toSeat = STRONG_SEAT, inTopGrid = false, face = rooms[SOURCE_ROOM].mySlots[STRONG_SEAT]!!)

private fun cordFrame(run: Int, mine: Boolean, fullRoom: Boolean, moveOf: (List<RoomUi>) -> TrickMove): BattleTestUiState {
    val rooms = cordRooms(fullRoom)
    val move = moveOf(rooms)
    val millis = if (move.toRoom != null) RACCORD_MILLIS else RACCORD_FIZZLE_MILLIS
    // La Corde : siège 1 de la salle 1 (notre camp), ou siège 2 de la salle 3 (camp adverse)
    val anchorRoom = if (mine) 0 else 2
    val originSeat = if (mine) 0 else 1
    return previewCombat().copy(
        rooms = CombatSequenceBuilder.withoutTrickCard(rooms, move), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, millis.toLong(), focusRoom = anchorRoom,
            scene = AbilityScene(MythicAbility.RACCORD_INVISIBLE, mine, anchorRoom, 3, trick = move, originSeat = originSeat),
        ),
    )
}

@Composable
private fun CordLoop(mine: Boolean, fullRoom: Boolean, moveOf: (List<RoomUi>) -> TrickMove, millis: Int) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millis + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(cordFrame(run, mine, fullRoom, moveOf), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Raccord invisible, en boucle (notre capacité)")
@Composable private fun CordLoopMinePreview() = CordLoop(mine = true, fullRoom = false, moveOf = ::ourMove, millis = RACCORD_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Raccord invisible, en boucle (capacité adverse)")
@Composable private fun CordLoopTheirsPreview() = CordLoop(mine = false, fullRoom = false, moveOf = ::theirMove, millis = RACCORD_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Raccord invisible, salle pleine, en boucle (repli)")
@Composable private fun CordLoopFullPreview() = CordLoop(mine = true, fullRoom = true, moveOf = ::fullMove, millis = RACCORD_FIZZLE_MILLIS)

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun CordFrozen(progress: Float, mine: Boolean = true, fullRoom: Boolean = false, moveOf: (List<RoomUi>) -> TrickMove = ::ourMove) =
    BattleContent(cordFrame(0, mine, fullRoom, moveOf), BattleActions(), scenePreviewProgress = progress)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible : la corde file vers la carte")
@Composable private fun CordThrowFrozenPreview() = CordFrozen(0.2f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible : la corde s'enroule")
@Composable private fun CordCatchFrozenPreview() = CordFrozen(0.45f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible : la corde tire la carte")
@Composable private fun CordPullFrozenPreview() = CordFrozen(0.7f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible : la carte se pose, la corde lâche")
@Composable private fun CordLandFrozenPreview() = CordFrozen(0.9f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible adverse : la corde tire leur carte")
@Composable private fun CordTheirsFrozenPreview() = CordFrozen(0.7f, mine = false, moveOf = ::theirMove)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible, salle pleine : la corde se tend, La Corde rougit")
@Composable private fun CordFullStrainFrozenPreview() = CordFrozen(0.75f, fullRoom = true, moveOf = ::fullMove)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Raccord invisible, salle pleine : le nœud lâche")
@Composable private fun CordFullSlipFrozenPreview() = CordFrozen(0.9f, fullRoom = true, moveOf = ::fullMove)
