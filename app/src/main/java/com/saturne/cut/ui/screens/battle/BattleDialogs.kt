package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.ui.components.BilletAmount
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.HandBonusUi
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.battle.board.RoomUi

/** Abandon : demande confirmation avant de perdre la partie en cours et de revenir au menu. */
@Composable
internal fun AbandonDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** Match en ligne misé : les billets perdus en quittant ; null sinon. */
    stakeLoss: Int? = null,
) {
    // Même habillage que la confirmation « Passer le tutoriel » : fond de fiche, confirmation dorée, annulation discrète
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetColors.Background,
        title = { Text("Abandonner la partie ?", style = SheetText.HeaderName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("La partie en cours sera perdue et vous reviendrez au menu.", color = BattleColors.OnDark)
                stakeLoss?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.stake_abandon_loss), color = BattleColors.Gold, fontWeight = FontWeight.Bold)
                        BilletAmount(it, fontSize = 16.sp, color = BattleColors.Gold, iconSize = 18.dp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abandonner", color = BattleColors.Gold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Continuer à jouer", color = SheetSoft) }
        },
    )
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


