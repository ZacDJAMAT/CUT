package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.board.placementGlowModifier
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.previewFace
import com.saturne.cut.ui.components.battle.mythic.IgniteBlastOverlay
import com.saturne.cut.ui.components.battle.mythic.IgniteBlastState
import com.saturne.cut.ui.components.battle.mythic.LocalIgniteBlast
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.REVEAL_LEGENDARY_MILLIS
import kotlinx.coroutines.delay

/*
 * Aperçus en boucle de la pose d'une légendaire : siège vide, carte posée (lueur de `PlacementGlow`), puis révélation
 * (le sacre de `Coronation`). À lancer en mode interactif ou sur appareil.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val ROOM = 1
private const val SEAT = 2

private val legendary = previewFace(id = "legend", title = "Le Parrain", rarity = CardRarity.LEGENDARY, cost = 4, atk = 7, pv = 9, pvMax = 9)

/** La carte à chaque temps de la boucle, et la durée de ce temps. */
private val steps: List<Pair<CardFaceUi?, Long>> = listOf(
    null to 500L,
    legendary.copy(status = CardStatus.PENDING) to 1100L,
    legendary.copy(igniting = true) to REVEAL_LEGENDARY_MILLIS,
    legendary to 700L,
)

@Composable
private fun rememberLoopStep(): Int {
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(step) {
        delay(steps[step].second)
        step = (step + 1) % steps.size
    }
    return step
}

/** Sur le vrai plateau, à la taille du jeu. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : pose d'une légendaire, en boucle")
@Composable
private fun LegendaryRevealScreenPreview() {
    val step = rememberLoopStep()
    val face = steps[step].first
    val base = remember { previewCombat() }
    val rooms = base.rooms.map { r ->
        if (r.index != ROOM) r else r.copy(mySlots = r.mySlots.mapIndexed { i, c -> if (i == SEAT) face else c })
    }
    BattleContent(
        base.copy(
            rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
            combat = CombatUi(step, steps.size, steps[step].second, focusRoom = ROOM, crown = face?.igniting == true),
        ),
        BattleActions(),
    )
}

/** La carte seule, en plus grand, pour travailler les détails. */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 480, name = "Zoom : pose d'une légendaire, en boucle")
@Composable
private fun LegendaryRevealZoomPreview() {
    val face = steps[rememberLoopStep()].first
    // L'overlay des ondes, comme sur l'écran de combat : sans lui la carte retombe sur son repli sans shader
    val blast = remember { IgniteBlastState() }
    BattlePreviewSurface {
        CompositionLocalProvider(LocalIgniteBlast provides blast) {
        Box(Modifier.size(332.dp, 452.dp), contentAlignment = Alignment.Center) {
            // La lueur de pose se dessine autour de l'emplacement, comme dans SeatGrid
            Box(placementGlowModifier(face?.id)) {
                if (face != null) BattleCard(face, CardSize.HAND, width = 120.dp) else Box(Modifier.size(120.dp, 168.dp))
            }
        }
        IgniteBlastOverlay(blast, Modifier.size(332.dp, 452.dp))
        }
    }
}
