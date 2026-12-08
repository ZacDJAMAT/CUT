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
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_LAND_MS
import com.saturne.cut.ui.components.battle.effects.BANDERSNATCH_MILLIS
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.STORY_CHOICE_BONUS
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Choisis ton histoire, aux couleurs de « Black Mirror: Bandersnatch » (360 x 800 dp, thème sombre). L'écran du choix (panneau noir, barre de
 * temps, PV à gauche et ATK à droite) a ses boucles ; l'animation de révélation rejoue la vraie image du déroulé sur le vrai plateau, pour chaque choix. Variante :
 * carte adverse (grille du haut). Les images figées arrêtent l'effet à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** Bandersnatch, 10 d'ATK et 8 de PV de base. [keep] : le bonus gardé ; [animated] : le bonus apparaît en cours de scène, quand le chemin gardé touche la carte. */
private fun bandersnatch(keep: StatChoice, animated: Boolean, landed: Boolean = true): CardFaceUi {
    val atk = if (keep == StatChoice.ATK && landed) 10 + STORY_CHOICE_BONUS else 10
    val pv = if (keep == StatChoice.PV && landed) 8 + STORY_CHOICE_BONUS else 8
    val face = previewFace(
        id = "bandersnatch", title = "Black Mirror: Bandersnatch", kind = CardKind.MOVIE, rarity = CardRarity.MYTHIC, cost = 4,
        atk = atk, pv = pv, pvMax = pv, atkBase = 10, pvBase = 8,
    )
    if (!animated) return face
    return if (keep == StatChoice.ATK) face.copy(atkBefore = 10, boostAtk = STORY_CHOICE_BONUS, boostDelayMillis = BANDERSNATCH_LAND_MS, statsDelayMillis = BANDERSNATCH_LAND_MS)
    else face.copy(pvBefore = 8, boostPv = STORY_CHOICE_BONUS, boostDelayMillis = BANDERSNATCH_LAND_MS, statsDelayMillis = BANDERSNATCH_LAND_MS)
}

private fun face(id: String, title: String, atk: Int, pv: Int): CardFaceUi = previewFace(id = id, title = title, atk = atk, pv = pv, pvMax = pv)

/** Plateau de la scène : Bandersnatch en salle 1 (siège 0 de notre camp, ou du camp adverse), avec quelques autres cartes autour. */
private fun storyRooms(mine: Boolean, card: CardFaceUi): List<RoomUi> = previewCombat().rooms.map { r ->
    if (r.index != 1) r else r.copy(
        mySlots = if (mine) listOf(card, face("m1", "Netflix", 1, 3), null, null) else listOf(face("m2", "Black Mirror", 3, 5), null, null, null),
        theirSlots = if (mine) listOf(face("t1", "Spectre", 6, 6), null, null, null) else listOf(card, face("t2", "Green Lantern", 2, 4), null, null),
    )
}

private fun storyFrame(run: Int, mine: Boolean, keep: StatChoice, animated: Boolean = true, landed: Boolean = true): BattleTestUiState =
    previewCombat().copy(
        rooms = storyRooms(mine, bandersnatch(keep, animated, landed)), isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, BANDERSNATCH_MILLIS.toLong(), focusRoom = 1,
            scene = AbilityScene(MythicAbility.CHOISIS_TON_HISTOIRE, mine, 1, 3, originSeat = 0, choice = keep),
        ),
    )

@Composable
private fun StoryLoop(mine: Boolean, keep: StatChoice) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(BANDERSNATCH_MILLIS + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(storyFrame(run, mine, keep), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Choisis ton histoire, PV, en boucle")
@Composable private fun StoryPvLoopPreview() = StoryLoop(mine = true, keep = StatChoice.PV)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Choisis ton histoire, ATK, en boucle")
@Composable private fun StoryAtkLoopPreview() = StoryLoop(mine = true, keep = StatChoice.ATK)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Choisis ton histoire adverse, ATK, en boucle")
@Composable private fun StoryTheirsLoopPreview() = StoryLoop(mine = false, keep = StatChoice.ATK)

/** L'écran du choix, sur le plateau : le panneau monte, la barre se resserre pendant 10 s, le choix se verrouille puis le panneau redescend. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : le choix de Choisis ton histoire")
@Composable private fun StoryChoiceScreenPreview() = BattleContent(previewCombat().copy(choicePrompt = "Black Mirror: Bandersnatch"), BattleActions())

/** Instants figés, sur le plateau mesuré. */
@Composable
private fun StoryFrozen(progress: Float, keep: StatChoice, mine: Boolean = true) {
    val landed = progress * BANDERSNATCH_MILLIS >= BANDERSNATCH_LAND_MS
    BattleContent(storyFrame(0, mine, keep, animated = false, landed = landed), BattleActions(), scenePreviewProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : la carte glitche")
@Composable private fun StoryGlitchFrozenPreview() = StoryFrozen(0.1f, StatChoice.ATK)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : deux chemins")
@Composable private fun StoryPathsFrozenPreview() = StoryFrozen(0.37f, StatChoice.ATK)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : l'ATK est gardée")
@Composable private fun StoryAtkShatterFrozenPreview() = StoryFrozen(0.5f, StatChoice.ATK)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : les PV sont gardés")
@Composable private fun StoryPvShatterFrozenPreview() = StoryFrozen(0.5f, StatChoice.PV)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : la lueur revient")
@Composable private fun StoryFlowFrozenPreview() = StoryFrozen(0.55f, StatChoice.PV)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire : le bonus touche")
@Composable private fun StoryLandFrozenPreview() = StoryFrozen(0.62f, StatChoice.PV)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Choisis ton histoire adverse : deux chemins")
@Composable private fun StoryTheirsFrozenPreview() = StoryFrozen(0.37f, StatChoice.ATK, mine = false)
