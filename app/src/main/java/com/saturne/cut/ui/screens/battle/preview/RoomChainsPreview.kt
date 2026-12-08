package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.effects.PSYCHOSE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PsychoseOverlay
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import kotlinx.coroutines.delay

/*
 * Aperçus de Porte fermée, ambiance Psychose (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé : l'écran passe en noir
 * et blanc, des lames de lumière balaient l'écran, deux chaînes se croisent sur la salle du milieu et le cadenas claque (secousse et éclair).
 * « Salle fermée » montre l'état permanent : seules les chaînes et le cadenas restent, les cartes sont visibles dessous.
 * Mode interactif ou appareil. Les aperçus figés montrent l'ambiance à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = PSYCHOSE_MILLIS + 1500L
private const val CLOSED_ROOM = 1
private const val ROOM_COUNT = 3

/** Plateau de combat dont la salle du milieu est fermée ; [closing] : le cadenas se ferme à cet instant, sinon c'est l'état permanent. */
private fun chainsFrame(run: Int, closing: Boolean): BattleTestUiState {
    val base = previewCombat()
    val rooms = base.rooms.map { if (it.index == CLOSED_ROOM) it.copy(chained = true, chainsClosing = closing) else it }
    return base.copy(
        rooms = rooms, isResolving = closing, selectedCardId = null, selectedTitle = null,
        combat = if (closing) CombatUi(
            run, 3, CombatSequenceBuilder.CHAINS_SCENE_MILLIS, focusRoom = CLOSED_ROOM,
            scene = AbilityScene(MythicAbility.PORTE_FERMEE, mine = true, room = CLOSED_ROOM, roomCount = ROOM_COUNT),
        ) else null,
    )
}

@Composable
private fun ChainsLoop() {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les chaînes repartent de zéro
    key(run) { BattleContent(chainsFrame(run, closing = true), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Porte fermée, en boucle")
@Composable private fun ChainsLoopPreview() = ChainsLoop()

/** L'état permanent d'une salle fermée : les chaînes et le cadenas, sans voile ni animation. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : salle fermée (état permanent)")
@Composable private fun ChainsClosedPreview() = BattleContent(chainsFrame(0, closing = false), BattleActions())

/** Instants figés de l'ambiance : lames de lumière (0,15), cadenas qui claque (0,31), légende posée (0,55). Les chaînes sont celles de l'état permanent. */
@Composable
private fun ChainsFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(chainsFrame(0, closing = false), BattleActions())
    PsychoseOverlay(
        centerX = (CLOSED_ROOM + 0.5f) / ROOM_COUNT, halfWidth = 0.5f / ROOM_COUNT, mine = true, key = null,
        modifier = Modifier.fillMaxSize(), frozenProgress = progress,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Porte fermée : lames de lumière")
@Composable private fun ChainsBladesPreview() = ChainsFrozen(0.15f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Porte fermée : le cadenas claque")
@Composable private fun ChainsSlamPreview() = ChainsFrozen(0.31f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Porte fermée : légende")
@Composable private fun ChainsCaptionPreview() = ChainsFrozen(0.55f)
