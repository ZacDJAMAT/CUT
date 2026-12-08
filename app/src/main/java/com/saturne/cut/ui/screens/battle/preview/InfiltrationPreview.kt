package com.saturne.cut.ui.screens.battle.preview

import com.saturne.cut.domain.battle.model.MythicValues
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
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.effects.FigurineSpawn
import com.saturne.cut.ui.components.battle.effects.INFILTRATION_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus d'Infiltration, aux couleurs de « Parasite » (360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du déroulé sur le vrai plateau :
 * Parasite est posé, un halo vert l'entoure, une graine dorée part vers chaque siège libre adverse, un projecteur s'allume et le Navet (logo des Razzie
 * Awards) y tombe et se pose. Variante : capacité adverse (les Navets arrivent dans notre camp, grille du bas). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

private fun navet(id: String): CardFaceUi =
    previewFace(id = id, title = "Navet", rarity = CardRarity.COMMON, cost = 0, atk = 0, pv = 0, pvMax = 0, status = CardStatus.FLOP).copy(navet = true)

/**
 * Plateau d'avant Infiltration : Parasite est en salle 1 (siège 1, notre camp, ou salle 3 pour la capacité adverse) et le camp d'en face a un siège occupé
 * et trois libres, qui reçoivent les Navets.
 */
private fun parasiteRooms(mine: Boolean): List<RoomUi> = previewCombat().rooms.map { r ->
    val anchor = if (mine) 0 else 2
    val parasite = face("m0", "Parasite", 6, 35)
    val casters = if (r.index == anchor) listOf(parasite, face("c1", "Hulk", 2, 3), null, null) else null
    val victims = if (r.index == anchor) listOf(face("v0", "Green Lantern", 2, 4), null, null, null) else null
    when (r.index) {
        0 -> r.copy(
            mySlots = (if (mine) casters else victims) ?: listOf(face("m2", "Batman Forever", 3, 5), null, null, null),
            theirSlots = (if (mine) victims else casters) ?: listOf(face("t0", "Green Lantern", 2, 4), null, null, null),
        )
        1 -> r.copy(
            mySlots = listOf(face("m3", "Catwoman", 6, 6), face("m4", "Joel Schumacher", 1, 3), null, null),
            theirSlots = listOf(face("t2", "Spectre", 6, 6), null, null, null),
        )
        else -> r.copy(
            mySlots = (if (mine) null else victims) ?: listOf(face("m5", "Jurassic World", 3, 5), null, null, null),
            theirSlots = (if (mine) null else casters) ?: listOf(face("t4", "Batman & Robin", 3, 5), null, null, null),
        )
    }
}

private fun parasiteFrame(run: Int, mine: Boolean): BattleTestUiState {
    val anchorRoom = if (mine) 0 else 2
    val spawns = (1..MythicValues.NAVETS).map { FigurineSpawn(it, navet("n$it")) }
    return previewCombat().copy(
        rooms = parasiteRooms(mine), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, INFILTRATION_MILLIS.toLong(), focusRoom = anchorRoom,
            scene = AbilityScene(MythicAbility.INFILTRATION, mine, anchorRoom, 3, originSeat = 0, spawns = spawns),
        ),
    )
}

@Composable
private fun ParasiteLoop(mine: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(INFILTRATION_MILLIS + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(parasiteFrame(run, mine), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Infiltration, en boucle (notre capacité)")
@Composable private fun ParasiteLoopMinePreview() = ParasiteLoop(mine = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Infiltration, en boucle (capacité adverse)")
@Composable private fun ParasiteLoopTheirsPreview() = ParasiteLoop(mine = false)

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun ParasiteFrozen(progress: Float, mine: Boolean = true) =
    BattleContent(parasiteFrame(0, mine), BattleActions(), scenePreviewProgress = progress)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration : la graine dorée part")
@Composable private fun ParasiteSeedFrozenPreview() = ParasiteFrozen(0.15f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration : le projecteur s'allume")
@Composable private fun ParasiteSpotFrozenPreview() = ParasiteFrozen(0.27f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration : le Navet tombe")
@Composable private fun ParasiteDropFrozenPreview() = ParasiteFrozen(0.4f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration : l'atterrissage")
@Composable private fun ParasiteLandFrozenPreview() = ParasiteFrozen(0.5f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration : les Navets posés")
@Composable private fun ParasiteDoneFrozenPreview() = ParasiteFrozen(0.75f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Infiltration adverse : le Navet tombe")
@Composable private fun ParasiteTheirsFrozenPreview() = ParasiteFrozen(0.4f, mine = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Navet : la carte")
@Composable private fun NavetCardPreview() = BattleContent(
    previewCombat().copy(rooms = previewCombat().rooms.map { if (it.index == 0) it.copy(theirSlots = listOf(navet("n1"), navet("n2"), navet("n3"), null)) else it }),
    BattleActions(),
)
