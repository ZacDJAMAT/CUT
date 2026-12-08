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
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.effects.PREMIERS_MOTS_MILLIS
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Premiers mots, aux couleurs du « Chanteur de jazz » (360 x 800 dp, thème sombre). La boucle rejoue la vraie image du déroulé sur le
 * vrai plateau : une carte quitte la main adverse (en haut à droite), grossit vers le centre en se retournant en 3D, reste lisible 4 s, puis repart
 * dans l'autre sens. Les images figées arrêtent l'effet à un instant (0 à 1 de la scène).
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** La carte la plus chère de la main adverse, telle que l'écran la révèle. */
private val seenFace = previewFace(id = "seen", title = "Avengers: Endgame", cost = 6, atk = 8, pv = 9, pvMax = 9)

/**
 * [mine] : notre capacité (la carte sort de la main adverse, 4e sur 5) ; sinon, notre carte sort de notre main : c'est une vraie carte de notre
 * main (2e), pour que l'écran la cache dans l'éventail et la fasse sortir de sa place.
 */
private fun firstWordsFrame(run: Int, mine: Boolean = true): BattleTestUiState {
    val base = previewCombat()
    val ours = base.hand.getOrNull(1)
    return base.copy(
        isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, PREMIERS_MOTS_MILLIS.toLong(), focusRoom = 1,
            scene = if (mine || ours == null) AbilityScene(
                MythicAbility.PREMIERS_MOTS, mine, seen = seenFace, handIndex = if (mine) 3 else 1, handSize = if (mine) 5 else 3,
                // La carte la plus chère est mythique : son mythe et son pouvoir s'affichent sous elle
                mythic = if (mine) MythicDetailUi(null, MythicAbility.PREMIERS_MOTS.label, MythicAbility.PREMIERS_MOTS.text) else null,
            )
            else AbilityScene(MythicAbility.PREMIERS_MOTS, false, seen = ours, handIndex = 1, handSize = base.hand.size),
        ),
    )
}

@Composable
private fun FirstWordsLoop(mine: Boolean = true) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(PREMIERS_MOTS_MILLIS + 1400L)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, la scène repart de zéro
    key(run) { BattleContent(firstWordsFrame(run, mine), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Premiers mots, en boucle")
@Composable private fun FirstWordsLoopPreview() = FirstWordsLoop()

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Premiers mots adverse, en boucle (notre carte)")
@Composable private fun FirstWordsTheirsLoopPreview() = FirstWordsLoop(mine = false)

@Composable
private fun FirstWordsFrozen(progress: Float, mine: Boolean = true) = BattleContent(firstWordsFrame(0, mine), BattleActions(), scenePreviewProgress = progress)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots : la carte quitte la main adverse")
@Composable private fun FirstWordsLeavingFrozenPreview() = FirstWordsFrozen(0.04f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots : la carte se retourne en 3D")
@Composable private fun FirstWordsFlipFrozenPreview() = FirstWordsFrozen(0.12f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots : la carte révélée (4 s)")
@Composable private fun FirstWordsRevealedFrozenPreview() = FirstWordsFrozen(0.5f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots : le retour dans la main")
@Composable private fun FirstWordsReturnFrozenPreview() = FirstWordsFrozen(0.92f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots adverse : notre carte quitte notre main")
@Composable private fun FirstWordsTheirsLeavingFrozenPreview() = FirstWordsFrozen(0.05f, mine = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Premiers mots adverse : notre carte révélée")
@Composable private fun FirstWordsTheirsRevealedFrozenPreview() = FirstWordsFrozen(0.5f, mine = false)
