package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.saturne.cut.R
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.components.BilletAmount
import com.saturne.cut.ui.components.CurrencyBadge
import com.saturne.cut.ui.components.CurrencyLook
import com.saturne.cut.ui.components.LocalWallet
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.FitText
import com.saturne.cut.ui.components.battle.actLabel
import com.saturne.cut.ui.components.battle.board.ClapBadge
import com.saturne.cut.ui.components.battle.board.PlayerBanner
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.online.OnlineStakeUi
import com.saturne.cut.ui.screens.battle.online.clapBlockText
import kotlinx.coroutines.flow.MutableStateFlow

/** Emplacement central fixe : le clap et l'acte y sont centrés sur l'écran, les bandeaux se partagent le reste à égalité. */
private val CENTER_SLOT_WIDTH = 120.dp

/** Taille du libellé d'acte : la plus grande qui tient dans l'emplacement central, sans descendre sous [ACT_LABEL_MIN_DP]. */
private const val ACT_LABEL_MAX_DP = 12f
private const val ACT_LABEL_TIGHT_MAX_DP = 10f
private const val ACT_LABEL_MIN_DP = 7f

/** Hauteur des bandeaux joueurs, sous la hauteur de la barre pour laisser de la marge au-dessus et en dessous. */
private val BANNER_HEIGHT = 40.dp
private val BANNER_TIGHT_HEIGHT = 32.dp

/** Le montant de la mise sous le clap : taille du texte et de l'icône, et gonflement à chaque changement. */
private const val STAKE_AMOUNT_SP = 13
private val STAKE_ICON = 24.dp
private const val STAKE_PULSE_SCALE = 1.25f
private const val STAKE_PULSE_MS = 70

/** Combien la rangée cagnotte et mise peut dépasser à droite de la bannière, vers le centre libre sous le clap. */
private val STAKE_ROW_OVERFLOW = 16.dp

/** Ombre du montant : lisible sur le clap sans fond. */
private val STAKE_SHADOW = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 4f), blurRadius = 14f)

/** La cagnotte sous ma bannière : tout le badge est réduit à cette échelle. */
private const val WALLET_SCALE = 0.72f
private val WALLET_GAP = 3.dp

/** Marge à gauche de la cagnotte : le badge ne touche pas le bord de l'écran. */
private val WALLET_MARGIN = 6.dp

/** Fond sombre du montant de la mise. */
private val STAKE_BACKDROP = Color.Black.copy(alpha = 0.45f)

/**
 * Pose [content] sous son parent sans lui prendre de place : le parent garde sa taille, le contenu déborde (la barre du
 * haut se dessine au-dessus du reste, rien ne le coupe). Mesuré sans borne de hauteur, pour qu'aucun texte ne soit tronqué ;
 * [extraWidth] le laisse aussi déborder à droite.
 */
@Composable
private fun Hanging(offsetY: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, extraWidth: androidx.compose.ui.unit.Dp = 0.dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val maxWidth = constraints.maxWidth + extraWidth.roundToPx()
        val placeables = measurables.map { it.measure(Constraints(0, maxWidth, 0, Constraints.Infinity)) }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        layout(width, 0) { placeables.forEach { it.placeRelative(0, offsetY.roundToPx()) } }
    }
}

/**
 * La mise sous ma bannière, à droite de la cagnotte : le montant et l'icône des billets, droits, en blanc. Elle se lit avec le clap par TalkBack ([clapDescription]). Le montant gonfle un instant à chaque changement, et sa position est
 * celle que visent les billets ([anchors]).
 */
