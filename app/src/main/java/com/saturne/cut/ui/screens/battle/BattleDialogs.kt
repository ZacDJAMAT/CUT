package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.HandBonusUi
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

/** Choisis ton histoire (Bandersnatch) : +8 ATK ou +8 PV. Refermer le dialogue choisit l'ATK. */
@Composable
internal fun ChooseStatDialog(title: String, onChoose: (StatChoice) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoose(StatChoice.ATK) },
        title = { Text("Choisis ton histoire") },
        text = { Text("$title : quel bonus pour cette carte ?") },
        confirmButton = { TextButton(onClick = { onChoose(StatChoice.ATK) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+8 ATK") } },
        dismissButton = { TextButton(onClick = { onChoose(StatChoice.PV) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+8 PV") } },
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
                // L'adversaire n'est jamais le deck du joueur
                DeckGroup("Deck de l'adversaire", state.decks.filter { it.id != state.playerDeckId }, state.opponentDeckId, actions.onSelectOpponentDeck)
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

/**
 * Info d'une salle, ouverte par un appui long ou un tap sans carte en main : titre, règle de la salle,
 * et les cartes de la main que cette règle touche (seulement si elle en touche).
 */
@Composable
internal fun RoomInfoDialog(room: RoomUi, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .clip(shape)
                .background(BattleColors.Panel)
                .border(2.dp, BattleColors.Gold, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RoomInfoHeader(title = if (room.revealed) room.name else "Salle Mystère", onClose = onClose)
            RoomRuleBox(
                if (room.revealed) room.effectText.replaceFirstChar { it.uppercase() } else "Révélée au tour ${room.revealTurn}",
            )
            if (room.revealed && room.handBonuses.isNotEmpty()) HandBonusBox("VOS CARTES CONCERNÉES PAR CET EFFET :", room.handBonuses)
            if (room.synergyHints.isNotEmpty()) HandBonusBox("VOS CARTES QUI S'ACTIVENT ICI :", room.synergyHints)
        }
    }
}

@Composable
private fun RoomInfoHeader(title: String, onClose: () -> Unit) {
    val style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    val outlinePx = with(LocalDensity.current) { 4.dp.toPx() }
    Box(Modifier.fillMaxWidth()) {
        // Titre doré à contour noir : le contour est dessiné sous le remplissage doré
        Box(Modifier.align(Alignment.Center).padding(horizontal = 40.dp)) {
            Text(
                title,
                style = style.copy(drawStyle = Stroke(width = outlinePx, join = StrokeJoin.Round)),
                color = Color.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                style = style,
                color = BattleColors.Gold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterEnd).size(40.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = BattleColors.OnDarkMuted)
        }
    }
}

/** Règle de la salle, dans un encadré sombre. */
@Composable
private fun RoomRuleBox(rule: String) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BattleColors.Ink)
            .border(1.dp, BattleColors.OnDark.copy(alpha = 0.12f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "RÈGLE DE CETTE SALLE :",
            color = BattleColors.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )
        Text(rule, color = BattleColors.OnDark, fontSize = 15.sp, lineHeight = 21.sp)
    }
}

/** Cartes de la main concernées (par l'effet de la salle ou par une synergie avec vos cartes déjà posées), avec le bonus (ou malus) qu'elles reçoivent. */
@Composable
private fun HandBonusBox(title: String, bonuses: List<HandBonusUi>) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BattleColors.Ink.copy(alpha = 0.5f))
            .border(1.dp, BattleColors.OnDark.copy(alpha = 0.12f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            color = BattleColors.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )
        bonuses.forEach { HandBonusRow(it) }
    }
}

@Composable
private fun HandBonusRow(bonus: HandBonusUi) {
    val tone = if (bonus.positive) BattleColors.EnergyGlow else BattleColors.StatMalus
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BattleColors.Panel)
            .border(1.dp, tone.copy(alpha = 0.6f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            bonus.title,
            modifier = Modifier.weight(1f),
            color = BattleColors.OnDark,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            bonus.label,
            modifier = Modifier.padding(start = 8.dp),
            color = tone,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
    }
}


