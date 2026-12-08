package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.mythic.MythicIntroUi
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi

/*
 * Aperçus de « La Projection », la présentation d'une mythique à sa première apparition, sur le vrai plateau (360 x 800 dp, thème sombre).
 * Dans les boucles interactives, toucher l'écran (une seconde après l'apparition) renvoie la carte à son siège puis relance la présentation.
 * Les images figées arrêtent l'apparition à un instant.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val ROOM = 1
private const val SEAT = 1

private fun introFrame(run: Int, mine: Boolean, title: String, ability: MythicAbility): BattleTestUiState {
    val face = previewFace(id = "myth", title = "Black Mirror: Bandersnatch", atk = 12, pv = 20, pvMax = 20).copy(rarity = CardRarity.MYTHIC)
    val base = previewCombat()
    val rooms = base.rooms.map { r ->
        if (r.index != ROOM) return@map r
        fun place(slots: List<com.saturne.cut.ui.components.battle.card.CardFaceUi?>) =
            slots.mapIndexed { i, c -> if (i == SEAT) face.copy(onStage = true) else c }
        if (mine) r.copy(mySlots = place(r.mySlots)) else r.copy(theirSlots = place(r.theirSlots))
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(run, run + 2, 0L, intro = MythicIntroUi(face, title, ability.text, mine)),
    )
}

@Composable
private fun IntroLoop(mine: Boolean, title: String, ability: MythicAbility) {
    var run by remember { mutableIntStateOf(0) }
    // key(run) : tout l'écran est recréé à chaque toucher, la présentation repart de zéro
    key(run) { BattleContent(introFrame(run, mine, title, ability), BattleActions(onCombatAdvance = { run++ })) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : La Projection, en boucle (notre mythique)")
@Composable private fun IntroLoopMinePreview() = IntroLoop(mine = true, title = "L'Épisode Interactif", ability = MythicAbility.CHOISIS_TON_HISTOIRE)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : La Projection, en boucle (mythique adverse)")
@Composable private fun IntroLoopTheirsPreview() = IntroLoop(mine = false, title = "Révolution Motion Capture", ability = MythicAbility.PERFORMANCE_CAPTUREE)

/** Instants figés de l'apparition. */
@Composable
private fun IntroFrozen(progress: Float, mine: Boolean = true) = BattleContent(
    introFrame(0, mine, "L'Épisode Interactif", MythicAbility.CHOISIS_TON_HISTOIRE), BattleActions(), scenePreviewProgress = progress,
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "La Projection : la carte tourne vers le centre")
@Composable private fun IntroFlightFrozenPreview() = IntroFrozen(0.36f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "La Projection : l'impact")
@Composable private fun IntroImpactFrozenPreview() = IntroFrozen(0.70f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "La Projection : le titre se découvre")
@Composable private fun IntroTitleFrozenPreview() = IntroFrozen(0.76f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "La Projection : affichage complet (nous)")
@Composable private fun IntroFullMinePreview() = IntroFrozen(1f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "La Projection : affichage complet (adversaire)")
@Composable private fun IntroFullTheirsPreview() = IntroFrozen(1f, mine = false)
