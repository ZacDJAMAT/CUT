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
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.FigurineSpawn
import com.saturne.cut.ui.components.battle.effects.PRODUITS_FIZZLE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PRODUITS_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Produits dérivés, aux couleurs de « La Guerre des étoiles » (360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du déroulé
 * sur le vrai plateau : La Guerre des étoiles est posée avec deux sièges libres, un saut en hyperespace part d'elle, deux blisters en sortent, se posent,
 * se fissurent, se déchirent, et les Figurines (stormtroopers) apparaissent dans un flash. Variantes : capacité adverse (grille du haut) et repli salle pleine
 * (un blister qui rougit et se dissout). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

private fun figurine(id: String): CardFaceUi =
    previewFace(id = id, title = "Figurine", rarity = CardRarity.COMMON, cost = 0, atk = 3, pv = 5, pvMax = 5).copy(figurine = true)

/**
 * Plateau d'avant Produits dérivés : La Guerre des étoiles est en salle 1 (siège 1, notre camp, ou salle 3 pour la capacité adverse) avec deux sièges libres
 * derrière elle. [fullRoom] remplit sa salle : plus de siège libre.
 */
private fun starRooms(mine: Boolean, fullRoom: Boolean): List<RoomUi> = previewCombat().rooms.map { r ->
    val anchor = if (mine) 0 else 2
    val star = face("m0", "La Guerre des étoiles", 6, 9)
    val ours = if (mine && r.index == anchor) {
        if (fullRoom) listOf(star, face("m1", "Hulk", 2, 3), face("m6", "Ang Lee", 1, 4), face("m7", "Jurassic Park", 4, 4)) else listOf(star, null, null, null)
    } else null
    val theirs = if (!mine && r.index == anchor) {
        if (fullRoom) listOf(star, face("t1", "Hulk", 2, 3), face("t6", "Ang Lee", 1, 4), face("t7", "Jurassic Park", 4, 4)) else listOf(star, null, null, null)
    } else null
    when (r.index) {
        0 -> r.copy(
            mySlots = ours ?: listOf(face("m2", "Batman Forever", 3, 5), null, null, null),
            theirSlots = listOf(face("t0", "Green Lantern", 2, 4), null, null, null),
        )
        1 -> r.copy(
            mySlots = listOf(face("m3", "Catwoman", 6, 6), face("m4", "Joel Schumacher", 1, 3), null, null),
            theirSlots = listOf(face("t2", "Spectre", 6, 6), null, null, null),
        )
        else -> r.copy(
            mySlots = listOf(face("m5", "Jurassic World", 3, 5), null, null, null),
            theirSlots = theirs ?: listOf(face("t4", "Batman & Robin", 3, 5), null, null, null),
        )
    }
}

private fun starFrame(run: Int, mine: Boolean, fizzle: Boolean): BattleTestUiState {
    val anchorRoom = if (mine) 0 else 2
    val spawns = if (fizzle) emptyList() else listOf(FigurineSpawn(1, figurine("f1")), FigurineSpawn(2, figurine("f2")))
    val millis = if (fizzle) PRODUITS_FIZZLE_MILLIS else PRODUITS_MILLIS
    return previewCombat().copy(
        rooms = starRooms(mine, fullRoom = fizzle), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, millis.toLong(), focusRoom = anchorRoom,
            scene = AbilityScene(MythicAbility.PRODUITS_DERIVES, mine, anchorRoom, 3, originSeat = 0, spawns = spawns),
        ),
    )
}

@Composable
private fun StarLoop(mine: Boolean, fizzle: Boolean, millis: Int) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millis + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(starFrame(run, mine, fizzle), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Produits dérivés, en boucle (notre capacité)")
@Composable private fun StarLoopMinePreview() = StarLoop(mine = true, fizzle = false, millis = PRODUITS_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Produits dérivés, en boucle (capacité adverse)")
@Composable private fun StarLoopTheirsPreview() = StarLoop(mine = false, fizzle = false, millis = PRODUITS_MILLIS)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Produits dérivés, salle pleine, en boucle (repli)")
@Composable private fun StarLoopFullPreview() = StarLoop(mine = true, fizzle = true, millis = PRODUITS_FIZZLE_MILLIS)

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun StarFrozen(progress: Float, mine: Boolean = true, fizzle: Boolean = false) =
    BattleContent(starFrame(0, mine, fizzle), BattleActions(), scenePreviewProgress = progress)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : l'hyperespace s'accélère")
@Composable private fun StarHyperFrozenPreview() = StarFrozen(0.15f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : le tunnel d'étoiles")
@Composable private fun StarTunnelFrozenPreview() = StarFrozen(0.3f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : le flash du saut")
@Composable private fun StarJumpFrozenPreview() = StarFrozen(0.35f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : les blisters en vol")
@Composable private fun StarFlightFrozenPreview() = StarFrozen(0.42f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : les blisters posés")
@Composable private fun StarLandedFrozenPreview() = StarFrozen(0.58f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : la bulle se fissure")
@Composable private fun StarCrackFrozenPreview() = StarFrozen(0.72f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : le carton se déchire")
@Composable private fun StarTearFrozenPreview() = StarFrozen(0.8f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés : les Figurines")
@Composable private fun StarRevealFrozenPreview() = StarFrozen(0.95f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés adverse : les blisters en vol")
@Composable private fun StarTheirsFrozenPreview() = StarFrozen(0.42f, mine = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés, salle pleine : le blister rougit")
@Composable private fun StarFullShakeFrozenPreview() = StarFrozen(0.65f, fizzle = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Produits dérivés, salle pleine : le blister se dissout")
@Composable private fun StarFullMeltFrozenPreview() = StarFrozen(0.88f, fizzle = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Figurine : la carte")
@Composable private fun FigurineCardPreview() = BattleContent(
    previewCombat().copy(rooms = previewCombat().rooms.map { if (it.index == 0) it.copy(mySlots = listOf(figurine("f1"), figurine("f2"), null, null)) else it }),
    BattleActions(),
)
