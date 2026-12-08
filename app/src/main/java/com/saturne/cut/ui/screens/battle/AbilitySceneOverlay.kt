package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.ui.components.battle.board.HandCardSpot
import com.saturne.cut.ui.components.battle.board.HandCardSpots
import com.saturne.cut.ui.components.battle.effects.BandersnatchOverlay
import com.saturne.cut.ui.components.battle.effects.CliffhangerOverlay
import com.saturne.cut.ui.components.battle.effects.DeadlyGameOverlay
import com.saturne.cut.ui.components.battle.effects.InfiltrationOverlay
import com.saturne.cut.ui.components.battle.effects.PandoraWaveOverlay
import com.saturne.cut.ui.components.battle.effects.PremiersMotsOverlay
import com.saturne.cut.ui.components.battle.effects.ProduitsDerivesOverlay
import com.saturne.cut.ui.components.battle.effects.PsychoseOverlay
import com.saturne.cut.ui.components.battle.effects.RaccordInvisibleOverlay
import com.saturne.cut.ui.components.battle.effects.SansPelliculeOverlay
import com.saturne.cut.ui.components.battle.effects.SatireOverlay
import com.saturne.cut.ui.components.battle.effects.SummerHeatOverlay
import com.saturne.cut.ui.components.battle.effects.TimeFreezeOverlay
import com.saturne.cut.ui.components.battle.effects.TrucageOverlay

/**
 * Animation sur mesure de la capacité dont on voit les effets, par-dessus le plateau. [key] : l'image du déroulé (une nouvelle
 * image relance l'animation), [stelas] : stèles mesurées des salles, [top] : haut de l'écran dans la fenêtre, [handSpots] : places
 * des cartes de la main, [frozenProgress] : aperçus seulement, fige l'animation à cet instant.
 */
@Composable
internal fun AbilitySceneOverlay(
    scene: AbilityScene,
    key: Int,
    stelas: Map<Int, Rect>,
    top: Float,
    handSpots: HandCardSpots,
    frozenProgress: Float?,
    /** Premiers mots, Piratage : la carte de l'animation se pose, la vraie revient dans la main. */
    onLentCardLanded: () -> Unit,
) {
    when (scene.ability) {
        MythicAbility.SORTIE_ESTIVALE -> SummerHeatOverlay(fromTop = scene.mine, key = key, modifier = Modifier.fillMaxSize())
        MythicAbility.VAGUE_3D -> PandoraWaveOverlay(lower = scene.mine, key = key, modifier = Modifier.fillMaxSize())
        MythicAbility.PORTE_FERMEE -> PsychoseOverlay(
            centerX = (scene.room + 0.5f) / scene.roomCount, halfWidth = 0.5f / scene.roomCount, mine = scene.mine, key = key,
            modifier = Modifier.fillMaxSize(),
        )
        MythicAbility.TEMPS_FIGE -> TimeFreezeOverlay(
            centerX = (scene.room + 0.5f) / scene.roomCount, halfWidth = 0.5f / scene.roomCount, key = key, modifier = Modifier.fillMaxSize(),
        )
        MythicAbility.SATIRE -> SatireOverlay(
            key = key, modifier = Modifier.fillMaxSize(), hitTop = scene.mine, measures = stelas, top = top,
        )
        MythicAbility.TRUCAGE -> TrucageOverlay(
            trick = scene.trick, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount,
        )
        MythicAbility.RACCORD_INVISIBLE -> RaccordInvisibleOverlay(
            move = scene.trick, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, originRoom = scene.room, originSeat = scene.originSeat,
        )
        MythicAbility.PRODUITS_DERIVES -> ProduitsDerivesOverlay(
            spawns = scene.spawns, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, originRoom = scene.room, originSeat = scene.originSeat,
            inTopGrid = !scene.mine,
        )
        MythicAbility.INFILTRATION -> InfiltrationOverlay(
            spawns = scene.spawns, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, originRoom = scene.room, originSeat = scene.originSeat,
            fromTop = !scene.mine,
        )
        MythicAbility.CLIFFHANGER -> CliffhangerOverlay(
            resume = scene.resume, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, room = scene.room, seat = scene.originSeat, inTop = !scene.mine,
        )
        MythicAbility.SANS_PELLICULE -> SansPelliculeOverlay(
            key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, room = scene.room, seat = scene.originSeat, inTop = !scene.mine,
        )
        MythicAbility.CHOISIS_TON_HISTOIRE -> BandersnatchOverlay(
            choice = scene.choice, key = key, modifier = Modifier.fillMaxSize(), frozenProgress = frozenProgress,
            measures = stelas, top = top, roomCount = scene.roomCount, room = scene.room, seat = scene.originSeat, inTop = !scene.mine,
            showPanel = scene.mine,
        )
        MythicAbility.PREMIERS_MOTS -> PremiersMotsOverlay(
            seen = scene.seen, key = key, modifier = Modifier.fillMaxSize(), fromTop = scene.mine,
            handIndex = scene.handIndex, handSize = scene.handSize, frozenProgress = frozenProgress, mythic = scene.mythic,
            onLanding = onLentCardLanded,
            // Notre carte : sa place réelle dans la main, dans le repère de l'écran (la main n'est pas mesurée pour la capacité adverse)
            from = scene.seen?.takeIf { !scene.mine }?.let { seen -> handSpots[seen.id] }
                ?.let { HandCardSpot(it.bounds.translate(0f, -top), it.rotationDeg) },
        )
        MythicAbility.JEU_MORTEL -> DeadlyGameOverlay(
            centerX = (scene.room + 0.5f) / scene.roomCount, halfWidth = 0.5f / scene.roomCount, mine = scene.mine, shootMs = scene.shootMs,
            key = key, modifier = Modifier.fillMaxSize(), measures = stelas, targetRoom = scene.room, top = top,
        )
        else -> Unit
    }
}
