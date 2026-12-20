package com.saturne.cut.ui.screens.battle.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface

private val SheetBackground = Color(0xFF2A1B22)
private val SelectedText = Color(0xFF3A2A00)

/**
 * Feuille « Adversaire » du combat en local : le niveau de l'IA, la force de son deck, puis « Jouer ». Elle reste ouverte pendant le
 * tirage du deck adverse, puis redescend quand l'écran « Versus » arrive. [canPlayNow] faux : « Jouer » est inerte (deck encore en chargement).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdversarySheet(
    level: DifficultyLevel,
    onLevelChange: (DifficultyLevel) -> Unit,
    deckSetting: OpponentDeckSetting,
    onDeckSettingChange: (OpponentDeckSetting) -> Unit,
    preparing: Boolean,
    opponentFailed: Boolean,
    onPlay: () -> Unit,
    canPlayNow: Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Le deck adverse est prêt : la feuille redescend (avec son animation) pendant que l'écran « Versus » apparaît, au lieu de rester
    // posée puis de disparaître d'un coup avec la page. Un échec la garde ouverte, avec son message.
    var wasPreparing by remember { mutableStateOf(false) }
    LaunchedEffect(preparing, opponentFailed) {
        if (preparing) wasPreparing = true
        else if (wasPreparing && !opponentFailed) {
            sheetState.hide()
            onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBackground,
    ) { AdversaryContent(level, onLevelChange, deckSetting, onDeckSettingChange, preparing, opponentFailed, onPlay, canPlayNow) }
}

@Composable
private fun AdversaryContent(
    level: DifficultyLevel,
    onLevelChange: (DifficultyLevel) -> Unit,
    deckSetting: OpponentDeckSetting,
    onDeckSettingChange: (OpponentDeckSetting) -> Unit,
    preparing: Boolean,
    opponentFailed: Boolean,
    onPlay: () -> Unit,
    canPlayNow: Boolean,
) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            stringResource(R.string.home_adversary_title), color = BattleColors.OnDark, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        SectionLabel(stringResource(R.string.home_adversary_level))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in DifficultyLevel.entries) {
                Choice(
                    "${option.number}", option == level, !preparing, { onLevelChange(option) },
                    Modifier.weight(1f).height(56.dp), fontSize = 20.sp,
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_adversary_easy), color = BattleColors.OnDarkMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.home_adversary_expert), color = BattleColors.OnDarkMuted, fontSize = 13.sp)
        }
        SectionLabel(stringResource(R.string.home_adversary_deck))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in OpponentDeckSetting.entries) {
                Choice(
                    when (option) {
                        OpponentDeckSetting.WEAK -> stringResource(R.string.home_adversary_weaker)
                        OpponentDeckSetting.EQUAL -> stringResource(R.string.home_adversary_equal)
                        OpponentDeckSetting.STRONG -> stringResource(R.string.home_adversary_stronger)
                    },
                    option == deckSetting, !preparing, { onDeckSettingChange(option) }, Modifier.weight(1f).heightIn(min = 52.dp), fontSize = 14.sp,
                )
            }
        }
        if (opponentFailed) {
            Text(stringResource(R.string.home_adversary_failed), color = BattleColors.PvHurt, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        HomeButton(
            stringResource(if (preparing) R.string.home_adversary_preparing else R.string.home_adversary_play), onClick = onPlay,
            modifier = Modifier.padding(top = 4.dp), enabled = !preparing && canPlayNow,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = BattleColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
}

/** Un choix d'un groupe : or plein quand il est retenu, sombre cerné d'or sinon. */
@Composable
private fun Choice(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier, fontSize: androidx.compose.ui.unit.TextUnit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape)
            .background(if (selected) BattleColors.Gold else BattleColors.Ink)
            .border(1.dp, BattleColors.Gold.copy(alpha = if (selected) 1f else 0.55f), shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) SelectedText else BattleColors.Gold, fontSize = fontSize, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    }
}

@Preview(widthDp = 360, name = "Feuille Adversaire")
@Composable
private fun AdversaryPreview() = BattlePreviewSurface {
    Box(Modifier.background(SheetBackground)) {
        AdversaryContent(DifficultyLevel.FIVE, {}, OpponentDeckSetting.WEAK, {}, preparing = false, opponentFailed = false, onPlay = {}, canPlayNow = true)
    }
}
