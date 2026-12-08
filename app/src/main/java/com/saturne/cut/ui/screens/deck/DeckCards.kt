package com.saturne.cut.ui.screens.deck

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.card.BattleCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.card.CardSize
import com.saturne.cut.ui.components.battle.HexBadge
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

/** Comment une carte se présente dans la construction de deck. */
enum class DeckCardState {
    NORMAL,
    /** Déjà dans le deck ouvert : sélectionnée et cochée. */
    IN_DECK,
    /** Possédée, mais sans place dans le deck ouvert : grisée comme une carte trop chère en combat. */
    UNFIT,
    /** À débloquer. */
    LOCKED,
    /** Carte du deck choisie pour être retirée ou échangée. */
    SELECTED,
    /** Carte du deck qui ne peut pas céder sa place à la carte qu'on veut ajouter. */
    DIMMED,
}

/** Largeur / hauteur d'une carte de la main, le format de toutes les cartes du deck. */
internal val DECK_CARD_RATIO = CardSize.HAND.widthDp / CardSize.HAND.heightDp

/**
 * La carte de combat de la main ([BattleCard]) à la largeur disponible : miniature fidèle, pastilles comprises. Les flammes
 * des pastilles restent figées, des dizaines de cartes étant visibles à la fois ; seules les mythiques possédées gardent leurs éclairs.
 */
@Composable
internal fun DeckBattleCard(card: DeckCardItem, modifier: Modifier = Modifier, state: DeckCardState = DeckCardState.NORMAL) {
    BoxWithConstraints(modifier.aspectRatio(DECK_CARD_RATIO)) {
        val density = LocalDensity.current
        val scale = maxWidth / CardSize.HAND.widthDp.dp
        // Lu avant de figer la carte : les éclairs d'une mythique restent animés, sauf animations réduites
        val motion = rememberMotionEnabled()
        val alpha = when (state) {
            DeckCardState.IN_DECK -> 0.55f
            DeckCardState.LOCKED -> 0.6f
            DeckCardState.DIMMED -> 0.4f
            else -> 1f
        }
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            ProvideMotionEnabled(false) {
                BattleCard(
                    card.toFace(), CardSize.HAND, Modifier.fade(alpha),
                    // Les éclairs distinguent les mythiques acquises : une carte à débloquer n'en a pas
                    lightning = state != DeckCardState.LOCKED,
                    lightningMotion = motion,
                    selected = state == DeckCardState.IN_DECK || state == DeckCardState.SELECTED,
                    unavailable = when (state) {
                        DeckCardState.UNFIT -> "sans place dans le deck"
                        DeckCardState.LOCKED -> "à débloquer"
                        else -> null
                    },
                )
            }
        }
        if (state == DeckCardState.IN_DECK) {
            HexBadge("✓", BattleColors.Pv, "Dans le deck", Modifier.align(Alignment.Center), size = maxWidth * 0.42f)
        }
    }
}

/**
 * Transparence qui ne rogne pas les pastilles : `Modifier.alpha` coupe le dessin aux bords de la carte, alors qu'elles
 * débordent. La couche hors écran est donc plus grande que la carte.
 */
private fun Modifier.fade(alpha: Float): Modifier = if (alpha == 1f) this else drawWithContent {
    val paint = Paint().apply { this.alpha = alpha }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-size.width * 0.2f, -size.height * 0.2f, size.width * 1.2f, size.height * 1.2f), paint)
        drawContent()
        canvas.restore()
    }
}

/** Toucher et appui long, comme en combat : l'appui long ouvre la fiche de la carte. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.deckCardGestures(onClick: () -> Unit, onLongClick: () -> Unit, clickLabel: String): Modifier =
    combinedClickable(onClickLabel = clickLabel, onLongClickLabel = "Voir la fiche", onLongClick = onLongClick, onClick = onClick)

@Preview(widthDp = 420, name = "Deck : états d'une carte")
@Composable
private fun DeckCardStatesPreview() = BattlePreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DeckCardState.entries.forEachIndexed { i, state ->
            Box { DeckBattleCard(DeckPreviewData.films[i], Modifier.width(52.dp), state) }
        }
    }
}

@Preview(widthDp = 380, name = "Deck : types et raretés")
@Composable
private fun DeckCardKindsPreview() = BattlePreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(DeckPreviewData.persons[0], DeckPreviewData.persons[3], DeckPreviewData.films[7], DeckPreviewData.mythic)
            .forEach { DeckBattleCard(it, Modifier.width(78.dp)) }
    }
}
