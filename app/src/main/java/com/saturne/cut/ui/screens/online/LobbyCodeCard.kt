package com.saturne.cut.ui.screens.online

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface

/** Taille d'un groupe du code affiché : deux groupes de trois se lisent et se dictent mieux qu'un bloc de six. */
private const val CODE_GROUP = 3

/**
 * Le code du salon en grand, en deux groupes (à 200 % de police, le second passe à la ligne au lieu de déborder), et
 * « Partager le code » qui ouvre le partage d'Android avec un texte simple. TalkBack lit le code caractère par caractère.
 */
@Composable
internal fun LobbyCodeCard(code: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val shareTitle = stringResource(R.string.online_lobby_share_title)
    val shareText = stringResource(R.string.online_lobby_share_text, code)
    val spelled = code.toList().joinToString(" ")
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)), shape)
            .border(1.5.dp, BattleColors.Gold, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.online_lobby_code_label), color = BattleColors.OnDarkMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        val description = stringResource(R.string.online_lobby_code_description, spelled)
        Text(
            code.chunked(CODE_GROUP).joinToString(" "),
            color = BattleColors.Gold, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace, letterSpacing = 4.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        )
        TextButton(onClick = { shareCode(context, shareTitle, shareText) }, modifier = Modifier.heightIn(min = 48.dp)) {
            // Le libellé du bouton suffit : l'icône n'ajoute rien pour TalkBack
            Icon(Icons.Filled.Share, contentDescription = null, tint = BattleColors.Gold, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.online_lobby_share), color = BattleColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** Partage du code en texte simple (aucun lien ni composant exporté) ; sans application de partage, rien ne se passe. */
private fun shareCode(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent.createChooser(send, title))
    } catch (e: ActivityNotFoundException) {
        // Aucun destinataire possible : le code reste affiché à l'écran
    }
}

@Preview(widthDp = 360, name = "Code du salon")
@Composable
private fun LobbyCodeCardPreview() = BattlePreviewSurface { LobbyCodeCard("ABC234") }

@Preview(widthDp = 360, fontScale = 2f, name = "Code du salon : police 200 %")
@Composable
private fun LobbyCodeCardLargeFontPreview() = BattlePreviewSurface { LobbyCodeCard("XK7P9Q") }
