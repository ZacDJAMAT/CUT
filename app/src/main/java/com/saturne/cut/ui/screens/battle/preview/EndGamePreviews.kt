package com.saturne.cut.ui.screens.battle.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.screens.battle.GameResult
import com.saturne.cut.ui.screens.battle.endgame.EndGameAnnouncement
import com.saturne.cut.ui.screens.battle.endgame.EndGamePanel
import com.saturne.cut.ui.screens.battle.endgame.sampleEndGame

/**
 * Banc d'essai de la fin de partie : joue le vrai enchaînement (annonce puis panneau) avec des boutons pour changer
 * de résultat ou rejouer. À lancer en mode interactif dans Android Studio (bouton « Interactive » de l'aperçu).
 * L'aperçu n'affiche pas les shaders AGSL : il montre leur repli. Les vrais shaders ne se voient que sur un appareil Android 13+.
 */
@Composable
private fun EndGameTestBench(motion: Boolean = true) {
    var result by remember { mutableStateOf(GameResult.VICTORY) }
    var run by remember { mutableIntStateOf(0) }
    val end = remember(result) { sampleEndGame(result) }
    ProvideMotionEnabled(motion) {
        Box(Modifier.fillMaxSize().background(BattleColors.Ink)) {
            key(result, run) {
                var introDone by remember { mutableStateOf(false) }
                if (introDone) EndGamePanel(end, onViewBoard = {}, onNewGame = { run++ }, onMenu = {})
                else EndGameAnnouncement(end, motion, onDone = { introDone = true })
            }
            // Au-dessus de tout : ces boutons restent cliquables pendant l'annonce
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BenchButton("Victoire", Modifier.weight(1f)) { result = GameResult.VICTORY; run++ }
                BenchButton("Défaite", Modifier.weight(1f)) { result = GameResult.DEFEAT; run++ }
                BenchButton("Égalité", Modifier.weight(1f)) { result = GameResult.DRAW; run++ }
                BenchButton("Rejouer", Modifier.weight(1f)) { run++ }
            }
        }
    }
}

@Composable
private fun BenchButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
    ) { Text(text, fontSize = 11.sp, maxLines = 1) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Banc d'essai (mode interactif)")
@Composable
private fun EndGameTestBenchPreview() = EndGameTestBench()

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Banc d'essai sans animations")
@Composable
private fun EndGameTestBenchReducedMotionPreview() = EndGameTestBench(motion = false)

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Annonce égalité")
@Composable
private fun EndGameDrawAnnouncementPreview() = EndGameAnnouncement(sampleEndGame(GameResult.DRAW), motion = true, onDone = {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Panneau défaite")
@Composable
private fun EndGameDefeatPanelPreview() = EndGamePanel(sampleEndGame(GameResult.DEFEAT), {}, {}, {})

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, name = "Panneau égalité")
@Composable
private fun EndGameDrawPanelPreview() = EndGamePanel(sampleEndGame(GameResult.DRAW), {}, {}, {})
