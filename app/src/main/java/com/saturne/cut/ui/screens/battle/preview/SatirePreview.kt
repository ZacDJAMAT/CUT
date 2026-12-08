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
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.effects.SATIRE_MILLIS
import com.saturne.cut.ui.components.battle.effects.SatireOverlay
import com.saturne.cut.ui.components.battle.effects.donutArrivalMillis
import com.saturne.cut.ui.screens.battle.AbilityScene
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleTestUiState
import com.saturne.cut.ui.screens.battle.CombatUi
import kotlinx.coroutines.delay

/*
 * Aperçus de Satire, aux couleurs des Simpson (360 x 800 dp, thème sombre). « en boucle » rejoue la vraie image du déroulé : le ciel et les nuages
 * du générique balaient l'écran, le tableau noir descend et la craie écrit la punition, le tableau remonte, le ciel se déchire, puis un donut géant
 * tombe à gauche, rebondit et roule sur les cartes adverses des trois salles : chacune perd de l'ATK à l'instant où il passe dessus, comme le total de
 * sa salle. Les aperçus figés montrent chaque moment pour régler couleurs et rythme (le donut y roule sans mesure de la grille, au tiers de la hauteur).
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES
private const val LOOP_MILLIS = SATIRE_MILLIS + 1500L
private const val ATK_LOSS = MythicValues.SATIRE_ATK_LOSS
private const val COLUMN_OFFSET = 0.22f

/** Instant où le donut atteint la carte de la colonne [column] (0 gauche, 1 droite) de la salle [room] parmi [roomCount]. */
private fun hitMillis(room: Int, column: Int, roomCount: Int): Int =
    donutArrivalMillis((room + 0.5f + if (column == 0) -COLUMN_OFFSET else COLUMN_OFFSET) / roomCount)

/**
 * Plateau de combat où chaque carte du camp visé perd de l'ATK, au passage du donut ; le total de chaque salle suit sa dernière carte touchée.
 * [mine] : la capacité est de votre camp, le donut roule sur les cartes adverses (en haut) ; sinon sur les vôtres (en bas).
 */
private fun satireFrame(run: Int, mine: Boolean = true): BattleTestUiState {
    val base = previewCombat()
    val roomCount = base.rooms.size
    val rooms = base.rooms.mapIndexed { room, r ->
        var lastHit = 0
        var hit = 0
        fun lose(slots: List<CardFaceUi?>): List<CardFaceUi?> = slots.mapIndexed { i, card ->
            if (card == null || card.status != com.saturne.cut.ui.components.battle.card.CardStatus.ALIVE) card
            else {
                val delay = hitMillis(room, i % 2, roomCount)
                lastHit = maxOf(lastHit, delay)
                hit++
                card.copy(atkBefore = card.atk + ATK_LOSS, boostAtk = -ATK_LOSS, boostDelayMillis = delay, statsDelayMillis = delay)
            }
        }
        val theirSlots = if (mine) lose(r.theirSlots) else r.theirSlots
        val mySlots = if (mine) r.mySlots else lose(r.mySlots)
        if (hit == 0) r
        else r.copy(
            theirSlots = theirSlots, mySlots = mySlots,
            theirAtk = if (mine) r.theirAtk - ATK_LOSS * hit else r.theirAtk,
            myAtk = if (mine) r.myAtk else r.myAtk - ATK_LOSS * hit,
            totalsBefore = RoomTotalsBefore(r.myPv, r.myAtk, r.theirPv, r.theirAtk, lastHit),
        )
    }
    return base.copy(
        rooms = rooms, isResolving = true, selectedCardId = null, selectedTitle = null,
        combat = CombatUi(
            run, 3, SATIRE_MILLIS.toLong(), focusRoom = 0,
            scene = AbilityScene(MythicAbility.SATIRE, mine = mine),
        ),
    )
}

@Composable
private fun SatireLoop(mine: Boolean) {
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(LOOP_MILLIS)
            run++
        }
    }
    // key(run) : tout l'écran est recréé à chaque tour de boucle, les cartes retrouvent leur ATK d'avant
    key(run) { BattleContent(satireFrame(run, mine), BattleActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Satire, en boucle (notre capacité)")
@Composable private fun SatireLoopPreview() = SatireLoop(mine = true)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Écran : Satire, en boucle (capacité adverse)")
@Composable private fun SatireLoopTheirsPreview() = SatireLoop(mine = false)

/** Instants figés (sur 6 600 ms) : le ciel (0,12), le tableau (0,22), la craie (0,34), la déchirure (0,52), le donut qui roule (0,78). */
@Composable
private fun SatireFrozen(progress: Float) = Box(Modifier.fillMaxSize()) {
    BattleContent(satireFrame(0), BattleActions())
    SatireOverlay(key = null, modifier = Modifier.fillMaxSize(), frozenProgress = progress)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Satire : le ciel du générique")
@Composable private fun SatireSkyPreview() = SatireFrozen(0.12f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Satire : le tableau arrive")
@Composable private fun SatireBoardPreview() = SatireFrozen(0.22f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Satire : la craie écrit")
@Composable private fun SatireChalkPreview() = SatireFrozen(0.34f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Satire : le ciel se déchire")
@Composable private fun SatireTearPreview() = SatireFrozen(0.52f)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Satire : le donut roule")
@Composable private fun SatireDonutPreview() = SatireFrozen(0.78f)
