package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.collection.CollectionCategory
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.collection.Tally
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.DropdownTrigger
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.theme.toPalette

/** Or du compteur et de son menu : le même que l'icône du déclencheur. */
private val Gold = SheetColors.Accent

/** Largeur d'écran (dp) pour laquelle les seuils d'échelle ci-dessous ont été réglés. */
private const val REFERENCE_SCREEN_WIDTH_DP = 360f

/** Échelle de texte à partir de laquelle l'icône du compteur s'efface pour laisser la place au titre. */
private const val HIDE_ICON_FONT_SCALE = 1.5f

/**
 * Échelle de texte à partir de laquelle « possédées / total » (jusqu'à « 20440 / 20440 ») ne tient plus (tronqué dès 115 %)
 * dans la largeur maximale des actions de la barre du haut : on affiche alors le pourcentage, plus court,
 * pour qu'aucun nombre ne soit tronqué. Le détail complet reste dans le menu.
 */
private const val COMPACT_LABEL_FONT_SCALE = 1.15f

/** Au-delà de ce nombre de cartes possédées, « possédées / total » (≈ 164 dp avec l'icône) dépasse la largeur des actions même à 100 % : pourcentage. */
private const val COMPACT_LABEL_MIN_OWNED = 10_000

/** Largeur minimale du menu ; il s'élargit en grande police. */
private val MENU_MIN_WIDTH = 280.dp

/** Espace minimal entre un libellé et son nombre. */
private val LABEL_VALUE_GAP = 8.dp

/**
 * Action de la barre du haut : cartes possédées sur le total ; le tap déroule le détail (total, rareté, type).
 * Le libellé visible peut n'être qu'un nombre : les lecteurs d'écran entendent « 12 cartes sur 340 » et l'état du menu.
 */
@Composable
fun CollectionProgressAction(progress: CollectionProgress?, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    // Place réellement disponible : l'échelle de police compte, mais aussi la largeur de l'écran (référence 360 dp)
    val fontScale = LocalDensity.current.fontScale * (REFERENCE_SCREEN_WIDTH_DP / LocalConfiguration.current.screenWidthDp.coerceAtLeast(1))
    val showIcon = fontScale < HIDE_ICON_FONT_SCALE
    val overall = progress?.overall
    val compact = fontScale >= COMPACT_LABEL_FONT_SCALE || (overall?.owned ?: 0) >= COMPACT_LABEL_MIN_OWNED
    val label = when {
        overall == null -> stringResource(R.string.collection_progress_loading_label)
        // Moins de 1 % mais au moins une carte : « < 1 % » plutôt qu'un « 0 % » qui laisserait croire à une collection vide.
        compact && overall.owned > 0 && collectionProgressPercent(overall.owned, overall.total) == 0 ->
            stringResource(R.string.collection_progress_compact_low)
        compact -> stringResource(R.string.collection_progress_compact, collectionProgressPercent(overall.owned, overall.total))
        else -> "${overall.owned}"
    }
    val description = if (overall == null) {
        stringResource(R.string.collection_progress_loading)
    } else {
        pluralStringResource(R.plurals.collection_progress_description, overall.owned, overall.owned, overall.total)
    }
    Box(modifier) {
        DropdownTrigger(
            label = label,
            onClick = { expanded = true },
            leadingIcon = Icons.Default.Style.takeIf { showIcon },
            onClickLabel = stringResource(R.string.collection_progress_details),
            contentDescription = description,
            stateDescription = stringResource(
                if (expanded) R.string.collection_progress_expanded else R.string.collection_progress_collapsed,
            ),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = FieldBackground) {
            CollectionProgressMenuContent(progress)
        }
    }
}

/** Contenu du menu « Collection » : avancement global, puis par rareté et par type de carte. */
@Composable
fun CollectionProgressMenuContent(progress: CollectionProgress?, modifier: Modifier = Modifier) {
    // Largeur minimale seulement : en grande police, le menu s'élargit plutôt que de faire disparaître les nombres
    Column(modifier = modifier.widthIn(min = MENU_MIN_WIDTH).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (progress == null) {
            Text(stringResource(R.string.collection_progress_loading), color = SheetColors.OnDark.copy(0.7f), fontSize = 14.sp)
            return@Column
        }

        val overall = progress.overall
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                stringResource(R.string.collection_menu_owned),
                color = SheetColors.OnDark,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false).padding(end = LABEL_VALUE_GAP),
            )
            MenuValue(stringResource(R.string.collection_menu_owned_value, overall.owned, overall.percent()))
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(overall.fraction, Gold)

        MenuSection(stringResource(R.string.collection_menu_by_rarity))
        // Même ordre que les raretés de l'en-tête, de commune à mythique
        CardRarity.entries.forEach { rarity ->
            val palette = rarity.toPalette()
            TallyRow(rarity.label, progress.byRarity.getValue(rarity), palette.accent, palette.background)
        }

        MenuSection(stringResource(R.string.collection_menu_by_type))
        CollectionCategory.entries.forEach { category ->
            TallyRow(category.label, progress.byCategory.getValue(category), SheetColors.OnDark, Gold)
        }
    }
}

@Composable
private fun MenuSection(title: String) {
    Spacer(Modifier.height(14.dp))
    Text(title.uppercase(), color = SheetColors.OnDark.copy(0.55f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun TallyRow(label: String, tally: Tally, labelColor: Color, barColor: Color) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(
                label,
                color = labelColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f, fill = false).padding(end = LABEL_VALUE_GAP),
            )
            MenuValue(stringResource(R.string.collection_menu_tally, tally.owned, tally.total))
        }
        Spacer(Modifier.height(4.dp))
        ProgressBar(tally.fraction, barColor)
    }
}

/** Nombre à droite d'une ligne du menu : jamais coupé ni renvoyé à la ligne, c'est le libellé de gauche qui cède la place. */
@Composable
private fun MenuValue(value: String) {
    Text(value, color = SheetColors.OnDark.copy(0.8f), fontSize = 13.sp, softWrap = false, maxLines = 1)
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    LinearProgressIndicator(
        progress = { fraction },
        color = color,
        trackColor = SheetColors.OnDark.copy(0.1f),
        gapSize = 0.dp,
        drawStopIndicator = {}, // pas de point au bout de la barre,
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
    )
}

private fun Tally.percent(): Int = (fraction * 100).toInt()

/** Pourcentage de cartes possédées, arrondi vers le bas (100 % seulement si tout est possédé), borné à 0..100. */
internal fun collectionProgressPercent(owned: Int, total: Int): Int {
    if (total <= 0) return 0
    // Calcul en Long : owned * 100 ne doit pas déborder, même sur des valeurs aberrantes.
    return (owned.toLong() * 100 / total).coerceIn(0L, 100L).toInt()
}
