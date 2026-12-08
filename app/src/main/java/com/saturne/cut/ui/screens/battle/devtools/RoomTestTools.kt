package com.saturne.cut.ui.screens.battle.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleTestUiState

/*
 * Outils de développement « Salles de test » : pratiques avant d'être jolis.
 */

/** Choix des salles (boutons 1, 2, 3 : la position) et des réglages, puis lancement d'une partie ou du parcours. */
@Composable
fun RoomTestDialog(onStart: (RoomTestSetup) -> Unit, onClose: () -> Unit) {
    var setup by remember { mutableStateOf(RoomTestSetup()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Salles de test") },
        text = {
            Column {
                Text(
                    setup.rooms.mapIndexed { i, e -> "${i + 1} : ${e?.let { RoomInfo.of(it).cinemaName } ?: "hasard"}" }.joinToString(" · "),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                )
                Toggle("Énergie illimitée (vous)", setup.unlimitedEnergy) { setup = setup.copy(unlimitedEnergy = it) }
                Toggle("Main complète (les deux camps)", setup.fullHand) { setup = setup.copy(fullHand = it) }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(RoomTestSetup.TOUR_ROOMS, key = { it }) { effect ->
                        RoomRow(effect, setup.rooms) { position ->
                            // Toucher la position déjà choisie la rend au hasard
                            val rooms = setup.rooms.toMutableList()
                            rooms[position] = if (rooms[position] == effect) null else effect
                            setup = setup.copy(rooms = rooms)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onStart(setup) }) { Text("Lancer") } },
        dismissButton = {
            // Le parcours démarre à la salle choisie en position 1, sinon à la première
            TextButton(onClick = { onStart(setup.copy(tour = true).let { if (it.rooms.first() == null) it.moved(0) else it }) }) {
                Text("Parcours")
            }
        },
    )
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked, onChange)
    }
}

@Composable
private fun RoomRow(effect: RoomEffect, chosen: List<RoomEffect?>, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(RoomInfo.of(effect).cinemaName, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        for (position in chosen.indices) {
            val on = chosen[position] == effect
            Box(
                Modifier.size(36.dp).background(if (on) BattleColors.Gold else Color.Gray.copy(alpha = 0.25f)).clickable { onPick(position) },
                contentAlignment = Alignment.Center,
            ) { Text("${position + 1}", fontWeight = FontWeight.Black, color = if (on) Color.Black else Color.Unspecified) }
        }
    }
}

/** Barre de test en partie, à la place des bandeaux : salle observée (toucher : quoi vérifier), précédente, suivante, relance. */
@Composable
internal fun RoomTestBar(state: BattleTestUiState, actions: BattleActions) {
    val setup = state.roomTest ?: return
    var help by remember { mutableStateOf(false) }
    val watched = setup.rooms.filterNotNull()
    val first = setup.rooms.first()
    val title = if (setup.tour && first != null) {
        "${RoomTestSetup.TOUR_ROOMS.indexOf(first) + 1}/${RoomTestSetup.TOUR_ROOMS.size} ${RoomInfo.of(first).cinemaName}"
    } else {
        watched.joinToString(" · ") { RoomInfo.of(it).cinemaName }.ifEmpty { "Salles au hasard" }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(max = BattleLayout.bannerHeight).fillMaxHeight().background(Color.Black.copy(alpha = 0.7f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (setup.tour) BarButton("◀") { actions.onRoomTestStep(-1) }
        Text(
            "$title  ⓘ", Modifier.weight(1f).clickable { help = true }.padding(horizontal = 4.dp),
            color = BattleColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        BarButton("↻") { actions.onNewGame() }
        if (setup.tour) BarButton("▶") { actions.onRoomTestStep(1) }
    }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("À vérifier") },
            text = {
                Text(
                    watched.joinToString("\n\n") { "${RoomInfo.of(it).cinemaName} : ${roomTestChecklist(it)}" }
                        .ifEmpty { "Aucune salle imposée." },
                )
            },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Fermer") } },
        )
    }
}

@Composable
private fun BarButton(label: String, onClick: () -> Unit) {
    Box(Modifier.size(width = 44.dp, height = 40.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
    }
}
