package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.RoomUi

/** Abandon : demande confirmation avant de perdre la partie en cours et de revenir au menu. */
@Composable
internal fun AbandonDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Abandonner la partie ?") },
        text = { Text("La partie en cours sera perdue et vous reviendrez au menu.") },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abandonner") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Continuer à jouer") } },
    )
}

/** Nouvelle partie depuis le menu de la partie : confirmation avant de perdre la partie en cours. */
@Composable
internal fun NewGameDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle partie ?") },
        text = { Text("La partie en cours sera perdue et une nouvelle partie commencera.") },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text("Nouvelle partie") } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Continuer à jouer") } },
    )
}

/** Outils de test : journal complet de la partie. */
@Composable
internal fun GameLogDialog(lines: List<String>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Journal complet") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(lines) { line ->
                    Text(line, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp), fontWeight = if (line.startsWith("Tour")) FontWeight.Black else FontWeight.Normal)
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}

/** Outils de test : graine de la partie, avec relance à l'identique. */
@Composable
internal fun SeedDialog(seed: Long, onReplay: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Graine de la partie") },
        text = { Text("Graine : $seed\nLa même graine redonne les mêmes salles, les mêmes pioches et la même IA.") },
        confirmButton = { TextButton(onClick = onReplay, modifier = Modifier.heightIn(min = 48.dp)) { Text("Relancer avec cette graine") } },
        dismissButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}

/** Outils de test : choix des decks (changer relance la partie). */
@Composable
internal fun DecksDialog(state: BattleTestUiState, actions: BattleActions, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Choix des decks") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Changer de deck relance la partie.", fontSize = 13.sp)
                DeckGroup("Votre deck", state.decks, state.playerDeckId, actions.onSelectPlayerDeck)
                DeckGroup("Deck de l'adversaire", state.decks, state.opponentDeckId, actions.onSelectOpponentDeck)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}

@Composable
private fun DeckGroup(title: String, decks: List<DeckOption>, selectedId: String, onSelect: (String) -> Unit) {
    Text(title, fontWeight = FontWeight.Black, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    decks.forEach { deck ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = deck.id == selectedId, role = Role.RadioButton, onClick = { onSelect(deck.id) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = deck.id == selectedId, onClick = null)
            Text(deck.name, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** Info d'une salle, ouverte par un appui long ou un tap sans carte en main. */
@Composable
internal fun RoomInfoDialog(room: RoomUi, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (room.revealed) room.name else "Salle mystère") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (room.revealed) room.effectText.replaceFirstChar { it.uppercase() } else "Révélée au tour ${room.revealTurn}",
                    fontSize = 14.sp,
                )
                Text("Vous : ${room.myPv} PV · ${room.myAtk} ATK", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Adversaire : ${room.theirPv} PV · ${room.theirAtk} ATK", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Le plus de PV capture la salle.", fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fermer") } },
    )
}
