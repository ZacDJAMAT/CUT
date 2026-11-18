package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.saturne.cut.ui.components.battle.BattleColors

/**
 * Choix du deck du joueur, ouvert par le bouton « Deck » du menu de combat. Chaque deck montre son style de jeu, les
 * totaux de ses films et, sur demande, ses 12 cartes. L'adversaire est tiré au hasard parmi les autres decks à chaque partie.
 */
@Composable
fun DeckPickerDialog(
    decks: List<DeckOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 640.dp)
                .clip(shape)
                .background(BattleColors.Panel)
                .border(2.dp, BattleColors.Gold, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Choisir votre deck", color = BattleColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                "Cinq decks du même niveau (même coût, mêmes personnes), qui diffèrent par le style de leurs films. " +
                    "L'adversaire joue un des quatre autres, tiré au hasard à chaque partie.",
                color = BattleColors.OnDarkMuted, fontSize = 13.sp, lineHeight = 18.sp,
            )
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(decks, key = { it.id }) { deck -> DeckRow(deck, selected = deck.id == selectedId, onSelect = { onSelect(deck.id) }) }
            }
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                Text("Fermer", color = BattleColors.Gold, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DeckRow(deck: DeckOption, selected: Boolean, onSelect: () -> Unit) {
    var expanded by rememberSaveable(deck.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (selected) BattleColors.Gold else BattleColors.OnDark.copy(alpha = 0.15f)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BattleColors.Ink)
            .border(BorderStroke(if (selected) 2.dp else 1.dp, borderColor), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected, onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = BattleColors.Gold, unselectedColor = BattleColors.OnDarkMuted),
            )
            Column(Modifier.padding(start = 10.dp)) {
                Text(deck.name, color = BattleColors.OnDark, fontSize = 17.sp, fontWeight = FontWeight.Black)
                if (deck.description.isNotBlank()) Text(deck.description, color = BattleColors.OnDarkMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (deck.summary.isNotBlank()) Text(deck.summary, color = BattleColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(if (expanded) "Masquer les cartes" else "Voir les cartes", color = BattleColors.OnDark, fontSize = 13.sp)
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                deck.cards.forEach { Text(it, color = BattleColors.OnDark, fontSize = 12.sp, lineHeight = 16.sp) }
            }
        }
    }
}
