package com.saturne.cut.ui.screens.simulator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.ui.screens.shop.labelRes
import com.saturne.cut.ui.screens.shop.nameRes

private val SelectedColor = Color(0xFF6B5420)
private val IdleColor = Color(0xFF27233A)
private const val OPTION_TEXT_SIZE_SP = 12

/** Choix du niveau et du type de pack simulés : le simulateur tire avec les mêmes règles que la boutique. */
@Composable
internal fun SimulatorPackPicker(
    selection: SimulatorSelection,
    onTierSelected: (PackTier) -> Unit,
    onFamilySelected: (PackFamily?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionRow(
            options = PackTier.entries,
            selected = selection.tier,
            label = { stringResource(it.nameRes()) },
            onSelect = onTierSelected,
        )
        OptionRow(
            options = listOf<PackFamily?>(null) + PackFamily.entries,
            selected = selection.family,
            label = { stringResource(it?.labelRes() ?: R.string.simulator_family_all) },
            onSelect = onFamilySelected,
        )
    }
}

@Composable
private fun <T> OptionRow(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { option ->
            Button(
                onClick = { onSelect(option) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (option == selected) SelectedColor else IdleColor),
            ) {
                Text(label(option), fontSize = OPTION_TEXT_SIZE_SP.sp, maxLines = 1)
            }
        }
    }
}