@Composable
private fun StakeAmount(pot: () -> Int, anchors: StakeAnchors?) {
    // Lu ici seulement : un billet arrivé ne recompose que le montant, pas toute la barre
    val amount = pot()
    val motion = rememberSystemMotionEnabled()
    val scale = remember { Animatable(1f) }
    var shown by remember { mutableIntStateOf(amount) }
    LaunchedEffect(amount) {
        if (amount == shown) return@LaunchedEffect
        shown = amount
        if (!motion) return@LaunchedEffect
        scale.snapTo(1f)
        scale.animateTo(STAKE_PULSE_SCALE, tween(STAKE_PULSE_MS))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    BilletAmount(
        amount, fontSize = STAKE_AMOUNT_SP.sp, color = Color.White, iconSize = STAKE_ICON, shadow = STAKE_SHADOW, gap = 0.dp,
        modifier = Modifier
            .onGloballyPositioned { anchors?.pot = it.boundsInRoot().center }
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            // Fond sombre : le montant se lit quel que soit le décor derrière
            .background(STAKE_BACKDROP, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clearAndSetSemantics {},
    )
}

/**
 * Ma cagnotte sous ma bannière, en petit : le solde du compte, qui baisse quand mes billets partent vers la mise. Rien de
 * l'adversaire. Pendant le match, c'est mon solde d'avant la mise moins ce qui est déjà parti ([transfer]) ; une fois la
 * partie finie, le solde réel du compte. Sans solde connu (aperçu), rien.
 */
@Composable
private fun MyWallet(stake: OnlineStakeUi, transfer: StakeTransfer?, anchors: StakeAnchors?) {
    val flow = LocalWallet.current ?: remember { MutableStateFlow(Wallet.EMPTY) }
    val wallet by flow.collectAsState()
    val known = LocalWallet.current != null
    val before = stake.balance ?: if (known) wallet.billets + stake.base else return
    val shown = when {
        stake.net != null && known -> wallet.billets
        else -> before - (transfer?.moved ?: stake.stake)
    }.coerceAtLeast(0)
    CurrencyBadge(
        shown, CurrencyLook.BILLET, rememberSystemMotionEnabled(), scale = WALLET_SCALE,
        modifier = Modifier.padding(start = WALLET_MARGIN).onGloballyPositioned { anchors?.wallet = it.boundsInRoot().center },
    )
}

/** Ce que TalkBack lit sur le clap d'un match misé : la mise, puis ce que fait le clap. */
@Composable
private fun clapDescription(stake: OnlineStakeUi): String {
    val amount = stringResource(R.string.stake_description, stake.stake * 2)
    val blocked = stake.blocked
    val action = when {
        stake.canClap -> stringResource(R.string.stake_clap_action)
        blocked != null -> clapBlockText(blocked)
        stake.clapped -> stringResource(R.string.stake_clap_done)
        else -> stringResource(R.string.stake_clap_unavailable)
    }
    return "$amount. $action"
}

/**
 * Barre du haut : bannière du joueur, clap au centre exact de l'écran et bannière adverse. Match misé : ma cagnotte sous ma
 * bannière, la mise sous le clap ; [transfer] mène leurs montants (billets qui partent de la cagnotte et de la bannière
 * adverse vers la mise), [anchors] reçoit leurs positions. Sans [transfer] (aperçus), la mise est celle de l'état.
 */
@Composable
internal fun BattleTopBar(
    state: BattleUiState,
    tight: Boolean,
    onClapPositioned: (Offset) -> Unit,
    onClapClick: () -> Unit,
    transfer: StakeTransfer? = null,
    anchors: StakeAnchors? = null,
) {
    val bannerHeight = if (tight) BANNER_TIGHT_HEIGHT else BANNER_HEIGHT
    val stake = state.online?.stake
    Row(
        Modifier
            // Au-dessus de la zone du dessous : ce qui déborde de la barre (cagnotte, mise) n'est pas recouvert
            .zIndex(1f)
            .fillMaxWidth()
            .height(if (tight) BattleLayout.topBarTightHeight else BattleLayout.topBarHeight)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Deux bandeaux au même poids : l'emplacement central est exactement au milieu de la barre
        Column(Modifier.weight(1f)) {
            PlayerBanner(state.playerName, isMine = true, modifier = Modifier.fillMaxWidth().height(bannerHeight))
            // Sous ma bannière, sans prendre de place dans la barre : la cagnotte à gauche, la mise à droite
            if (stake != null) {
                Hanging(WALLET_GAP, extraWidth = STAKE_ROW_OVERFLOW) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        MyWallet(stake, transfer, anchors)
                        StakeAmount({ transfer?.pot ?: (stake.stake * 2) }, anchors)
                    }
                }
            }
        }

        // Centre : libellé de l'acte au-dessus du clap, pour toujours savoir où l'on en est
        Column(Modifier.width(CENTER_SLOT_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
            // Le libellé grandit jusqu'à la largeur de l'emplacement puis rétrécit pour rester entier
            FitText(
                actLabel(state.act),
                color = Color.White,
                maxDp = if (tight) ACT_LABEL_TIGHT_MAX_DP else ACT_LABEL_MAX_DP,
                minDp = ACT_LABEL_MIN_DP,
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
            // Centre : Clap de cinéma 3D stylisé ("Clap!") 
            val clapSize = if (tight) 40.dp else 46.dp
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ClapBadge(
                    size = clapSize,
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .onGloballyPositioned { onClapPositioned(it.boundsInRoot().center) },
                    onClick = onClapClick,
                    dimmed = stake?.canClap == false,
                    description = stake?.let { clapDescription(it) } ?: stringResource(R.string.clap_description),
                )
            }
        }

        Column(Modifier.weight(1f)) {
            PlayerBanner(
                state.opponentName, isMine = false,
                modifier = Modifier.fillMaxWidth().height(bannerHeight).onGloballyPositioned { anchors?.opponent = it.boundsInRoot().center },
            )
        }
    }
}
