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
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_MILLIS
import com.saturne.cut.ui.components.battle.effects.SANS_PELLICULE_SHIELD_MS
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Sans pellicule, aux couleurs de « L'Attaque des clones » (360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du déroulé sur le vrai
 * plateau : la salle 0 (IMAX) voit arriver la carte, qui saute en hyperespace puis se couvre de son champ de force, sur lequel rebondissent les effets de la
 * salle. Variante : carte adverse (grille du haut). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** La carte de la scène. [shielded] : son champ de force est déjà en place (il ne se déploie pas pendant les images figées). */
private fun clone(shielded: Boolean = true): CardFaceUi = previewFace(
    id = "clones", title = "Star Wars, épisode II", rarity = CardRarity.MYTHIC, cost = 4, atk = 19, pv = 16, pvMax = 16, atkBase = 19,
).copy(shielded = shielded)

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

/** Plateau de la scène : La carte en salle 0 (IMAX), siège 0 de notre camp ou du camp adverse, avec quelques cartes autour. */
private fun cloneRooms(mine: Boolean, shielded: Boolean = true): List<RoomUi> = previewCombat().rooms.map { r ->
    if (r.index != 0) r else r.copy(
        mySlots = if (mine) listOf(clone(shielded), face("m1", "Ang Lee", 1, 3), null, null) else listOf(face("m2", "Hulk", 3, 5), null, null, null),
        theirSlots = if (mine) listOf(face("t1", "Batman & Robin", 6, 6), face("t2", "Green Lantern", 2, 4), null, null) else listOf(clone(shielded), face("t3", "Spectre", 2, 4), null, null),
    )
}

private fun cloneFrame(run: Int, mine: Boolean, shielded: Boolean = true, deploying: Boolean = true): BattleTestUiState =
    previewCombat().copy(
        rooms = cloneRooms(mine, shielded).map { r ->
            if (!deploying) r else r.copy(
                mySlots = r.mySlots.map { c -> if (c?.id == "clones") c.copy(shieldDelayMillis = SANS_PELLICULE_SHIELD_MS) else c },
                theirSlots = r.theirSlots.map { c -> if (c?.id == "clones") c.copy(shieldDelayMillis = SANS_PELLICULE_SHIELD_MS) else c },
            )
        }, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, SANS_PELLICULE_MILLIS.toLong(), focusRoom = 0,
            scene = AbilityScene(MythicAbility.SANS_PELLICULE, mine, 0, 3, originSeat = 0),
        ),
    )

@Composable
private fun CloneLoop(mine: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SANS_PELLICULE_MILLIS + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(cloneFrame(run, mine), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Sans pellicule, en boucle")
@Composable private fun CloneLoopPreview() = CloneLoop(mine = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Sans pellicule adverse, en boucle")
@Composable private fun CloneTheirsLoopPreview() = CloneLoop(mine = false)

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun CloneFrozen(progress: Float, mine: Boolean = true) {
    val deployed = progress * SANS_PELLICULE_MILLIS >= SANS_PELLICULE_SHIELD_MS
    BattleContent(cloneFrame(0, mine, shielded = deployed, deploying = false), BattleActions(), scenePreviewProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sans pellicule : l'hyperespace")
@Composable private fun CloneHyperspaceFrozenPreview() = CloneFrozen(0.25f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sans pellicule : le bouclier se déploie")
@Composable private fun CloneShieldFrozenPreview() = CloneFrozen(0.5f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sans pellicule : un effet rebondit")
@Composable private fun CloneBoltFrozenPreview() = CloneFrozen(0.7f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sans pellicule : le bouclier en place")
@Composable private fun CloneSettledFrozenPreview() = CloneFrozen(0.86f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sans pellicule adverse : un effet rebondit")
@Composable private fun CloneTheirsFrozenPreview() = CloneFrozen(0.7f, mine = false)
