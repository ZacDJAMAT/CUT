package com.saturne.cut.ui.screens.deck

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.deck.DeckStructure
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.SlantedShape

private val GoldFace = Brush.verticalGradient(listOf(Color(0xFFFFEBA8), BattleColors.Gold, Color(0xFFD9A52B)))
private val ChipShape = RoundedCornerShape(10.dp)

/** Ce que la barre de filtres peut demander. */
internal class FilterActions(
    val onType: (DeckTypeFilter) -> Unit = {},
    val onToggleCost: (Int) -> Unit = {},
    val onToggleOnlyFit: () -> Unit = {},
    val onSort: (DeckSort) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onClear: () -> Unit = {},
)

/** Nombre de filtres actifs, affiché sur le bouton « Filtres » quand le panneau est replié. */
private fun DeckFilter.activeCount(): Int = costs.size + (if (type != DeckTypeFilter.ALL) 1 else 0) + (if (onlyFit) 1 else 0)

/**
 * Une seule ligne au repos : « Filtres » (le panneau se déploie dessous), la recherche et le tri. Le panneau regroupe le type,
 * les coûts **exacts** (on peut en allumer plusieurs, aucun allumé = tous) et « Compatibles », qui cache ce qui ne peut plus
 * entrer dans le deck. Il reste replié tant qu'on ne l'ouvre pas, pour laisser la place à la collection.
 */
@Composable
internal fun DeckFilterBar(filter: DeckFilter, actions: FilterActions, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    var searching by rememberSaveable { mutableStateOf(filter.query.isNotEmpty()) }
    var open by rememberSaveable(initiallyOpen) { mutableStateOf(initiallyOpen) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (searching) {
                SearchField(filter.query, actions.onQuery, onClose = { searching = false; actions.onQuery("") }, Modifier.weight(1f))
            } else {
                FilterToggle(open, filter.activeCount()) { open = !open }
                Spacer(Modifier.weight(1f))
                SquareButton(Icons.Filled.Search, "Rechercher une carte") { searching = true }
            }
            SortButton(filter.sort, actions.onSort)
        }
        AnimatedVisibility(
            visible = open && !searching,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DeckTypeFilter.entries.forEach { type -> TypeTab(type, filter.type == type, Modifier.weight(1f)) { actions.onType(type) } }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..DeckStructure.COST_FILTER_MAX).forEach { cost ->
                        CostChip(cost, cost in filter.costs, Modifier.weight(1f)) { actions.onToggleCost(cost) }
                    }
                    FitChip(filter.onlyFit, Modifier.weight(2.4f), actions.onToggleOnlyFit)
                }
            }
        }
    }
}

/** Bouton « Filtres » : ouvre ou replie le panneau, avec le nombre de filtres actifs en pastille dorée. */
@Composable
private fun FilterToggle(open: Boolean, active: Int, onClick: () -> Unit) {
    val description = "Filtres" + if (active > 0) ", $active actifs" else ""
    Box(
        Modifier
            .size(48.dp)
            .clip(ChipShape)
            .background(if (open) Brush.verticalGradient(listOf(Color(0xFF3F8AD6), Color(0xFF1B4F8C))) else Brush.verticalGradient(listOf(Color(0xFF283044), BattleColors.Panel)))
            .border(1.dp, if (open) Color.White else BattleColors.Mine.copy(alpha = 0.45f), ChipShape)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Tune, contentDescription = null, tint = BattleColors.OnDark, modifier = Modifier.size(22.dp))
        if (active > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).clip(CircleShape).background(GoldFace),
                contentAlignment = Alignment.Center,
            ) { Text("$active", color = Color(0xFF3A2A00), fontSize = 11.sp, fontWeight = FontWeight.Black) }
        }
    }
}

@Composable
private fun TypeTab(type: DeckTypeFilter, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val slant = with(LocalDensity.current) { 9.dp.toPx() }
    val shape = remember(slant) { SlantedShape(slant) }
    Box(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) Brush.verticalGradient(listOf(Color(0xFF3F8AD6), Color(0xFF1B4F8C))) else Brush.verticalGradient(listOf(Color(0xFF283044), BattleColors.Panel)))
            .border(1.dp, if (selected) Color.White else BattleColors.Mine.copy(alpha = 0.4f), shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(type.label, color = if (selected) Color.White else BattleColors.OnDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}

/** Pastille de coût exact ; la dernière, « 5+ », reçoit aussi les coûts plus grands. */
@Composable
private fun CostChip(cost: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val label = if (cost == DeckStructure.COST_FILTER_MAX) "$cost+" else "$cost"
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(ChipShape)
            .background(if (selected) GoldFace else Brush.verticalGradient(listOf(Color(0xFF283044), BattleColors.Panel)))
            .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else BattleColors.Energy.copy(alpha = 0.55f), ChipShape)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = "Coût $label" },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Color(0xFF3A2A00) else BattleColors.EnergyGlow, fontSize = 18.sp, fontWeight = FontWeight.Black)
    }
}

