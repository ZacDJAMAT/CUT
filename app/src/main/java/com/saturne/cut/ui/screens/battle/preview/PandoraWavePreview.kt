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
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.PANDORA_WAVE_MILLIS
import com.saturne.cut.ui.components.battle.effects.PandoraWaveOverlay
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.effects.pandoraArrivalMillis
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import kotlinx.coroutines.delay

/*
 * Aperçus de Vague 3D, aux couleurs d'Avatar (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé : la vague
 * de lumière traverse l'écran et les bonus d'ATK et de PV jaillissent sur chaque carte quand elle passe. Mode interactif ou appareil.
 * Les aperçus figés montrent la vague à un instant pour régler couleurs et densité.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val ATK = MythicValues.VAGUE_3D_ATK
private const val PV = MythicValues.VAGUE_3D_PV
private const val LOOP_MILLIS = PANDORA_WAVE_MILLIS + 1500L

/** Plateau de combat où toutes les cartes du camp concerné gagnent leur bonus d'ATK et de PV, chacune à l'instant où la vague atteint sa salle. */
private fun waveFrame(mine: Boolean, run: Int): BattleTestUiState {
    val base = previewCombat()
    val roomCount = base.rooms.size
    fun boost(slots: List<CardFaceUi?>, room: Int) =
        slots.map {
            val arrival = pandoraArrivalMillis((room + 0.5f) / roomCount)
            it?.copy(
                atk = it.atk + ATK, pv = it.pv + PV, pvMax = it.pvMax + PV, boostAtk = ATK, boostPv = PV,
                boostDelayMillis = arrival, atkBefore = it.atk, pvBefore = it.pv, statsDelayMillis = arrival,
            )
        }
    // Les totaux de la salle montent par carte, quand la vague atteint la salle
    val rooms = base.rooms.mapIndexed { i, r ->
        val n = (if (mine) r.mySlots else r.theirSlots).count { it != null }
        val before = RoomTotalsBefore(r.myPv, r.myAtk, r.theirPv, r.theirAtk, pandoraArrivalMillis((i + 0.5f) / roomCount))
        if (mine) r.copy(mySlots = boost(r.mySlots, i), myAtk = r.myAtk + ATK * n, myPv = r.myPv + PV * n, totalsBefore = before)
        else r.copy(theirSlots = boost(r.theirSlots, i), theirAtk = r.theirAtk + ATK * n, theirPv = r.theirPv + PV * n, totalsBefore = before)
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, CombatSequenceBuilder.ABILITY_SCENE_MILLIS, focusRoom = 0,
            scene = AbilityScene(MythicAbility.VAGUE_3D, mine),
        ),
    )
}

@Composable
private fun WaveLoop(mine: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les bonus repartent de zéro
    key(run) { BattleContent(waveFrame(mine, run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Vague 3D, en boucle (notre capacité)")
@Composable private fun WaveLoopMinePreview() = WaveLoop(mine = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Vague 3D, en boucle (capacité adverse)")
@Composable private fun WaveLoopTheirsPreview() = WaveLoop(mine = false)

/** Instants figés : le front entre (0,20), traverse le plateau (0,45), spores et veines derrière lui (0,70). */
@Composable
private fun WaveFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(waveFrame(mine = true, run = 0), BattleActions())
    PandoraWaveOverlay(lower = true, key = null, modifier = Modifier.fillMaxSize(), frozenProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Vague 3D : le front entre")
@Composable private fun WaveEntryFrozenPreview() = WaveFrozen(0.20f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Vague 3D : le front traverse")
@Composable private fun WaveMiddleFrozenPreview() = WaveFrozen(0.45f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Vague 3D : spores et veines")
@Composable private fun WaveTrailFrozenPreview() = WaveFrozen(0.70f)
