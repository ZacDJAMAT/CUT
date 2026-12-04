package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.RarityStar
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.theme.toPalette

/** Style des puces de type : pilule arrondie, dorée pleine quand elle est sélectionnée. */
private val PILL_TEXT_SIZE = 14.sp
private val PILL_HORIZONTAL_PADDING = 16.dp
private val PILL_VERTICAL_PADDING = 9.dp
private const val PILL_IDLE_BORDER_ALPHA = 0.25f

/** Diamètre de la pastille de rareté ; sa cible tactile est portée à 48 dp. */
private val RARITY_CHIP_SIZE = 44.dp

/** Agrandissement de l'étoile dans la pastille de rareté (environ 17 à 22 dp selon la rareté). */
private const val FILTER_STAR_SCALE = 1.7f

/** Opacité du fond d'une rareté non choisie : à peine teintée, pour trancher avec le fond plein d'une rareté choisie. */
private const val RARITY_IDLE_ALPHA = 0.12f

/**
 * Fond d'une rareté choisie : nettement plus teinté qu'au repos, sans être plein, pour que l'étoile commune et l'étoile rare,
 * proches de leur fond, restent lisibles (≥ 3:1). Le choix se lit surtout au liseré épais et à la coche.
 */
private const val RARITY_SELECTED_ALPHA = 0.45f

/** Liseré d'une rareté au repos, assez contrasté sur le fond de la feuille (≥ 3:1, mythique comprise). */
private const val RARITY_IDLE_BORDER_ALPHA = 0.6f
private val RARITY_IDLE_BORDER = 1.5.dp

/** Liseré épais d'une rareté choisie : c'est lui, plus que le fond, qui marque le choix. */
private val RARITY_SELECTED_BORDER = 2.5.dp

/** Coche d'une rareté choisie : disque doré, icône, et anneau sombre qui la détache de la pastille. */
private val CHECK_BADGE_SIZE = 16.dp
private val CHECK_ICON_SIZE = 12.dp
private val CHECK_BADGE_RING = 1.dp

/**
 * Type de carte écrit en entier ; doré plein avec texte noir quand il est sélectionné.
 */
@Composable
internal fun TypePill(label: String, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Text(
        text = label,
        color = if (selected) Color.Black else Color.White,
        fontSize = PILL_TEXT_SIZE,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(if (selected) SheetColors.Accent else Color.Transparent)
            .border(BorderStroke(1.dp, if (selected) SheetColors.Accent else Color.White.copy(PILL_IDLE_BORDER_ALPHA)), shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = PILL_HORIZONTAL_PADDING, vertical = PILL_VERTICAL_PADDING),
    )
}

/**
 * Pastille ronde avec l'étoile d'une rareté (la même que sur les cartes), aux couleurs franches de la rareté :
 * liserée et légèrement teintée au repos ; plus teintée, cerclée d'un liseré épais et marquée d'une coche quand elle est choisie,
 * pour que le choix ne se lise pas qu'à la couleur. L'étoile porte le nom de la rareté pour les lecteurs d'écran ;
 * la coche est muette, l'état « coché » étant déjà annoncé par la case à cocher.
 */
@Composable
internal fun RarityChip(rarity: CardRarity, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    // Le nœud cliquable couvre toute la cible de 48 dp ; le disque de 44 dp est centré dedans. La coche déborde du disque :
    // le rognage rond porte sur le disque seul, et l'onde du tap reste ronde sans rognage
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = selected,
                interactionSource = null,
                indication = ripple(bounded = false, radius = RARITY_CHIP_SIZE / 2),
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(RARITY_CHIP_SIZE)) {
            RarityDisc(rarity, selected)
        }
    }
}

/** Disque, étoile et coche d'une [RarityChip], à la taille de son parent. */
@Composable
private fun BoxScope.RarityDisc(rarity: CardRarity, selected: Boolean) {
    val palette = rarity.toPalette()
    Box(
        modifier = Modifier
            .matchParentSize()
            .clip(CircleShape)
            .background(palette.background.copy(alpha = if (selected) RARITY_SELECTED_ALPHA else RARITY_IDLE_ALPHA))
            .border(
                if (selected) {
                    BorderStroke(RARITY_SELECTED_BORDER, palette.accent)
                } else {
                    BorderStroke(RARITY_IDLE_BORDER, palette.accent.copy(alpha = RARITY_IDLE_BORDER_ALPHA))
                },
                CircleShape,
            ),
    )
    RarityStar(rarity = rarity, scale = FILTER_STAR_SCALE, modifier = Modifier.align(Alignment.Center))
    if (selected) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = SheetColors.Background,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(CHECK_BADGE_SIZE)
                .clip(CircleShape)
                .background(SheetColors.Accent)
                // Anneau sombre : la coche dorée se détache aussi de la pastille légendaire, dorée elle aussi
                .border(CHECK_BADGE_RING, SheetColors.Background, CircleShape)
                .padding((CHECK_BADGE_SIZE - CHECK_ICON_SIZE) / 2),
        )
    }
}
