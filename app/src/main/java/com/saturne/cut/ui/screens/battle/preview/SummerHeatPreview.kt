package com.saturne.cut.ui.screens.battle.preview

import com.saturne.cut.domain.battle.model.MythicValues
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
import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.effects.SUMMER_HEAT_MILLIS
import com.saturne.cut.ui.components.battle.effects.SummerHeatOverlay
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import kotlinx.coroutines.delay

/*
 * Aperçus de Sortie estivale (360 x 800 dp, thème sombre). « Écran : Sortie estivale, en boucle » rejoue la vraie image du déroulé
 * (vague de chaleur, secousse, bulles de dégâts sur les cartes adverses) : lancer en mode interactif (ou sur appareil via l'aperçu).
 * Les autres aperçus figent la vague à un instant pour la régler sans attendre.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = SUMMER_HEAT_MILLIS + 1200L

/** Plateau de combat où chaque carte du camp ciblé encaisse sa part des dégâts, comme après Sortie estivale. */
private fun summerFrame(mine: Boolean, run: Int): BattleTestUiState {
    val base = previewCombat()
    // Les dégâts de la salle sont répartis entre ses cartes, le reste allant aux premières
    fun share(k: Int, n: Int) = MythicValues.SORTIE_ESTIVALE_DAMAGE / n + if (k < MythicValues.SORTIE_ESTIVALE_DAMAGE % n) 1 else 0
    fun hit(slots: List<com.saturne.cut.ui.components.battle.card.CardFaceUi?>): List<com.saturne.cut.ui.components.battle.card.CardFaceUi?> {
        val n = slots.count { it != null }
        var k = 0
        return slots.map { card ->
            card?.let { val d = share(k++, n); it.copy(hitAmount = d, pvBefore = it.pv + d, statsDelayMillis = IMPACT_DELAY_MILLIS.toInt()) }
        }
    }
    // Le total de la salle baisse des dégâts répartis, quand l'onde arrive
    val rooms = base.rooms.map { r ->
        val n = (if (mine) r.theirSlots else r.mySlots).count { it != null }
        val delay = IMPACT_DELAY_MILLIS.toInt()
        if (mine) r.copy(theirSlots = hit(r.theirSlots), theirPv = (r.theirPv - MythicValues.SORTIE_ESTIVALE_DAMAGE * minOf(n, 1)).coerceAtLeast(0), totalsBefore = RoomTotalsBefore(r.myPv, r.myAtk, r.theirPv, r.theirAtk, delay))
        else r.copy(mySlots = hit(r.mySlots), myPv = (r.myPv - MythicValues.SORTIE_ESTIVALE_DAMAGE * minOf(n, 1)).coerceAtLeast(0), totalsBefore = RoomTotalsBefore(r.myPv, r.myAtk, r.theirPv, r.theirAtk, delay))
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, CombatSequenceBuilder.ABILITY_SCENE_MILLIS, focusRoom = 0, damage = MythicValues.SORTIE_ESTIVALE_DAMAGE * base.rooms.size,
            scene = AbilityScene(MythicAbility.SORTIE_ESTIVALE, mine),
        ),
    )
}

@Composable
private fun SummerLoop(mine: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les bulles et la secousse repartent de zéro
    key(run) { BattleContent(summerFrame(mine, run), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Sortie estivale, en boucle (notre capacité)")
@Composable private fun SummerLoopMinePreview() = SummerLoop(mine = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Sortie estivale, en boucle (capacité adverse)")
@Composable private fun SummerLoopTheirsPreview() = SummerLoop(mine = false)

/** Instants figés de la vague, sur le plateau : le soleil se lève (0,15), le front passe sur les cartes adverses (0,35), puis la brume retombe (0,60). */
@Composable
private fun SummerFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(summerFrame(mine = true, run = 0), BattleActions())
    SummerHeatOverlay(fromTop = true, key = null, modifier = Modifier.fillMaxSize(), frozenProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sortie estivale : le soleil se lève")
@Composable private fun SummerSunriseFrozenPreview() = SummerFrozen(0.15f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sortie estivale : le front passe")
@Composable private fun SummerFrontFrozenPreview() = SummerFrozen(0.35f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Sortie estivale : la brume retombe")
@Composable private fun SummerHazeFrozenPreview() = SummerFrozen(0.60f)
