package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.BattleColors

private fun RecapKind.icon(): ImageVector = when (this) {
    RecapKind.YOUR_PLAY -> Icons.Filled.Person
    RecapKind.OPPONENT_PLAY -> Icons.Filled.PersonOutline
    RecapKind.NO_COMBAT -> Icons.Filled.Block
    RecapKind.DAMAGE_DEALT -> Icons.Filled.Bolt
    RecapKind.DAMAGE_TAKEN -> Icons.Filled.HeartBroken
    RecapKind.FLOP -> Icons.Filled.Cancel
    RecapKind.CAPTURE -> Icons.Filled.Flag
    RecapKind.INFO -> Icons.Filled.Info
}

/**
 * « Tour n · ce qui s'est passé » : une ligne de bilan par salle, détails repliés. Fermable (bouton, croix, toucher hors du panneau).
 * Chaque ligne commence par un sujet écrit (Vous, L'adversaire, FLOP…) : l'icône n'est qu'un repère de plus.
 */
@Composable
fun TurnRecapPanel(recap: TurnRecap, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClickLabel = "Fermer le récapitulatif", onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(8.dp).heightIn(max = 640.dp)
                .clip(RoundedCornerShape(16.dp)).background(BattleColors.Panel)
                .clickable(enabled = false, onClick = {}),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    recap.title, color = BattleColors.Gold, fontSize = 18.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f).semantics { heading(); liveRegion = LiveRegionMode.Polite },
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = BattleColors.OnDark)
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                recap.intro?.let { Text(it, color = BattleColors.OnDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp) }
                recap.rooms.forEach { RoomSection(it) }
                recap.footer.forEach { Line(RecapLine(RecapKind.INFO, it)) }
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = BattleColors.Action, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(min = 48.dp),
            ) { Text("Continuer", fontSize = 16.sp, fontWeight = FontWeight.Black) }
        }
    }
}

/**
 * UNE ligne de bilan par salle (« Salle 1 : vous menez 9 PV à 4 »). Les détails (poses, dégâts, flops) sont repliés
 * et n'existent que pour les salles où quelque chose s'est passé.
 */
@Composable
private fun RoomSection(room: RecapRoom) {
    var expanded by rememberSaveable(room.roomIndex, room.bilan) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BattleColors.Ink.copy(alpha = 0.55f)),
    ) {
        val rowModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 10.dp)
        Row(
            if (room.hasEvents) {
                rowModifier.clickable(
                    onClickLabel = if (expanded) "Masquer le détail" else "Voir le détail", role = Role.Button, onClick = { expanded = !expanded },
                )
            } else rowModifier,
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                room.bilan.ifEmpty { room.title }, color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (room.hasEvents) {
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null, tint = BattleColors.OnDarkMuted,
                )
            }
        }
        if (expanded) {
            Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(room.title, color = BattleColors.OnDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                room.lines.forEach { Line(it) }
                room.damageSummary?.let { Text(it, color = BattleColors.Atk, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Line(line: RecapLine) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(line.kind.icon(), contentDescription = null, tint = BattleColors.OnDarkMuted, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Text(line.text, color = BattleColors.OnDark, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
    }
}

// --- Aperçu ------------------------------------------------------------------------------------

internal fun sampleRecap(): TurnRecap = TurnRecapBuilder.build(
    turn = 4,
    events = listOf(
        CardPlaced(Side.A, 1, 0, 0), CardPlaced(Side.B, 12, 0, 0), CardPlaced(Side.B, 13, 2, 0),
        DamageDealt(0, Side.A, 12, 5, 1), DamageDealt(0, Side.B, 1, 3, 0), CardFlopped(Side.B, 12, 0),
        CombatSkipped(1, CombatSkipReason.DRIVE_IN),
        TurnStarted(5), RoomRevealed(2, RoomEffect.ARMORED),
    ),
    names = mapOf(1 to "Inception", 12 to "Hulk", 13 to "Catwoman"),
    roomLabels = listOf("IMAX", "Drive-in", "Salle mystère"),
    standings = listOf(RoomStanding(9, 4), RoomStanding(4, 4), RoomStanding(2, 3)),
    config = BattleConfig(),
)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Récap de tour")
@Composable
private fun TurnRecapPanelPreview() = TurnRecapPanel(sampleRecap(), onDismiss = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 1.3f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES, name = "Récap police x1,3")
@Composable
private fun TurnRecapPanelBigFontPreview() = TurnRecapPanel(sampleRecap(), onDismiss = {})
