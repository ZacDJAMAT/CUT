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
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_BOOST_MS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_RESUME_MILLIS
import com.saturne.cut.ui.components.battle.effects.CLIFFHANGER_SLAM_MS
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Cliffhanger, aux couleurs de « Dallas » (360 x 800 dp, thème sombre). Les boucles rejouent la vraie image du déroulé sur le vrai plateau :
 * à l'arrivée, le panneau « À SUIVRE… » claque et l'ATK tombe à 0 ; le tour suivant, le soleil se lève et l'ATK est multipliée. Variante : carte
 * adverse (grille du haut). Les images figées arrêtent l'effet à un instant, la carte montrant la valeur d'ATK de cet instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** Dallas, ATK normale 7 : inchangée à l'arrivée, multipliée le tour suivant avec les PV du pouvoir. [atk] : la valeur affichée ; [animated] : la valeur change en cours de scène. */
private fun dallas(atk: Int, animated: Boolean, resume: Boolean): CardFaceUi {
    // Les PV du pouvoir arrivent au même instant que la multiplication
    val pv = if (atk != 7) 17 + MythicValues.CLIFFHANGER_PV else 17
    val face = previewFace(id = "dallas", title = "Dallas", kind = CardKind.SERIES, rarity = CardRarity.MYTHIC, cost = 3, atk = atk, pv = pv, pvMax = pv, atkBase = 7, pvBase = 17)
    if (!animated) return face
    if (!resume) return face
    return face.copy(
        atkBefore = 7, boostAtk = atk - 7, pvBefore = 17, boostPv = MythicValues.CLIFFHANGER_PV,
        boostDelayMillis = CLIFFHANGER_BOOST_MS, statsDelayMillis = CLIFFHANGER_BOOST_MS,
    )
}

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

/** Plateau de la scène : Dallas en salle 1 (siège 0 de notre camp, ou du camp adverse), avec quelques autres cartes autour. */
private fun dallasRooms(mine: Boolean, dallas: CardFaceUi): List<RoomUi> = previewCombat().rooms.map { r ->
    when (r.index) {
        1 -> r.copy(
            mySlots = if (mine) listOf(dallas, face("m1", "Joel Schumacher", 1, 3), null, null) else listOf(face("m2", "Batman Forever", 3, 5), null, null, null),
            theirSlots = if (mine) listOf(face("t1", "Spectre", 6, 6), null, null, null) else listOf(dallas, face("t2", "Green Lantern", 2, 4), null, null),
        )
        else -> r
    }
}

private fun dallasFrame(run: Int, mine: Boolean, resume: Boolean, atk: Int, animated: Boolean = true): BattleTestUiState =
    previewCombat().copy(
        rooms = dallasRooms(mine, dallas(atk, animated, resume)), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, (if (resume) CLIFFHANGER_RESUME_MILLIS else CLIFFHANGER_MILLIS).toLong(), focusRoom = 1,
            scene = AbilityScene(MythicAbility.CLIFFHANGER, mine, 1, 3, originSeat = 0, resume = resume),
        ),
    )

@Composable
private fun DallasLoop(mine: Boolean, resume: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    val millis = if (resume) CLIFFHANGER_RESUME_MILLIS else CLIFFHANGER_MILLIS
    LaunchedEffect(Unit) {
        while (true) {
            delay(millis + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(dallasFrame(run, mine, resume, atk = if (resume) 7 * MythicValues.CLIFFHANGER_MULTIPLIER else 7), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Cliffhanger, arrivée, en boucle")
@Composable private fun DallasArrivalLoopPreview() = DallasLoop(mine = true, resume = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Cliffhanger, tour suivant, en boucle")
@Composable private fun DallasResumeLoopPreview() = DallasLoop(mine = true, resume = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Cliffhanger adverse, arrivée, en boucle")
@Composable private fun DallasTheirsArrivalLoopPreview() = DallasLoop(mine = false, resume = false)

/** Instants figés, sur le plateau mesuré. [atk] : la valeur d'ATK affichée à cet instant, [animated] faux pour la valeur finale. */
@Composable
private fun DallasFrozen(progress: Float, resume: Boolean, mine: Boolean = true) {
    val total = if (resume) CLIFFHANGER_RESUME_MILLIS else CLIFFHANGER_MILLIS
    val changeMs = if (resume) CLIFFHANGER_BOOST_MS else CLIFFHANGER_SLAM_MS
    val changed = progress * total >= changeMs
    // L'ATK normale (7) ne change qu'au tour suivant, quand elle est multipliée
    val atk = if (resume && changed) 7 * MythicValues.CLIFFHANGER_MULTIPLIER else 7
    BattleContent(dallasFrame(0, mine, resume, atk = atk, animated = false), BattleActions(), scenePreviewProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : le panneau claque")
@Composable private fun DallasSlamFrozenPreview() = DallasFrozen(0.23f, resume = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : les points du suspense")
@Composable private fun DallasDotsFrozenPreview() = DallasFrozen(0.35f, resume = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : l'annonce du prochain tour")
@Composable private fun DallasAnnounceFrozenPreview() = DallasFrozen(0.47f, resume = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : le panneau installé")
@Composable private fun DallasPanelFrozenPreview() = DallasFrozen(0.65f, resume = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger adverse : le panneau")
@Composable private fun DallasTheirsFrozenPreview() = DallasFrozen(0.35f, resume = false, mine = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : le soleil se lève")
@Composable private fun DallasSunriseFrozenPreview() = DallasFrozen(0.3f, resume = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : l'ATK monte")
@Composable private fun DallasBoostFrozenPreview() = DallasFrozen(0.45f, resume = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Cliffhanger : le multiplicateur monte")
@Composable private fun DallasStampFrozenPreview() = DallasFrozen(0.62f, resume = true)
