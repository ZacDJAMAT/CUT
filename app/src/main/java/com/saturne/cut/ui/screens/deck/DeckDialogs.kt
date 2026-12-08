package com.saturne.cut.ui.screens.deck

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant

/** Confirmation avant de vider un deck : les cartes reviennent dans la collection, rien n'est perdu. */
@Composable
internal fun ClearDeckDialog(number: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) { ClearDeckContent(number, onConfirm, onDismiss) }
}

@Composable
private fun ClearDeckContent(number: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(shape).background(BattleColors.Panel)
            .border(2.dp, BattleColors.Gold, shape).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "VIDER LE DECK $number ?", color = BattleColors.Gold, fontSize = 19.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Les 12 places redeviennent libres. Les cartes restent dans ta collection.", color = BattleColors.OnDark, fontSize = 15.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SlantedButton("ANNULER", onDismiss, SlantedVariant.ACTION, Modifier.weight(1f).height(52.dp))
            SlantedButton("VIDER", onConfirm, SlantedVariant.DANGER, Modifier.weight(1f).height(52.dp), leaning = false)
        }
    }
}

@Preview(widthDp = 360, name = "Fenêtre : vider le deck")
@Composable
private fun ClearDeckDialogPreview() = BattlePreviewSurface { ClearDeckContent(3, {}, {}) }
