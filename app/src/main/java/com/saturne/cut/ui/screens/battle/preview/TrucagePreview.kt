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
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.TRUCAGE_MILLIS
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
 * Aperçus de Trucage, aux couleurs du « Voyage dans la Lune » de Méliès (360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du
 * déroulé sur le vrai plateau : l'iris s'ouvre sur la carte adverse la plus forte de la salle 2, elle disparaît dans un nuage de fumée, une fusée
 * la porte devant la Lune jusqu'à la salle 3, où elle reparaît sous un coloriage à la main. Variantes : capacité adverse (c'est notre carte qui part
 * vers la salle 1) et repli sans siège libre (la carte revient en secouant la tête). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val SOURCE_ROOM = 1
private const val STRONG_SEAT = 1

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

/** Plateau d'avant Trucage : la salle 2 a trois cartes de chaque camp (la deuxième est la plus forte), les salles 1 et 3 ont des sièges libres. */
private fun trickRooms(): List<RoomUi> = previewCombat().rooms.map { r ->
    when (r.index) {
        0 -> r.copy(
            mySlots = listOf(face("m0", "Hulk", 2, 3), face("m1", "Ang Lee", 1, 4), null, null),
            theirSlots = listOf(face("t0", "Green Lantern", 2, 4), null, null, null),
        )
        SOURCE_ROOM -> r.copy(
            mySlots = listOf(face("m2", "Batman Forever", 3, 5), face("m3", "Catwoman", 6, 6), face("m4", "Joel Schumacher", 1, 3), null),
            theirSlots = listOf(face("t1", "Hulk", 2, 3), face("t2", "Spectre", 6, 6), face("t3", "Suicide Squad", 4, 2), null),
        )
        else -> r.copy(
            mySlots = listOf(face("m5", "Jurassic World", 3, 5), null, null, null),
            theirSlots = listOf(face("t4", "Batman & Robin", 3, 5), null, null, null),
        )
    }
}

/** Notre capacité : la carte adverse la plus forte (haut, salle 2, siège 2) part en salle 3, au siège 2. */
private fun ourTrick(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = 2, toSeat = 1, inTopGrid = true, face = rooms[SOURCE_ROOM].theirSlots[STRONG_SEAT]!!)

/** Capacité adverse : notre carte la plus forte (bas, salle 2, siège 2) part en salle 1, au siège 3. */
private fun theirTrick(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = 0, toSeat = 2, inTopGrid = false, face = rooms[SOURCE_ROOM].mySlots[STRONG_SEAT]!!)

/** Aucun siège libre ailleurs : la carte visée reste en place. */
private fun stuckTrick(rooms: List<RoomUi>) = TrickMove(SOURCE_ROOM, STRONG_SEAT, toRoom = null, toSeat = STRONG_SEAT, inTopGrid = true, face = rooms[SOURCE_ROOM].theirSlots[STRONG_SEAT]!!)

private fun trickFrame(run: Int, mine: Boolean, trickOf: (List<RoomUi>) -> TrickMove): BattleTestUiState {
    val rooms = trickRooms()
    val trick = trickOf(rooms)
    val millis = if (trick.toRoom != null) TRUCAGE_MILLIS else TRUCAGE_FIZZLE_MILLIS
    return previewCombat().copy(
        rooms = CombatSequenceBuilder.withoutTrickCard(rooms, trick), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, millis.toLong(), focusRoom = SOURCE_ROOM,
            scene = AbilityScene(MythicAbility.TRUCAGE, mine, SOURCE_ROOM, 3, trick = trick),
        ),
    )
}

@Composable
private fun TrickLoop(mine: Boolean, trickOf: (List<RoomUi>) -> TrickMove, millis: Int) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millis + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(trickFrame(run, mine, trickOf), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Trucage, en boucle (notre capacité)")
@Composable private fun TrickLoopMinePreview() = TrickLoop(mine = true, trickOf = ::ourTrick, millis = TRUCAGE_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Trucage, en boucle (capacité adverse)")
@Composable private fun TrickLoopTheirsPreview() = TrickLoop(mine = false, trickOf = ::theirTrick, millis = TRUCAGE_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Trucage sans siège libre, en boucle (repli)")
@Composable private fun TrickLoopStuckPreview() = TrickLoop(mine = true, trickOf = ::stuckTrick, millis = TRUCAGE_FIZZLE_MILLIS)

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun TrickFrozen(progress: Float, mine: Boolean = true, trickOf: (List<RoomUi>) -> TrickMove = ::ourTrick) =
    BattleContent(trickFrame(0, mine, trickOf), BattleActions(), scenePreviewProgress = progress)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage : l'iris s'ouvre sur la carte")
@Composable private fun TrickIrisFrozenPreview() = TrickFrozen(0.10f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage : la carte s'efface dans la fumée")
@Composable private fun TrickSmokeFrozenPreview() = TrickFrozen(0.33f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage : la fusée passe devant la Lune")
@Composable private fun TrickRocketFrozenPreview() = TrickFrozen(0.55f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage : l'atterrissage")
@Composable private fun TrickLandingFrozenPreview() = TrickFrozen(0.76f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage : le coloriage à la main")
@Composable private fun TrickTintFrozenPreview() = TrickFrozen(0.88f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Trucage sans siège libre : la carte revient")
@Composable private fun TrickStuckFrozenPreview() = TrickFrozen(0.72f, trickOf = ::stuckTrick)
