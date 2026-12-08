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
import com.saturne.cut.domain.battle.catalog.RealCardCatalog
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.handFace
import kotlinx.coroutines.delay

/*
 * Aperçu de la pioche (360 x 800 dp, thème sombre) : une carte, comme au début d'un tour, puis deux d'un coup, en boucle.
 * Mode interactif ou appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private val Deck = listOf("hulk", "halle-berry", "george-clooney", "batman-robin", "batman-forever", "catwoman")

/** Nombre de cartes en main à chaque étape. */
private val Steps = listOf(3, 4, 6)

@Composable
private fun DrawLoop() {
    var step by remember { mutableIntStateOf(0) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1400)
            if (step == Steps.lastIndex) {
                delay(800)
                step = 0
                run++
            } else step++
        }
    }
    val hand = Deck.take(Steps[step]).mapIndexed { i, id -> handFace(CardInstance(i, RealCardCatalog.card(id))) }
    // Une nouvelle partie à chaque boucle : la main de départ réapparaît sans animation
    key(run) { BattleContent(previewCombat().copy(hand = hand, selectedCardId = null, selectedTitle = null, gameId = run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : pioche, en boucle")
@Composable private fun DrawLoopPreview() = DrawLoop()
