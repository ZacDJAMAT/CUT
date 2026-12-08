package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.board.OpponentHandStrip
import com.saturne.cut.ui.screens.battle.devtools.RoomTestBar

/** Premiers mots : la carte la plus chère de la main adverse. */
@Composable
internal fun SeenCardBanner(title: String, cost: Int) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Ink.copy(alpha = 0.6f)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            "Main adverse : $title (coût $cost)", color = BattleColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Message d'erreur de pose ou de tour. Il disparaît seul (voir BattleContent). */
@Composable
internal fun ErrorBanner(text: String) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Danger.copy(alpha = 0.35f)).padding(horizontal = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = "Erreur", tint = Color.White, modifier = Modifier.size(20.dp))
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

/**
 * Bande au-dessus des salles, réservée en permanence (un bandeau ne recouvre jamais les salles) : main adverse à découvert
 * (Fuite de Scénario), progression du combat, outils de la salle de test, ou bandeaux d'état.
 */
@Composable
internal fun BannerZone(state: BattleUiState, combat: CombatUi?, tight: Boolean, motion: Boolean, actions: BattleActions) {
    // Zone de bandeaux : sa place est réservée en permanence, un bandeau ne recouvre jamais les salles
    // Fuite de Scénario : la bande s'agrandit pour la main adverse, les salles se resserrent d'autant
    val leak = state.opponentHand
    val bannerReserve = if (tight) BattleLayout.bannerTightReserveHeight else BattleLayout.bannerReserveHeight
    val stripHeight = if (tight) BattleLayout.opponentHandTightHeight else BattleLayout.opponentHandHeight
    // En salle de test, la barre d'outils garde sa bande et la main adverse prend la sienne en dessous
    val testing = state.roomTest != null
    val zoneHeight by animateDpAsState(
        if (leak != null && !testing) stripHeight else bannerReserve, tween(if (motion) 300 else 0), label = "banner",
    )
    val shownOpponentCards = remember(state.gameId) { HashSet<String>() }
    // Au-dessus des salles : les cartes arrivent du haut à droite
    Box(Modifier.fillMaxWidth().zIndex(1f)) {
        Column {
            Box(Modifier.fillMaxWidth().height(zoneHeight), contentAlignment = Alignment.Center) {
                val progress = combat?.focusRoom != null && !combat.roomEffect
                if (leak != null && !testing && state.errorText == null && !progress) {
                    key(state.gameId) { OpponentHandStrip(leak, tight, onCardClick = { actions.onShowDetail(it) }, known = shownOpponentCards) }
                } else when {
                    progress -> CombatProgress(combat?.focusRoom ?: 0, state.rooms.size)
                    else -> if (state.roomTest != null && state.errorText == null) RoomTestBar(state, actions) else StatusBanners(state)
                }
            }
            if (leak != null && testing) {
                Box(Modifier.fillMaxWidth().height(stripHeight), contentAlignment = Alignment.Center) {
                    key(state.gameId) { OpponentHandStrip(leak, tight, onCardClick = { actions.onShowDetail(it) }, known = shownOpponentCards) }
                }
            }
        }
    }
}

/** Zone des bandeaux : seul le message d'erreur y apparaît, il disparaît seul. */
@Composable
private fun StatusBanners(state: BattleUiState) {
    val error = state.errorText
    val seen = state.seenOpponentCard
    Box(Modifier.fillMaxWidth().heightIn(max = BattleLayout.bannerHeight).fillMaxHeight(), contentAlignment = Alignment.Center) {
        if (error != null) ErrorBanner(error) else if (seen != null) SeenCardBanner(seen.title, seen.cost)
    }
}