/** Interrupteur « Compatibles » : seules les cartes qui peuvent entrer dans le deck (ou y remplacer une autre). */
@Composable
private fun FitChip(checked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(ChipShape)
            .background(if (checked) Brush.verticalGradient(listOf(Color(0xFF3FBF78), Color(0xFF1F7A4A))) else Brush.verticalGradient(listOf(Color(0xFF283044), BattleColors.Panel)))
            .border(if (checked) 2.dp else 1.dp, if (checked) Color.White else BattleColors.Mine.copy(alpha = 0.4f), ChipShape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onClick() })
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            (if (checked) "✓ " else "") + "COMPATIBLES", color = if (checked) Color.White else BattleColors.OnDarkMuted,
            fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1,
        )
    }
}

@Composable
private fun SquareButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(ChipShape).background(BattleColors.Panel).border(1.dp, BattleColors.Mine.copy(alpha = 0.45f), ChipShape)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = description, tint = BattleColors.OnDark, modifier = Modifier.size(22.dp)) }
}

/** Tri : le mot du tri en cours dans un bouton, qui ouvre la liste. */
@Composable
private fun SortButton(sort: DeckSort, onSort: (DeckSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(48.dp).widthIn(min = 78.dp).clip(ChipShape).background(BattleColors.Panel).border(1.dp, BattleColors.Gold.copy(alpha = 0.7f), ChipShape)
                .clickable(onClickLabel = "Changer le tri", role = Role.Button) { open = true }
                .padding(horizontal = 10.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Tri : ${sort.label}" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text("↕ ${sort.label}", color = BattleColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = BattleColors.Panel) {
            DeckSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label, color = if (option == sort) BattleColors.Gold else BattleColors.OnDark,
                            fontWeight = if (option == sort) FontWeight.Black else FontWeight.Normal, style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    onClick = { open = false; onSort(option) },
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onClose: () -> Unit, modifier: Modifier) {
    // Le texte vit ici : il ne doit pas attendre l'aller-retour par le ViewModel pour suivre la frappe
    var text by rememberSaveable { mutableStateOf(query) }
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) requester.requestFocus() }
    BasicTextField(
        value = text,
        onValueChange = { text = it; onQuery(it) },
        singleLine = true,
        textStyle = TextStyle(color = BattleColors.OnDark, fontSize = 16.sp),
        cursorBrush = SolidColor(BattleColors.Gold),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = modifier.focusRequester(requester).semantics { contentDescription = "Rechercher une carte" },
        decorationBox = { field ->
            Row(
                Modifier.height(48.dp).clip(ChipShape).background(BattleColors.Panel).border(1.5.dp, BattleColors.Gold, ChipShape).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = BattleColors.Gold, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text("Titre d'une carte", color = BattleColors.OnDarkMuted, fontSize = 16.sp)
                    field()
                }
                Box(
                    Modifier.size(48.dp).clickable(onClickLabel = "Fermer la recherche", role = Role.Button) { text = ""; onClose() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, contentDescription = "Fermer la recherche", tint = BattleColors.OnDark, modifier = Modifier.size(20.dp)) }
            }
        },
    )
}

@Preview(widthDp = 400, name = "Filtres : repos, coûts 1-3 et compatibles, recherche")
@Composable
private fun DeckFilterBarPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        DeckFilterBar(DeckFilter(), FilterActions())
        DeckFilterBar(DeckFilter(type = DeckTypeFilter.FILMS, costs = setOf(1, 2, 3), onlyFit = true, sort = DeckSort.RARITY), FilterActions(), initiallyOpen = true)
        DeckFilterBar(DeckFilter(query = "Dune", costs = setOf(5)), FilterActions())
    }
}

@Preview(widthDp = 340, name = "Filtres : petit écran")
@Composable
private fun DeckFilterBarSmallPreview() = BattlePreviewSurface {
    DeckFilterBar(DeckFilter(type = DeckTypeFilter.PERSONS, costs = setOf(2, 4), onlyFit = true), FilterActions(), initiallyOpen = true)
}
