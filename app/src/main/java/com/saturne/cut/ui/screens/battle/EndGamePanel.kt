package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.RoomArt
import com.saturne.cut.ui.components.battle.roomThemeGradient

/** Fin de partie : résultat en grand, une carte par salle, totaux de PV, départage éventuel. « Nouvelle partie » est l'action principale. */
@Composable
fun EndGamePanel(
    end: EndGameUi,
    onViewBoard: () -> Unit,
    onReplay: () -> Unit,
    onNewGame: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = when (end.result) {
        GameResult.VICTORY -> BattleColors.Gold
        GameResult.DEFEAT -> BattleColors.Theirs
        GameResult.DRAW -> BattleColors.OnDark
    }
    val icon: ImageVector = when (end.result) {
        GameResult.VICTORY -> Icons.Filled.EmojiEvents
        GameResult.DEFEAT -> Icons.Filled.SentimentDissatisfied
        GameResult.DRAW -> Icons.Filled.Balance
    }
    Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 720.dp).clip(RoundedCornerShape(18.dp)).background(BattleColors.Panel).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(48.dp))
            Text(
                end.title, color = tint, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Assertive },
            )
            Text("Salles gagnées : vous ${end.roomsMine}, adversaire ${end.roomsTheirs}", color = BattleColors.OnDarkMuted, fontSize = 13.sp)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                end.rooms.forEach { RoomResultCard(it) }
                Text(
                    "PV totaux : vous ${end.totalPvMine}, adversaire ${end.totalPvTheirs}", color = BattleColors.OnDark,
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
                end.tiebreakText?.let {
                    Text(it, color = BattleColors.Gold, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            Button(
                onClick = onNewGame,
                colors = ButtonDefaults.buttonColors(containerColor = BattleColors.Action, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text("Nouvelle partie", fontSize = 16.sp, fontWeight = FontWeight.Black) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onViewBoard, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Voir le plateau", fontSize = 14.sp, color = BattleColors.OnDark, textAlign = TextAlign.Center)
                }
                // Secondaire : rejouer exactement la même partie (mêmes salles, mêmes pioches) ; le mot « graine » reste dans le menu de test
                TextButton(onClick = onReplay, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("Rejouer la même partie", fontSize = 14.sp, color = BattleColors.OnDark, textAlign = TextAlign.Center)
                }
            }
            // Sortie du mode combat : retour au menu Combat (la barre de navigation revient)
            TextButton(onClick = onMenu, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Retour au menu", fontSize = 14.sp, color = BattleColors.OnDarkMuted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun RoomResultCard(room: EndRoomUi) {
    val (label, icon) = when (room.result) {
        RoomResult.MINE -> "À vous" to Icons.Filled.Check
        RoomResult.THEIRS -> "À l'adversaire" to Icons.Filled.Close
        RoomResult.TIED -> "Égalité : personne" to Icons.Filled.Balance
    }
    val tint = when (room.result) {
        RoomResult.MINE -> BattleColors.Mine
        RoomResult.THEIRS -> BattleColors.Theirs
        RoomResult.TIED -> BattleColors.OnDarkMuted
    }
    val description = "Salle ${room.index + 1}, ${room.name} : $label. Vous ${room.myPv} PV, ${room.myAtk} ATK. Adversaire ${room.theirPv} PV, ${room.theirAtk} ATK."
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BattleColors.Ink.copy(alpha = 0.6f)).padding(8.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(roomThemeGradient(room.art)))
        Column(Modifier.weight(1f)) {
            Text("Salle ${room.index + 1} · ${room.name}", color = BattleColors.OnDark, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text("Vous ${room.myPv} PV · adversaire ${room.theirPv} PV", color = BattleColors.OnDark, fontSize = 13.sp)
            Text("ATK ${room.myAtk} contre ${room.theirAtk}", color = BattleColors.OnDarkMuted, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

internal fun sampleEndGame(result: GameResult = GameResult.VICTORY) = EndGameUi(
    result = result, roomsMine = 2, roomsTheirs = 1,
    rooms = listOf(
        EndRoomUi(0, "IMAX", RoomArt.IMAX, RoomResult.MINE, 9, 4, 12, 7),
        EndRoomUi(1, "Drive-in", RoomArt.DRIVE_IN, RoomResult.THEIRS, 4, 6, 3, 5),
        EndRoomUi(2, "Casting Ouvert", RoomArt.OPEN_CASTING, RoomResult.MINE, 8, 8 - 1, 6, 6),
    ),
    totalPvMine = 21, totalPvTheirs = 17, decidedByPv = false,
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Fin de partie victoire")
@Composable
private fun EndGameVictoryPreview() = EndGamePanel(sampleEndGame(), {}, {}, {}, {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 1.3f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Fin de partie départage x1,3")
@Composable
private fun EndGameTiebreakPreview() = EndGamePanel(
    sampleEndGame(GameResult.DEFEAT).copy(
        roomsMine = 1, roomsTheirs = 1, decidedByPv = true, totalPvMine = 14, totalPvTheirs = 17,
        rooms = sampleEndGame().rooms.mapIndexed { i, r -> if (i == 2) r.copy(result = RoomResult.TIED) else r },
    ),
    {}, {}, {}, {},
)
